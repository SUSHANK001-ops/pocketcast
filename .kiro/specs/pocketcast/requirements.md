# PocketCast Studio — Requirements

## Vision
A two-device streaming system where a Windows laptop captures game video/audio cheaply and a phone does all the composition and multi-platform broadcast.

## Actors
- **Streamer**: owns both devices, configures sources, scenes and destinations.
- **Desktop agent**: capture + encode + send.
- **Phone studio**: receive + composite + encode-once + fan-out.

## User stories (EARS)

### Capture & send (desktop)
- WHEN the user selects a monitor or window, THE desktop agent SHALL capture it via Windows Graphics Capture keeping frames on the GPU.
- THE desktop agent SHALL hardware-encode H.264 using the first available of h264_nvenc, h264_amf, h264_qsv, and SHALL fall back to libx264 ultrafast WITH a visible warning.
- THE desktop agent SHALL send video as MPEG-TS over TCP and each audio source as a separate timestamped Opus TCP channel.
- WHILE streaming, THE desktop agent SHALL use < ~80 MB RAM and target < 5% game FPS loss.
- THE desktop agent SHALL offer an A/V sync offset slider (-500..+500 ms) and auto-calibration from timestamps.

### Receive & broadcast (phone)
- WHEN a laptop connects with a valid token, THE phone SHALL accept the link; otherwise it SHALL reject it.
- IN RELAY mode, THE phone SHALL forward received H.264 to all enabled destinations without re-encoding.
- IN STUDIO mode, THE phone SHALL composite scenes, encode once, and fan out the same frames to all enabled destinations.
- THE phone SHALL store stream keys encrypted (Keystore / EncryptedSharedPreferences).
- WHEN thermal status rises, THE phone SHALL lower fps/bitrate or suggest RELAY mode and warn the user.
- THE phone SHALL auto-reconnect the laptop link and each destination with exponential backoff.
- THE phone SHALL run a foreground service so streaming continues with the screen off.

### Pairing & connection
- THE phone SHALL act as server, show a QR + 6-digit code containing IP, port and a one-time token.
- THE laptop SHALL connect as client via scan/paste or mDNS discovery, LAN/USB only.
- BOTH apps SHALL show connection type, latency, bitrate and packet loss.

### Scenes
- THE scene model SHALL be shared JSON validated by the schema in `/shared/schemas`.
- WHEN a scene changes on either device, THE other SHALL reflect it within 200 ms using last-write-wins with version counters.

### Branding, licensing, antivirus
- BOTH apps SHALL ship the master icon in all required sizes and an About dialog with name/version/license.
- THE Windows .exe SHALL embed version resource info (ProductName, CompanyName "Sushanka", etc.).
- THE project SHALL ship LICENSE (MIT), THIRD_PARTY_NOTICES, PRIVACY, and ANTIVIRUS docs, and CI signing hooks.
- THE software SHALL use only official APIs; no injection, hooks, keylogging, packers, or obfuscation.
