# Third-Party Notices

JioM3U IPTV uses or integrates with the following third-party open-source projects and public data sources.

## Bundled Binary

### JioTV Go (`jiotv-go/jiotv_go`, latest upstream release)
- **Repository:** https://github.com/jiotv-go/jiotv_go
- **License:** Creative Commons Attribution 4.0 International (**CC BY 4.0**)
- **License text:** https://creativecommons.org/licenses/by/4.0/
- **Usage:** Release APKs bundle unmodified prebuilt Android binaries (`jiotv_go-android-arm64` and `jiotv_go-android5-armv7`) downloaded directly from the official latest GitHub Release during CI builds as `libjiotv_go.so` (via `.github/scripts/download-jiotv-go.sh`).
- **Changes made:** None to the binary itself. It is launched locally by the app as a background process on `127.0.0.1` (or `0.0.0.0` only if the user explicitly enables LAN sharing).
- **Note:** This app is an independent community project and is **not endorsed by** the JioTV Go authors or by Reliance Jio.

## Public Playlist & EPG Directories (Fetched Live — Not Bundled)

No playlists or TV streams are hardcoded or bundled inside the APK. Users choose which public sources to fetch:

- **Free-Codecs IPTV Finder:** https://www.free-codecs.com/app/iptv-finder/
- **iptv-org/iptv:** https://github.com/iptv-org/iptv
- **Free-TV/IPTV:** https://github.com/Free-TV/IPTV
- **mitthu786/tvepg (Indian XMLTV EPG):** https://github.com/mitthu786/tvepg
- **epgshare01 (Country XMLTV EPG):** https://epgshare01.online/

## Core Android Libraries

- **AndroidX Compose, Material 3, Lifecycle, Core** — Apache License 2.0
- **AndroidX Media3 (ExoPlayer, DASH, HLS, Session)** — Apache License 2.0
- **OkHttp & Okio** — Apache License 2.0
- **Coil (Image Loading)** — Apache License 2.0
- **Kotlinx Serialization & Coroutines** — Apache License 2.0
- **JUnit 4** (tests) — Eclipse Public License 1.0
- **kxml2** (tests) — BSD-style / Public Domain
