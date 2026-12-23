package com.ashafizullah.klikdash;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import static com.ashafizullah.klikdash.HomeActivity.AMBER;
import static com.ashafizullah.klikdash.HomeActivity.DIM;
import static com.ashafizullah.klikdash.HomeActivity.LINE;
import static com.ashafizullah.klikdash.HomeActivity.SOFT;
import static com.ashafizullah.klikdash.HomeActivity.TEXT;
import static com.ashafizullah.klikdash.QuranActivity.MATCH;
import static com.ashafizullah.klikdash.QuranActivity.WRAP;

/**
 * Layar penuh Al-Qur'an: satu ayat yang sedang diputar, sebesar yang muat, tanpa daftar surah dan bilah sistem.
 * Selalu mengikuti pemutar ({@link QuranService}), bukan surah yang sedang dibuka di daftar. Latin dan terjemahan
 * mengikuti pilihan di layar Al-Qur'an.
 */
final class QuranFull extends LinearLayout {
    private final QuranActivity a;
    private final TextView title, sub, arab, latin, trans;
    private final LinearLayout body;
    private final ScrollView scroll;
    private final View progress;
    private final QuranActivity.PlayKey play;
    /** Ukuran huruf Arab terbesar (sp) di layar ini. */
    private final float maxArab;
    /** Yang sedang tampil: indeks global ayat, -2 = basmalah, -1 = belum ada. */
    private int shown = -1;
    private float done;

    QuranFull(QuranActivity a) {
        super(a);
        this.a = a;
        maxArab = Math.max(38, Math.min(76, Math.min(a.wDp * 0.056f, a.hDp * 0.1f)));
        setOrientation(VERTICAL);
        Theme.fill(this);
        setClickable(true); // ketukan tidak tembus ke daftar di belakangnya
        setVisibility(GONE);

        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(a.px(28), a.px(16), a.px(16), a.px(8));
        LinearLayout names = new LinearLayout(a);
        names.setOrientation(VERTICAL);
        title = a.text("", a.fBold, 26, TEXT);
        names.addView(title);
        sub = a.text("", a.fMono, 11, DIM);
        sub.setLetterSpacing(0.15f);
        sub.setPadding(0, a.px(6), 0, 0);
        names.addView(sub);
        head.addView(names, new LayoutParams(0, WRAP, 1f));
        View close = a.new PlayKey(QuranActivity.PlayKey.CLOSE, this::hide);
        close.setContentDescription(a.getString(R.string.quran_full_exit));
        head.addView(close, new LayoutParams(a.px(76), a.px(64)));
        addView(head);

        body = new LinearLayout(a);
        body.setOrientation(VERTICAL);
        body.setGravity(Gravity.CENTER);
        body.setPadding(a.px(40), a.px(4), a.px(40), a.px(12));
        arab = para(a.fArab, TEXT, 1.25f);
        arab.setTextDirection(TEXT_DIRECTION_RTL);
        body.addView(arab, new LayoutParams(MATCH, WRAP));
        latin = para(a.fSerif, AMBER & 0xCCFFFFFF, 1.2f);
        body.addView(latin, gap(14));
        trans = para(a.fSerif, SOFT, 1.3f);
        body.addView(trans, gap(14));
        scroll = new ScrollView(a) {
            @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
                super.onSizeChanged(w, h, ow, oh);
                post(QuranFull.this::fit); // bilah sistem baru hilang, atau layar pertama kali tampil
            }
        };
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        scroll.addView(body, MATCH, WRAP);
        addView(scroll, new LayoutParams(MATCH, 0, 1f));

        progress = new View(a) {
            final Paint p = new Paint();
            @Override protected void onDraw(Canvas c) {
                p.setColor(LINE);
                c.drawRect(0, 0, getWidth(), getHeight(), p);
                p.setColor(AMBER);
                c.drawRect(0, 0, getWidth() * done, getHeight(), p);
            }
        };
        addView(progress, new LayoutParams(MATCH, a.px(3)));

        LinearLayout keys = new LinearLayout(a);
        keys.setGravity(Gravity.CENTER);
        keys.setPadding(a.px(16), a.px(12), a.px(16), a.px(12));
        View prev = a.new PlayKey(QuranActivity.PlayKey.PREV, () -> QuranService.send(a, QuranService.ACTION_PREV));
        play = a.new PlayKey(QuranActivity.PlayKey.PLAY, () -> QuranService.send(a, QuranService.ACTION_TOGGLE));
        View next = a.new PlayKey(QuranActivity.PlayKey.NEXT, () -> QuranService.send(a, QuranService.ACTION_NEXT));
        keys.addView(prev, new LayoutParams(a.px(100), a.px(68)));
        LayoutParams pl = new LayoutParams(a.px(140), a.px(68));
        pl.leftMargin = pl.rightMargin = a.px(12);
        keys.addView(play, pl);
        keys.addView(next, new LayoutParams(a.px(100), a.px(68)));
        addView(keys);
    }

    private TextView para(Typeface f, int color, float spacing) {
        TextView t = new TextView(a);
        t.setTypeface(f);
        t.setTextColor(color);
        t.setLineSpacing(0, spacing);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        return t;
    }

    private LayoutParams gap(int top) {
        LayoutParams l = new LayoutParams(MATCH, WRAP);
        l.topMargin = a.px(top);
        return l;
    }

    boolean shown() { return getVisibility() == VISIBLE; }

    void show() {
        if (!QuranData.loaded()) return;
        setVisibility(VISIBLE);
        shown = -1;
        bars();
        a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        refresh();
    }

    void hide() {
        if (!shown()) return;
        setVisibility(GONE);
        bars();
        a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        // Daftar di belakangnya kembali ke ayat yang sedang dibaca; saat dijeda, surah lain yang sedang dibuka dibiarkan.
        if (QuranService.playing || a.surah == QuranService.surah) a.open(QuranService.surah, QuranService.bismillah ? 1 : QuranService.ayah);
    }

    /** Hanya bendera tampil/sembunyi; ikon gelap tema Siang dari Theme.apply tetap. Sistem mencabutnya saat dialog muncul. */
    void bars() {
        View d = a.getWindow().getDecorView();
        int f = d.getSystemUiVisibility();
        d.setSystemUiVisibility(shown() ? f | HomeActivity.HIDE_BARS : f & ~HomeActivity.HIDE_BARS);
    }

    /** Status pemutar berubah. Teks hanya disusun ulang saat ayatnya berganti. */
    void refresh() {
        if (!shown() || !QuranData.loaded()) return;
        int s = QuranService.surah, n = QuranService.ayah;
        title.setText(a.npTitle.getText());
        sub.setText(a.npSub.getText());
        sub.setTextColor(a.npSub.getCurrentTextColor());
        play.setPlaying(QuranService.playing);
        boolean bis = QuranService.bismillah;
        done = bis ? 0 : n / (float) QuranData.count(s);
        progress.invalidate();

        int g = QuranData.index(s, n), key = bis ? -2 : g;
        if (key == shown) return;
        shown = key;
        arab.setText(bis ? QuranData.BISMILLAH : QuranData.arab[g]);
        put(latin, a.showLatin ? bis ? QuranActivity.BISMILLAH_LATIN : QuranData.latin[g] : null);
        put(trans, a.showIndo ? bis ? a.bismillahTranslation() : a.translation(g) : null);
        fit();
        scroll.scrollTo(0, 0);
    }

    private static void put(TextView t, String s) {
        t.setText(s);
        t.setVisibility(s != null ? VISIBLE : GONE);
    }

    /**
     * Huruf terbesar yang membuat seluruh ayat muat tanpa digulir. Ayat yang tetap tidak muat di ukuran terkecil
     * (mis. 2:282) bisa digulir.
     */
    private void fit() {
        int w = scroll.getWidth(), h = scroll.getHeight();
        if (w == 0 || h == 0) return;
        float lo = 0, hi = 1;
        if (!fits(1, w, h)) {
            for (int i = 0; i < 5; i++) {
                float mid = (lo + hi) / 2;
                if (fits(mid, w, h)) lo = mid; else hi = mid;
            }
            size(lo);
        }
    }

    private boolean fits(float k, int w, int h) {
        size(k);
        body.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        return body.getMeasuredHeight() <= h;
    }

    /** {@code k} 0..1: dari ukuran terkecil sampai terbesar. */
    private void size(float k) {
        arab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24 + (maxArab - 24) * k);
        latin.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14 + 8 * k);
        trans.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15 + 11 * k);
    }
}
