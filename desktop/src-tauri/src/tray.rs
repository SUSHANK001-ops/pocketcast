//! System tray: start/stop, status, quit. Remembers settings via AppState.

use crate::state::AppState;
use std::sync::Arc;
use tauri::menu::{Menu, MenuItem};
use tauri::tray::{TrayIcon, TrayIconBuilder};
use tauri::{AppHandle, Manager, Wry};

pub fn build_tray(app: &AppHandle) -> tauri::Result<TrayIcon> {
    let toggle = MenuItem::with_id(app, "toggle", "Start streaming", true, None::<&str>)?;
    let show = MenuItem::with_id(app, "show", "Open PocketCast Studio", true, None::<&str>)?;
    let status = MenuItem::with_id(app, "status", "Status: idle", false, None::<&str>)?;
    let quit = MenuItem::with_id(app, "quit", "Quit", true, None::<&str>)?;
    let menu = Menu::with_items(app, &[&status, &toggle, &show, &quit])?;

    TrayIconBuilder::with_id("main")
        .tooltip("PocketCast Studio")
        .icon(app.default_window_icon().unwrap().clone())
        .menu(&menu)
        .on_menu_event(move |app: &AppHandle<Wry>, event| match event.id.as_ref() {
            "toggle" => {
                let state = app.state::<Arc<AppState>>();
                if *state.streaming.lock().unwrap() {
                    state.sidecar.stop();
                    state.audio.stop();
                    *state.streaming.lock().unwrap() = false;
                }
                // Starting requires a chosen source, done from the window.
                if let Some(w) = app.get_webview_window("main") {
                    let _ = w.show();
                    let _ = w.set_focus();
                }
            }
            "show" => {
                if let Some(w) = app.get_webview_window("main") {
                    let _ = w.show();
                    let _ = w.set_focus();
                }
            }
            "quit" => {
                let state = app.state::<Arc<AppState>>();
                state.sidecar.stop();
                state.audio.stop();
                app.exit(0);
            }
            _ => {}
        })
        .build(app)
}
