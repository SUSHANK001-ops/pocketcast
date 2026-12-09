//! Audio capture + Opus encode + audio TCP channel.
//! Per-application WASAPI process loopback (Win 10 2004+) and any input/render device.
//! Each source is a separate Opus track multiplexed on one TCP connection.

pub mod opus_sender;
pub mod sources;
pub mod sync;

use serde::{Deserialize, Serialize};
use std::sync::Mutex;

pub use sources::{list_audio_sources, AudioSourceInfo};

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct MixerChannel {
    pub id: String,
    pub kind: String, // "process-loopback" | "input-device" | "render-device"
    pub target: String,
    pub label: String,
    pub volume: f32, // 0..1 linear
    pub muted: bool,
    /// Last measured RMS level, 0..1, for the UI meter.
    pub level: f32,
}

pub struct AudioEngine {
    channels: Mutex<Vec<MixerChannel>>,
    running: Mutex<bool>,
}

impl AudioEngine {
    pub fn new() -> Self {
        AudioEngine { channels: Mutex::new(Vec::new()), running: Mutex::new(false) }
    }

    pub fn channels(&self) -> Vec<MixerChannel> {
        self.channels.lock().unwrap().clone()
    }

    pub fn set_channels(&self, ch: Vec<MixerChannel>) {
        *self.channels.lock().unwrap() = ch;
    }

    pub fn set_volume(&self, id: &str, volume: f32, muted: bool) {
        let mut ch = self.channels.lock().unwrap();
        if let Some(c) = ch.iter_mut().find(|c| c.id == id) {
            c.volume = volume.clamp(0.0, 1.0);
            c.muted = muted;
        }
    }

    pub fn is_running(&self) -> bool {
        *self.running.lock().unwrap()
    }

    /// Start capturing all configured channels and streaming Opus to the phone.
    pub fn start(&self, _phone_ip: &str, _audio_port: u16) -> anyhow::Result<()> {
        *self.running.lock().unwrap() = true;
        #[cfg(windows)]
        {
            // Spawn capture threads per channel; see opus_sender for the wire format.
            opus_sender::start_streaming(self.channels(), _phone_ip, _audio_port)?;
        }
        Ok(())
    }

    pub fn stop(&self) {
        *self.running.lock().unwrap() = false;
        #[cfg(windows)]
        opus_sender::stop_streaming();
    }
}

impl Default for AudioEngine {
    fn default() -> Self {
        Self::new()
    }
}
