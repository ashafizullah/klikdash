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
 * lewat {@code am} di ADB lokal seperti {@link SplitScreen}. Panel jam di kiri tetap bisa disentuh tanpa menutupnya.
 *
 * Tombol Home menaruh home di atas semua jendela, jadi aplikasinya dibawa ke depan lagi tiap kali home paling depan dan
 * tidak ada yang tampil di atasnya (laci, dialog, sambutan). Sebaliknya home dibawa ke depan ({@link #raise}) saat laci
 * dibuka. Ubin aplikasi itu sendiri membukanya selayar penuh; navigasinya tidak terputus karena task-nya tetap sama.
 *
 * Android 10+: di versi lebih lama home disembunyikan atau dijeda sistem di belakang jendela freeform.
 */
final class AppPane {
    static final String PREF = "homeApp";
    /** Intent dari {@link #raise}: bukan tombol Home, jadi laci tidak ditutup. */
    static final String RAISE = "raise";
    /** Boot saat firmware menolak jendela freeform: tidak dicoba lagi sampai headunit dinyalakan ulang. */
    private static final String BLOCKED = "homeAppBlocked";
    private static final int IDLE = 0, OPENING = 1, NO_ADB = 2, NEED_REBOOT = 3, PAUSED = 4, SPLIT = 5;

    /** Dipakai semua home (juga yang dibangun ulang): perintah tidak pernah tumpang tindih. */
    private static Handler worker;

    /**
     * Letak jendela aplikasinya yang sedang tampil, atau null. Statis: home yang dibangun ulang (layar berputar, tema berganti)
     * tetap tertutup jendela itu dan tidak menerima kabar "paling depan", jadi harus tahu aplikasinya perlu dipindah.
     */
    private static Rect shownAt;

    private final HomeActivity h;
    final ComponentName cn;
    final Frame view;
    private final String label;
    private int state = IDLE;
    /** Home paling depan (menutupi jendela aplikasinya). */
    private boolean top;
    private boolean busy, dead;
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
        if (worker == null) {
            HandlerThread t = new HandlerThread("app-pane");
            t.start();
            worker = new Handler(t.getLooper());
        }
        if (blocked(h.prefs)) state = NEED_REBOOT;
    }

    static boolean supported() { return Build.VERSION.SDK_INT >= 29; }

    /** Aplikasi di home, atau null: kotak pintasan seperti biasa (juga bila aplikasinya sudah dihapus). */
    static ComponentName get(Context c, SharedPreferences p) {
        String s = supported() ? p.getString(PREF, null) : null;
        ComponentName cn = s != null ? ComponentName.unflattenFromString(s) : null;
        return cn != null && StartApp.label(c, cn) != null ? cn : null;
    }

    /**
     * {@code o} aplikasi yang sama dengan pilihan di home. Aplikasi KlikDash sendiri (Al-Qur'an, Dzikir, ...) satu paket
     * dengan home, jadi dibandingkan per layar, bukan per paket.
     */
    private boolean same(ComponentName o) {
        return cn.getPackageName().equals(h.getPackageName()) ? cn.equals(o) : cn.getPackageName().equals(o.getPackageName());
    }

    /** Task aplikasinya yang paling depan, atau null. */
    private SplitScreen.Task find(List<SplitScreen.Stack> stacks) {
        for (SplitScreen.Stack s : stacks) {
            for (int i = s.tasks.size() - 1; i >= 0; i--) {
                ComponentName t = ComponentName.unflattenFromString(s.tasks.get(i).cn);
                if (t != null && same(t)) return s.tasks.get(i);
            }
        }
        return null;
    }

    /** Izin jendela freeform; sebagian firmware baru menerimanya setelah dinyalakan ulang. */
    static final String PREPARE = "settings put global enable_freeform_support 1; settings put global force_resizable_activities 1";

    private static boolean blocked(SharedPreferences p) {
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

    private void set(int s) {
        if (state == s) return;
        state = s;
        view.invalidate();
    }

    /** Tempatnya diketuk selagi aplikasinya tidak ada. */
    private void tap() {
        if (busy) return;
        openedN = 0;
        h.prefs.edit().remove(BLOCKED).apply();
        set(OPENING);
        Tweaks.askAsync(PREPARE, () -> Notice.info(h, h.getString(R.string.home_adb_allow)), r -> h.runOnUiThread(() -> {
            if (dead) return;
            if (r != Tweaks.DONE) {
                set(NO_ADB);
                HelpVideo.fail(h, h.getString(HomeSwitch.failure(h, r)), HelpVideo.forAdb(h, r));
                return;
            }
            open(null);
        }));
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
    @SuppressWarnings("deprecation")
    private Rect screen() {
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
        worker.post(() -> {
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
        shownAt = pane && r == IDLE ? at : null;
        if (r == NEED_REBOOT) {
            h.prefs.edit().putString(BLOCKED, HomeActivity.bootId()).apply();
            Notice.info(h, h.getString(R.string.split_need_reboot));
        } else if (r == NO_ADB) {
            view.postDelayed(check, 10_000); // ADB bisa menyala belakangan setelah boot
        } else if (pane && launched != null && !same(launched)) {
            ComponentName a = launched; // aplikasi lain dibuka selagi aplikasinya sedang dibawa ke depan: ia yang diinginkan
            launched = null;
            h.apps.launch(a);
        }
    }

    /** Seperti ketukan ikon launcher, tanpa animasi: aplikasinya langsung di tempatnya. */
    private String intent() {
        return "-a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10210000 -n '" + cn.flattenToString() + "'";
    }

    private int full() throws IOException {
        Tweaks.exec("am start --windowingMode 1 " + intent());
        return IDLE;
    }

    private int window(Rect b) throws IOException {
        String size = " " + b.left + " " + b.top + " " + b.right + " " + b.bottom;
        SplitScreen.Task t = find(list("am start --windowingMode 5 " + intent()));
        if (t != null && !t.stack.mode.equals("freeform") && Build.VERSION.SDK_INT < 31) {
            // Android 10-11: task yang sudah berjalan selayar penuh tidak ikut berubah; pindahkan ke stack jangkar freeform.
            String anchor = h.getPackageName() + "/" + SplitAnchor.class.getName();
            SplitScreen.Task a = null;
            for (SplitScreen.Stack s : list("am start --windowingMode 5 -n " + anchor)) {
                for (SplitScreen.Task x : s.tasks) if (x.cn.equals(anchor) && s.mode.equals("freeform")) a = x;
            }
            if (a != null) t = find(list("am stack move-task " + t.id + " " + a.stack.id + " true"));
            SplitAnchor.dismiss();
        }
        if (t == null || !t.stack.mode.equals("freeform")) {
            // Firmware membukanya selayar penuh: jangan sampai pengguna tidak bisa kembali ke home.
            Tweaks.exec("am start -a android.intent.action.MAIN -c android.intent.category.HOME");
            return NEED_REBOOT;
        }
        Tweaks.exec("am task resize " + t.id + size);
        return IDLE;
    }

    private static List<SplitScreen.Stack> list(String cmd) throws IOException {
        return SplitScreen.parse(Tweaks.exec(cmd + "; am stack list"));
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
            String s = h.getString(state == NO_ADB ? R.string.pane_no_adb : state == NEED_REBOOT ? R.string.pane_reboot
                    : state == PAUSED ? R.string.pane_paused : state == SPLIT ? R.string.pane_split : R.string.pane_opening);
            android.text.TextPaint tp = new android.text.TextPaint(p);
            c.drawText(TextUtils.ellipsize(s, tp, getWidth() - h.px(32), TextUtils.TruncateAt.END).toString(), x, y + h.sp(30), p);
        }
    }
}
