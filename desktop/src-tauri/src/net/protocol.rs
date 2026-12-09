//! Control-channel message types. Must match shared/schemas/control.schema.json.

use crate::scene::Scene;
use serde::{Deserialize, Serialize};

pub const PROTOCOL_VERSION: u32 = 1;

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(tag = "type", rename_all = "lowercase")]
pub enum ControlMessage {
    Hello {
        v: u32,
        token: String,
        role: String,
        app: String,
        version: String,
    },
    Welcome {
        v: u32,
        #[serde(rename = "sessionId")]
        session_id: String,
        ports: Ports,
        #[serde(rename = "serverVersion", default)]
        server_version: String,
    },
    Error {
        v: u32,
        code: String,
        message: String,
    },
    Ping {
        v: u32,
        t: i64,
    },
    Pong {
        v: u32,
        t: i64,
    },
    #[serde(rename = "settings.update")]
    SettingsUpdate {
        v: u32,
        #[serde(flatten)]
        patch: serde_json::Value,
    },
    #[serde(rename = "scene.list")]
    SceneList {
        v: u32,
        scenes: Vec<Scene>,
        #[serde(rename = "activeSceneId", skip_serializing_if = "Option::is_none")]
        active_scene_id: Option<String>,
    },
    #[serde(rename = "scene.update")]
    SceneUpdate { v: u32, scene: Scene },
    #[serde(rename = "scene.switch")]
    SceneSwitch {
        v: u32,
        #[serde(rename = "sceneId")]
        scene_id: String,
    },
    Stats {
        v: u32,
        #[serde(flatten)]
        data: serde_json::Value,
    },
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct Ports {
    pub video: u16,
    pub audio: u16,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct PairingPayload {
    pub v: u32,
    pub ip: String,
    pub ctrl: u16,
    pub video: u16,
    pub audio: u16,
    pub token: String,
}

impl PairingPayload {
    pub fn parse(code: &str) -> anyhow::Result<PairingPayload> {
        let p: PairingPayload = serde_json::from_str(code.trim())?;
        anyhow::ensure!(p.v == PROTOCOL_VERSION, "unsupported pairing version {}", p.v);
        anyhow::ensure!(p.token.len() >= 8, "token too short");
        Ok(p)
    }
}
