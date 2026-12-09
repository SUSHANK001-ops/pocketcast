//! Shared application state behind Tauri's managed state.

use crate::audio::AudioEngine;
use crate::encode::{EncoderInfo, Sidecar};
use crate::net::control::ControlClient;
use crate::net::protocol::PairingPayload;
use crate::scene::SceneStore;
use crate::settings::Settings;
use std::sync::{Arc, Mutex};

pub struct AppState {
    pub settings: Mutex<Settings>,
    pub scenes: SceneStore,
    pub control: Arc<ControlClient>,
    pub sidecar: Sidecar,
    pub audio: AudioEngine,
    pub encoder: Mutex<Option<EncoderInfo>>,
    pub pairing: Mutex<Option<PairingPayload>>,
    pub ffmpeg_path: String,
    pub streaming: Mutex<bool>,
}

impl AppState {
    pub fn new(ffmpeg_path: String) -> Self {
        AppState {
            settings: Mutex::new(Settings::load()),
            scenes: SceneStore::default(),
            control: Arc::new(ControlClient::default()),
            sidecar: Sidecar::new(ffmpeg_path.clone()),
            audio: AudioEngine::new(),
            encoder: Mutex::new(None),
            pairing: Mutex::new(None),
            ffmpeg_path,
            streaming: Mutex::new(false),
        }
    }
}
