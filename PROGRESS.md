# PocketCast Studio — Build Progress

Resume rule: read this file, continue from the first unchecked item.

## Phase 0 — Setup
- [x] Repo structure
- [x] git init + branch main
- [x] .gitignore
- [x] LICENSE (MIT, Sushanka)
- [x] README skeleton
- [x] Spec written (.kiro/specs/pocketcast/)
- [x] PROGRESS.md / DECISIONS.md / KNOWN_ISSUES.md
- [x] Toolchain check

## Phase 1 — Shared
- [x] PROTOCOL.md
- [x] JSON schemas (control messages)
- [x] Scene schema
- [x] Example scenes

## Phase 2 — Desktop core
- [x] Tauri app shell
- [x] Tray + settings storage
- [x] Capture source enumeration
- [x] FFmpeg sidecar launch/stop
- [x] Encoder detection + fallback

## Phase 3 — Desktop audio
- [x] WASAPI per-app + device capture
- [x] Opus encode + audio channel
- [x] Mixer UI

## Phase 4 — Android core
- [x] Project + Compose
- [x] Pairing server + QR
- [x] mDNS
- [x] Receive video/audio/control
- [x] Live preview

## Phase 5 — Android RELAY + fan-out
- [x] RELAY mode
- [x] Multi-destination fan-out
- [x] Destinations manager
- [x] Foreground service

## Phase 6 — Scenes
- [x] Shared scene model
- [x] Desktop editor UI
- [x] Android editor UI
- [x] Two-way sync

## Phase 7 — Android STUDIO mode
- [x] GL compositor
- [x] Single encode + fan-out
- [x] Thermal guard
- [x] Auto-reconnect

## Phase 8 — Icons & branding
- [x] Master icon.svg + monochrome
- [x] Desktop icons config
- [x] Android adaptive/themed/notification icons
- [x] Splash + About dialogs
- [x] Windows version resource info

## Phase 9 — CI/CD & docs & tests
- [x] CI build workflows
- [x] Signing hooks
- [x] Release workflow + checksums
- [x] Docs (README, SETUP, ANTIVIRUS)
- [x] Tests (schema, scene sync, loopback)
- [x] Final build attempt
