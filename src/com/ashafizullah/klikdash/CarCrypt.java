package com.ashafizullah.klikdash;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Locale;
import java.util.TimeZone;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Enkripsi end-to-end data lokasi, sisi headunit (rancangan: klikbeam/docs/E2E.md). Kunci mobil dibuat di sini dan sampai
 * ke HP lewat QR di tab AKUN, atau tanpa scan: terkunci dengan kunci publik HP pemilik ({@link #handover}). Server
 * KlikBeam cuma menyimpan hasil enkripsinya. Yang dikunci: rute, lokasi parkir,
 * lokasi saat dinyalakan dan saat penjaga terpicu, jaringan yang pernah tersambung, dan isi penjaga anti-maling.
 *
 * <p>Sekali aktif, lokasi tidak pernah lagi dikirim polos sampai headunit dilepas dari akun ({@link #forget}), apa pun
 * jawaban server. Kunci ada di prefs utama, sama seperti token perangkat.
 */
final class CarCrypt {
    /** Kunci yang dipakai; kunci baru yang QR-nya menunggu di-scan; daftar jaringan; server tidak mengenal kuncinya. */
    private static final String K_KEY = "e2eKey", K_PENDING = "e2ePending", K_SEEN = "e2eSeen", K_RESCAN = "e2eRescan";
    /**
     * Serah terima tanpa QR: "kunci publik HP|kunci baru" yang menunggu dibuka HP, dan kunci publik yang dipakai bila kunci
     * sekarang datang dari situ (hilang setelah diverifikasi lewat QR). Kunci ini tidak pernah sama dengan {@link #K_PENDING}.
     */
    private static final String K_AUTO = "e2eAuto", K_VIA = "e2eVia";
    private static final int SEEN_MAX = 20, SEEN_SEALED_MAX = 8_000, MINI_POINTS = 120; // batas server
    private static final SecureRandom RANDOM = new SecureRandom();

    private CarCrypt() { }

    // ---------------------------------------------------------------- kunci

    /** Kunci mobil bila enkripsi aktif, selain itu null. */
    static byte[] key(Context c) { return unb64(Prefs.of(c).getString(K_KEY, null)); }

    static boolean on(Context c) { return Prefs.of(c).contains(K_KEY); }

    /** Server tidak (lagi) mengenal kunci ini, mis. enkripsi disetel ulang dari HP: QR perlu di-scan lagi. */
    static boolean needsScan(Context c) { return Prefs.of(c).getBoolean(K_RESCAN, false); }

    /** Kunci sekarang diserahkan lewat server dan belum dicocokkan lewat QR. */
    static boolean unverified(Context c) { return on(c) && Prefs.of(c).contains(K_VIA); }

    /** Pemilik melihat "terverifikasi" di HP: setelah ini kunci baru hanya bisa lewat QR. */
    static void verified(Context c) { Prefs.of(c).edit().remove(K_VIA).apply(); }

    static byte[] newKey() {
        byte[] k = new byte[16];
        RANDOM.nextBytes(k);
        return k;
    }

    /**
     * Isi QR untuk mobil yang sudah terhubung. Kunci hasil serah terima membawa sidik kunci publiknya, supaya HP bisa
     * memastikan server tidak menukarnya. Selain itu kunci yang dipakai, atau kunci baru yang disimpan sampai HP memakainya.
     */
    static String offer(Context c) {
        String via = Prefs.of(c).getString(K_VIA, null);
        byte[] k = key(c);
        if (k != null && via != null && !needsScan(c)) return "&k=" + b64(k) + "&p=" + fingerprint(via);
        if (k == null || via != null) {
            k = unb64(Prefs.of(c).getString(K_PENDING, null));
            if (k == null) {
                k = newKey();
                Prefs.of(c).edit().putString(K_PENDING, b64(k)).apply();
            }
        }
        return "&k=" + b64(k);
    }

    static void use(Context c, byte[] key) { use(c, key, null); }

    private static void use(Context c, byte[] key, String via) {
        SharedPreferences.Editor e = Prefs.of(c).edit().putString(K_KEY, b64(key)).remove(K_PENDING).remove(K_AUTO).remove(K_RESCAN);
        if (via == null) e.remove(K_VIA); else e.putString(K_VIA, via);
        e.apply();
    }

    static void forget(Context c) {
        Prefs.of(c).edit().remove(K_KEY).remove(K_PENDING).remove(K_AUTO).remove(K_VIA).remove(K_SEEN).remove(K_RESCAN).apply();
    }

    /**
     * Badan `PUT /v1/device/handover` bila server menawarkan serah terima dan kuncinya belum diserahkan; selain itu null.
     * Mobil yang diaktifkan atau diverifikasi lewat QR tidak pernah ikut. Tiap kunci publik mendapat kunci mobil baru.
     */
    static JSONObject handover(Context c, JSONObject device) throws JSONException, GeneralSecurityException {
        JSONObject h = device.optJSONObject("handover");
        if (h == null || device.optJSONObject("enc") != null || on(c) && !(unverified(c) && needsScan(c))) return null;
        String pub = h.getString("pub");
        String[] auto = Prefs.of(c).getString(K_AUTO, "").split("\\|");
        byte[] key = auto.length == 2 && auto[0].equals(pub) ? unb64(auto[1]) : null;
        if (key != null && kid(key).equals(h.optString("kid"))) return null;
        if (key == null) {
            key = newKey();
            Prefs.of(c).edit().putString(K_AUTO, pub + "|" + b64(key)).apply();
        }
        return new JSONObject().put("pub", pub).put("kid", kid(key)).put("box", box(key, pub, device.getString("id")));
    }

    /** `enc {kid, proof}` dari server benar-benar dibuat HP yang memegang kunci ini. */
    static boolean proves(JSONObject enc, byte[] key) {
        return enc != null && key != null && kid(key).equals(enc.optString("kid"))
                && MessageDigest.isEqual(proof(key).getBytes(StandardCharsets.US_ASCII), enc.optString("proof").getBytes(StandardCharsets.US_ASCII));
    }

    /**
     * Cocokkan jawaban `GET /v1/device` dengan kunci di sini: aktifkan kunci yang baru di-scan atau diserahkan, atau tandai
     * perlu di-scan lagi. Enkripsi tidak pernah dimatikan dari jawaban server.
     * @return true bila keadaannya berubah
     */
    static boolean check(Context c, JSONObject device) {
        JSONObject enc = device.optJSONObject("enc");
        byte[] now = key(c), next = unb64(Prefs.of(c).getString(K_PENDING, null));
        String[] auto = Prefs.of(c).getString(K_AUTO, "").split("\\|");
        if (proves(enc, next)) {
            use(c, next);
            return true;
        }
        if (auto.length == 2 && proves(enc, unb64(auto[1]))) {
            use(c, unb64(auto[1]), auto[0]);
            return true;
        }
        // Server menganggap mobil ini terenkripsi dengan kunci lain, atau sudah melupakan kunci yang dipakai di sini.
        boolean rescan = now != null ? !proves(enc, now) : enc != null;
        if (rescan == needsScan(c)) return false;
        Prefs.of(c).edit().putBoolean(K_RESCAN, rescan).apply();
        return true;
    }

    // ---------------------------------------------------------------- isi kiriman

    /** Isi antrean trip (polos di penyimpanan headunit) → badan `POST /v1/device/trips`. */
    static String trip(byte[] key, String plain) throws Exception {
        JSONObject t = new JSONObject(plain);
        String line = t.getString("polyline"), id = t.getString("clientId") + "|" + ms(t.getString("startedAt"));
        java.util.List<double[]> pts = TripRecorder.Polyline.decode(line);
        double[] end = pts.get(pts.size() - 1);
        t.remove("polyline");
        t.put("sealed", seal(key, "trip|" + id, new JSONObject().put("p", line).toString()));
        t.put("sealedMini", seal(key, "mini|" + id, new JSONObject().put("p", TripRecorder.Polyline.mini(pts, MINI_POINTS)).toString()));
        t.put("parkedSealed", sealSpot(key, "parked", t.getString("endedAt"), end[0], end[1]));
        return t.toString();
    }

    static String parked(byte[] key, String plain) throws Exception {
        JSONObject p = new JSONObject(plain);
        return spot(key, "parked", p.getString("at"), new double[]{p.getDouble("lat"), p.getDouble("lng")}).toString();
    }

    /** `{at}` dengan lokasi (bila diketahui): polos selama enkripsi belum aktif, terkunci sesudahnya. */
    static JSONObject spot(byte[] key, String type, String at, double[] loc) throws JSONException, GeneralSecurityException, ParseException {
        JSONObject b = new JSONObject().put("at", at);
        if (loc == null) return b;
        return key == null ? b.put("lat", loc[0]).put("lng", loc[1]) : b.put("sealed", sealSpot(key, type, at, loc[0], loc[1]));
    }

    private static String sealSpot(byte[] key, String type, String at, double lat, double lng) throws JSONException, GeneralSecurityException, ParseException {
        return seal(key, type + "|" + ms(at), new JSONObject().put("lat", lat).put("lng", lng).toString());
    }

    /** Gabungkan laporan jaringan ke daftar di headunit (server tidak bisa menggabungkan yang terkunci), terbaru dulu. */
    static String seen(Context c, byte[] key, JSONObject report, String at) throws Exception {
        JSONArray fresh = new JSONArray(), old = new JSONArray(Prefs.of(c).getString(K_SEEN, "[]"));
        if (report.has("wifi")) fresh.put(new JSONObject().put("type", "wifi").put("name", report.getString("wifi")).put("at", at));
        JSONArray bt = report.optJSONArray("bt");
        for (int i = 0; bt != null && i < bt.length(); i++) {
            fresh.put(new JSONObject().put("type", "bt").put("name", bt.getJSONObject(i).getString("name")).put("addr", bt.getJSONObject(i).getString("addr")).put("at", at));
        }
        java.util.Set<String> have = new java.util.HashSet<>();
        for (int i = 0; i < fresh.length(); i++) have.add(peer(fresh.getJSONObject(i)));
        for (int i = 0; i < old.length() && fresh.length() < SEEN_MAX; i++) {
            if (have.add(peer(old.getJSONObject(i)))) fresh.put(old.getJSONObject(i));
        }
        String box = seal(key, "seen", fresh.toString());
        while (box.length() > SEEN_SEALED_MAX) { // nama panjang ber-emoji: yang paling lama dibuang
            fresh.remove(fresh.length() - 1);
            box = seal(key, "seen", fresh.toString());
        }
        Prefs.of(c).edit().putString(K_SEEN, fresh.toString()).apply();
        return box;
    }

    private static String peer(JSONObject p) {
        return p.optString("type") + "|" + (p.has("addr") ? p.optString("addr") : p.optString("name"));
    }

    /**
     * Pengaturan penjaga dari server dengan isi yang sudah dibuka. Belum dikunci (data lama yang belum dipindahkan HP):
     * apa adanya. null bila terkunci dan tidak bisa dibuka: pemanggil memakai salinan sebelumnya.
     */
    static JSONObject guard(byte[] key, JSONObject d) throws JSONException {
        String sealed = d.optString("sealed", "");
        if (sealed.isEmpty()) return d;
        String in = key == null ? null : open(key, "guard", sealed);
        if (in == null) return null;
        JSONObject inner = new JSONObject(in);
        for (String k : new String[]{"message", "phone", "trusted", "pinAlgo", "pinHash", "pinSalt"}) if (inner.has(k)) d.put(k, inner.get(k));
        d.remove("sealed");
        return d;
    }

    // ---------------------------------------------------------------- kriptografi

    static String kid(byte[] key) { return b64(derive(key, "klikbeam/1/kid", 8)); }

    static String proof(byte[] key) { return b64(derive(key, "klikbeam/1/proof", 32)); }

    /** Awalan SubjectPublicKeyInfo kunci P-256; 65 byte titiknya menyusul. */
    private static final byte[] P256 = {0x30, 0x59, 0x30, 0x13, 0x06, 0x07, 0x2a, (byte) 0x86, 0x48, (byte) 0xce, 0x3d, 0x02, 0x01, 0x06, 0x08,
            0x2a, (byte) 0x86, 0x48, (byte) 0xce, 0x3d, 0x03, 0x01, 0x07, 0x03, 0x42, 0x00};

    /** Kunci mobil, dikunci untuk kunci publik HP: kunci publik sekali pakai ‖ nonce ‖ ciphertext ‖ tag. */
    static String box(byte[] key, String pub, String car) throws GeneralSecurityException {
        byte[] point = unb64(pub);
        if (point == null || point.length != 65) throw new GeneralSecurityException("kunci publik tidak valid");
        byte[] spki = Arrays.copyOf(P256, P256.length + 65);
        System.arraycopy(point, 0, spki, P256.length, 65);
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair once = g.generateKeyPair();
        byte[] mine = once.getPublic().getEncoded(), eph = Arrays.copyOfRange(mine, mine.length - 65, mine.length);
        if (mine.length != spki.length || eph[0] != 4) throw new GeneralSecurityException("format kunci publik tak terduga");
        KeyAgreement a = KeyAgreement.getInstance("ECDH");
        a.init(once.getPrivate());
        a.doPhase(KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(spki)), true);
        byte[] nonce = new byte[12];
        RANDOM.nextBytes(nonce);
        Cipher x = Cipher.getInstance("AES/GCM/NoPadding");
        x.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(derive(a.generateSecret(), "klikbeam/1/handover|" + b64(eph) + "|" + pub, 32), "AES"),
                new GCMParameterSpec(128, nonce));
        x.updateAAD(("handover|" + car + "|" + kid(key)).getBytes(StandardCharsets.UTF_8));
        byte[] ct = x.doFinal(key), all = Arrays.copyOf(eph, 65 + 12 + ct.length);
        System.arraycopy(nonce, 0, all, 65, 12);
        System.arraycopy(ct, 0, all, 77, ct.length);
        return b64(all);
    }

    private static String fingerprint(String pub) {
        try {
            return b64(Arrays.copyOf(MessageDigest.getInstance("SHA-256").digest(unb64(pub)), 16));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e); // wajib ada di semua Android
        }
    }

    static String seal(byte[] key, String aad, String plain) throws GeneralSecurityException {
        byte[] nonce = new byte[12];
        RANDOM.nextBytes(nonce);
        return seal(key, aad, plain, nonce);
    }

    static String seal(byte[] key, String aad, String plain, byte[] nonce) throws GeneralSecurityException {
        byte[] box = gcm(Cipher.ENCRYPT_MODE, key, aad, nonce, plain.getBytes(StandardCharsets.UTF_8), 0);
        byte[] all = Arrays.copyOf(nonce, nonce.length + box.length);
        System.arraycopy(box, 0, all, nonce.length, box.length);
        return "1." + kid(key) + "." + b64(all);
    }

    /** null bila bukan untuk kunci ini, rusak, atau dipindahkan dari tempat lain. */
    static String open(byte[] key, String aad, String sealed) {
        String[] p = sealed.split("\\.");
        if (p.length != 3 || !"1".equals(p[0]) || !kid(key).equals(p[1])) return null;
        try {
            byte[] all = unb64(p[2]);
            if (all == null || all.length < 28) return null;
            return new String(gcm(Cipher.DECRYPT_MODE, key, aad, Arrays.copyOf(all, 12), all, 12), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            return null;
        }
    }

    private static byte[] gcm(int mode, byte[] key, String aad, byte[] nonce, byte[] data, int from) throws GeneralSecurityException {
        Cipher x = Cipher.getInstance("AES/GCM/NoPadding");
        x.init(mode, new SecretKeySpec(derive(key, "klikbeam/1/data", 32), "AES"), new GCMParameterSpec(128, nonce));
        x.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
        return x.doFinal(data, from, data.length - from);
    }

    /** HKDF-SHA256 dengan salt kosong; paling panjang satu blok (32 byte). */
    private static byte[] derive(byte[] ikm, String info, int len) {
        byte[] prk = hmac(new byte[32], ikm), i = info.getBytes(StandardCharsets.UTF_8), t = Arrays.copyOf(i, i.length + 1);
        t[i.length] = 1;
        return Arrays.copyOf(hmac(prk, t), len);
    }

    private static byte[] hmac(byte[] key, byte[] data) {
        try {
            Mac m = Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec(key, "HmacSHA256"));
            return m.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e); // wajib ada di semua Android
        }
    }

    static String b64(byte[] b) { return Base64.encodeToString(b, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP); }

    private static byte[] unb64(String s) {
        try {
            return s == null ? null : Base64.decode(s, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Waktu ISO dari {@link TripRecorder#iso} → epoch ms (java.time baru ada di Android 8). */
    private static long ms(String iso) throws ParseException {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.parse(iso).getTime();
    }
}
