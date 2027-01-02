# How to Install & Use KlikDash

A beginner's guide. No computer needed: just the headunit, a USB stick, and internet (for example your
phone's hotspot) during the first setup.

**English** | [Bahasa Indonesia](INSTALL.id.md)

> ⚠️ **Do this with the car parked.** Do not operate the screen while driving.
>
> The app starts in Indonesian; the button names below are shown as they appear on screen in Indonesian. To switch
> the interface to English, open **⚙ › Launcher › BAHASA** and tap **ENGLISH**.

▶️ Prefer video? Watch the **[5-minute install tutorial on YouTube](https://youtu.be/sSRKIyC3Ato)** (Indonesian, with subtitles).

📺 All KlikDash videos (install, TANYA AI, TinyFish web search, updates, USB debugging, Wireless debugging) are in the **[YouTube playlist](https://www.youtube.com/playlist?list=PLEAZ252hW8a4)**.

## What you need

- An Android **7 or newer** headunit, ideally with a **1280×720** screen (developed and tested on the NWD K2401)
- A USB stick, or another way to copy a file to the headunit
- Internet once, to download the Quran text (~6 MB), and for the recitation of any surah you want to play

## 1. Download the app

On your phone or laptop, open **[klikapps.ashafizullah.com](https://klikapps.ashafizullah.com)** and tap **Download
KlikDash**, or use the [Releases](https://github.com/ashafizullah/klikdash/releases/latest) page. You get a
file called `klikdash-<version>.apk`. Copy it to a USB stick.

## 2. Install it on the headunit

1. Plug the USB stick into the headunit.
2. Open **File Manager** (sometimes called *File Explorer*) and find `klikdash-<version>.apk`.
3. Tap the file and choose **Install**.
4. If you see *"apps from unknown sources"*, tap **Settings**, allow the File Manager to install apps, go
   back and tap **Install** again.

## 3. Make it the home screen

Open **KlikDash**. At the top left there is a yellow **JADIKAN TAMPILAN UTAMA** ("make it the main screen")
button. Tap it.

![The JADIKAN TAMPILAN UTAMA button at the top left](img/home-chip.png)

- **NWD headunits:** KlikDash sets itself as the home screen right away and shows *"KlikDash sekarang
  tampilan utama"* ("KlikDash is now the main screen"). The yellow button then disappears.
- **Other headunits:** the **Default home app** page opens. Pick **KlikDash** and press Back.

![Pick KlikDash as the home app](img/home-settings.png)

**Seeing "Belum berhasil. Aktifkan USB debugging" ("not done yet, turn on USB debugging")?** The headunit's
developer options are off. ▶️ Watch the **[USB debugging video](https://youtu.be/eVMA64kG_H8)** (2 minutes, Indonesian
with subtitles), or turn them on:
1. Open **Settings › About** (or *Device info*) and tap **Build number / Version** 7 times until you see
   *"You are now a developer"*. Some headunits ask for a factory code here. It is usually in the manual or
   available from the seller (often `8888`, `3368` or `1234`).
2. Open **Settings › Developer options** and turn on **USB debugging**.
3. Go back to KlikDash and tap the yellow button again.

**Asked "Allow USB debugging?"** after tapping the yellow button? That is the headunit asking whether KlikDash
may use its ADB. Tick **Always allow** and tap **OK**. It is asked only once.

**USB debugging is on, but ADB is not open yet (port 5555)?** Common on Android 11 and later headunits: ADB
only listens on the USB cable and is not yet open to apps on the headunit itself. KlikDash can open it without a
computer over **Wireless debugging** (▶️ **[video tutorial](https://youtu.be/qDb4Irg5wok)**, 3 minutes, Indonesian with subtitles): tap **Start** on the *Open ADB without a computer* offer, then:

1. Connect the headunit to WiFi, for example your phone's hotspot.
2. In **Developer options** (opened for you), turn on **Wireless debugging** and allow the network, then tap
   **Pair device with pairing code**.
3. Leave the code dialog open. Pull down the notification panel, tap **ENTER CODE** on the KlikDash
   notification, and type the 6-digit code.
4. Settings closes by itself and KlikDash comes back. Wireless debugging is turned off again automatically.

If the headunit was paired before (Android remembers it for up to 7 days), step 3 is skipped: just turn on
Wireless debugging. If the pairing dialog isn't found, type the port and the code together (for example
`37215 482913`, the port is shown below the code). For **Power Saver**, tap the *ADB not open yet* message on that
tab: port 5555 is opened too, until the headunit restarts.

**Android 10 and older, with a Windows laptop** (▶️ **[video tutorial](https://youtu.be/fZOYDMW89rU)**, in Indonesian,
3 minutes): no commands to type.

1. On the laptop, download **[klikapps.ashafizullah.com/adb](https://klikapps.ashafizullah.com/adb)** (`buka-adb-klikdash.bat`). If
   the browser warns you, choose **Keep**.
2. Double-click the file. If *Windows protected your PC* appears, click **More info**, then **Run anyway**.
3. Connect the headunit to the laptop with a USB cable, then allow **Allow USB debugging?** on the headunit.
4. When it says **BERHASIL** (done), unplug the cable.

The file downloads Google's official ADB once, then opens port 5555 and (where the firmware allows it) keeps it open
after the headunit restarts.

**Android 10 and older, with a MacBook** or any other Mac (▶️ **[video tutorial](https://youtu.be/rOYZm3u_1oc)**, in Indonesian,
4 minutes): copy and paste three commands into Terminal.

1. Press **Command + Space**, type `Terminal`, and press Return.
2. Paste this command and press Return. It downloads Google's official ADB to your home folder, only once. If
   *Possible Malware, Paste Blocked* appears: this warning is common when Terminal is rarely used. Check that the
   command is the same, then click **Paste Anyway**.
   ```
   cd ~ && curl -O https://dl.google.com/android/repository/platform-tools-latest-darwin.zip && unzip -oq platform-tools-latest-darwin.zip
   ```
3. Connect the headunit to the MacBook with a USB cable that can transfer data (for a MacBook with only USB-C: a USB-C
   to USB-A cable or an adapter). If *Allow accessory to connect?* appears, click **Allow**.
4. Paste this command, then allow **Allow USB debugging?** on the headunit (tick **Always allow**). `unauthorized` in
   Terminal is normal. If the list is empty, wait a moment and run it once more.
   ```
   ./platform-tools/adb devices
   ```
5. Paste this command. When it says `restarting in TCP mode port: 5555`, unplug the cable.
   ```
   ./platform-tools/adb -d shell setprop persist.adb.tcp.port 5555; ./platform-tools/adb -d tcpip 5555
   ```

The first part of the last command keeps the port open after the headunit restarts. Not every firmware allows it, so
you can ignore a `failed to set property` message. If the port closes again, repeat from step 3 (open Terminal first).
When you are done, you can delete the `platform-tools` folder and its zip file from your home folder.

**The manual way, on any computer.** Headunits without a Wireless debugging menu (or Android 10 and older) need a
computer with [Android platform-tools](https://developer.android.com/tools/releases/platform-tools):

1. Connect the headunit and the computer to the same WiFi (for example your phone's hotspot).
2. On the headunit, open **Settings › Developer options › Wireless debugging**, turn it on, then tap
   **Pair device with pairing code**. Note the address (`IP:port`) and the 6-digit code.
3. On the computer, run:
   ```
   adb pair IP:PAIRING_PORT CODE
   adb connect IP:PORT
   adb tcpip 5555
   ```
   `IP:PORT` is the address shown on the main Wireless debugging page (not the pairing address).
   If the headunit's USB port can be connected to a computer, just plug in the cable and run `adb tcpip 5555`.
4. Go back to KlikDash, tap the yellow button again, and allow it as above.

The home screen choice is saved permanently, so this is needed only once. Port 5555 closes again when the
headunit restarts, so **Power Saver** and the automatic tweaks (ksmd, Zlink) stop working until it is opened
again. To keep it open, also run `adb shell setprop persist.adb.tcp.port 5555` (not every firmware allows it).
Open ADB gives full access to the headunit: connect it only to a private network, never to public WiFi.

## 4. Allow location

Tap **Allow** when asked. Location is used to calculate prayer times for your city. Until the GPS gets a
signal, an estimated city is used (for example *JAKARTA · PERKIRAAN*). Park in the open so the GPS locks on
faster.

## 5. Quran

1. Connect the headunit to the internet, for example through your phone's hotspot.
2. Tap the **AL-QUR'AN** tile, then **UNDUH TEKS** ("download text"). This is needed only once; after that
   the mushaf works offline.

   ![Download the Quran text once](img/quran-download.png)

3. Pick a surah and tap a verse or the ▶ button. Mishary Alafasy's recitation downloads as it plays.
4. Want to play it offline on the road? Tap **UNDUH** ("download") on that surah before you leave. Complete
   surahs are marked **OFFLINE**.

   ![The per-surah UNDUH button shows a percentage while it runs](img/quran-unduh.png)

The recitation keeps playing while you use Maps or other apps, and can be paused or resumed from the
notification or media buttons (including steering-wheel buttons, if the headunit passes them to apps).

## Morning & evening dhikr

Tap the **DZIKIR** tile next to AL-QUR'AN. Before Asr it opens the morning dhikr, from Asr the evening dhikr;
switch with **PAGI** (morning) / **PETANG** (evening). Read the text and tap the big yellow button each time you
finish one recitation. Once the count is reached (for example 3×), it moves to the next reading by itself. The
day's progress is saved, so you can leave and come back.

## 6. Check before you drive

With the car parked, make sure all of these still work:
- **Reverse camera:** shift into R and the camera image must appear right away
- **360° camera** (if fitted)
- **Door-open warnings** and car info
- **Steering-wheel buttons:** volume, next track and phone
- **Radio, Bluetooth and phone calls**

If anything does not work, **switch back to the stock launcher** (see below) and report it in an
[issue](https://github.com/ashafizullah/klikdash/issues). **Do not drive with a reverse camera that is not
working.**

## Everyday use

- **Open an app:** tap its tile.
- **Change a tile's app:** long-press the tile, release in place, then tap **CHANGE APP** (or **CLEAR**). You can also
  do it from **Settings › Launcher › HOME › HOME SHORTCUTS › CHANGE**.
- **Swap two tiles:** long-press a tile, drag it onto another one, and release.
- **All apps:** tap the **SEMUA** tile. Tap **CARI APLIKASI** ("search apps") and type part of a name to filter;
  when one app is left, the keyboard's search key opens it. Long-press an app there to open its info (for example to
  uninstall).
- **Quick panel:** tap **☰** at the top left of the home screen, or swipe in from the left edge (the right edge with
  left-hand drive): media volume (with
  **MUTE**), screen brightness, **LAYAR TERBAGI** (split screen), **SCREENSAVER SEKARANG** (screensaver now) and
  **⚙ PENGATURAN** (Settings). In this guide **⚙ › …** means Settings opened from here; before 1.9.8 it was the ⚙
  button on the home screen.
- **Two apps on one screen:** **☰ › LAYAR TERBAGI › PILIH 2 APLIKASI**, pick the left app, then the right one (for
  example YouTube and Maps). Drag the handle in the middle to resize, or to the edge to close that side. Tap the
  handle for **✕** on each app (the other one goes full screen), **⇄ TUKAR** (swap sides) and **✕ TUTUP SEMUA**
  (close both and go home). Needs USB debugging, like Power saver. Android 12 and newer use side-by-side windows,
  which some headunits allow only after one restart; an app that is not made to be resized may close when the
  divider is moved.
- **Bigger tiles:** open **⚙**, then under **JUMLAH PINTASAN** (number of shortcuts) pick 9, 6 or 4 (default 12,
  including SEMUA). Fewer tiles means a bigger clock, speed, date and prayer
  times on the left, and bigger tiles, icons and text. Hidden shortcuts are kept and come back when you
  raise the number again.
- **An app on the home screen** (since 1.13.0, Android 10 and later): **⚙ › Launcher › TAMPILAN HOME / HOME SCREEN ›
  APLIKASI LAIN / OTHER APP**, then pick Maps, Waze, YouTube or any other app. It takes the place of the shortcuts; the
  clock, prayer times and first three shortcuts stay beside it. Needs USB debugging, and some headunits need one restart
  before the app appears. While ADB is off, the usual shortcuts are shown. Heavier on headunits with little RAM. Pick
  **PINTASAN / SHORTCUTS** to go back.
- **Left-hand drive** (since 1.13.0): **⚙ › Launcher › POSISI SETIR / STEERING WHEEL › KIRI / LEFT** moves the shortcuts to
  the left, next to the driver, and the clock to the right.
- **CPU temperature** at the top left turns amber from 70 °C and red ("PANAS", hot) from 85 °C.

## Power saver (Hemat Daya)

Headunit running hot or slow? Some apps, such as Netflix or Spotify, can keep running in the background even
when you are not using them. To stop that:

1. Open **⚙** (☰ at the top left of the home screen, then **⚙ PENGATURAN**), then the **HEMAT DAYA** tab.
2. Tap **BATASI** ("restrict") on any app that does not need to run in the background. It changes to
   **DIBATASI** ("restricted"). Apps that are *SEDANG BERJALAN DI LATAR* (running in the background now) are
   listed first.

![The Hemat Daya screen](img/power.png)

The app is **not removed** and still opens as usual; it just cannot run on its own in the background. Tap it
again to allow it, or **KEMBALIKAN SEMUA** ("restore all") to undo everything. System apps, Maps, Waze and Zlink
are deliberately left out so navigation and CarPlay keep working. This needs USB debugging on, like the
home-screen button.

## Voice assistant (TANYA AI)

▶️ Prefer video? Watch the **[6-minute TANYA AI setup tutorial on YouTube](https://youtu.be/v9Bm6FzUKm8)** (Indonesian, with subtitles):
API key for Claude or an OpenAI-compatible service, the free Android voice, and your first voice command.

[![TANYA AI setup tutorial on YouTube](img/video-tanya-ai.png)](https://youtu.be/v9Bm6FzUKm8)

Optional. TANYA AI understands short commands in Indonesian, such as *"putar surat Yasin"* (play Surah Yasin),
*"navigasi ke masjid terdekat pakai Waze"*, *"buka Zlink"* or *"stop murottalnya"*, and answers out loud.

1. Get an API key from [console.anthropic.com](https://console.anthropic.com) (Claude) or from any
   OpenAI-compatible provider. ElevenLabs ([elevenlabs.io](https://elevenlabs.io)) is optional; its key needs the
   *Text to Speech*, *Speech to Text* and *Voices* permissions.
2. Open **⚙ › ASISTEN AI**, tap **+ CLAUDE** (or **+ OPENAI-COMPATIBLE**), paste the key, tap
   **PILIH MODEL** to pick a model (Claude Haiku 5.5 is the fastest), then **SIMPAN** and **UJI**.
   Typing a long key on the headunit is tedious: tap the field, then from a computer run
   `adb shell input text 'YOUR_KEY'`.
3. Voice: under **SUARA JAWABAN** and **PENGENALAN SUARA**, **ANDROID** is free; the description names the Android
   app in use. If that app isn't installed yet, tap **PASANG** to open it in the Play Store (Speech Recognition &
   Synthesis for the voice, the Google app for recognition); in Speech Recognition & Synthesis, download the
   Indonesian voice so answers are spoken offline. **DENGAR** plays a sample. For ElevenLabs instead, tap
   **API KEY** under **SUARA ELEVENLABS** and paste its key; the **ELEVENLABS** buttons only become available after
   that, an Indonesian voice is set for you, and **SUARA** picks another one.
4. Web search: TANYA AI looks up current information (news, prices, weather, schedules) when needed. Official Claude
   profiles can search right away through Anthropic's web search, billed to the Claude account ($10 per 1,000
   searches). To have every profile search through TinyFish (free), create an API key at
   [agent.tinyfish.ai](https://agent.tinyfish.ai), then under **PENCARIAN WEB** tap **KEY TINYFISH**, paste it, and
   make sure **AKTIF** is selected.
5. Put TANYA AI on the home screen: long-press a home shortcut, release it in place, tap **CHANGE APP** and pick **Tanya AI**.

![TANYA AI answering a command](img/tanya.png)

Keys are stored encrypted on the headunit and are only sent to the provider you set. Usage is billed to your own
accounts.

## Updates

Open **⚙ › PEMBARUAN** (UPDATES) and tap **CEK UPDATE**; before 1.8.9 the button is under **⚙ › LAUNCHER**. If there is a new version, tap **Unduh & pasang**: KlikDash checks
that the download is signed by the same key, installs it and opens again. Settings and downloaded audio are kept.

Since 1.12.3, KlikDash also checks for a new version by itself when the headunit turns on, and offers it while the car is
stopped; turn it off under **⚙ › UPDATES › AUTOMATIC UPDATE CHECK**.

![The Launcher tab in Settings](img/settings.png)

## Switch back to the stock launcher

Open **⚙ › LAUNCHER › SISTEM** (SYSTEM), tap **LAUNCHER BAWAAN** ("stock launcher") and confirm. KlikDash stays installed and can
be made the home screen again at any time.

To remove KlikDash completely, tap **LAUNCHER BAWAAN** first so the screen direction is put back too, then open **Settings › Apps › KlikDash › Uninstall**. Downloaded recitation audio
is deleted with it.

## FAQ

**After a restart, the old screen shows up.**
Open KlikDash from the app list and tap the yellow **JADIKAN TAMPILAN UTAMA** button again. On NWD headunits
the setting is permanent and usually needs to be done only once.

**It says "AUDIO BELUM ADA · SAMBUNGKAN INTERNET" ("no audio yet, connect to the internet").**
That surah's recitation has not been downloaded yet. Connect to the internet and play it again, or tap
**UNDUH**.

**WiFi turns off by itself when wireless CarPlay or Android Auto connects.**
That is normal. Wireless CarPlay uses the headunit's hotspot, and the headunit cannot run a hotspot and normal
WiFi at the same time. Download the surahs you want before connecting CarPlay.

**The screen turned portrait or upside down, even after removing KlikDash.**
Pick **LANDSCAPE** under **⚙ › Launcher › DISPLAY › SCREEN ORIENTATION**, or use the small KlikPutar app. The steps are in the
[README](../README.md#screen-turned-portrait-or-upside-down).

**Some tiles are empty or say "KETUK UNTUK ISI" ("tap to fill").**
The stock app for that tile is not on your headunit. Tap the tile and pick another app.

**The CPU temperature does not show.**
The temperature sensor on that headunit cannot be read by apps. Everything else still works.

**The Hijri date is one day off from the official announcement.**
Tap the Hijri date on the home screen and pick a correction from −2 to +2 days.

**The speed shows "--".**
The GPS has no fix yet, for example in a basement or garage. The number comes back once the GPS gets a signal.
GPS speed can differ slightly from the car's speedometer, which usually reads a little high.

**Prayer times differ from the mosque by about a minute.**
They are calculated with the Kemenag method, or JAKIM when the headunit's time zone is Malaysia (choose in
**⚙ › Launcher › Prayer times**), and can differ by about a minute. Follow your local mosque or authority.
