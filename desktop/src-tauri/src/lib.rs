//! PocketCast Studio desktop agent — library root.

pub mod audio;
pub mod capture;
pub mod commands;
pub mod encode;
pub mod net;
pub mod scene;
pub mod settings;
pub mod state;
pub mod tray;

use state::AppState;
use std::sync::Arc;
use tauri::Manager;

/// Resolve the bundled FFmpeg sidecar path. Tauri names external bins with the
/// target triple suffix; we try the plain name too for dev runs.
fn ffmpeg_path(app: &tauri::AppHandle) -> String {
    if let Ok(exe) = std::env::current_exe() {
        if let Some(dir) = exe.parent() {
            let bundled = dir.join(if cfg!(windows) { "ffmpeg.exe" } else { "ffmpeg" });
            if bundled.is_file() {
                return bundled.to_string_lossy().into_owned();
            }
        }
    }
    if let Ok(dir) = app.path().resource_dir() {
        for name in ["ffmpeg.exe", "ffmpeg"] {
            let p = dir.join(name);
            if p.exists() {
                return p.to_string_lossy().into_owned();
            }
        }
    }
    // Fall back to PATH.
    "ffmpeg".to_string()
}

#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
    tracing_subscriber::fmt()
        .with_env_filter(
            tracing_subscriber::EnvFilter::try_from_default_env()
                .unwrap_or_else(|_| "info".into()),
        )
        .init();

    tauri::Builder::default()
        .plugin(tauri_plugin_shell::init())
        .setup(|app| {
            let ffmpeg = ffmpeg_path(&app.handle());
            let state = Arc::new(AppState::new(ffmpeg));
            app.manage(state);
            let _tray = tray::build_tray(&app.handle())?;
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![
            commands::get_settings,
            commands::save_settings,
            commands::list_capture_sources,
            commands::list_audio,
            commands::get_mixer,
            commands::set_mixer,
            commands::set_channel_volume,
            commands::detect_encoder,
            commands::discover_phones,
            commands::pair,
            commands::start_stream,
            commands::stop_stream,
            commands::is_streaming,
            commands::list_scenes,
            commands::update_scene,
            commands::switch_scene,
        ])
        .run(tauri::generate_context!())
        .expect("error while running PocketCast Studio");
}
