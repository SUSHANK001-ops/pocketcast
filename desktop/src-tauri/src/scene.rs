//! Shared scene model. Mirrors shared/schemas/scene.schema.json.
//! Last-write-wins by `version`.

use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::sync::Mutex;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct Rect {
    pub x: f32,
    pub y: f32,
    pub w: f32,
    pub h: f32,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct Source {
    pub id: String,
    pub kind: String, // monitor|window|camera|image|text|color
    pub rect: Rect,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub crop: Option<Rect>,
    pub z: i32,
    #[serde(default = "default_opacity")]
    pub opacity: f32,
    #[serde(default = "default_visible")]
    pub visible: bool,
    #[serde(default)]
    pub props: serde_json::Value,
}

fn default_opacity() -> f32 {
    1.0
}
fn default_visible() -> bool {
    true
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct Scene {
    pub id: String,
    pub name: String,
    pub version: u64,
    pub sources: Vec<Source>,
}

/// In-memory scene store with last-write-wins semantics.
#[derive(Default)]
pub struct SceneStore {
    inner: Mutex<SceneState>,
}

#[derive(Default)]
struct SceneState {
    scenes: HashMap<String, Scene>,
    order: Vec<String>,
    active: Option<String>,
}

impl SceneStore {
    pub fn list(&self) -> (Vec<Scene>, Option<String>) {
        let s = self.inner.lock().unwrap();
        let scenes = s.order.iter().filter_map(|id| s.scenes.get(id).cloned()).collect();
        (scenes, s.active.clone())
    }

    /// Apply an incoming scene. Returns true if applied (newer version or new scene).
    pub fn apply(&self, scene: Scene) -> bool {
        let mut s = self.inner.lock().unwrap();
        let apply = match s.scenes.get(&scene.id) {
            Some(existing) => scene.version > existing.version,
            None => {
                s.order.push(scene.id.clone());
                true
            }
        };
        if apply {
            s.scenes.insert(scene.id.clone(), scene);
        }
        apply
    }

    /// Bump version for a local edit and store it. Returns the stored scene.
    pub fn local_edit(&self, mut scene: Scene) -> Scene {
        let mut s = self.inner.lock().unwrap();
        let next = s.scenes.values().map(|sc| sc.version).max().unwrap_or(0) + 1;
        scene.version = next;
        if !s.order.contains(&scene.id) {
            s.order.push(scene.id.clone());
        }
        s.scenes.insert(scene.id.clone(), scene.clone());
        scene
    }

    pub fn switch(&self, id: &str) -> bool {
        let mut s = self.inner.lock().unwrap();
        if s.scenes.contains_key(id) {
            s.active = Some(id.to_string());
            true
        } else {
            false
        }
    }
}
