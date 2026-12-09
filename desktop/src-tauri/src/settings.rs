//! Persistent settings stored as JSON in the OS app-data directory.

use serde::{Deserialize, Serialize};
use std::fs;
use std::path::PathBuf;

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Settings {
    pub resolution: String, // "720p" | "1080p" | "1440p"
    pub fps: u32,           // 30 | 60
    pub bitrate_kbps: u32,
    pub encoder: Option<String>, // forced encoder, else auto-probe
    pub preset: String,          // "low" | "balanced" | "max"
    pub av_offset_ms: i32,       // -500..500
    pub mode: String,            // "relay" | "studio"
    pub last_source_id: Option<String>,
    pub audio_sources: Vec<AudioSourceSetting>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AudioSourceSetting {
    pub id: String,
    pub kind: String, // "process-loopback" | "input-device" | "render-device"
    pub target: String,
    pub volume: f32,
    pub muted: bool,
}

impl Default for Settings {
    fn default() -> Self {
        Settings {
            resolution: "1080p".into(),
            fps: 60,
            bitrate_kbps: 8000,
            encoder: None,
            preset: "balanced".into(),
            av_offset_ms: 0,
            mode: "relay".into(),
            last_source_id: None,
            audio_sources: Vec::new(),
        }
    }
}

fn settings_path() -> Option<PathBuf> {
    directories::ProjectDirs::from("dev", "Sushanka", "PocketCast Studio")
        .map(|d| d.config_dir().join("settings.json"))
}

impl Settings {
    pub fn load() -> Settings {
        if let Some(p) = settings_path() {
            if let Ok(txt) = fs::read_to_string(&p) {
                if let Ok(s) = serde_json::from_str::<Settings>(&txt) {
                    return s;
                }
            }
        }
        Settings::default()
    }

    pub fn save(&self) -> anyhow::Result<()> {
        if let Some(p) = settings_path() {
            if let Some(parent) = p.parent() {
                fs::create_dir_all(parent)?;
            }
            fs::write(&p, serde_json::to_string_pretty(self)?)?;
        }
        Ok(())
    }

    /// Width/height for the configured resolution.
    pub fn dimensions(&self) -> (u32, u32) {
        match self.resolution.as_str() {
            "720p" => (1280, 720),
            "1440p" => (2560, 1440),
            _ => (1920, 1080),
        }
    }
}
