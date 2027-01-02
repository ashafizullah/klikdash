package com.ashafizullah.klikdash;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Point;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Display;
import android.view.WindowManager;
import android.widget.TextView;

import java.io.IOException;
import java.lang.ref.WeakReference;

/**
 * Rotasi layar sistem (user_rotation) selama KlikDash jadi home.
 *
 * Home kembali ke rotasi bawaan firmware. Aplikasi seperti Maps bisa memutar layar ke potret, dan headunit tanpa
 * sensor putar membiarkannya begitu setelah aplikasi itu ditutup. Firmware NWD mengabaikan setRequestedOrientation
 * dari home, jadi rotasinya dikembalikan lewat pengaturan sistem (ADB lokal, seperti Tweaks). Rotasi bawaan dicatat
 * saat headunit baru menyala; NWD: ro.boot.nwd.orientation (atau .rotation). Belum diketahui: dibiarkan (mis. headunit tegak).
 * Orientasi dipilih di Pengaturan (lihat Orientation): di NWD diputar ke sana dengan cara yang sama, di headunit
 * lain setRequestedOrientation dari Theme.apply sudah cukup.
 *
 * Pengaturan sistem itu tetap tersimpan setelah KlikDash di-uninstall, dan rotasi bawaan bisa salah ditebak (arti property
 * NWD beda antar platform). Maka:
 * <ul>
 *   <li>keadaan sebelum KlikDash mengubahnya dicatat ({@link #BASE}) dan dipulihkan saat kembali ke launcher bawaan
 *   ({@link #restoreCmd});</li>
 *   <li>OTOMATIS hanya memutar diam-diam ke arah yang sudah terbukti: home pernah tampil begitu tanpa diputar KlikDash, atau
 *   pengguna menjawab. Selain itu ditanya dulu ("Layar sudah benar?", 15 detik). Tanpa jawaban: dikembalikan, dan
 *   KlikDash tidak memutarnya lagi sampai orientasi dipilih di Pengaturan.</li>
 * </ul>
 */
final class SystemRotation {
    /** Keadaan asli ({@link State}), dan rotasi yang terakhir ditulis KlikDash. */
    private static final String BASE = "rotBase", SET = "rotSet";
    /** Rotasi yang terbukti benar untuk OTOMATIS, dan user_rotation saat itu: bila berubah, ada yang mengaturnya di luar KlikDash. */
    private static final String OK = "rotOk", SEEN = "rotSeen";
    /** Jawaban pengguna: rotasi yang benar; atau tidak dijawab: jangan putar sendiri lagi. */
    private static final String RIGHT = "rotRight", NEVER = "rotNever";
    /** Pertanyaan yang belum dijawab: "rotasi baru;keadaan sebelumnya". Tetap ada bila headunit mati sebelum dijawab. */
    private static final String ASK = "rotAsk";
    private static final int ASK_S = 15;

    private SystemRotation() { }

    /** Keadaan rotasi pada satu saat; disimpan sebagai "auto,user,rot,land". */
    private static final class State {
        final int auto, user, rot, land;

        State(int auto, int user, int rot, int land) {
            this.auto = auto;
            this.user = user;
            this.rot = rot;
            this.land = land;
        }

        static State now(Context c) {
            Display d = display(c);
            Point p = new Point();
            d.getRealSize(p);
            return new State(Settings.System.getInt(c.getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0),
                    user(c), d.getRotation(), p.x > p.y ? 1 : 0);
        }

        static State parse(String s) {
            if (s == null) return null;
            try {
                String[] v = s.split(",");
                return new State(Integer.parseInt(v[0]), Integer.parseInt(v[1]), Integer.parseInt(v[2]), Integer.parseInt(v[3]));
            } catch (RuntimeException e) {
                return null;
            }
        }

        @Override public String toString() { return auto + "," + user + "," + rot + "," + land; }
    }

    @SuppressWarnings("deprecation")
    private static Display display(Context c) {
        return ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay();
    }

    private static int user(Context c) {
        return Settings.System.getInt(c.getContentResolver(), Settings.System.USER_ROTATION, 0);
    }

    private static volatile Integer nwdRotation;

    /** Property rotasi NWD sebagai Surface.ROTATION_* (0–3), atau -1. degrees: nilainya 0/90/180/270. */
    private static int nwdProp(String name, boolean degrees) {
        int v;
        try { v = Integer.parseInt(HomeSwitch.getprop(name).trim()); } catch (NumberFormatException e) { return -1; }
        if (v >= 90 && v % 90 == 0) v /= 90; // derajat → Surface.ROTATION_*
        else if (degrees && v != 0) return -1;
        return v >= 0 && v <= 3 ? v : -1;
    }

    private static int nwd() {
        if (nwdRotation == null) { // getprop menjalankan proses: sekali saja
            int r = -1;
            if (HomeSwitch.isNwd()) {
                // ro.boot.nwd.orientation (derajat) dulu: arti ro.boot.nwd.rotation beda antar platform. Panel 720x1280
                // yang sama: K2401 orientation=90 rotation=1, K4811 (Orca Pro G2+) orientation=90 rotation=0, padahal
                // keduanya mendatar di 90°; rotation=0 di K4811 membuat OTOMATIS memutar layar ke tegak.
                r = nwdProp("ro.boot.nwd.orientation", true);
                if (r < 0) r = nwdProp("ro.boot.nwd.rotation", false);
            }
            nwdRotation = r;
        }
        return nwdRotation;
    }

    // ---------------------------------------------------------------- home tampil

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** Home yang sedang di depan: diputar berarti dibuat ulang, jadi pertanyaannya pindah ke home yang baru. */
    private static WeakReference<HomeActivity> front = new WeakReference<>(null);
    private static volatile boolean asking;
    private static Sheet sheet;
    private static TextView count;
    private static int left;

    /** Dari onResume home. */
    static void keep(HomeActivity h) {
        front = new WeakReference<>(h);
        if (asking) {
            MAIN.post(SystemRotation::show); // sesudah onResume selesai
            return;
        }
        // Di thread latar: getprop pertama menjalankan 2–3 proses, ±50–70 ms di onResume saat cold start (atrace).
        SharedPreferences p = h.prefs;
        new Thread(() -> check(h, p), "orientation").start();
    }

    /** Dari onPause home: hitung mundur hanya jalan selama pertanyaannya terlihat, dan mulai lagi saat home kembali. */
    static void pause(HomeActivity h) {
        if (front.get() == h) front.clear();
        close();
    }

    private static synchronized void check(Context c, SharedPreferences p) {
        if (asking) return;
        int nwd = nwd(), mode = Orientation.mode(p);
        State now = State.now(c);
        if (State.parse(p.getString(BASE, null)) == null) p.edit().putString(BASE, now.toString()).apply();

        // NWD: rotasi bawaan dari firmware, bukan yang dicatat saat boot. Catatan itu bisa salah (home pertama dibuat
        // sebelum firmware memutar layar, atau rotasi aplikasi lain) dan lalu terkunci lewat user_rotation.
        int want = nwd >= 0 ? nwd : p.getInt("homeRotation", -1);
        if (mode != Orientation.AUTO) {
            if (!HomeSwitch.isNwd()) return;
            want = Orientation.rotation(mode, display(c), want);
            if (want >= 0 && want <= 3 && want != now.rot) turn(c, p, want, now.auto == 1);
            return;
        }

        String open = p.getString(ASK, null);
        if (open != null) {
            if (open.startsWith(now.rot + ";")) { // headunit mati sebelum dijawab, dan layarnya masih di arah itu
                asking = true;
                MAIN.post(SystemRotation::show);
                return;
            }
            p.edit().remove(ASK).apply();
        }
        int right = p.getInt(RIGHT, -1);
        if (right >= 0) want = right;
        if (want < 0 || want > 3) return;
        if (now.rot == want) {
            if (p.getInt(OK, -1) != want || p.getInt(SEEN, -1) != now.user) {
                p.edit().putInt(OK, want).putInt(SEEN, now.user).apply();
            }
            return;
        }
        if (p.getBoolean(NEVER, false)) return;
        // Putar otomatis mati dan user_rotation bukan lagi yang terakhir dilihat: diatur pengguna atau aplikasi lain
        // (mis. KlikPutar), jadi jangan dibalik diam-diam.
        boolean known = right >= 0 || p.getInt(OK, -1) == want && (now.auto == 1 || p.getInt(SEEN, -1) == now.user);
        if (known) turn(c, p, want, now.auto == 1);
        else ask(c, p, want, now);
    }

    /** Putar ke arah yang belum terbukti, lalu tanyakan. */
    private static void ask(Context c, SharedPreferences p, int want, State before) {
        p.edit().putString(ASK, want + ";" + before).commit(); // sebelum diputar: headunit bisa mati kapan saja
        asking = true;
        if (turn(c, p, want, before.auto == 1)) {
            long end = SystemClock.elapsedRealtime() + 4000;
            while (display(c).getRotation() != want && SystemClock.elapsedRealtime() < end) SystemClock.sleep(100);
            if (display(c).getRotation() == want) {
                MAIN.post(SystemRotation::show);
                return;
            }
            // Firmware mengabaikannya: tidak ada yang perlu ditanyakan, dan jangan dicoba tiap home tampil.
            if (turn(c, p, before.user, before.auto == 1)) p.edit().putBoolean(NEVER, true).apply();
        }
        p.edit().remove(ASK).apply();
        asking = false;
    }

    /** Kunci sebentar ke rotasi itu, lalu kembalikan putar otomatis bila tadinya aktif (rotasi tetap di sana). */
    private static String cmd(int rot, boolean free) {
        return "settings put system accelerometer_rotation 0; settings put system user_rotation " + rot
                + (free ? "; settings put system accelerometer_rotation 1" : "");
    }

    private static boolean turn(Context c, SharedPreferences p, int rot, boolean free) {
        try {
            Tweaks.exec(cmd(rot, free));
        } catch (IOException e) { // ADB tidak aktif, atau terputus sesudah perintahnya jalan
            if (user(c) != rot) return false;
        }
        p.edit().putInt(SET, rot).putInt(SEEN, rot).apply();
        return true;
    }

    // ---------------------------------------------------------------- "Layar sudah benar?"

    private static final Runnable TICK = new Runnable() {
        @Override public void run() {
            HomeActivity h = front.get();
            if (sheet == null || h == null) return;
            if (--left <= 0) {
                sheet.dismiss();
                answer(h, false, false);
                return;
            }
            count.setText(h.getString(R.string.home_turn_text, left));
            MAIN.postDelayed(this, 1000);
        }
    };

    private static void show() {
        HomeActivity h = front.get();
        if (!asking || sheet != null || h == null || !h.resumed || h.isFinishing() || h.isDestroyed()) return;
        left = ASK_S;
        sheet = new Sheet(h, HomeActivity.AMBER, h.getString(R.string.home_turn_tag), h.getString(R.string.home_turn_title),
                HelpVideo.NONE).modal();
        count = sheet.live(h.getString(R.string.home_turn_text, left));
        sheet.key(h.getString(R.string.home_turn_no), false, () -> answer(h, false, true))
                .key(h.getString(R.string.home_turn_yes), true, () -> answer(h, true, true))
                .show();
        MAIN.postDelayed(TICK, 1000);
    }

    private static void close() {
        MAIN.removeCallbacks(TICK);
        if (sheet != null) sheet.dismiss();
        sheet = null;
        count = null;
    }

    private static void answer(HomeActivity h, boolean yes, boolean answered) {
        close();
        SharedPreferences p = h.prefs;
        new Thread(() -> settle(h, p, yes, answered), "orientation").start();
    }

    private static synchronized void settle(HomeActivity h, SharedPreferences p, boolean yes, boolean answered) {
        String s = p.getString(ASK, "");
        State before = State.parse(s.substring(s.indexOf(';') + 1));
        if (yes || before == null) {
            State now = State.now(h);
            // Arah yang benar tidak bergantung launcher: kembali ke launcher bawaan juga ke arah ini.
            p.edit().putInt(RIGHT, now.rot).putString(BASE, now.toString()).remove(ASK).apply();
            asking = false;
            return;
        }
        if (!turn(h, p, before.rot, before.auto == 1)) {
            asking = false; // ASK tetap: ditanya lagi saat home tampil lagi
            notice(R.string.home_turn_failed, true);
            return;
        }
        SharedPreferences.Editor e = p.edit().putString(BASE, before.toString()).remove(ASK);
        if (answered) e.putInt(RIGHT, before.rot);
        else e.putBoolean(NEVER, true);
        e.apply();
        asking = false;
        notice(R.string.home_turn_back, false);
    }

    /** Di home yang baru: memutar layar kembali membuat home dibuat ulang. */
    private static void notice(int text, boolean failed) {
        MAIN.postDelayed(() -> {
            HomeActivity h = front.get();
            if (h == null) return;
            if (failed) Notice.fail(h, h.getString(text)); else Notice.info(h, h.getString(text));
        }, 1500);
    }

    // ---------------------------------------------------------------- pengaturan dan launcher bawaan

    /** Orientasi dipilih (lagi) di Pengaturan: jawaban dan catatan OTOMATIS dimulai dari awal. */
    static SharedPreferences.Editor forget(SharedPreferences.Editor e) {
        asking = false;
        return e.remove(OK).remove(SEEN).remove(RIGHT).remove(NEVER).remove(ASK);
    }

    /**
     * Perintah ADB (diakhiri "; ") yang mengembalikan arah layar sebelum KlikDash mengubahnya, atau "" bila KlikDash tidak
     * mengubahnya atau setelannya sudah diganti lagi oleh yang lain.
     */
    static String restoreCmd(Context c, SharedPreferences p) {
        State base = State.parse(p.getString(BASE, null));
        if (base == null || p.getInt(SET, -1) != user(c)) return "";
        // KlikDash dipasang saat layarnya sudah telanjur tegak, lalu MENDATAR dipilih untuk membetulkannya: jangan dirusak lagi.
        if (Orientation.mode(p) == Orientation.LANDSCAPE && base.land == 0) return "";
        return cmd(base.rot, base.auto == 1) + "; ";
    }
}
