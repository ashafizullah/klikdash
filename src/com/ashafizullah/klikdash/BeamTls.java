package com.ashafizullah.klikdash;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import android.util.Log;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Principal;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.net.ssl.KeyManager;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.X509ExtendedKeyManager;

/**
 * Identitas TLS penerima KlikBeam (protokol v2, docs/PROTOCOL.md di repo KlikBeam): kunci EC P-256 dan sertifikat
 * self-signed yang dibuat sekali. HP mengenali headunit dari sidik jari sertifikat ini ({@link #fingerprint}, ikut di QR
 * pairing), jadi sertifikatnya disimpan, bukan dibuat ulang: tanda tangan ECDSA berbeda setiap kali. Kuncinya terpisah
 * dari kunci ADB ({@link Tweaks#key}). Disimpan di prefs "beam", bersama kode pairing.
 */
final class BeamTls {
    private static final String TAG = "KlikBeam", ALIAS = "beam";

    private static BeamTls instance;

    private final X509Certificate cert;
    private final SSLContext context;

    private BeamTls(PrivateKey key, X509Certificate cert) throws Exception {
        this.cert = cert;
        context = SSLContext.getInstance("TLS");
        // TrustManager bawaan tidak dipakai: HP tidak mengirim sertifikat, ia dikenali dari kode pairing.
        context.init(new KeyManager[]{new Keys(key, cert)}, null, null);
    }

    /** null bila headunit tidak bisa membuatnya: penerima tetap jalan tanpa enkripsi (v1). */
    static synchronized BeamTls get(Context c) {
        if (instance != null) return instance;
        SharedPreferences p = c.getSharedPreferences("beam", Context.MODE_PRIVATE);
        try {
            instance = load(p);
        } catch (Exception e) {
            Log.w(TAG, "identitas TLS rusak, dibuat ulang", e);
        }
        try {
            if (instance == null) instance = create(p);
        } catch (Exception e) {
            Log.w(TAG, "identitas TLS", e);
        }
        return instance;
    }

    /**
     * 16 byte pertama SHA-256 sertifikat (DER), base64url tanpa padding: 22 karakter. Dipotong supaya QR pairing tidak terlalu
     * rapat untuk layar 160 dpi; memalsukannya tetap butuh sekitar 2^128 percobaan.
     */
    String fingerprint() {
        try {
            return Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(cert.getEncoded()), 0, 16,
                    Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
        } catch (Exception e) {
            throw new IllegalStateException(e); // sertifikat sudah terurai dan SHA-256 selalu ada
        }
    }

    /** Sisi server TLS di atas {@code raw}; handshake dijalankan pemanggil (memblok). Menutupnya juga menutup {@code raw}. */
    SSLSocket wrap(Socket raw) throws IOException {
        SSLSocket s = (SSLSocket) context.getSocketFactory()
                .createSocket(raw, raw.getInetAddress().getHostAddress(), raw.getPort(), true);
        s.setUseClientMode(false);
        s.setEnabledProtocols(pick(s.getSupportedProtocols(), "TLSv1.3", "TLSv1.2")); // 1.3 mulai Android 10
        List<String> suites = new ArrayList<>();
        for (String n : s.getSupportedCipherSuites())
            if (n.startsWith("TLS_ECDHE_ECDSA_") && (n.contains("_GCM_") || n.contains("_CHACHA20_"))
                    || n.startsWith("TLS_AES_") || n.startsWith("TLS_CHACHA20_")) suites.add(n);
        s.setEnabledCipherSuites(suites.toArray(new String[0]));
        return s;
    }

    private static String[] pick(String[] supported, String... wanted) {
        List<String> out = new ArrayList<>(Arrays.asList(wanted));
        out.retainAll(Arrays.asList(supported));
        return out.toArray(new String[0]);
    }

    private static BeamTls load(SharedPreferences p) throws Exception {
        String k = p.getString("tlsKey", null), c = p.getString("tlsCert", null);
        if (k == null || c == null) return null;
        PrivateKey key = KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(Base64.decode(k, Base64.NO_WRAP)));
        return new BeamTls(key, parse(Base64.decode(c, Base64.NO_WRAP)));
    }

    private static BeamTls create(SharedPreferences p) throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair k = g.generateKeyPair();
        byte[] der = selfSigned(k);
        BeamTls t = new BeamTls(k.getPrivate(), parse(der));
        // Tanpa tersimpan, sidik jari di QR tidak berlaku lagi setelah KlikDash dimulai ulang: lebih baik tetap v1.
        if (!p.edit().putString("tlsKey", Base64.encodeToString(k.getPrivate().getEncoded(), Base64.NO_WRAP))
                .putString("tlsCert", Base64.encodeToString(der, Base64.NO_WRAP)).commit()) throw new IOException("tidak tersimpan");
        return t;
    }

    private static X509Certificate parse(byte[] der) throws Exception {
        return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(der));
    }

    /** Sertifikat X.509 minimal (ecdsa-with-SHA256). Masa berlakunya lebar: jam headunit sering salah. */
    private static byte[] selfSigned(KeyPair k) throws Exception {
        byte[] alg = AdbWifi.der(0x30, new byte[]{0x06, 0x08, 0x2a, (byte) 0x86, 0x48, (byte) 0xce, 0x3d, 0x04, 0x03, 0x02});
        byte[] name = AdbWifi.der(0x30, AdbWifi.der(0x31, AdbWifi.der(0x30, AdbWifi.cat(new byte[]{0x06, 0x03, 0x55, 0x04, 0x03},
                AdbWifi.der(0x0c, "KlikBeam".getBytes(StandardCharsets.UTF_8))))));
        byte[] validity = AdbWifi.der(0x30, AdbWifi.cat(AdbWifi.der(0x17, "000101000000Z".getBytes(StandardCharsets.US_ASCII)),
                AdbWifi.der(0x17, "491231235959Z".getBytes(StandardCharsets.US_ASCII))));
        byte[] tbs = AdbWifi.der(0x30, AdbWifi.cat(AdbWifi.der(0xa0, AdbWifi.der(0x02, new byte[]{2})),
                AdbWifi.der(0x02, new byte[]{1}), alg, name, validity, name, k.getPublic().getEncoded()));
        Signature sig = Signature.getInstance("SHA256withECDSA");
        sig.initSign(k.getPrivate());
        sig.update(tbs);
        return AdbWifi.der(0x30, AdbWifi.cat(tbs, alg, AdbWifi.der(0x03, AdbWifi.cat(new byte[]{0}, sig.sign()))));
    }

    /** Satu kunci EC untuk semua koneksi. */
    private static final class Keys extends X509ExtendedKeyManager {
        private final PrivateKey key;
        private final X509Certificate cert;

        Keys(PrivateKey key, X509Certificate cert) {
            this.key = key;
            this.cert = cert;
        }

        @Override public String[] getClientAliases(String type, Principal[] issuers) { return null; }
        @Override public String chooseClientAlias(String[] type, Principal[] issuers, Socket s) { return null; }
        @Override public String[] getServerAliases(String type, Principal[] issuers) { return new String[]{ALIAS}; }
        @Override public String chooseServerAlias(String type, Principal[] issuers, Socket s) {
            return type.startsWith("EC") ? ALIAS : null; // "EC", atau "EC_EC" di Android lama
        }
        @Override public X509Certificate[] getCertificateChain(String alias) { return new X509Certificate[]{cert}; }
        @Override public PrivateKey getPrivateKey(String alias) { return key; }
    }
}
