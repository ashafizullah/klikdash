package com.ashafizullah.klikdash;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.Build;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;

import javax.net.ssl.SSLSocket;

/**
 * Server TCP protokol KlikBeam v1 dan v2 (docs/PROTOCOL.md di repo KlikBeam, yang juga berisi aplikasi pengirim iOS):
 * menerima koneksi dari HP, memeriksa kode pairing, lalu meneruskan CONFIG dan FRAME ke {@link BeamDecoder}.
 * Satu pengirim sekaligus; koneksi baru yang lolos handshake menggantikan yang lama. Juga mendaftarkan layanan
 * Bonjour/NSD supaya HP menemukan headunit. Saat penerima ditutup pengguna, pengirim diberi STOP supaya siaran di HP
 * ikut berhenti (tanpa itu HP menganggapnya putus dan mencoba menyambung ulang hingga 60 detik).
 *
 * v2 = percakapan v1 yang sama di dalam TLS, di port {@link #TLS_PORT} dengan layanan Bonjour sendiri ({@link BeamTls}).
 * Port v1 tetap dibuka untuk aplikasi KlikBeam lama. Bila v2 gagal menyala, v1 tetap jalan.
 */
final class BeamServer {
    /** Dipanggil setelah kode pairing cocok; false: tutup tanpa jawaban (pengirim menganggapnya putus, bukan kode salah). */
    interface Gate {
        boolean admit();
    }

    interface Listener {
        void onWaiting();
        void onConnected(String from, boolean encrypted);
        void onRejected(String from);
        void onConfig(int width, int height);
        void onEnded();
        void onServerError(String message);
    }

    static final int PORT = 47720;
    static final String SERVICE_TYPE = "_klikbeam._tcp";
    static final int TLS_PORT = 47721;
    static final String TLS_SERVICE_TYPE = "_klikbeam-tls._tcp";

    private static final String TAG = "KlikBeam";
    private static final int MAGIC = 0x4B424D31; // "KBM1"
    private static final int T_CONFIG = 1, T_FRAME = 2, T_PING = 3;
    /** Penerima → pengirim: penerima ditutup, hentikan siaran (pengirim lama tidak membacanya dan menyambung ulang). */
    private static final int T_STOP = 4;
    private static final int MAX_LEN = 8 << 20;
    private static final int IDLE_TIMEOUT_MS = 6000;

    private final Context context;
    private final int code;
    private final BeamDecoder decoder;
    private final Listener listener;
    private final Gate gate;
    private volatile ServerSocket server, tlsServer;
    private volatile boolean stopped;
    private Socket client;
    private NsdManager nsd;
    private final List<NsdManager.RegistrationListener> nsdListeners = new ArrayList<>();

    BeamServer(Context context, int code, BeamDecoder decoder, Listener listener, Gate gate) {
        this.context = context.getApplicationContext();
        this.code = code;
        this.decoder = decoder;
        this.listener = listener;
        this.gate = gate;
    }

    void start() {
        new Thread(this::acceptPlain, "KlikBeam-accept").start();
        new Thread(this::acceptTls, "KlikBeam-accept-tls").start();
        register(SERVICE_TYPE, PORT, "1");
    }

    void stop() {
        stopped = true;
        unregister();
        closeQuietly(server);
        closeQuietly(tlsServer);
        final Socket c;
        synchronized (this) {
            c = client;
            client = null; // serve() tidak lagi melapor onEnded: penerima memang ditutup
        }
        // Di thread lain: stop() dipanggil dari tombol (thread UI melarang jaringan). Socket tidak langsung ditutup:
        // close() dengan data masuk yang belum dibaca mengirim RST, dan HP bisa membuang STOP yang belum dibacanya.
        // serve() terus membaca (dan membuang) sampai HP menutup koneksinya; batasnya 2 detik.
        if (c != null) new Thread(() -> {
            sendStop(c);
            try { Thread.sleep(2000); } catch (InterruptedException ignored) { }
            closeQuietly(c);
        }, "KlikBeam-stop").start();
        decoder.stop();
    }

    /**
     * [u8 STOP][u32 0], lalu FIN. Cukup sekali: pengirim lama tidak membacanya, yang baru menutup koneksi. Lewat TLS tanpa
     * FIN: SSLSocket Android lama tidak mendukung shutdownOutput (UnsupportedOperationException).
     */
    private static void sendStop(Socket s) {
        try {
            OutputStream out = s.getOutputStream();
            out.write(new byte[]{T_STOP, 0, 0, 0, 0});
            out.flush();
            if (!(s instanceof SSLSocket)) s.shutdownOutput();
        } catch (IOException ignored) {
        }
    }

    private void acceptPlain() {
        try {
            server = bind(PORT);
        } catch (IOException e) {
            if (stopped) return;
            Log.e(TAG, "bind", e);
            listener.onServerError(e.getMessage());
            return;
        }
        if (stopped) { closeQuietly(server); return; } // stop() sebelum bind selesai
        listener.onWaiting();
        acceptLoop(server, null);
    }

    /** Penerima v2. Gagal menyala hanya dicatat: HP turun ke v1. */
    private void acceptTls() {
        BeamTls tls = BeamTls.get(context); // pertama kali: membuat kunci, jadi di thread ini
        if (tls == null || stopped) return;
        try {
            tlsServer = bind(TLS_PORT);
        } catch (IOException e) {
            Log.w(TAG, "bind TLS", e);
            return;
        }
        if (stopped) { closeQuietly(tlsServer); return; }
        register(TLS_SERVICE_TYPE, TLS_PORT, "2"); // baru diumumkan setelah siap
        acceptLoop(tlsServer, tls);
    }

    private static ServerSocket bind(int port) throws IOException {
        ServerSocket s = new ServerSocket();
        try {
            s.setReuseAddress(true);
            s.bind(new InetSocketAddress(port));
            return s;
        } catch (IOException e) {
            closeQuietly(s);
            throw e;
        }
    }

    private void acceptLoop(ServerSocket from, BeamTls tls) {
        while (!from.isClosed()) {
            try {
                final Socket s = from.accept();
                new Thread(() -> serve(s, tls), "KlikBeam-client").start();
            } catch (IOException e) {
                if (!from.isClosed()) Log.w(TAG, "accept", e);
            }
        }
    }

    /** {@code tls} null: v1 tanpa enkripsi. */
    private void serve(Socket raw, BeamTls tls) {
        String from = raw.getInetAddress().getHostAddress() + (tls != null ? " (TLS)" : "");
        Socket s = raw;
        try {
            raw.setTcpNoDelay(true);
            raw.setReceiveBufferSize(1 << 20);
            raw.setSoTimeout(IDLE_TIMEOUT_MS);
            if (blocked()) { // terlalu banyak kode salah: tutup tanpa membaca kodenya
                Log.i(TAG, "dijeda (kode salah berulang): " + from);
                return;
            }
            if (tls != null) {
                SSLSocket t = tls.wrap(raw);
                s = t;
                t.setSoTimeout(IDLE_TIMEOUT_MS);
                t.startHandshake();
                Log.i(TAG, t.getSession().getProtocol() + " " + t.getSession().getCipherSuite());
            }
            DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream(), 64 * 1024));
            OutputStream out = s.getOutputStream();
            boolean magic = in.readInt() == MAGIC;
            if (!magic || in.readInt() != code) {
                out.write(0);
                out.flush();
                Log.w(TAG, "ditolak: " + from);
                if (magic) wrongCode();
                listener.onRejected(from);
                return;
            }
            rightCode();
            if (!gate.admit()) {
                Log.i(TAG, "ditunda (penerima baru ditutup): " + from);
                return;
            }
            out.write(1);
            out.flush();
            synchronized (this) {
                closeQuietly(client); // pengirim lama digantikan
                client = s;
            }
            Log.i(TAG, "tersambung: " + from);
            listener.onConnected(from, tls != null);
            readLoop(s, in);
        } catch (EOFException | SocketTimeoutException e) {
            Log.i(TAG, "putus: " + from + " (" + e.getClass().getSimpleName() + ")");
        } catch (IOException e) {
            Log.i(TAG, "putus: " + from + " (" + e.getMessage() + ")");
        } catch (RuntimeException e) {
            Log.w(TAG, "putus: " + from, e); // pesan rusak dari pengirim tidak boleh mematikan proses
        } finally {
            closeQuietly(s);
            closeQuietly(raw); // bila TLS gagal sebelum terbentuk
            boolean wasCurrent;
            synchronized (this) {
                wasCurrent = client == s;
                if (wasCurrent) client = null;
            }
            if (wasCurrent) {
                decoder.stop();
                listener.onEnded();
            }
        }
    }

    // Kode pairing 6 angka: tanpa jeda, perangkat lain di WiFi yang sama bisa mencoba semuanya dalam hitungan menit.
    // Statis: bertahan saat server dibuat ulang (penerima ditutup lalu siaga lagi).
    private static final int MAX_WRONG = 5;
    private static final long BLOCK_MS = 30_000, BLOCK_MAX_MS = 30 * 60_000L;
    private static int wrong, blockLevel;
    private static long blockedUntil;

    private static synchronized boolean blocked() { return android.os.SystemClock.elapsedRealtime() < blockedUntil; }

    /** Setelah MAX_WRONG kode salah: semua koneksi ditolak 30 detik, lalu berlipat tiap terulang (maks. 30 menit). */
    private static synchronized void wrongCode() {
        if (++wrong < MAX_WRONG) return;
        wrong = 0;
        blockedUntil = android.os.SystemClock.elapsedRealtime() + Math.min(BLOCK_MAX_MS, BLOCK_MS << Math.min(blockLevel, 10));
        blockLevel++;
    }

    private static synchronized void rightCode() {
        wrong = 0;
        blockLevel = 0;
    }

    private void readLoop(Socket s, DataInputStream in) throws IOException {
        byte[] buf = new byte[512 * 1024];
        while (!s.isClosed()) {
            int type = in.readUnsignedByte();
            int len = in.readInt();
            if (len < 0 || len > MAX_LEN) throw new IOException("panjang pesan tidak wajar: " + len);
            if (stopped) { // STOP sudah dikirim: buang sisa frame sampai HP menutup koneksi
                while (len > 0) len -= Math.max(1, in.skipBytes(len)); // skipBytes boleh melewati lebih sedikit
                continue;
            }
            switch (type) {
                case T_CONFIG: {
                    int w = in.readUnsignedShort();
                    int h = in.readUnsignedShort();
                    byte[] sps = new byte[size(in.readInt())];
                    in.readFully(sps);
                    byte[] pps = new byte[size(in.readInt())];
                    in.readFully(pps);
                    Log.i(TAG, "CONFIG " + w + "x" + h);
                    decoder.configure(w, h, sps, pps);
                    listener.onConfig(w, h);
                    break;
                }
                case T_FRAME: {
                    boolean key = (in.readUnsignedByte() & 1) != 0;
                    long pts = in.readLong();
                    int n = size(len - 9);
                    if (n > buf.length) buf = new byte[n + n / 2];
                    in.readFully(buf, 0, n);
                    decoder.feed(buf, n, pts, key);
                    break;
                }
                case T_PING:
                    if (len > 0) in.skipBytes(len);
                    break;
                default:
                    in.skipBytes(len); // tipe dari versi protokol yang lebih baru
            }
        }
    }

    /**
     * Panjang dari pengirim sebelum dipakai mengalokasikan: negatif atau terlalu besar memutus koneksi, bukan
     * melempar NegativeArraySizeException/OutOfMemoryError yang mematikan seluruh proses (termasuk home).
     */
    private static int size(int n) throws IOException {
        if (n < 0 || n > MAX_LEN) throw new IOException("panjang isi tidak wajar: " + n);
        return n;
    }

    private synchronized void register(String type, int port, String version) {
        if (stopped) return;
        NsdServiceInfo info = new NsdServiceInfo();
        info.setServiceName("KlikBeam " + Build.MODEL);
        info.setServiceType(type);
        info.setPort(port);
        info.setAttribute("v", version);
        NsdManager.RegistrationListener l = new NsdManager.RegistrationListener() {
            @Override public void onServiceRegistered(NsdServiceInfo i) { Log.i(TAG, "NSD v" + version + ": " + i.getServiceName()); }
            @Override public void onRegistrationFailed(NsdServiceInfo i, int err) { Log.w(TAG, "NSD gagal: " + err); }
            @Override public void onServiceUnregistered(NsdServiceInfo i) { }
            @Override public void onUnregistrationFailed(NsdServiceInfo i, int err) { }
        };
        try {
            nsd = (NsdManager) context.getSystemService(Context.NSD_SERVICE);
            nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, l);
            nsdListeners.add(l);
        } catch (RuntimeException e) {
            // Tanpa Bonjour HP tetap bisa memakai IP yang tampil di layar.
            Log.w(TAG, "NSD", e);
        }
    }

    private synchronized void unregister() {
        for (NsdManager.RegistrationListener l : nsdListeners)
            try { nsd.unregisterService(l); } catch (RuntimeException ignored) { }
        nsdListeners.clear();
    }

    private static void closeQuietly(java.io.Closeable c) {
        if (c == null) return;
        try { c.close(); } catch (IOException ignored) { }
    }
}
