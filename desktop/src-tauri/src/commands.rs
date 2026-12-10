//! Tauri IPC commands exposed to the TS frontend.

use crate::audio::{list_audio_sources, AudioSourceInfo, MixerChannel};
use crate::capture::{list_sources, CaptureSource};
use crate::encode::{detect, CaptureTarget, EncoderInfo};
use crate::net::discovery::{browse, DiscoveredPhone};
use crate::net::protocol::{ControlMessage, PairingPayload, PROTOCOL_VERSION};
use crate::scene::Scene;
use crate::settings::Settings;
use crate::state::AppState;
use std::sync::Arc;
use std::time::Duration;
use tauri::{Emitter, State};

#[tauri::command]
pub fn get_settings(state: State<Arc<AppState>>) -> Settings {
    state.settings.lock().unwrap().clone()
}

#[tauri::command]
pub fn save_settings(state: State<Arc<AppState>>, settings: Settings) -> Result<(), String> {
    settings.save().map_err(|e| e.to_string())?;
    *state.settings.lock().unwrap() = settings;
    Ok(())
}

#[tauri::command]
pub fn list_capture_sources() -> Vec<CaptureSource> {
    list_sources()
}

#[tauri::command]
pub fn list_audio() -> Vec<AudioSourceInfo> {
    list_audio_sources()
}

#[tauri::command]
pub fn get_mixer(state: State<Arc<AppState>>) -> Vec<MixerChannel> {
    state.audio.channels()
}

#[tauri::command]
pub fn set_mixer(state: State<Arc<AppState>>, channels: Vec<MixerChannel>) {
    state.audio.set_channels(channels);
}

#[tauri::command]
pub fn set_channel_volume(state: State<Arc<AppState>>, id: String, volume: f32, muted: bool) {
    state.audio.set_volume(&id, volume, muted);
}

#[tauri::command]
pub fn detect_encoder(state: State<Arc<AppState>>) -> Result<EncoderInfo, String> {
    let forced = state.settings.lock().unwrap().encoder.clone();
    let info = detect(&state.ffmpeg_path, forced.as_deref()).map_err(|error| error.to_string())?;
    *state.encoder.lock().unwrap() = Some(info.clone());
    Ok(info)
}

#[tauri::command]
pub fn discover_phones() -> Vec<DiscoveredPhone> {
    browse(Duration::from_millis(1500))
}

#[tauri::command]
pub async fn pair(
    app: tauri::AppHandle,
    state: State<'_, Arc<AppState>>,
    code: String,
) -> Result<(), String> {
    let payload = PairingPayload::parse(&code).map_err(|e| e.to_string())?;
    let control = Arc::clone(&state.control);
    let app_version = env!("CARGO_PKG_VERSION").to_string();
    let store: Arc<AppState> = (*state).clone();
    control
        .connect(&payload, &app_version, move |msg| {
            // Incoming control messages from the phone: apply scene sync + re-emit to UI.
            match &msg {
                ControlMessage::SceneUpdate { scene, .. } => {
                    if store.scenes.apply(scene.clone()) {
                        let _ = app.emit("scene-sync", serde_json::json!({ "kind": "update" }));
                    }
                }
                ControlMessage::SceneSwitch { scene_id, .. } => {
                    store.scenes.switch(scene_id);
                    let _ = app.emit("scene-sync", serde_json::json!({ "kind": "switch" }));
                }
                ControlMessage::SceneList { scenes, .. } => {
                    for s in scenes {
                        store.scenes.apply(s.clone());
                    }
                    let _ = app.emit("scene-sync", serde_json::json!({ "kind": "list" }));
                }
                _ => {}
            }
        })
        .await
        .map_err(|e| e.to_string())?;
    *state.pairing.lock().unwrap() = Some(payload);
    Ok(())
}

#[tauri::command]
pub async fn start_stream(state: State<'_, Arc<AppState>>, source: CaptureSource) -> Result<(), String> {
    if !state.control.is_connected().await {
        return Err("Connection to the phone was lost. Pair again before starting capture.".into());
    }
    let payload = state
        .pairing
        .lock()
        .unwrap()
        .clone()
        .ok_or("not paired with a phone")?;
    let settings = state.settings.lock().unwrap().clone();
    let encoder = {
        let mut lock = state.encoder.lock().unwrap();
        if lock.is_none() {
            *lock = Some(detect(&state.ffmpeg_path, settings.encoder.as_deref()).map_err(|error| error.to_string())?);
        }
        lock.clone().unwrap()
    };
    let target = CaptureTarget { kind: source.kind, handle: source.handle };
    state
        .sidecar
        .start(&settings, &encoder, &target, &payload.ip, payload.video)
        .map_err(|e| e.to_string())?;
    *state.streaming.lock().unwrap() = true;
    Ok(())
}

#[tauri::command]
pub fn stop_stream(state: State<Arc<AppState>>) {
    state.sidecar.stop();
    state.audio.stop();
    *state.streaming.lock().unwrap() = false;
}

#[tauri::command]
pub fn is_streaming(state: State<Arc<AppState>>) -> bool {
    *state.streaming.lock().unwrap()
}

#[tauri::command]
pub fn list_scenes(state: State<Arc<AppState>>) -> serde_json::Value {
    let (scenes, active) = state.scenes.list();
    serde_json::json!({ "scenes": scenes, "activeSceneId": active })
}

#[tauri::command]
pub async fn update_scene(state: State<'_, Arc<AppState>>, scene: Scene) -> Result<Scene, String> {
    let stored = state.scenes.local_edit(scene);
    state
        .control
        .send(ControlMessage::SceneUpdate { v: PROTOCOL_VERSION, scene: stored.clone() })
        .await;
    Ok(stored)
}

#[tauri::command]
pub async fn switch_scene(state: State<'_, Arc<AppState>>, scene_id: String) -> Result<(), String> {
    state.scenes.switch(&scene_id);
    state
        .control
        .send(ControlMessage::SceneSwitch { v: PROTOCOL_VERSION, scene_id })
        .await;
    Ok(())
}
