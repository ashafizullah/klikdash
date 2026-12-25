package com.ashafizullah.klikdash;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.os.UserManager;
import android.text.TextUtils;
import android.view.View;
import android.view.WindowInsets;

import java.io.IOException;
import java.util.List;

/**
 * Aplikasi pilihan pengguna di home (Maps, Waze, YouTube, ...), menggantikan kotak pintasan (Pengaturan › TAMPILAN HOME).
 * Home tetap home biasa di belakang; aplikasinya dibuka sebagai jendela freeform tepat di atas tempat kotak pintasan,
 * lewat {@code am} di ADB lokal seperti {@link SplitScreen}. Panel jam di sampingnya tetap bisa disentuh tanpa menutupnya.
 *
 * Tombol Home menaruh home di atas semua jendela, jadi aplikasinya dibawa ke depan lagi tiap kali home paling depan dan
 * tidak ada yang tampil di atasnya (laci, dialog, sambutan). Sebaliknya home dibawa ke depan ({@link #raise}) saat laci
 * dibuka. Ubin aplikasi itu sendiri membukanya selayar penuh; navigasinya tidak terputus karena task-nya tetap sama.
 *
 * ADB mati (di sebagian headunit tertutup lagi tiap dinyalakan ulang) atau firmware menolak jendela freeform: home kembali
 * ke kotak pintasan biasa, dan aplikasinya tampil lagi sendiri begitu bisa ({@link #now}, {@link Watch}).
 *
 * Android 10+: di versi lebih lama home disembunyikan atau dijeda sistem di belakang jendela freeform.
 */
final class AppPane {
    static final String PREF = "homeApp";
    /** Aplikasi yang pernah tampil di home dan belum dikembalikan ke layar penuh, lihat {@link #openFull}. */
    private static final String PAST = "homeAppPast";
    /** Intent dari {@link #raise}: bukan tombol Home, jadi laci tidak ditutup. */
    static final String RAISE = "raise";
    /** Boot saat firmware menolak jendela freeform: tidak dicoba lagi sampai headunit dinyalakan ulang. */
    private static final String BLOCKED = "homeAppBlocked";
    private static final int IDLE = 0, OPENING = 1, NO_ADB = 2, NEED_REBOOT = 3, PAUSED = 4, SPLIT = 5;

    /** Dipakai semua home (juga yang dibangun ulang): perintah tidak pernah tumpang tindih. */
    private static Handler worker;

    private static synchronized Handler worker() {
        if (worker == null) {
            HandlerThread t = new HandlerThread("app-pane");
            t.start();
            worker = new Handler(t.getLooper());
        }
        return worker;
    }

    /** ADB terakhir kali menjawab. Proses baru mulai dari kotak pintasan sampai {@link Watch} memastikannya. */
    private static volatile boolean ready;
    private static long readyAt;
    /** Setelah gagal: {@link Watch} menunggu sampai saat ini, makin lama bila ADB putus-putus, supaya home tidak bolak-balik. */
    private static long probeAt, retry = 10_000;
    /** Pesan untuk home pengganti (kotak pintasan): kenapa aplikasinya tidak tampil. */
    private static String tell;
    private static boolean toldAdb;

    /**
     * Letak jendela aplikasinya yang sedang tampil, atau null. Statis: home yang dibangun ulang (layar berputar, tema berganti)
     * tetap tertutup jendela itu dan tidak menerima kabar "paling depan", jadi harus tahu aplikasinya perlu dipindah.
     */
    private static volatile Rect shownAt;

    private final HomeActivity h;
    final ComponentName cn;
    final Frame view;
    private final String label;
    private int state = IDLE;
    /** Home paling depan (menutupi jendela aplikasinya). */
    private boolean top;
    private boolean busy, dead, failed;
    private long holdUntil;
    private ComponentName launched;
    private final long[] opened = new long[5];
    private int openedN;

    AppPane(HomeActivity h, ComponentName cn) {
        this.h = h;
        this.cn = cn;
        String l = StartApp.label(h, cn);
        label = l != null ? l : "";
        view = new Frame(h);
        java.util.Set<String> past = past(h.prefs);
        if (past.add(cn.flattenToString())) h.prefs.edit().putStringSet(PAST, past).apply();
    }

    private static java.util.Set<String> past(SharedPreferences p) {
        return new java.util.HashSet<>(p.getStringSet(PAST, java.util.Collections.emptySet()));
    }

    /**
     * Android 10+ mengingat jendela freeform tiap aplikasi: yang pernah tampil di home akan terus terbuka mengambang dari
     * pintasannya, juga setelah pilihannya diganti. Di sini dibuka selayar penuh; sekali berhasil, Android mengingat itu.
     * true bila {@code cn} ditangani di sini.
     */
    static boolean openFull(HomeActivity h, ComponentName cn) {
        if (!supported() || !past(h.prefs).contains(cn.flattenToString())) return false;
        Rect all = screen(h);
        worker().post(() -> {
            boolean done;
            try {
                SplitScreen.Task t = find(h, cn, list("am start --windowingMode 1 " + intent(cn)));
                if (t != null && t.stack.mode.equals("freeform")) t = find(h, cn, move(h, t, 1));
                done = t != null && !t.stack.mode.equals("freeform");
                if (t == null) throw new IOException("tidak terbuka");
            } catch (IOException e) { // ADB mati: jendela sebesar layar, dicoba lagi lain kali
                h.runOnUiThread(() -> {
                    // Android 10-11 mengabaikan mode layar penuh di sini: jendela freeform sebesar layar.
                    boolean full = Build.VERSION.SDK_INT >= 31;
                    android.app.ActivityOptions a = android.app.ActivityOptions.makeBasic();
                    android.os.Bundle o = (full ? a : a.setLaunchBounds(all)).toBundle();
                    o.putInt("android.activity.windowingMode", full ? 1 : 5);
                    h.apps.start(cn, o);
                });
                return;
            }
            if (!done) return;
            h.runOnUiThread(() -> {
                java.util.Set<String> past = past(h.prefs);
                if (past.remove(cn.flattenToString())) h.prefs.edit().putStringSet(PAST, past).apply();
            });
        });
        return true;
    }

    /** Android 10-11: pindahkan task ke stack bermode {@code mode} lewat {@link SplitAnchor}, karena am start tidak mengubahnya. */
    private static List<SplitScreen.Stack> move(HomeActivity h, SplitScreen.Task t, int mode) throws IOException {
        String anchor = h.getPackageName() + "/" + (mode == 5 ? SplitAnchor.class : FullAnchor.class).getName(), want = mode == 5 ? "freeform" : "fullscreen";
        SplitScreen.Task a = null;
        List<SplitScreen.Stack> now = list("am start --windowingMode " + mode + " -n " + anchor);
        for (SplitScreen.Stack s : now) {
            for (SplitScreen.Task x : s.tasks) if (x.cn.equals(anchor) && s.mode.equals(want)) a = x;
        }
        if (a != null) now = list("am stack move-task " + t.id + " " + a.stack.id + " true");
        SplitAnchor.dismiss();
        return now;
    }

    static boolean supported() { return Build.VERSION.SDK_INT >= 29; }

    /** Aplikasi yang dipilih untuk home, atau null: kotak pintasan (juga bila aplikasinya sudah dihapus). */
    static ComponentName get(Context c, SharedPreferences p) {
        String s = supported() ? p.getString(PREF, null) : null;
        ComponentName cn = s != null ? ComponentName.unflattenFromString(s) : null;
        return cn != null && StartApp.label(c, cn) != null ? cn : null;
    }

    /** Seperti {@link #get}, tapi null juga selama aplikasinya tidak bisa ditampilkan: home memakai kotak pintasan. */
    static ComponentName now(Context c, SharedPreferences p) {
        return ready && !blocked(p) ? get(c, p) : null;
    }

    /** Dipilih di Pengaturan dan ADB baru saja menjawab {@link #PREPARE}: langsung dicoba, juga bila tadi ditolak firmware. */
    static void choose(SharedPreferences p, ComponentName cn) {
        p.edit().putString(PREF, cn.flattenToString()).remove(BLOCKED).apply();
        adb(true);
    }

    private static void adb(boolean on) {
        long now = SystemClock.elapsedRealtime();
        if (on && !ready) readyAt = now;
        if (!on) {
            retry = ready && now - readyAt < 60_000 ? Math.min(retry * 2, 300_000) : 10_000;
            probeAt = now + retry;
        }
        ready = on;
    }

    /**
     * {@code o} aplikasi yang sama dengan pilihan di home. Aplikasi KlikDash sendiri (Al-Qur'an, Dzikir, ...) satu paket
     * dengan home, jadi dibandingkan per layar, bukan per paket.
     */
    private boolean same(ComponentName o) { return same(h, cn, o); }

    private static boolean same(Context h, ComponentName cn, ComponentName o) {
        return cn.getPackageName().equals(h.getPackageName()) ? cn.equals(o) : cn.getPackageName().equals(o.getPackageName());
    }

    /** Task aplikasinya yang paling depan, atau null. */
    private SplitScreen.Task find(List<SplitScreen.Stack> stacks) { return find(h, cn, stacks); }

    private static SplitScreen.Task find(Context h, ComponentName cn, List<SplitScreen.Stack> stacks) {
        for (SplitScreen.Stack s : stacks) {
            for (int i = s.tasks.size() - 1; i >= 0; i--) {
                ComponentName t = ComponentName.unflattenFromString(s.tasks.get(i).cn);
                if (t != null && same(h, cn, t)) return s.tasks.get(i);
            }
        }
        return null;
    }

    /** Izin jendela freeform; sebagian firmware baru menerimanya setelah dinyalakan ulang. */
    static final String PREPARE = "settings put global enable_freeform_support 1; settings put global force_resizable_activities 1";

    static boolean blocked(SharedPreferences p) {
        String b = p.getString(BLOCKED, null);
        return b != null && b.equals(HomeActivity.bootId());
    }

    // ---------------------------------------------------------------- kapan aplikasinya tampil

    private final Runnable check = this::check;

    /** Sesuatu berubah (home ke depan, laci atau dialog ditutup, kunci dibuka): aplikasinya mungkin perlu dibuka. */
    void update() {
        if (dead) return;
        view.removeCallbacks(check);
        view.postDelayed(check, 60);
    }

    /** Home paling depan (true), atau jendela aplikasinya/aplikasi lain (false). */
    void top(boolean on) {
        top = on;
        if (on) {
            shownAt = null;
            update();
        } else {
            view.removeCallbacks(check);
        }
    }

    void close() {
        dead = true;
        view.removeCallbacks(check);
        view.removeCallbacks(keep);
    }

    /** Aplikasinya sedang tampil di samping panel jam. */
    boolean shown() { return !top && h.resumed; }

    private void check() {
        view.removeCallbacks(check);
        if (dead || !top || busy || state == NEED_REBOOT || state == PAUSED) return;
        long wait = holdUntil - SystemClock.uptimeMillis();
        if (wait > 0 || h.locked || h.overlaid() || h.saverShown() || view.getWidth() == 0
                || !h.getSystemService(UserManager.class).isUserUnlocked()) {
            view.postDelayed(check, Math.max(wait, 1000)); // sambutan, dialog, dll. tidak selalu memberi kabar saat ditutup
            return;
        }
        if (SplitScreen.active) {
            set(SPLIT);
            view.postDelayed(check, 1000);
            return;
        }
        // Aplikasinya terus tertutup (macet saat dibuka): berhenti mencoba, tunggu diketuk.
        long now = SystemClock.uptimeMillis();
        if (openedN >= opened.length && now - opened[openedN % opened.length] < 15_000) {
            openedN = 0;
            set(PAUSED);
            return;
        }
        opened[openedN++ % opened.length] = now;
        open(null);
    }

    /** Tempatnya berpindah selagi aplikasinya tampil. */
    private void moved() {
        if (dead || top || busy || !h.resumed || shownAt == null || view.getWidth() == 0 || shownAt.equals(place())) return;
        open(null);
    }

    private final Runnable keep = this::keepNow;
    /** Ukuran yang diberikan firmware walau yang diminta {@link #shownAt} (mis. ukuran minimum aplikasinya). */
    private Rect settled;

    /**
     * Selama aplikasinya tampil: tiap 5 detik jendelanya dikembalikan ke tempatnya bila tergeser. Bilah judul dan pinggir
     * jendela freeform (30dp di luarnya) bisa terseret jari, dan sistem tidak memberi kabar ke home.
     */
    void keep() {
        view.removeCallbacks(keep);
        if (!dead && !top && shownAt != null) view.postDelayed(keep, 5000);
    }

    private void keepNow() {
        Rect b = shownAt;
        if (dead || top || b == null || !h.resumed) return; // dilanjutkan opened() atau onResume
        if (busy || SplitScreen.active) {
            keep();
            return;
        }
        Rect ok = settled;
        worker().post(() -> {
            Rect now = null;
            try {
                SplitScreen.Task t = find(SplitScreen.parse(Tweaks.exec("am stack list")));
                // Selayar penuh (tombol di bilah judul) = keinginan pengguna: dibiarkan.
                if (t != null && t.stack.mode.equals("freeform") && !t.bounds.isEmpty() && !t.bounds.equals(b)
                        && !t.bounds.equals(ok) && b.equals(shownAt)) {
                    t = find(list("am task resize " + t.id + size(b)));
                    if (t != null) now = t.bounds;
                }
            } catch (IOException ignored) { } // ADB mati: ditangani saat home tampil lagi
            Rect got = now;
            h.runOnUiThread(() -> {
                if (got != null && b.equals(shownAt)) settled = got;
                keep();
            });
        });
    }

    private static String size(Rect b) { return " " + b.left + " " + b.top + " " + b.right + " " + b.bottom; }

    private void set(int s) {
        if (state == s) return;
        state = s;
        view.invalidate();
    }

    /** Tempatnya diketuk selagi aplikasinya tidak ada. */
    private void tap() {
        if (busy) return;
        openedN = 0;
        open(null);
    }

    /**
     * Aplikasi dibuka dari home: aplikasinya jangan muncul lagi di atasnya. true bila ditangani di sini (aplikasi itu
     * sendiri: selayar penuh).
     */
    boolean launch(ComponentName a) {
        holdUntil = SystemClock.uptimeMillis() + 1500;
        launched = a;
        shownAt = null;
        update();
        if (!same(a) || state == NEED_REBOOT || state == NO_ADB) return false;
        open(screen());
        return true;
    }

    /** Laci atau dialog akan tampil di home: bawa home ke atas jendela aplikasinya. */
    void raise() {
        if (top || !h.resumed) return;
        holdUntil = Math.max(holdUntil, SystemClock.uptimeMillis() + 1000); // dialog baru memegang fokus sesaat kemudian
        // Bukan AppTask.moveToFront: di Android 10 jendelanya tetap tergambar di atas home.
        h.startActivity(new Intent(h, HomeActivity.class).putExtra(RAISE, true).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
    }

    // ---------------------------------------------------------------- perintah am

    /** Tempat kotak pintasan, dalam koordinat layar. */
    private Rect place() {
        int[] at = new int[2];
        view.getLocationOnScreen(at);
        return new Rect(at[0], at[1], at[0] + view.getWidth(), at[1] + view.getHeight());
    }

    /** Layar tanpa bilah sistem. */
    private Rect screen() { return screen(h); }

    @SuppressWarnings("deprecation")
    private static Rect screen(HomeActivity h) {
        View d = h.getWindow().getDecorView();
        Rect r = new Rect(0, 0, d.getWidth(), d.getHeight());
        WindowInsets in = d.getRootWindowInsets();
        if (in != null) {
            r.left += in.getStableInsetLeft();
            r.top += in.getStableInsetTop();
            r.right -= in.getStableInsetRight();
            r.bottom -= in.getStableInsetBottom();
        }
        return r;
    }

    /** Buka atau bawa ke depan di {@code full}, atau di tempat kotak pintasan bila null. */
    private void open(Rect full) {
        boolean pane = full == null;
        Rect b = pane ? place() : full;
        busy = true;
        if (pane) launched = null;
        set(OPENING);
        worker().post(() -> {
            int r;
            long t0 = SystemClock.elapsedRealtime();
            try {
                r = !pane && Build.VERSION.SDK_INT >= 31 ? full() : window(b);
            } catch (IOException e) {
                r = NO_ADB;
            }
            int res = r;
            android.util.Log.i("KlikDashPane", (pane ? "home " : "penuh ") + b.toShortString() + " hasil " + res + ", "
                    + (SystemClock.elapsedRealtime() - t0) + " ms");
            h.runOnUiThread(() -> opened(res, pane, b));
        });
    }

    private void opened(int r, boolean pane, Rect at) {
        busy = false;
        if (dead) {
            shownAt = pane && r == IDLE ? at : null; // home penggantinya memindahkannya
            return;
        }
        set(r);
        if (r == IDLE) failed = false;
        shownAt = pane && r == IDLE ? at : null;
        settled = null;
        keep();
        if (r == NEED_REBOOT) {
            h.prefs.edit().putString(BLOCKED, HomeActivity.bootId()).apply();
            tell = h.getString(R.string.split_need_reboot);
            h.paneWatch.start();
        } else if (r == NO_ADB) {
            if (pane && !failed) { // adbd bisa sedang dimulai ulang: sekali lagi sebelum kembali ke kotak pintasan
                failed = true;
                view.postDelayed(check, 1000);
                return;
            }
            adb(false);
            if (!toldAdb) tell = h.getString(R.string.pane_lost, label);
            toldAdb = true;
            h.paneWatch.start();
            if (!pane) h.apps.launch(cn); // ubinnya diketuk: tetap dibuka, seperti pintasan biasa
        } else if (pane && launched != null && !same(launched)) {
            ComponentName a = launched; // aplikasi lain dibuka selagi aplikasinya sedang dibawa ke depan: ia yang diinginkan
            launched = null;
            h.apps.launch(a);
        }
    }

    /** Seperti ketukan ikon launcher, tanpa animasi: aplikasinya langsung di tempatnya. */
    private String intent() { return intent(cn); }

    private static String intent(ComponentName cn) {
        return "-a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10210000 -n '" + cn.flattenToString() + "'";
    }

    private int full() throws IOException {
        Tweaks.exec("am start --windowingMode 1 " + intent());
        return IDLE;
    }

    private int window(Rect b) throws IOException {
        SplitScreen.Task t = find(list("am start --windowingMode 5 " + intent()));
        if (t != null && !t.stack.mode.equals("freeform") && Build.VERSION.SDK_INT < 31) {
            // Android 10-11: task yang sudah berjalan selayar penuh tidak ikut berubah; pindahkan ke stack jangkar freeform.
            t = find(move(h, t, 5));
        }
        if (t == null || !t.stack.mode.equals("freeform")) {
            // Firmware membukanya selayar penuh: jangan sampai pengguna tidak bisa kembali ke home.
            Tweaks.exec("am start -a android.intent.action.MAIN -c android.intent.category.HOME");
            return NEED_REBOOT;
        }
        Tweaks.exec("am task resize " + t.id + size(b));
        return IDLE;
    }

    private static List<SplitScreen.Stack> list(String cmd) throws IOException {
        return SplitScreen.parse(Tweaks.exec(cmd + "; am stack list"));
    }

    // ---------------------------------------------------------------- ganti-ganti dengan kotak pintasan

    /**
     * Selama home tampil: ADB dicek sampai menjawab, lalu home dibangun ulang dengan aplikasinya; atau tanpa aplikasinya
     * bila ternyata tidak bisa. Ditunda selagi home disentuh atau tertutup sesuatu.
     */
    static final class Watch implements Runnable {
        private final HomeActivity h;
        private boolean probing;

        Watch(HomeActivity h) { this.h = h; }

        void start() { again(0); }

        void stop() { h.home.removeCallbacks(this); }

        private void again(long ms) {
            stop();
            h.home.postDelayed(this, ms);
        }

        @Override public void run() {
            if (!h.resumed || h.isFinishing() || h.isDestroyed()) return;
            ComponentName now = now(h, h.prefs);
            if (!java.util.Objects.equals(now, h.pane != null ? h.pane.cn : null)) {
                if (h.calm()) h.rebuild(); else again(1000);
                return;
            }
            if (now == null && tell != null) {
                Notice.info(h, tell);
                tell = null;
            }
            if (now != null || probing || blocked(h.prefs) || !supported() || !h.prefs.contains(PREF)) return;
            if (get(h, h.prefs) == null) { // baru menyala: aplikasi lain belum terbaca sampai penyimpanan terbuka
                again(h.getSystemService(UserManager.class).isUserUnlocked() ? 10_000 : 1000);
                return;
            }
            long wait = probeAt - SystemClock.elapsedRealtime();
            if (wait > 0) {
                again(wait);
                return;
            }
            probing = true;
            worker().post(() -> {
                boolean ok;
                try {
                    Tweaks.exec(PREPARE);
                    ok = true;
                } catch (IOException e) {
                    ok = false; // mati, atau kunci KlikDash belum diizinkan
                }
                boolean on = ok;
                h.runOnUiThread(() -> {
                    probing = false;
                    if (on) adb(true);
                    if (h.resumed) again(on ? 0 : 10_000);
                });
            });
        }
    }

    // ---------------------------------------------------------------- tempatnya di home

    /** Bingkai kosong di belakang jendela aplikasinya; terlihat sesaat sebelum aplikasinya tampil, atau bila tidak bisa dibuka. */
    final class Frame extends HomeViews.Panel {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Frame(HomeActivity h) {
            super(h);
            setOnClickListener(v -> tap());
            p.setTextAlign(Paint.Align.CENTER);
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            if (changed) postDelayed(AppPane.this::moved, 500); // sesudah onResume dan layar selesai berputar
        }

        @Override protected void onDraw(Canvas c) {
            drawFrame(c);
            float x = getWidth() / 2f, y = getHeight() / 2f;
            p.setTypeface(h.fBold);
            p.setTextSize(h.sp(34));
            p.setColor(down ? HomeActivity.INK : HomeActivity.TEXT);
            c.drawText(label.toUpperCase(Lang.locale()), x, y, p);
            p.setTypeface(h.fMono);
            p.setTextSize(h.sp(13));
            p.setColor(down ? HomeActivity.INK : HomeActivity.DIM);
            String s = h.getString(state == NO_ADB ? R.string.pane_no_adb
                    : state == PAUSED ? R.string.pane_paused : state == SPLIT ? R.string.pane_split : R.string.pane_opening);
            android.text.TextPaint tp = new android.text.TextPaint(p);
            c.drawText(TextUtils.ellipsize(s, tp, getWidth() - h.px(32), TextUtils.TruncateAt.END).toString(), x, y + h.sp(30), p);
        }
    }
}
