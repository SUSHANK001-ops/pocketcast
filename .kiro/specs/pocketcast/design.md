# PocketCast Studio — Design

## Topology
```
[Windows laptop]                         [Android phone]
 WGC capture (GPU)                         pairing SERVER (QR + token)
   │ frames on GPU                         ├─ Ch A: MPEG-TS/TCP  ← video
 FFmpeg sidecar (nvenc/amf/qsv/x264)       ├─ Ch B: Opus/TCP     ← audio
   │ H.264                                 └─ Ch C: WS JSON       ↔ control
 WASAPI per-app/device → Opus              MediaCodec decode → GL compositor
   │                                       MediaCodec encode ONCE
 tokio client  ───────── USB/Wi-Fi ──────► RTMP fan-out → N platforms
```

## Desktop (Tauri 2 + Rust)
- **Capture**: `windows` crate, `Windows.Graphics.Capture`. Enumerate monitors (`EnumDisplayMonitors`) and windows (`EnumWindows`) with thumbnails. Frames stay on a D3D11 texture; handed to FFmpeg via `ddagrab`/`gfxcapture`.
- **Encode**: FFmpeg sidecar process. `EncoderProbe` runs `ffmpeg -encoders` + a 1-frame test to pick the first working HW encoder; CBR, `-g` = 2×fps, `-bf 0`, low-latency preset. Output `mpegts` to `tcp://phone:portA`.
- **Audio**: `wasapi` crate. Process loopback (ActivateAudioInterfaceAsync with `VIRTUAL_AUDIO_DEVICE_PROCESS_LOOPBACK`) per picked app; input devices for mic/line-in. Each source → `opus` encoder → length-prefixed frames with 64-bit μs timestamps on `tcp://phone:portB`.
- **Control**: `tokio-tungstenite` WS client; `serde` messages matching `/shared/schemas`. `mdns-sd` for discovery.
- **State**: settings JSON in `%APPDATA%/PocketCast Studio/settings.json`. Tray via Tauri. Scene store in memory + persisted, synced over WS.
- **Modules**: `capture/`, `encode/`, `audio/`, `net/` (client, discovery, control), `scene/`, `settings.rs`, `tray.rs`, `commands.rs` (Tauri IPC).

## Android (Kotlin + Compose)
- **Pairing**: `PairingServer` (Ktor/raw socket) binds a port, mints a one-time token, renders QR (ZXing). mDNS advertise via `NsdManager`.
- **Receive**: `TsReceiver` (TCP MPEG-TS → MediaCodec decode to Surface), `AudioReceiver` (Opus frames), `ControlServer` (WS JSON).
- **RELAY**: `RelayStreamer` writes received AVCC NAL units + AAC straight into N `RootEncoder` RTMP clients. No decode/encode.
- **STUDIO**: `GlCompositor` draws laptop Surface + camera + overlays/text; `StudioEncoder` (MediaCodec) encodes once; frames fanned to the same N clients.
- **Destinations**: `DestinationRepository` + `EncryptedSharedPreferences`. Per-dest enable + live stats.
- **Guards**: `ThermalGuard` (PowerManager.OnThermalStatusChangedListener), `ReconnectController` (exponential backoff). `StreamingService` foreground + wake lock.
- **UI**: Compose screens Onboarding → Pairing → Live → Scenes → Destinations → Settings/About.

## Scene model (shared)
`Scene { id, name, version, sources[] }`, `Source { id, kind(monitor|window|camera|image|text|color), rect{x,y,w,h in 0..1}, z, crop, opacity, props }`. Last-write-wins by `version`; both sides bump and broadcast `scene.update`.

## Protocol
See `/shared/PROTOCOL.md`. Three channels A/B/C; every control message has `v` and `type`.
