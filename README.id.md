<p align="center">
  <img src="design/header.id.png" alt="KlikDash di headunit Android mobil: home dengan jadwal sholat dan Al-Qur'an offline">
</p>

<p align="center">
  Launcher ringan, gratis, dan open source untuk headunit Android mobil (Android 7 atau lebih baru): home bergaya panel instrumen pengganti animasi 3D bawaan, jadwal sholat dari GPS dengan hitung mundur, suhu CPU, pintasan yang bisa disusun, Al-Qur'an offline dengan murattal Mishary Alafasy, dan asisten suara opsional untuk perintah mobil. Tidak wajib punya akun. Dikembangkan dan diuji di NWD K2401.
</p>

<p align="center">
  ⚠️ <b>Tidak resmi.</b> KlikDash adalah launcher buatan komunitas. Tidak dibuat, didukung, maupun disahkan oleh NWD atau produsen headunit.
</p>

<p align="center">
  <a href="https://github.com/ashafizullah/klikdash/releases/latest"><img src="https://img.shields.io/github/v/release/ashafizullah/klikdash?label=release" alt="Release"></a>
  <a href="https://github.com/ashafizullah/klikdash/releases"><img src="https://img.shields.io/github/downloads/ashafizullah/klikdash/total?color=1fa77a" alt="Downloads"></a>
  <a href="LICENSE"><img src="https://img.shields.io/github/license/ashafizullah/klikdash?color=blue" alt="MIT License"></a>
  <img src="https://img.shields.io/badge/Android-7%2B-3DDC84?logo=android&logoColor=white" alt="Android 7+">
  <img src="https://img.shields.io/badge/diuji%20di-NWD%20K2401%20%C2%B7%201280%C3%97720-lightgrey" alt="Diuji di NWD K2401, 1280x720">
  <br>
  <img src="https://img.shields.io/badge/CPU%20saat%20diam-~0%25-FFB000" alt="CPU saat diam sekitar 0%">
  <img src="https://img.shields.io/badge/offline-setelah%20unduhan%20pertama-FFB000" alt="Bisa offline setelah unduhan pertama">
  <img src="https://img.shields.io/badge/tampilan-Indonesia%20%7C%20English-lightgrey" alt="Tampilan berbahasa Indonesia atau Inggris">
</p>

<p align="center">
  <a href="https://trakteer.id/adamshafizullah/tip"><img src="https://img.shields.io/badge/Traktir%20token%20AI-Trakteer-C02E2E?style=for-the-badge" alt="Traktir token AI di Trakteer"></a>
</p>

<p align="center">
  Bagian dari <a href="https://klikapps.ashafizullah.com"><b>Klik Apps</b></a>, kumpulan aplikasi gratis dan open source: <a href="https://klikapps.ashafizullah.com">klikapps.ashafizullah.com</a>
</p>

<p align="center">
  <a href="README.md">English</a> | <b>Bahasa Indonesia</b><br>
  <sub>Proyek komunitas, tidak berafiliasi dengan NWD.</sub>
</p>

## Tentang

KlikDash menggantikan launcher bawaan headunit dengan home statis bergaya panel instrumen (~0–1% CPU, ~30 MB RAM).
Ditulis dengan Java murni tanpa library. Tampilan berbahasa Indonesia atau Inggris (**⚙ › Launcher › TAMPILAN › BAHASA**),
dan asisten suara punya pengaturan bahasanya sendiri. Di NWD K2401 tempat KlikDash dikembangkan, launcher bawaannya terus
merender animasi 3D (~40% CPU).

## Fitur

- **Home:** jam besar, kecepatan dari GPS, tanggal Masehi dan Hijriah, suhu CPU, serta hingga 11 pintasan yang bisa
  disusun ulang dengan tekan lama lalu geser (tampilkan 12, 9, 6, atau 4 pintasan: makin sedikit, makin besar jam dan pintasannya, makin mudah dibaca).
  Tekan lama lalu lepas untuk mengganti atau mengosongkan pintasan, atau ubah semuanya dari daftar di Pengaturan.
- **Aplikasi di home (opsional):** tampilkan Maps, Waze, YouTube, atau aplikasi lain di tempat kotak pintasan
  (**⚙ › Launcher › TAMPILAN HOME**). Android 10 ke atas, perlu USB debugging headunit; sebagian headunit
  perlu dinyalakan ulang sekali dulu. Selama ADB mati, home memakai kotak pintasan biasa. Lebih berat untuk headunit ber-RAM kecil.
- **Posisi setir:** pintasan di kanan untuk setir kanan (bawaan), atau di kiri untuk setir kiri
  (**⚙ › Launcher › POSISI SETIR**).
- **Jadwal sholat:** offline, metode Kemenag (JAKIM di Malaysia), lokasi dari GPS, hitung mundur ke waktu sholat berikutnya.
- **Al-Qur'an:** 114 surah dengan teks dan terjemahan Kemenag, murattal Mishary Rashid Alafasy per ayat, bisa
  dibaca offline. Mode layar penuh menampilkan hanya ayat yang sedang dibaca, dengan huruf sebesar yang muat.
- **Dzikir:** dzikir pagi dan petang dengan penghitung terpandu, dan audio yang tetap diputar di latar sambil
  menyetir (tiap bacaan diulang sebanyak hitungannya dan penghitung ikut bertambah).
- **Notch pemutar:** selama murattal, dzikir, atau musik aplikasi lain (Spotify, YouTube Music, ...) diputar, bilah
  kecil di atas home menampilkan yang diputar, dengan tombol jeda dan berikutnya.
- **KlikBeam (mirror HP):** tampilkan layar HP di headunit lewat Wi-Fi dengan aplikasi KlikBeam
  ([Android](https://play.google.com/store/apps/details?id=com.ashafizullah.klikbeam),
  [iPhone](https://apps.apple.com/id/app/klikbeam/id6826742960)). Pairing dengan memindai QR atau mengetik kode 6 angka
  (**⚙ › KLIKBEAM**). Layar penuh, atau jendela melayang di atas Maps yang bisa digeser dan diubah ukurannya dengan dua
  jari. Nyalakan **BUKA OTOMATIS** (bawaan mati) supaya penerima terbuka sendiri saat HP mulai
  mirror; menutupnya menghentikan mirror di HP.
  Mirror **gratis**, tanpa akun, dan penerimanya bagian dari KlikDash (MIT). Dengan KlikBeam versi terbaru, mirror
  terenkripsi antara HP dan headunit.
- **Akun KlikBeam (opsional):** hubungkan headunit di **⚙ › AKUN** untuk melihat lokasi parkir terakhir dan riwayat
  perjalanan 7 hari di HP, gratis. Langganan **Pro** menambah riwayat 1 tahun, sampai 5 mobil, statistik dan ekspor,
  pengingat servis, catatan BBM, dan anti maling. Selain fitur akun ini, semua fitur KlikDash gratis. Data yang
  dikirim: lihat [Catatan](#catatan).
- **Panel cepat:** ketuk **☰** di kiri atas home, atau geser dari tepi kiri layar (setir kiri: tepi kanan): volume media, kecerahan layar,
  layar terbagi, screensaver sekarang, dan **⚙ PENGATURAN**.
- **Layar terbagi:** dua aplikasi berdampingan, misalnya YouTube dan Maps (**☰ › LAYAR TERBAGI**). Geser pegangan
  di tengah untuk mengubah ukuran; ketuk untuk menutup salah satu, menukar sisi, atau menutup keduanya. Butuh USB
  debugging headunit.
- **Hemat Daya:** larang aplikasi seperti Netflix atau Spotify berjalan di latar.
- **Asisten suara TANYA AI (opsional):** ucapkan *"putar surat Yasin"*, *"navigasi ke masjid terdekat pakai Waze"*,
  atau *"buka Zlink"*. Pakai key Claude atau OpenAI-compatible sendiri; mendengar dan berbicara dengan suara
  Android headunit (gratis) atau ElevenLabs, dan mencari info terkini di web (pencarian Claude, atau pencarian
  TinyFish yang gratis untuk penyedia mana pun). ▶️ **[Video cara mengaturnya](https://youtu.be/v9Bm6FzUKm8)** (6 menit, dengan subtitle).
- **Kunci layar:** PIN 4 angka (**⚙ › Launcher › HOME › KUNCI LAYAR**) dan ikon gembok di home, supaya anak-anak tidak
  membuka aplikasi atau mengubah pengaturan. Jam dan jadwal sholat tetap tampil.
- **Screensaver:** jam dan tanggal di atas latar hitam atau foto sendiri, muncul bila home tidak disentuh 30 detik
  sampai 10 menit (**⚙ › Launcher › SCREENSAVER**). Tidak pernah menutupi aplikasi lain seperti Maps atau CarPlay.
- **Pengaturan & pembaruan:** **⚙ PENGATURAN** di panel cepat (**☰**; sebelum 1.9.8 tombol ⚙ di home), ditulis
  **⚙ › …** di panduan ini; empat tema (AMBER, ZAMRUD, SIANG, dan KILAP berpanel kaca),
  yang bisa berganti sendiri antara tema siang dan malam mengikuti matahari (opsional);
  **CEK UPDATE** memasang versi baru tanpa komputer, dan **CEK UPDATE OTOMATIS** (bawaan menyala, bisa
  dimatikan) menawarkannya sendiri saat headunit menyala; tidak ada yang diunduh sebelum Anda mengetuk.

## Pemasangan

▶️ **[Video tutorial di YouTube](https://youtu.be/sSRKIyC3Ato)** (5 menit, dengan subtitle) ·
👉 **[Panduan langkah demi langkah](docs/INSTALL.id.md)** dengan screenshot dan tanya jawab ·
📺 **[Semua video tutorial](https://www.youtube.com/playlist?list=PLEAZ252hW8a4)**: pemasangan, TANYA AI, pencarian web TinyFish, update, USB dan Wireless debugging

[![Tutorial pemasangan KlikDash di YouTube](docs/img/video.png)](https://youtu.be/sSRKIyC3Ato)

1. Unduh `klikdash-<versi>.apk` dari [Releases](https://github.com/ashafizullah/klikdash/releases/latest), lalu
   salin ke flashdisk.
2. Di headunit, buka APK-nya lewat file manager, ketuk **INSTALL**, lalu **OPEN**.
3. Ketuk tombol kuning **JADIKAN TAMPILAN UTAMA** (di firmware NWD butuh USB debugging aktif).
4. Saat ada internet, buka **Al-Qur'an** sekali dan ketuk **UNDUH TEKS**.
5. Jalankan [daftar uji sebelum berkendara](#disclaimer) dalam keadaan mobil diam.

Memperbarui: **⚙ › PEMBARUAN › CEK UPDATE** (sebelum 1.8.9 di **⚙ › Launcher**), atau pasang APK baru di atas yang lama. Pengaturan dan
audio tetap ada.

## Perangkat yang didukung

KlikDash butuh **Android 7.0 atau lebih baru** dan dirancang untuk layar **1280×720 landscape**.
Bagian yang khusus headunit (launcher default, tidur/bangun, Zlink, ksmd) ditujukan untuk firmware NWD. Bagian ini
berjalan lewat ADB headunit itu sendiri, jadi USB debugging harus aktif; headunit yang bertanya "Allow USB
debugging?" didukung, dan di Android 11 ke atas ADB biasanya perlu dibuka sekali: tanpa komputer lewat Wireless
debugging, atau dari komputer dengan `adb tcpip 5555` (lihat [docs/INSTALL.id.md](docs/INSTALL.id.md)).

| Perangkat | Layar | Android | Status |
|---|---|---|---|
| NWD K2401 (Allwinner sun50iw10) | 1280×720 | 10 | ✅ diuji di perangkat asli |
| Headunit lain dengan firmware NWD | 1280×720 | 7+ | ⚠️ seharusnya jalan, belum diuji |
| Headunit Android lain (FYT, MTK, Rockchip, …) | 1280×720 | 7+ | ⚠️ launcher, jadwal sholat, dan Al-Qur'an seharusnya jalan; penyetelan khusus NWD tidak berlaku |
| Ukuran layar lain atau layar portrait | 800×480 ke atas | 7+ | ⚠️ tata letak menyesuaikan (dicek di emulator berbagai ukuran), belum diuji di perangkat asli |

Di Android 7.0–8.1 (dicek di emulator, belum di headunit asli) semua fitur jalan, hanya Hemat Daya yang lebih
lemah: Android 8.1 ke bawah belum punya pembatasan latar yang ketat, jadi aplikasi yang diblokir hanya dihentikan
paksa dan dilarang berjalan di latar.

Zlink dipakai dengan CarPlay nirkabel di iPhone; Android Auto belum diuji. Laporan dari headunit lain sangat membantu:
buka issue dengan menyebut model, ukuran layar, dan versi Android.

## Perubahan pada headunit

Semua yang diubah KlikDash, dan cara mengembalikannya. **KlikDash tidak menghapus atau mematikan aplikasi apa
pun**; ia mengganti tampilan home, dan fitur Hemat Daya (opsional) hanya melarang aplikasi pilihan Anda berjalan
di latar.

| Perubahan | Kapan | Cara mengembalikan |
|---|---|---|
| Launcher default `persist.nwd.launcher.default=com.ashafizullah.klikdash` (NWD) dan preferensi HOME | Saat Anda mengetuk **JADIKAN TAMPILAN UTAMA** | **Pengaturan › Launcher › SISTEM › LAUNCHER BAWAAN**, atau `adb shell setprop persist.nwd.launcher.default com.android.launcher` |
| ksmd dimatikan | Setiap boot, selama KlikDash jadi tampilan home (butuh ADB aktif) | Kembali ke launcher bawaan atau uninstall KlikDash, lalu reboot |
| Zlink dikembalikan ke home bila terbuka sendiri | 3 menit pertama setelah boot atau bangun dari tidur | Sama seperti di atas |
| Aplikasi dilarang jalan di latar (`appops RUN_ANY_IN_BACKGROUND/RUN_IN_BACKGROUND ignore`) | Hanya untuk aplikasi yang Anda nyalakan di **HEMAT DAYA**, atau atas permintaan ke TANYA AI | Ketuk aplikasinya lagi, atau **KEMBALIKAN SEMUA** |
| Kunci ADB KlikDash diizinkan (headunit yang bertanya "Allow USB debugging?") | Sekali, saat Anda mencentang **Always allow** pertama kali KlikDash butuh ADB | **Pengaturan › Opsi pengembang › Cabut otorisasi debug USB** (komputer yang pernah diizinkan juga ikut dicabut) |
| Arah layar sistem (`user_rotation`, `accelerometer_rotation`) | Saat home KlikDash tampil dan arah layarnya berbeda dari bawaan firmware atau pilihan di **ORIENTASI LAYAR** (butuh ADB aktif); arah yang belum pernah terbukti benar ditanyakan dulu, dan dikembalikan bila tidak dijawab dalam 15 detik. **Tetap tersimpan setelah uninstall** | **LAUNCHER BAWAAN** (seperti di atas) mengembalikannya sejak 1.13.2; ketuk itu **sebelum** uninstall. Sudah telanjur: lihat [Layar jadi tegak atau terbalik](#layar-jadi-tegak-atau-terbalik) |
| KlikDash diperbarui dengan `pm install` | Hanya saat Anda mengetuk **Unduh & pasang** di Pengaturan | Pasang APK lama dengan `adb install -r -d` |

Launcher NWD lama **tidak dihapus**. Prosesnya tetap ada karena juga menangani info mobil dari CAN.

### Layar jadi tegak atau terbalik

Di sebagian headunit, layar bisa jadi tegak (vertikal) atau terbalik setelah KlikDash dipasang atau ADB diaktifkan, dan
**tetap begitu walau KlikDash sudah di-uninstall**, karena arah layar tersimpan di setelan sistem. Sejak 1.13.2 KlikDash bertanya dulu sebelum memakai arah baru, dan tombol
**LAUNCHER BAWAAN** mengembalikan arah aslinya; ketuk tombol itu sebelum uninstall.

1. Bila KlikDash masih terpasang, buka **⚙ › Launcher › TAMPILAN › ORIENTASI LAYAR** dan pilih **MENDATAR**.
2. Bila belum berhasil, atau KlikDash sudah dihapus, pasang **[KlikPutar (APK, 33 KB)](https://github.com/ashafizullah/klikdash/releases/download/klikputar-1.0.1/klikputar-1.0.1.apk)**, buka, lalu
   ketuk **MENDATAR** (atau **PUTAR 180°** bila terbalik) dan **SUDAH BENAR**. Setelah layarnya benar dan **KUNCI PAKSA** mati,
   KlikPutar boleh di-uninstall.
3. Masih salah? Foto bagian **INFO HEADUNIT** di KlikPutar dan kirim lewat [issue](https://github.com/ashafizullah/klikdash/issues).

KlikPutar sudah diuji di headunit NWD K2401; headunit lain belum diuji. Bila aplikasi lain terus memutar layar, nyalakan
**KUNCI PAKSA** dan biarkan KlikPutar terpasang.

## Catatan

- **Laporan crash.** Bila KlikDash tertutup karena error, pesan error, jejak kode, versi, dan model headunit dikirim
  ke pengembang saat online berikutnya (tanpa lokasi atau data pribadi; dikaitkan ke akun KlikBeam hanya bila
  headunit terhubung). Disimpan 30 hari. Matikan lewat **PENGATURAN › PEMBARUAN › LAPORAN CRASH**.
- **Privasi lokasi.** Tanpa akun KlikBeam, rute dan lokasi parkir tidak dikirim ke server KlikBeam. Bila headunit
  terhubung ke akun, yang dikirim ke server KlikBeam untuk ditampilkan di HP Anda: rute, jarak, waktu, dan kecepatan
  perjalanan, lokasi parkir terakhir, serta waktu dan lokasi saat mobil dinyalakan; untuk anti maling juga nama
  hotspot dan perangkat Bluetooth yang tersambung. Bila **⚙ › AKUN › ENKRIPSI LOKASI** aktif, lokasi dan isi anti
  maling terenkripsi end-to-end: hanya HP di akun Anda yang bisa membukanya. Jam, jarak, dan kecepatan tidak ikut
  dienkripsi. Untuk nama kota di jadwal sholat, koordinat dikirim ke layanan geocoder bawaan Android headunit bila
  ada. Lihat [kebijakan privasi KlikBeam](https://klikbeam.ashafizullah.com/privacy).
- **Privasi dan biaya asisten suara.** Ucapan Anda ditranskripsi oleh pengenal yang dipilih di **Pengenalan
  suara**: Android (aplikasi Google, diproses Google) atau ElevenLabs Scribe. Teksnya, beserta
  daftar nama aplikasi terpasang, jam sekarang, dan lokasi bila perintahnya butuh, dikirim ke penyedia AI profil
  yang aktif. Pemakaian ditagihkan ke akun Anda sendiri. Tidak ada yang lewat server KlikDash. AI bisa keliru:
  periksa apa yang dilakukannya, dan jangan andalkan untuk hal yang menyangkut keselamatan.
- **Suara dan pengenal suara Android (opsional).** **Suara jawaban** dan **Pengenalan suara** masing-masing bisa
  ANDROID atau ELEVENLABS. ANDROID memakai mesin headunit sendiri lewat API standar Android, jadi tidak butuh akun
  ElevenLabs. Bila headunit belum punya, ketuk ANDROID untuk membuka aplikasinya di Play Store:
  [Speech Recognition & Synthesis](https://play.google.com/store/apps/details?id=com.google.android.tts) (Speech Services by Google) untuk berbicara dan
  [aplikasi Google](https://play.google.com/store/apps/details?id=com.google.android.googlequicksearchbox) untuk mendengar.
  Keduanya aplikasi terpisah dan gratis dari Google dengan ketentuan Google sendiri; KlikDash tidak menyertakan
  atau menyebarkannya ulang. Setelah suara bahasa Indonesia diunduh di Speech Recognition & Synthesis, jawaban
  dibacakan offline; ucapan yang dikenali aplikasi Google diproses Google. Firmware yang memblokir pembaruan Google
  Play services (seperti NWD) bisa membuat aplikasi Google meminta pembaruan; pengenal suaranya tetap berfungsi.
- **Keamanan.** ADB WiFi yang aktif memberi akses penuh ke headunit. Hanya sambungkan headunit ke jaringan
  pribadi (misalnya hotspot HP sendiri), jangan ke WiFi publik.
- **Akurasi jadwal sholat** ±1 menit dibanding jadwal Kemenag (sudah dibandingkan untuk enam kota sepanjang
  2027; 86% sama persis), dan selisih paling banyak 1 menit dari jadwal e-Solat JAKIM pada 92,7% hari (enam zona Malaysia, 2026).

## Disclaimer

**Gunakan dengan risiko sendiri.** Perangkat lunak ini diberikan "apa adanya", tanpa jaminan apa pun
(lihat [LICENSE](LICENSE)). Dengan memasang KlikDash, Anda menanggung sendiri risikonya, termasuk bila ada fungsi headunit yang
berubah atau terganggu.

> 🔄 **Risiko yang pernah dilaporkan: layar jadi tegak atau terbalik**, dan tidak kembali sendiri setelah KlikDash dihapus. Cara
> mengatasinya: [Layar jadi tegak atau terbalik](#layar-jadi-tegak-atau-terbalik).

> ⚠️ **Uji dulu sebelum berkendara.** Setelah memasang KlikDash, dalam keadaan mobil diam, pastikan semua ini masih berfungsi:
> - **Kamera mundur:** masuk gigi R, gambar kamera harus langsung muncul.
> - **Kamera 360** (jika ada).
> - **Peringatan pintu terbuka dan info mobil** dari CAN.
> - **Tombol setir:** volume, lagu berikutnya, dan telepon.
> - **Radio, Bluetooth, dan telepon.**
>
> Kalau ada yang tidak jalan, **kembalikan ke launcher bawaan** (lihat
> [Perubahan pada headunit](#perubahan-pada-headunit)) dan laporkan lewat issue. Jangan berkendara dengan kamera
> mundur yang tidak berfungsi. Sebagian firmware menampilkan kamera mundur atau peringatan pintu lewat launcher
> bawaan, jadi hasilnya bisa berbeda di tiap headunit.

- Mengganti launcher default dan pengaturan sistem tidak didukung produsen headunit dan bisa berpengaruh
  pada garansi. Semua perubahan bisa dikembalikan (lihat [Perubahan pada headunit](#perubahan-pada-headunit)).
- **Jangan mengoperasikan layar sambil menyetir.** Pakai tombol setir, atau berhenti dengan aman dulu. TANYA AI
  tetap perlu diketuk untuk mulai mendengar; cukup perintah singkat dan tetap fokus ke jalan.
- Jadwal sholat adalah hasil hitungan dan bisa selisih sekitar satu menit dari jadwal resmi; ikuti masjid
  atau otoritas setempat.
- Teks Al-Qur'an dan terjemahannya tidak disertakan; periksa teks yang Anda bangun terhadap mushaf resmi.
- KlikDash adalah proyek komunitas dan tidak berafiliasi dengan maupun didukung oleh NWD.

## Untuk developer

Struktur kode, build tanpa Gradle, audio murattal, membuat teks Al-Qur'an, dan cara kerja firmware NWD: lihat
**[docs/DEVELOPMENT.id.md](docs/DEVELOPMENT.id.md)**.

## Dukungan

KlikDash gratis. Kalau aplikasi ini menghemat waktu Anda, **[traktir saya token AI di Trakteer](https://trakteer.id/adamshafizullah/tip)** ☕🤖.

## Sumber & lisensi

- **Kode:** [MIT](LICENSE).
- **Font:** [SIL Open Font License 1.1](assets/licenses/), yaitu Big Shoulders, Martian Mono, Amiri Quran,
  dan Literata (via Google Fonts). Literata di-instance dan di-subset; nama dan lisensinya tetap.
- **Teks, transliterasi, dan terjemahan** (tidak disertakan): [equran.id](https://equran.id), yaitu mushaf
  standar dan terjemahan Kemenag RI. Hak dan ketentuannya ada pada pemiliknya.
- **Terjemahan Inggris** (tidak disertakan, diunduh bila diminta): Saheeh International lewat
  [alquran.cloud](https://alquran.cloud) (dari [Tanzil](https://tanzil.net/trans/)). Haknya ada pada pemiliknya.
- **Audio** (tidak disertakan): [everyayah.com](https://everyayah.com) / versebyversequran.com, Mishary
  Rashid Alafasy 128 kbps. Ikuti lisensi di situs tersebut.
- **Jadwal sholat:** dihitung di perangkat dengan parameter Kemenag RI (Subuh 20°, Isya 18°, Ashar Syafi'i,
  ihtiyath +2 menit, Dzuhur dan Maghrib +3), atau JAKIM di Malaysia (Subuh 18°, Isyak 18°, ihtiyath +1 menit, Zuhur +2), memakai rumus posisi matahari perkiraan dari U.S. Naval Observatory dan hari Julian dari
  *Astronomical Algorithms* karya Meeus.
- **Dzikir** (`assets/dzikir.json`): dari [KlikBand](https://github.com/ashafizullah/klikband); urutan dan jumlah dari
  [Almanhaj](https://almanhaj.or.id/11518-dzikir-pagi-dan-petang.html), Latin mengikuti Hisnul Muslim, ayat
  Al-Qur'an dari [Tanzil](https://tanzil.net): Tanzil Quran Text (Simple Plain, Version 1.1), © Tanzil Project,
  CC BY 3.0 dengan ketentuan Tanzil (hanya salinan apa adanya, dengan kredit dan tautan). Bangun ulang dengan
  `node tools/build_dzikir.mjs <klikband>/src/common/dhikrmorningevening.js assets/dzikir.json`.
  Audio dzikir: ayat Al-Qur'an dibacakan Mishary Rashid Alafasy (everyayah.com); bacaan lainnya rekaman KlikDash di
  `audio/dzikir/`, diunduh aplikasi sekali (`python3 tools/build_dzikir_audio.py <folder rekaman>`).

Proyek ini tidak berafiliasi dengan NWD, Zjinnova (Zlink), Apple, Google, Anthropic, OpenAI, ElevenLabs, TinyFish,
maupun Kemenag RI. Nama produk adalah merek dagang pemiliknya.

<p>
  <a href="https://github.com/ashafizullah"><img src="https://github.com/ashafizullah.png?size=64" width="32" height="32" alt="" align="left" style="border-radius:50%"></a>
  &nbsp;Dibuat oleh <a href="https://github.com/ashafizullah"><b>Adam Suchi Hafizullah</b></a>
</p>
