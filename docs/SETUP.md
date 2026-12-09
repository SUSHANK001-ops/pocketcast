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
1. Open the Android app → **Pair** tab. It shows a QR + 6-digit code and starts the pairing server.
2. **USB:** enable **USB tethering** on the phone, plug into the laptop. The laptop reaches the phone at the tether gateway IP automatically. No adb needed.
   **Wi-Fi:** keep both on the same LAN.
3. On the desktop app → **Connect**: scan/paste the code, or click **Auto-discover** (mDNS).
4. Pick a capture source (**Sources**), set quality (**Quality**), then **Start streaming**.
5. On the phone, add destinations (**Destinations**) and tap **Go live**. Start in **Relay** mode for the lowest phone load.

## What to test first
- USB-tethering link end to end (lowest latency, no Wi-Fi congestion).
- 1080p60 in **Studio** mode and watch the thermal warning / auto-downshift.
- 3-platform fan-out (e.g. YouTube + Twitch + a custom RTMP) in **Relay** mode.
