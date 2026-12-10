//! FFmpeg sidecar argument construction tests (pure, no process spawn).

use pocketcast_lib::encode::probe::EncoderInfo;
use pocketcast_lib::encode::{CaptureTarget, Sidecar};
use pocketcast_lib::settings::Settings;

fn enc(name: &str, hw: bool) -> EncoderInfo {
    EncoderInfo { name: name.into(), hardware: hw, fallback_warning: !hw }
}

#[test]
fn builds_mpegts_tcp_output_to_phone() {
    let settings = Settings::default(); // 1080p60
    let target = CaptureTarget { kind: "monitor".into(), handle: "0".into() };
    let args = Sidecar::build_args(&settings, &enc("h264_nvenc", true), &target, "192.168.49.1", 7778);
    let joined = args.join(" ");
    assert!(joined.contains("mpegts"));
    assert!(joined.contains("tcp://192.168.49.1:7778"));
    // 2-second keyframe interval at 60fps.
    assert!(args.windows(2).any(|w| w[0] == "-g" && w[1] == "120"));
    // No B-frames.
    assert!(args.windows(2).any(|w| w[0] == "-bf" && w[1] == "0"));
}

#[test]
fn nvenc_uses_low_latency_cbr() {
    let settings = Settings::default();
    let target = CaptureTarget { kind: "monitor".into(), handle: "0".into() };
    let args = Sidecar::build_args(&settings, &enc("h264_nvenc", true), &target, "10.0.0.1", 7778);
    let joined = args.join(" ");
    assert!(joined.contains("cbr"));
    assert!(joined.contains("ll"));
}

#[test]
fn window_capture_uses_gdigrab() {
    let settings = Settings::default();
    let target = CaptureTarget { kind: "window".into(), handle: "12345".into() };
    let args = Sidecar::build_args(&settings, &enc("libx264", false), &target, "10.0.0.1", 7778);
    assert!(args.windows(2).any(|w| w[0] == "-f" && w[1] == "gdigrab"));
    assert!(args.windows(2).any(|w| w[0] == "-i" && w[1] == "hwnd=12345"));
}

#[test]
fn resolution_maps_to_dimensions() {
    let mut s = Settings::default();
    s.resolution = "720p".into();
    assert_eq!(s.dimensions(), (1280, 720));
    s.resolution = "1440p".into();
    assert_eq!(s.dimensions(), (2560, 1440));
}
