<p align="center"><img src="assets/icon/icon.svg" width="120" alt="PocketCast Studio"/></p>

<h1 align="center">PocketCast Studio</h1>

<p align="center">Capture on your PC. Compose and multi-stream from your phone. Your laptop stays free for gaming.</p>

---

PocketCast Studio is a self-hosted live-streaming system in two parts:

- **Desktop agent** (Windows 10/11, Tauri + Rust) captures a screen or window and the audio you choose, hardware-encodes video, and ships it to your phone over USB or Wi-Fi. Designed to stay under ~80 MB RAM and cost <5% FPS while you game.
- **Android studio** (Kotlin, Jetpack Compose) receives the feed, builds scenes (webcam, overlays, text, images, phone mic), encodes **once**, and fans the same encoded frames out to **many platforms at once** — YouTube, Twitch, Facebook, Kick, custom RTMP/RTMPS, optional SRT.

All the streaming load lives on the phone. Scenes edit and sync both ways within ~200 ms.

## Repository layout

| Path | Contents |
|------|----------|
| `desktop/` | Tauri 2 app: Rust backend (capture, encode, audio, control) + TS UI |
| `android/` | Kotlin app: receive, composite, encode-once, multi-destination fan-out |
| `shared/` | Protocol docs and JSON Schemas (source of truth for both apps) |
| `assets/` | Master icon and brand art |
| `docs/` | Decisions, setup, antivirus/signing guidance |
| `.github/workflows/` | CI builds, signing hooks, release + checksums |

## Status

See [`PROGRESS.md`](PROGRESS.md), [`KNOWN_ISSUES.md`](KNOWN_ISSUES.md) and [`docs/DECISIONS.md`](docs/DECISIONS.md).

## Install on Android

Download the APK from a release or from the latest successful Android workflow
under the `pocketcast-android` artifact. Extract the artifact ZIP before opening
the APK on your phone.

- `PocketCast-Android.apk` is the release build signed with the maintainer?s key.
- `PocketCast-Android-Preview.apk` is a separately installable debug build used
  when release signing credentials are unavailable. Hosted runners can generate
  different debug keys, so a preview update may require uninstalling the old
  preview first. Uninstalling deletes its local settings.

Android may ask you to allow installation from the app that opened the APK.
Managed devices can block sideloading. Install the APK only from a GitHub build
you trust.

## Build

- Desktop: `cd desktop && npm install && npm run tauri build` (needs Rust + the Tauri CLI).
- Android: `cd android && ./gradlew assembleRelease` (needs Android SDK + JDK 17+).

Full instructions in [`docs/SETUP.md`](docs/SETUP.md). Signing and antivirus notes in [`docs/ANTIVIRUS.md`](docs/ANTIVIRUS.md).

## License

MIT © Sushanka. Third-party notices in [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md). Privacy posture in [`PRIVACY.md`](PRIVACY.md): nothing is collected; no data leaves your devices except the streams you send to the platforms you choose.
