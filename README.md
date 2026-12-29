<p align="center">
  <img src="docs/logo.png" width="112" alt="JioM3U IPTV Logo" />
</p>

<h1 align="center">JioM3U IPTV</h1>

<p align="center">
  <strong>JioM3U IPTV</strong> is a fast, modern Android IPTV player built with <strong>Kotlin, Jetpack Compose, Material 3, and AndroidX Media3 (ExoPlayer)</strong>. It combines an optional built-in <strong><a href="https://github.com/jiotv-go/jiotv_go">JioTV Go</a></strong> (always latest release) local server with full M3U, Xtream Codes, and XMLTV EPG support in one clean app.
</p>

> **Disclaimer:** JioM3U IPTV is **NOT** an official Jio or JioTV app. It is not affiliated with, endorsed by, or sponsored by Reliance Jio Infocomm Limited or any broadcaster. The app does not host or distribute any TV streams; it only plays content provided by the user's own account, playlists, or third-party public directories.

---

## Screenshots

### Live TV & 36-Hour TV Guide
<p align="center">
  <img src="docs/screenshots/live-tv.png" width="200" alt="Live TV Channel List" />
  &nbsp;
  <img src="docs/screenshots/live-tv-miniplayer.png" width="200" alt="Live TV with Docked Mini-Player" />
  &nbsp;
  <img src="docs/screenshots/epg-guide.png" width="200" alt="36-Hour Live TV Guide" />
  &nbsp;
  <img src="docs/screenshots/epg-guide-miniplayer.png" width="200" alt="36-Hour TV Guide with Mini-Player" />
</p>
<p align="center">
  <sub>Live TV list &bull; Live TV with mini-player &bull; 36h TV Guide &bull; Guide with mini-player (PiP &amp; Audio-Only)</sub>
</p>

### Sources, Settings & First-Launch Setup
<p align="center">
  <img src="docs/screenshots/sources.png" width="210" alt="Sources and Playlists" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/settings.png" width="210" alt="Settings and Material You Themes" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/setup-wizard.png" width="210" alt="First-Launch Setup Wizard" />
</p>
<p align="center">
  <sub>Sources &amp; JioTV Go server &bull; Settings &amp; Material You themes &bull; First-launch setup tips</sub>
</p>

### Fullscreen Player
<p align="center">
  <img src="docs/screenshots/player-fullscreen.png" width="420" alt="Fullscreen Landscape Player" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/player-drawer.png" width="420" alt="Fullscreen Player with Channel Drawer" />
</p>
<p align="center">
  <sub>Fullscreen player (Audio-Only, Audio track, Quality, Aspect &amp; PiP) &bull; Swipeable category channel drawer</sub>
</p>

---

## Features

### Discover
- **One-tap decision:** a ranked hero pick ("Watch Now"), plus quick **Past episode**, **Surprise**, and **More picks** actions — no scrolling through hundreds of channels.
- **Mood chips:** `For You`, `Favorites`, `Movies`, `Serials`, `Sports`, `News`, `Kids`, `Catch-up` filter every row at once.
- **Language filter:** pick any language (shared with Live TV / Guide) and every hero pick, row and catch-up show is limited to that language.
- **Smart local ranking:** Favorites, recently watched channels/categories/languages, HD, posters, and time remaining are scored on-device; duplicate titles are collapsed. No extra network calls, no analytics.
- **Episode-wise catch-up:** past programs on catch-up-capable channels are grouped by show (episode-number suffixes normalized) into one card per serial with date, time, and channel — tapping plays through the existing catch-up pipeline.

### Live TV & Channels
- **Docked Mini-Player** at the top of both Live TV and Guide tabs — seamlessly expands to fullscreen or shrinks back without reloading the stream.
- **Active Playing Highlight** on both Live TV cards (Recent / List / Grid) and the Guide sticky channel column.
- **Clear Channel Logos** with compact framing across Live TV, Guide, and the player drawer.
- **Filters & Search:** Playlist source chips, Category, Language, Favorites, and instant search.
- **List & Grid Views** plus a **Recently Watched** row.
- **Channel Editing:** Long-press any channel to rename, move category, favorite, hide, lock with PIN, or pin to top.
- **Auto-play Last Channel** (optional toggle under **Settings → Playback**).

### 36-Hour TV Guide (EPG) & Program Reminders
- **36-hour forward timeline** anchored strictly at **LIVE NOW** with a sticky left channel column, category/language filters, and time jump pills (`Now`, `+6h` ... `+36h`).
- **Program Reminders:** Tap any upcoming show in the Guide to schedule a notification **`At start`**, **`5m before`**, or **`15m before`**.
  - Reminded shows highlight with an amber border and bell badge.
  - Tapping the notification (**Watch Now**) jumps directly to that channel.
  - Reminders survive app restarts, phone reboots (`BOOT_COMPLETED`), and app updates (`MY_PACKAGE_REPLACED`).
  - Manage or clear reminders anytime from **Settings → Upcoming Reminders**.
- **Free Playlist EPG:**
  - **India:** Smart normalized channel-name matching against [`mitthu786/tvepg`](https://github.com/mitthu786/tvepg) (`epg.xml.gz`) with `epgshare01` fallback, controlled remotely via [`config/sources.json`](config/sources.json).
  - **Other Countries:** Automatically reads comma-separated `url-tvg` / `x-tvg-url` links from each playlist header (US, PK, UK, etc.).
  - Optional **Custom Free EPG URL** and toggle in **Settings → Free Playlist EPG**.
  - JioTV login channels keep using the built-in server's live 36-hour EPG independently.

### Free Live TV & Sources (No Hardcoded Playlists)
- **First-Launch Setup Wizard:** Choose Free Live TV (fetched live online), JioTV OTP Login, M3U URL, Local `.m3u` File, or Xtream Codes.
- **3 Live Online Directories:**
  - **Free-Codecs IPTV Finder** (`free-codecs.com/app/iptv-finder/` — verified working counts)
  - **iptv-org** (`github.com/iptv-org/iptv` — countries, categories, and 200+ languages)
  - **Free-TV** (`github.com/Free-TV/IPTV` — curated country playlists)
- **Dead Channel Checker:** Tests free/external IPTV channels concurrently (`HEAD` / `GET Range`), shows live Working / Dead / Skip counts, and lets you bulk-hide dead channels (restorable in Settings).

### Video Player, PiP & Media Controls
- **Shared Media3 (ExoPlayer) Session:** Smooth transitions between Mini-Player, Guide Mini-Player, Fullscreen, and PiP.
- **Swipe Gestures:** Vertical swipe to switch channels (with centered **logo + name switch banner**), plus brightness and volume swipes.
- **Track & Display Controls:** Audio track selector (also in Mini-Player), video quality/resolution, subtitles, aspect ratio, and auto-reconnect.
- **Compact Landscape Channel Drawer:** Swipe left/right between categories, filter by language, search, and see live Now EPG.
- **Picture-in-Picture (PiP):** Auto-enter when leaving the app while playing, with **Prev | Play/Pause | Next** buttons; closing PiP stops playback cleanly.
- **Lock Screen & Headphone Controls:** Full `MediaSession` integration with media notification controls and audio focus handling.

### Built-in JioTV Go Server (Optional)
- Runs embedded **JioTV Go (latest upstream release, auto-fetched at build time)** as an Android foreground service (Android 15 `dataSync` `onTimeout` safe).
- In-app **OTP Login / Logout**, Start / Stop / Restart controls, live server logs, `Copy M3U` & `Copy EPG` URLs, DRM toggle, remote server mode, and optional LAN sharing (`0.0.0.0`) with explicit security warning.

### Appearance, Updates & Diagnostics
- **Material You Theme Engine:** `System`, `Light`, `Dusk`, `Dark`, and `OLED` (pure black) + Android 12+ Dynamic Colors.
- **In-App Updater:** Silent launch check + manual **Check for Update**, popup changelog, automatic CPU ABI selection (`arm64-v8a` / `armeabi-v7a` / universal fallback), and direct in-app download/install.
- **Diagnostics & Logs:** View, copy, share, or clear recent app logs and crash reports right from **Settings → Diagnostics & Logs**.

---

## Installation

1. Open the [**Releases**](https://github.com/balveerjat7/jiom3u-iptv/releases/latest) page.
2. Download the APK matching your phone:
   - **`JioM3U-IPTV-vX.Y.Z-arm64-v8a.apk`** (~11 MB) — Recommended for almost all modern Android phones (2018+).
   - **`JioM3U-IPTV-vX.Y.Z-armeabi-v7a.apk`** (~11 MB) — Older 32-bit Android phones.
   - **`JioM3U-IPTV-vX.Y.Z.apk`** (~18 MB) — Universal APK (works on both).
3. Tap the downloaded APK and allow **Install unknown apps** if prompted.
   - *Note about Google Play Protect:* Because this APK is sideloaded from GitHub instead of the Google Play Store, Play Protect may show an informational warning (*"Unrecognized app"*). Verify you downloaded it from this official GitHub repository before installing.
4. Future updates arrive automatically inside the app (**Settings → App Updates**).

---

## Privacy & Security

JioM3U IPTV collects **no analytics, no ads, and no telemetry**. All personal data stays strictly **on your device**:

- **Stored locally only:** Playlists, Xtream credentials, channel edits/favorites, reminders, and settings live inside private app storage (`SQLite` + `SharedPreferences`).
- **JioTV tokens:** Kept privately inside `filesDir/jiotv_go/` and only sent to the local/configured JioTV Go server.
- **Backups disabled:** `android:allowBackup="false"` prevents Xtream credentials or tokens from being uploaded to cloud backups.
- **Automatic log redaction:** Before anything is written to **Diagnostics & Logs**, tokens, OTPs, phone numbers, `Authorization`/`Cookie` headers, `username=`/`user=`/`password=` query params, `/live|movie|series/user/pass/` Xtream paths, and `http://user:pass@` URLs are automatically replaced with `***`.
- **Optional App PIN Lock:** 4-digit PIN lock on app launch and per-channel protection.

---

## Building from Source

1. Clone this repository.
2. Fetch the latest prebuilt JioTV Go Android binaries from [jiotv-go/jiotv_go Releases](https://github.com/jiotv-go/jiotv_go/releases/latest) (with `gh` authenticated):
   ```bash
   bash .github/scripts/download-jiotv-go.sh
   ```
   This places them at `app/src/main/jniLibs/arm64-v8a/libjiotv_go.so` and `app/src/main/jniLibs/armeabi-v7a/libjiotv_go.so`. CI (PR + release) uses the same script automatically.
3. Configure your Android SDK path in `local.properties` (SDK 35, JDK 17+, Gradle 8.8).
4. Run unit tests:
   ```bash
   gradle testReleaseUnitTest
   ```
5. Build APK:
   ```bash
   gradle assembleDebug
   ```
   *(For signed release APKs, provide `keystore.properties` or use the automated `.github/workflows/release.yml` GitHub Actions workflow.)*

---

## License & Third-Party Notices

- Release APKs bundle unmodified prebuilt binaries of **[jiotv-go/jiotv_go](https://github.com/jiotv-go/jiotv_go) (latest upstream release)**, which is licensed under **[Creative Commons Attribution 4.0 International (CC BY 4.0)](https://creativecommons.org/licenses/by/4.0/)**.
- See [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) for full attribution details covering JioTV Go, public playlist/EPG projects, and Android open-source libraries.
