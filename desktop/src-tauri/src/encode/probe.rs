//! Hardware encoder detection and fallback.
//! Order: h264_nvenc -> h264_amf -> h264_qsv -> libx264 (ultrafast, warned).

use serde::Serialize;
use std::process::Command;

pub const ENCODER_ORDER: [&str; 4] = ["h264_nvenc", "h264_amf", "h264_qsv", "h264_mf"];
pub const FALLBACK: &str = "libx264";

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct EncoderInfo {
    pub name: String,
    pub hardware: bool,
    /// True when it is the libx264 software fallback the user should be warned about.
    pub fallback_warning: bool,
}

/// List encoders that FFmpeg reports as compiled in.
fn listed_encoders(ffmpeg: &str) -> Vec<String> {
    let out = Command::new(ffmpeg).args(["-hide_banner", "-encoders"]).output();
    let mut names = Vec::new();
    if let Ok(o) = out {
        let txt = String::from_utf8_lossy(&o.stdout);
        for line in txt.lines() {
            for enc in ENCODER_ORDER.iter().chain([&FALLBACK]) {
                if line.contains(enc) {
                    names.push((*enc).to_string());
                }
            }
        }
    }
    names
}

/// Run a one-frame null-output test to confirm the encoder actually initializes
/// on this machine (present in the build != usable at runtime).
fn test_encoder(ffmpeg: &str, encoder: &str) -> bool {
    let status = Command::new(ffmpeg)
        .args([
            "-hide_banner", "-loglevel", "error",
            "-f", "lavfi", "-i", "nullsrc=s=320x240:d=0.1",
            "-frames:v", "1", "-c:v", encoder,
            "-f", "null", "-",
        ])
        .status();
    matches!(status, Ok(s) if s.success())
}

/// Pick the best working encoder. `forced` overrides probing when usable.
pub fn detect(ffmpeg: &str, forced: Option<&str>) -> anyhow::Result<EncoderInfo> {
    let listed = listed_encoders(ffmpeg);

    if let Some(f) = forced {
        if listed.iter().any(|e| e == f) && test_encoder(ffmpeg, f) {
            return Ok(EncoderInfo {
                name: f.to_string(),
                hardware: f != FALLBACK,
                fallback_warning: f == FALLBACK,
            });
        }
    }

    for enc in ENCODER_ORDER {
        if listed.iter().any(|e| e == enc) && test_encoder(ffmpeg, enc) {
            return Ok(EncoderInfo { name: enc.to_string(), hardware: true, fallback_warning: false });
        }
    }

    if listed.iter().any(|e| e == FALLBACK) && test_encoder(ffmpeg, FALLBACK) {
        return Ok(EncoderInfo {
            name: FALLBACK.to_string(),
            hardware: false,
            fallback_warning: true,
        });
    }
    anyhow::bail!("FFmpeg could not initialize an H.264 encoder")
}
