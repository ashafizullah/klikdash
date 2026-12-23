package com.ashafizullah.klikdash;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.File;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Akun KlikBeam di headunit (opsional): menghubungkan mobil ke akun lewat QR, lalu {@link TripService} mengirim
 * riwayat perjalanan dan lokasi parkir. Headunit tidak pernah login; ia memegang token perangkat dari pairing
 * ({@code Authorization: Device …}). API: klikbeam/server/README.md.
 *
 * Alamat server bisa diganti untuk uji (emulator ke server di Mac), hanya di build debuggable (DEBUGGABLE=1 ./build.sh):
 * {@code am start -n com.ashafizullah.klikdash/.HomeActivity --es api http://10.0.2.2:3110}
 * ({@code --es api ""} kembali ke bawaan).
 */
final class Account {
    static final String API = "https://klikbeam.ashafizullah.com";
    static final String LINK_PAGE = "klikbeam.ashafizullah.com/link";

    private static final String K_TOKEN = "acctToken", K_CAR = "acctCar", K_API = "acctApi", K_TRIPS = "acctTrips",
            K_ACCOUNT = "acctAccount";

    /** Satu antrean jaringan untuk pairing dan unggah: urut, tidak pernah dua sekaligus. */
    static final ExecutorService NET = Executors.newSingleThreadExecutor(r -> new Thread(r, "klikbeam-api"));
    static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** Pengaturan tab AKUN mendengarkan perubahan pairing dan antrean. */
    static final CopyOnWriteArrayList<Runnable> listeners = new CopyOnWriteArrayList<>();

    private Account() { }

    static boolean linked(Context c) { return Prefs.of(c).getString(K_TOKEN, null) != null; }

    static String carName(Context c) { return Prefs.of(c).getString(K_CAR, ""); }

    /** Email (atau nama) akun KlikBeam yang terhubung; kosong untuk sambungan dari KlikDash 1.9.14. */
    static String account(Context c) { return Prefs.of(c).getString(K_ACCOUNT, ""); }

    /** Riwayat perjalanan dicatat (bawaan nyala setelah terhubung; bisa dimatikan tanpa memutus akun). */
    static boolean tripsOn(Context c) { return Prefs.of(c).getBoolean(K_TRIPS, true); }

    static void setTripsOn(Context c, boolean on) {
        Prefs.of(c).edit().putBoolean(K_TRIPS, on).apply();
        TripService.sync(c);
    }

    static String api(Context c) {
        String a = Prefs.of(c).getString(K_API, null);
        return a != null && !a.isEmpty() ? a : API;
    }

    static void applyExtras(Context c, Intent i) {
        // Hanya build debuggable (DEBUGGABLE=1 ./build.sh): HomeActivity bisa dibuka aplikasi lain, jadi di APK rilis
        // aplikasi lain bisa mengalihkan token perangkat dan perjalanan ke server mereka.
        if ((c.getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) == 0) return;
        if (i == null || !i.hasExtra("api")) return;
        String a = i.getStringExtra("api");
        SharedPreferences.Editor e = Prefs.of(c).edit();
        if (a == null || a.trim().isEmpty()) e.remove(K_API); else e.putString(K_API, a.trim().replaceAll("/+$", ""));
        e.apply();
    }

    static File dir(Context c) { return new File(c.createDeviceProtectedStorageContext().getFilesDir(), "trips"); }

    static void changed() { MAIN.post(() -> { for (Runnable r : listeners) r.run(); }); }

    // ---------------------------------------------------------------- HTTP

    static final class ApiError extends Exception {
        final int status;
        final String code;

        ApiError(int status, String code, String message) {
            super(message);
            this.status = status;
            this.code = code;
        }

        /** Data ditolak server (bukan masalah jaringan): jangan dikirim ulang. */
        boolean rejected() { return status == 400 || status == 413 || status == 422; }
    }

    /** Panggilan JSON ke API; {@code auth} lengkap dengan skema ("Device …", "Pair …") atau null. Thread latar. */
    static JSONObject call(Context c, String method, String path, String auth, String body) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(api(c) + path).openConnection();
        h.setConnectTimeout(10_000);
        h.setReadTimeout(20_000);
        h.setRequestMethod(method);
        h.setRequestProperty("Accept", "application/json");
        h.setRequestProperty("X-KlikDash-Version", Updater.installedVersion(c)); // ditampilkan di halaman admin
        if (auth != null) h.setRequestProperty("Authorization", auth);
        try {
            if (body != null) {
                h.setDoOutput(true);
                h.setRequestProperty("Content-Type", "application/json");
                try (OutputStream o = h.getOutputStream()) { o.write(body.getBytes(StandardCharsets.UTF_8)); }
            }
            int code = h.getResponseCode();
            String txt = AiClient.read(code >= 400 ? h.getErrorStream() : h.getInputStream());
            JSONObject j;
            try {
                j = new JSONObject(txt);
            } catch (org.json.JSONException e) {
                throw new ApiError(code, "HTTP_" + code, "HTTP " + code);
            }
            if (code >= 400 || !j.optBoolean("ok")) {
                JSONObject err = j.optJSONObject("error");
                ApiError e = new ApiError(code, err != null ? err.optString("code") : "HTTP_" + code,
                        err != null ? err.optString("message") : "HTTP " + code);
                if ("DEVICE_UNLINKED".equals(e.code) && auth != null && auth.startsWith("Device ")) forget(c);
                throw e;
            }
            return j;
        } finally {
            h.disconnect();
        }
    }

    static String deviceAuth(Context c) {
        String t = Prefs.of(c).getString(K_TOKEN, null);
        return t != null ? "Device " + t : null;
    }

    // ---------------------------------------------------------------- pairing

    /** Pairing yang sedang tampil di tab AKUN: satu sekaligus, bertahan walau Pengaturan ditutup sampai kodenya habis. */
    static final class Pairing {
        /** CONFIRM: kode sudah dipakai dari HP; menunggu pemilik menekan SETUJU atau TOLAK di headunit. */
        static final int WAITING = 0, SHOWING = 1, FAILED = 2, CONFIRM = 3;

        volatile int state = WAITING;
        volatile String code, error;
        /** Akun yang memakai kode dan nama mobil yang akan disimpan (state CONFIRM). */
        volatile String account, car;
        /** SETUJU/TOLAK sudah ditekan: polling tidak lagi memunculkan pertanyaan yang sama. */
        volatile boolean answered;
        volatile long expiresAt;
        private String poll;
        private volatile boolean cancelled;

        /** Kunci enkripsi lokasi mobil ini; sampai ke HP hanya lewat QR (fragmen URL tidak dikirim ke server). */
        final byte[] key = CarCrypt.newKey();
        /** Hasil di HP (state CONFIRM): terenkripsi, tidak (kode diketik atau KlikBeam lama), atau kuncinya bukan dari QR ini. */
        static final int ENC_NONE = 0, ENC_OK = 1, ENC_WRONG = 2;
        volatile int enc = ENC_NONE;

        String url() { return "https://" + LINK_PAGE + "#c=" + code + "&k=" + CarCrypt.b64(key); }

        /** "ABCDE-FGHIJ", untuk diketik bila kamera HP tidak bisa membaca QR. */
        String codeText() { return code == null ? "" : code.substring(0, 5) + "-" + code.substring(5); }
    }

    static volatile Pairing pairing;

    static Pairing startPairing(Context app) {
        Context c = app.getApplicationContext();
        cancelPairing();
        Pairing p = new Pairing();
        pairing = p;
        NET.execute(() -> {
            try {
                String model = android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL;
                // confirm: server menunggu persetujuan di headunit sebelum menyerahkan token (lihat confirm()).
                JSONObject d = call(c, "POST", "/v1/pair/start", null,
                        new JSONObject().put("model", model.trim()).put("confirm", true).toString())
                        .getJSONObject("data");
                p.code = d.getString("code");
                p.poll = d.getString("pollToken");
                p.expiresAt = System.currentTimeMillis() + 10 * 60_000;
                p.state = Pairing.SHOWING;
                changed();
                MAIN.postDelayed(() -> poll(c, p), 2000);
            } catch (Exception e) {
                fail(p, e);
            }
        });
        changed();
        return p;
    }

    static void cancelPairing() {
        Pairing p = pairing;
        if (p != null) p.cancelled = true;
        pairing = null;
    }

    private static void fail(Pairing p, Exception e) {
        p.state = Pairing.FAILED;
        p.error = e instanceof ApiError ? e.getMessage() : null; // null: tidak ada internet / server tidak terjangkau
        changed();
    }

    /** Tiap 2 detik selama kode berlaku; jaringan putus sesaat tidak menghentikannya. */
    private static void poll(Context c, Pairing p) {
        if (p.cancelled || pairing != p) return;
        if (System.currentTimeMillis() > p.expiresAt + 30_000) {
            fail(p, new ApiError(410, "PAIR_EXPIRED", Lang.wrap(c).getString(R.string.account_expired)));
            return;
        }
        NET.execute(() -> {
            if (p.cancelled) return;
            try {
                JSONObject d = call(c, "GET", "/v1/pair/status", "Pair " + p.poll, null).getJSONObject("data");
                String status = d.optString("status");
                if ("linked".equals(status)) {
                    linked(c, p, d);
                    return;
                }
                if ("confirm".equals(status)) {
                    if (p.state != Pairing.CONFIRM && !p.answered) {
                        p.account = d.optString("account");
                        p.car = d.getJSONObject("device").optString("name");
                        JSONObject enc = d.optJSONObject("enc");
                        p.enc = enc == null ? Pairing.ENC_NONE : CarCrypt.proves(enc, p.key) ? Pairing.ENC_OK : Pairing.ENC_WRONG;
                        p.expiresAt = System.currentTimeMillis() + 10 * 60_000;
                        p.state = Pairing.CONFIRM;
                        changed();
                    }
                }
            } catch (ApiError e) {
                if (e.status == 410) { fail(p, e); return; }
            } catch (Exception ignored) { } // jaringan: coba lagi
            MAIN.postDelayed(() -> poll(c, p), 2000);
        });
    }

    private static void linked(Context c, Pairing p, JSONObject d) throws org.json.JSONException {
        // Sebelum tokennya disimpan: tidak ada celah untuk mengirim lokasi polos.
        CarCrypt.forget(c);
        if (CarCrypt.proves(d.optJSONObject("enc"), p.key)) CarCrypt.use(c, p.key);
        Prefs.of(c).edit()
                .putString(K_TOKEN, d.getString("deviceToken"))
                .putString(K_CAR, d.getJSONObject("device").optString("name"))
                .putString(K_ACCOUNT, d.optString("account"))
                .putBoolean(K_TRIPS, true)
                .apply();
        if (pairing == p) pairing = null;
        changed();
        MAIN.post(() -> TripService.sync(c));
    }

    /**
     * Jawaban pemilik atas akun yang memakai kode. SETUJU: token perangkat diterima dan headunit terhubung. TOLAK: server
     * menghapus mobil dari akun itu, dan pairing berakhir dengan pesan (bisa buat kode baru).
     */
    static void confirm(Context app, Pairing p, boolean approve) {
        Context c = app.getApplicationContext();
        if (p.state != Pairing.CONFIRM || (approve && p.enc == Pairing.ENC_WRONG)) return;
        p.answered = true;
        p.state = Pairing.WAITING;
        changed();
        NET.execute(() -> {
            try {
                JSONObject d = call(c, "POST", "/v1/pair/confirm", "Pair " + p.poll,
                        new JSONObject().put("approve", approve).toString()).getJSONObject("data");
                if ("linked".equals(d.optString("status"))) {
                    linked(c, p, d);
                } else {
                    p.cancelled = true;
                    fail(p, new ApiError(200, "PAIR_REJECTED", Lang.wrap(c).getString(R.string.account_rejected)));
                }
            } catch (Exception e) {
                if (!approve) p.cancelled = true;
                fail(p, e);
            }
        });
    }

    /**
     * Saat tab AKUN dibuka: nama mobil diganti dari HP ikut tampil, dan mobil yang dihapus dari HP (atau akun yang
     * dihapus) langsung terlepas di sini ({@code DEVICE_UNLINKED} → {@link #forget}) tanpa menunggu unggahan berikutnya.
     */
    static void refresh(Context app) {
        Context c = app.getApplicationContext();
        String auth = deviceAuth(c);
        if (auth == null) return;
        CarGuard.refresh(c); // pengaturan penjaga anti-maling yang baru diubah dari HP ikut tampil
        NET.execute(() -> {
            try {
                JSONObject d = call(c, "GET", "/v1/device", auth, null).getJSONObject("data");
                String name = d.optString("name"), account = d.optString("account");
                if (!auth.equals(deviceAuth(c))) return;
                encryption(c, d);
                if ((!name.isEmpty() && !name.equals(carName(c))) || !account.equals(account(c))) {
                    SharedPreferences.Editor e = Prefs.of(c).edit().putString(K_ACCOUNT, account);
                    if (!name.isEmpty()) e.putString(K_CAR, name);
                    e.apply();
                    changed();
                }
            } catch (Exception ignored) { } // offline; DEVICE_UNLINKED sudah ditangani call()
        });
    }

    // ---------------------------------------------------------------- enkripsi lokasi (CarCrypt)

    /** QR enkripsi untuk mobil yang sudah terhubung, tampil di tab AKUN sampai HP memindainya. */
    static final class Offer {
        /** null selama id mobil diambil dari server. */
        volatile String url;
        volatile boolean failed;
        /** Mencocokkan kunci hasil serah terima; hasilnya tampil di HP, dan pemilik menutup QR ini sendiri. */
        volatile boolean verify;
        final long until = android.os.SystemClock.elapsedRealtime() + 10 * 60_000;
    }

    static volatile Offer offer;

    static void startOffer(Context app) {
        Context c = app.getApplicationContext();
        Offer o = new Offer();
        offer = o;
        changed();
        pollOffer(c, o);
    }

    static void verified(Context app) {
        CarCrypt.verified(app.getApplicationContext());
        cancelOffer();
    }

    static void cancelOffer() {
        offer = null;
        changed();
    }

    /** Ambil id mobil, lalu tunggu sampai HP mengaktifkan kuncinya. Jaringan putus sesaat tidak menghentikannya. */
    private static void pollOffer(Context c, Offer o) {
        if (offer != o) return;
        if (android.os.SystemClock.elapsedRealtime() > o.until || !linked(c)) {
            cancelOffer();
            return;
        }
        NET.execute(() -> {
            String auth = deviceAuth(c);
            if (offer != o || auth == null) return;
            try {
                JSONObject d = call(c, "GET", "/v1/device", auth, null).getJSONObject("data");
                if (!auth.equals(deviceAuth(c))) return;
                encryption(c, d);
                if (offer != o) return;
                // QR-nya dipindai, atau (serah terima selesai selagi QR tampil) isinya berubah jadi QR verifikasi.
                if (CarCrypt.on(c) && !CarCrypt.needsScan(c) && (!CarCrypt.unverified(c) || o.url != null && !o.verify)) {
                    cancelOffer();
                    return;
                }
                if (o.url == null) {
                    o.verify = CarCrypt.unverified(c) && !CarCrypt.needsScan(c);
                    o.url = "https://" + LINK_PAGE + "#e=" + d.getString("id") + CarCrypt.offer(c);
                    o.failed = false;
                    changed();
                }
            } catch (Exception e) {
                if (o.url == null && !o.failed) {
                    o.failed = true;
                    changed();
                }
            }
            MAIN.postDelayed(() -> pollOffer(c, o), 3000);
        });
    }

    /** Cocokkan enkripsi dengan jawaban `GET /v1/device` (thread NET). true bila keadaannya berubah. */
    private static boolean encryption(Context c, JSONObject device) {
        boolean changed = CarCrypt.check(c, device);
        String auth = deviceAuth(c);
        try {
            JSONObject h = auth == null ? null : CarCrypt.handover(c, device);
            if (h != null) call(c, "PUT", "/v1/device/handover", auth, h.toString());
        } catch (Exception e) {
            android.util.Log.w("KlikDash", "serah terima kunci gagal, dicoba lagi nanti: " + e);
        }
        if (!changed) return false;
        if (CarCrypt.on(c)) CarGuard.encrypted();
        changed();
        return true;
    }

    /**
     * Tiap sinkronisasi {@link CarGuard}: serahkan kunci ke HP bila ditawari, mulai memakainya, atau ketahui bahwa enkripsi
     * disetel ulang dari HP sebelum ada unggahan yang ditolak (thread NET).
     */
    static void autoEncrypt(Context c) {
        String auth = deviceAuth(c);
        if (auth != null) recheck(c, auth);
    }

    /** Laporan ditolak karena enkripsi baru saja aktif: periksa sekarang, pemanggil mengirim ulang nanti (thread NET). */
    static void rejected(Context c, Exception e) {
        String auth = deviceAuth(c);
        if (auth != null && e instanceof ApiError && ((ApiError) e).code.startsWith("ENC_")) recheck(c, auth);
    }

    /** Server menolak karena enkripsi (409 ENC_…): HP mungkin baru mengaktifkannya. true bila layak dikirim ulang. */
    private static boolean recheck(Context c, String auth) {
        try {
            JSONObject d = call(c, "GET", "/v1/device", auth, null).getJSONObject("data");
            return auth.equals(deviceAuth(c)) && encryption(c, d) && !CarCrypt.needsScan(c);
        } catch (Exception e) {
            return false;
        }
    }

    // ---------------------------------------------------------------- putus

    /** "Putuskan" di headunit: beri tahu server bila bisa, lalu lupakan token dan buang antrean. */
    static void unlink(Context app) {
        Context c = app.getApplicationContext();
        String auth = deviceAuth(c);
        forget(c);
        if (auth != null) NET.execute(() -> {
            try {
                call(c, "DELETE", "/v1/device", auth, null);
            } catch (Exception ignored) { } // offline: mobil tetap tampil di akun sampai dihapus dari KlikBeam
        });
    }

    /** Token tidak berlaku lagi (diputus dari HP atau akun dihapus): kembali ke keadaan tanpa akun. */
    static void forget(Context c) {
        Prefs.of(c).edit().remove(K_TOKEN).remove(K_CAR).remove(K_ACCOUNT).remove(K_TRIPS).apply();
        CarCrypt.forget(c);
        offer = null;
        CarGuard.forget(c); // penjaga milik akun lama: pengaturan, keadaan, dan layarnya ikut hilang
        deleteTree(dir(c));
        MAIN.post(() -> TripService.sync(c));
        changed();
    }

    private static void deleteTree(File f) {
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteTree(k);
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }

    // ---------------------------------------------------------------- unggah

    static volatile long lastUpload;
    static volatile boolean uploadFailed;

    static int pending(Context c) {
        String[] f = new File(dir(c), "queue").list((d, n) -> n.endsWith(".json"));
        return f == null ? 0 : f.length;
    }

    /**
     * Kirim lokasi parkir dan antrean trip, yang lama dulu. Berhenti di galat jaringan atau server (dicoba lagi oleh
     * {@link TripService}); trip yang ditolak server dibuang supaya tidak menyumbat antrean. Thread {@link #NET}.
     * Isi antrean polos di penyimpanan headunit dan baru dikunci di sini, jadi trip dari sebelum enkripsi aktif ikut terkunci.
     * @return true bila antrean kosong setelahnya
     */
    static boolean flush(Context c) {
        File dir = dir(c);
        try {
            File parked = new File(dir, "parked.json");
            if (parked.isFile()) {
                String auth = deviceAuth(c);
                if (auth == null) return true;
                try {
                    byte[] key = CarCrypt.key(c);
                    String body = readText(parked);
                    if (key != null) body = CarCrypt.parked(key, body);
                    call(c, "PUT", "/v1/device/parked", auth, body);
                } catch (org.json.JSONException | java.text.ParseException e) {
                    android.util.Log.w("KlikDash", "file lokasi parkir rusak, dibuang: " + e);
                } catch (ApiError e) {
                    if (e.code.startsWith("ENC_") && recheck(c, auth)) return flush(c);
                    if (!e.rejected()) throw e; // ditolak server: buang, supaya tidak menyumbat antrean trip di belakangnya
                    android.util.Log.w("KlikDash", "lokasi parkir ditolak server: " + e.code + " " + e.getMessage());
                }
                parked.delete();
            }
            File[] q = new File(dir, "queue").listFiles((d, n) -> n.endsWith(".json"));
            if (q != null) {
                java.util.Arrays.sort(q);
                for (File f : q) {
                    String auth = deviceAuth(c);
                    if (auth == null) return true;
                    try {
                        byte[] key = CarCrypt.key(c);
                        String body = readText(f);
                        if (key != null) body = CarCrypt.trip(key, body);
                        call(c, "POST", "/v1/device/trips", auth, body);
                    } catch (org.json.JSONException | java.text.ParseException | IndexOutOfBoundsException e) {
                        android.util.Log.w("KlikDash", "file trip rusak, dibuang: " + e);
                    } catch (ApiError e) {
                        if (e.code.startsWith("ENC_") && recheck(c, auth)) return flush(c);
                        if (!e.rejected()) throw e;
                        android.util.Log.w("KlikDash", "trip ditolak server: " + e.code + " " + e.getMessage());
                    }
                    f.delete();
                    lastUpload = System.currentTimeMillis();
                }
            }
            uploadFailed = false;
            return true;
        } catch (Exception e) {
            android.util.Log.w("KlikDash", "unggah trip gagal: " + e);
            uploadFailed = true;
            return false;
        } finally {
            changed();
        }
    }

    private static String readText(File f) throws java.io.IOException {
        return AiClient.read(new java.io.FileInputStream(f)); // java.nio.file baru ada di Android 8
    }
}
