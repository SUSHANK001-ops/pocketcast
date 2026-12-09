# Known Issues

Logged per the build mandate when a phase cannot be verified locally.

- **Local Android build not run**: Android SDK/`gradle` absent on the build machine. Kotlin sources, Gradle config and CI are complete; `compileDebugKotlin` runs only in GitHub Actions.
- **Local Tauri icon generation skipped**: `cargo tauri` CLI not installed. `assets/icon/icon.svg` and a Node rasterizer are committed; CI runs `cargo tauri icon` and the full installer build.
- **`gh` CLI absent**: repository must be created manually or via existing git remote. Push commands printed in the final report if the remote is missing.
- **RootEncoder API**: pinned to a known stable tag; CI compile will confirm the exact `RtmpClient` surface. If the API moved, adjust `RelayStreamer.kt`/`StudioStreamer.kt` (single call site).
