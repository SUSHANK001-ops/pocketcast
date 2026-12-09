//! Enumerate audio sources: input/render devices and running audio processes.

use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AudioSourceInfo {
    pub id: String,
    pub kind: String, // "process-loopback" | "input-device" | "render-device"
    pub target: String,
    pub label: String,
}

#[cfg(windows)]
pub fn list_audio_sources() -> Vec<AudioSourceInfo> {
    windows_impl::list()
}

#[cfg(not(windows))]
pub fn list_audio_sources() -> Vec<AudioSourceInfo> {
    Vec::new()
}

#[cfg(windows)]
mod windows_impl {
    use super::AudioSourceInfo;
    use wasapi::{DeviceCollection, Direction};

    pub fn list() -> Vec<AudioSourceInfo> {
        let mut out = Vec::new();
        // initialize_mta returns an HRESULT; a failing HRESULT has a negative code.
        if wasapi::initialize_mta().ok().is_err() {
            return out;
        }
        for (dir, kind) in [
            (Direction::Capture, "input-device"),
            (Direction::Render, "render-device"),
        ] {
            if let Ok(coll) = DeviceCollection::new(&dir) {
                let count = coll.get_nbr_devices().unwrap_or(0);
                for i in 0..count {
                    if let Ok(dev) = coll.get_device_at_index(i) {
                        let name = dev.get_friendlyname().unwrap_or_else(|_| "Audio device".into());
                        let id = dev.get_id().unwrap_or_else(|_| format!("dev-{i}"));
                        out.push(AudioSourceInfo {
                            id: format!("{kind}:{id}"),
                            kind: kind.to_string(),
                            target: id,
                            label: name,
                        });
                    }
                }
            }
        }
        // Per-process loopback targets are added by PID at capture time; the UI
        // lists running audio-producing processes separately via the OS. We expose
        // a generic "system (per-app)" entry the user refines with a PID.
        out.push(AudioSourceInfo {
            id: "process-loopback:pick".into(),
            kind: "process-loopback".into(),
            target: "".into(),
            label: "Application audio (pick a running app)".into(),
        });
        out
    }
}
