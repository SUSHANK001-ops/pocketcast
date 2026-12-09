# PocketCast Studio Protocol v1

Three transport channels between the **laptop (client)** and the **phone (server)**.
LAN/USB only. All ports are advertised by the phone during pairing.

## Pairing
The phone is the server. On "Start pairing" it:
1. Binds the control port and mints a one-time 128-bit `token` (hex).
2. Advertises `_pocketcast._tcp` over mDNS with TXT records `v=1`, `ctrl=<port>`.
3. Shows a QR code and a 6-digit short code. The QR encodes a JSON payload:

```json
{ "v": 1, "ip": "192.168.49.1", "ctrl": 7777, "video": 7778, "audio": 7779, "token": "a1b2..." }
```

The 6-digit code maps to the same payload via the mDNS-discovered record (code is the last 6 hex digits of the token, used to disambiguate when several phones are discovered). The laptop either scans the QR, pastes the JSON, or auto-discovers via mDNS and then supplies the code.

USB: the phone enables USB tethering; the laptop reaches the phone at the tether gateway IP (commonly `192.168.42.129`/`192.168.49.1`). No adb.

Any TCP/WS connection that does not present the exact `token` in its `hello` is closed immediately.

## Channel A — Video (laptop → phone)
- Transport: **TCP**, raw **MPEG-TS** stream.
- Codec: H.264, CBR, keyframe every 2 s, no B-frames, low-latency preset.
- The phone demuxes the TS; in RELAY it re-packetizes the elementary H.264 into RTMP, in STUDIO it feeds the decoder.

## Channel B — Audio (laptop → phone)
- Transport: **TCP**, length-prefixed frames. One TCP connection carries all tracks, multiplexed by `trackId`.
- Frame wire format (big-endian):

```
u32  frameLen           # bytes after this field
u8   trackId            # 0..N audio source
u8   flags              # bit0 = keyframe (unused for opus, reserved)
i64  ptsMicros          # presentation timestamp, microseconds, monotonic
u16  opusLen
u8[] opusData           # one Opus packet
```
- Each laptop audio source (per-app loopback or device) is its own `trackId`, low-bitrate Opus (default 64 kbps mono / 96 kbps stereo).
- A/V sync: phone aligns `ptsMicros` against the TS PTS; the user offset (-500..+500 ms) is added on the phone. Auto-calibration estimates the mean skew over a 5 s window.

## Channel C — Control (bidirectional)
- Transport: **WebSocket**, text frames, JSON. Phone is WS server.
- Every message: `{ "v": 1, "type": "<name>", "id": "<uuid>", ... }`. Replies echo `id`.
- Schemas in `shared/schemas/`. Both apps validate against them in tests.

### Message types
| type | dir | purpose |
|------|-----|---------|
| `hello` | laptop→phone | `{token, role:"desktop", app, version}` — first message, authenticates. |
| `welcome` | phone→laptop | `{sessionId, ports:{video,audio}, serverVersion}` on success. |
| `error` | any | `{code, message}`; connection may close after. |
| `ping` / `pong` | any | `{t}` round-trip time for latency display. |
| `source.list` | laptop→phone | laptop advertises monitors/windows/audio sources. |
| `settings.update` | any | `{resolution,fps,bitrate,encoder,avOffsetMs,mode}`. |
| `scene.list` | any | full scene array snapshot, used on connect and on request. |
| `scene.update` | any | one scene with bumped `version`; last-write-wins. |
| `scene.switch` | any | `{sceneId}` make this scene active (program). |
| `stats` | any | `{connType, latencyMs, bitrateKbps, packetLossPct, fps, destinations:[{name,state,bitrateKbps,droppedFrames}], thermal, batteryPct}`. |

### Last-write-wins
Each scene carries an integer `version`. On edit a side sets `version = max(localVersions)+1` and broadcasts `scene.update`. The receiver applies it only if the incoming `version` is greater than its stored one. `scene.switch` is independent of versioning.

## Versioning
`v` is the protocol version. A peer that receives a higher `v` than it supports replies `error{code:"version"}` and keeps the link for `ping`/`stats` only.
