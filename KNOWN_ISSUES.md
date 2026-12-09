# Known Issues

Logged per the build mandate when a phase cannot be verified locally.

- **Local Android build not run**: Android SDK absent and the installed JDK is 27, which Android Gradle Plugin 8.5 does not support (needs JDK 17). Kotlin sources (18 files), Gradle config and the committed wrapper are complete; `compileDebugKotlin`/`assembleRelease` run only in GitHub Actions (JDK 17 + SDK provisioned there).
- **Local Tauri icon generation skipped**: `cargo tauri` CLI not installed. `assets/icon/icon.svg` and a Node rasterizer are committed; CI runs `cargo tauri icon` and the full installer build.
- **`gh` CLI absent**: repository must be created manually or via existing git remote. Push commands printed in the final report if the remote is missing.
- **RootEncoder API**: pinned to `2.8.2` and written against the verified 2.8.x `RtmpClient`/`ConnectChecker` API (constructor, `setVideoInfo`, `sendVideo/sendAudio`, `setReTries`). CI compile confirms it.
- **Local `cargo check`/build blocked**: the MSVC linker (`link.exe`) is not installed on the build machine (Visual C++ Build Tools absent), and only the `x86_64-pc-windows-msvc` toolchain is present (no GNU fallback). Dependency resolution and proc-macro expansion succeed; linking build scripts fails. Per the mandate I did not install build tools. The Rust code is verified for dependency resolution; full `cargo check` and the installer build run in GitHub Actions (`windows-latest` has the toolchain). To verify locally, install "Build Tools for Visual Studio" with the Desktop C++ workload.
