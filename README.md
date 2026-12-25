# JioM3U IPTV

Android mobile IPTV player built with **Kotlin + Jetpack Compose + Media3 (ExoPlayer)** combining:
- **Built-in [JioTV Go](https://github.com/jiotv-go/jiotv_go) (`v3.22.0`)** embedded server (`arm64-v8a` & `armeabi-v7a`) with auto-start foreground service, in-app OTP login, quality selector, DRM support, EPG, Catch-up, and remote server URL mode.
- **Clean IPTV Player features** inspired by modern M3U IPTV players: unlimited M3U/M3U8 URL & local file playlists, Xtream Codes API, streaming XMLTV/GZIP EPG, `#KODIPROP` Widevine/ClearKey & `#EXTVLCOPT` headers, favorites, rename/group/hide channel editing, swipe brightness/volume gestures, PiP, auto-reconnect, and 4-digit App PIN lock.

## Download
Download the ready-to-install signed APK from the **Releases** tab on GitHub.

## Building from Source
1. Download `jiotv_go-android-arm64` and `jiotv_go-android5-armv7` from [JioTV Go Releases](https://github.com/jiotv-go/jiotv_go/releases/tag/v3.22.0) and place them at:
   - `app/src/main/jniLibs/arm64-v8a/libjiotv_go.so`
   - `app/src/main/jniLibs/armeabi-v7a/libjiotv_go.so`
2. Configure Android SDK in `local.properties`.
3. Build with `gradle assembleDebug` (or add `keystore.properties` and run `gradle assembleRelease`).

## Attribution
Bundles prebuilt binaries of [jiotv-go/jiotv_go](https://github.com/jiotv-go/jiotv_go) (licensed under CC BY 4.0) inside release APKs.
