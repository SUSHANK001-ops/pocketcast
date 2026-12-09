# Third-Party Notices

PocketCast Studio (MIT, © Sushanka) bundles or depends on the following. Each is
used under its own license; this file summarizes them.

## Bundled binaries

### FFmpeg (LGPL-2.1+)
A shared, unmodified LGPL build of FFmpeg is bundled as a sidecar for capture and
encoding. FFmpeg is © the FFmpeg developers. Source and license:
https://ffmpeg.org/ and https://www.ffmpeg.org/legal.html
The build is used as-is via its command-line interface; it is not statically linked
into our code, and it can be replaced by the user with another compatible build.

## Android dependencies

| Library | License | Use |
|---------|---------|-----|
| RootEncoder (pedroSG94) `library:2.8.2` | Apache-2.0 | RTMP/RTMPS/SRT clients for multi-destination fan-out |
| Jetpack Compose, Activity, Lifecycle, Core-KTX | Apache-2.0 | UI and app framework |
| androidx.security:security-crypto | Apache-2.0 | Encrypted stream-key storage |
| ZXing `core` | Apache-2.0 | QR code generation for pairing |
| kotlinx.serialization, kotlinx.coroutines | Apache-2.0 | JSON control protocol, async |

## Desktop (Rust) dependencies

| Crate | License | Use |
|-------|---------|-----|
| tauri, tauri-plugin-shell, tauri-build | MIT / Apache-2.0 | App shell, tray, sidecar mgmt |
| tokio, tokio-tungstenite, futures-util | MIT | Async runtime, WebSocket control |
| mdns-sd | MIT / Apache-2.0 | mDNS discovery |
| serde, serde_json | MIT / Apache-2.0 | Serialization |
| windows, wasapi | MIT / Apache-2.0 | Windows Graphics Capture, WASAPI audio |
| audiopus | MIT / Apache-2.0 | Opus encoding |
| winres | MIT / Apache-2.0 | Windows version resource embedding |
| directories, uuid, byteorder, anyhow, thiserror, tracing | MIT / Apache-2.0 | Utilities |

Full dependency license texts are reproduced by `cargo about` / `gradle licenses`
in CI and attached to releases. If any attribution is missing, open an issue.
