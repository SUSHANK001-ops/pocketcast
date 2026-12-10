# Setup & Build

## Prerequisites

### Desktop (Windows 10/11)
- Rust (stable) with the MSVC toolchain. Install **Build Tools for Visual Studio** with the *Desktop development with C++* workload so `link.exe` is available.
- Node.js 18+.
- Tauri CLI: `cargo install tauri-cli --version "^2" --locked`.
- An LGPL **shared** FFmpeg build placed at `desktop/src-tauri/binaries/ffmpeg-x86_64-pc-windows-msvc.exe` (CI fetches this automatically; see `desktop.yml`).

### Android
- JDK **17** (not newer — Android Gradle Plugin 8.5 targets 17).
- Android SDK (API 34) + build-tools. `ANDROID_HOME` set, or use Android Studio.

## Build — desktop
```powershell
cd desktop
npm install
# generate icons (once): node ../assets/icon/rasterize.mjs && cargo tauri icon ../assets/icon/icon-1024.png
cargo tauri build
```
Output: NSIS `.exe` and `.msi` under `desktop/src-tauri/target/release/bundle/` (per-user install, no admin).

## Build — Android
```bash
cd android
./gradlew assembleRelease     # APK
./gradlew bundleRelease        # AAB for Play
```
For a **signed** release, create `android/keystore.properties` (git-ignored):
```
storeFile=release.keystore
storePassword=...
keyAlias=...
keyPassword=...
```
Generate a debug keystore for local testing:
```bash
keytool -genkey -v -keystore release.keystore -alias pocketcast -keyalg RSA -keysize 2048 -validity 10000
```

## Pairing & connection
1. Put your Android phone and Windows PC on the same local network.
2. On Android, open **Pair**, tap **Share pairing details**, and transfer the text to your PC.
3. In Windows, open **Connect**, paste the full text, and select **Pair phone**.
4. Select a Windows capture source. On Android, configure an enabled destination and tap **Go live**. Then select **Start capture** on Windows.

## What to test first
- USB-tethering link end to end (lowest latency, no Wi-Fi congestion).
- 1080p60 in **Studio** mode and watch the thermal warning / auto-downshift.
- 3-platform fan-out (e.g. YouTube + Twitch + a custom RTMP) in **Relay** mode.
