//! FFmpeg sidecar: builds the capture+encode command and manages the process.
//! Video goes out as MPEG-TS over TCP to the phone.

use super::probe::EncoderInfo;
use crate::settings::Settings;
use std::process::{Child, Command, Stdio};
use std::sync::Mutex;

pub struct Sidecar {
    child: Mutex<Option<Child>>,
    ffmpeg_path: String,
}

#[derive(Debug, Clone)]
pub struct CaptureTarget {
    pub kind: String,   // "monitor" | "window"
    pub handle: String, // monitor index or HWND string
}

impl Sidecar {
    pub fn new(ffmpeg_path: impl Into<String>) -> Self {
        Sidecar { child: Mutex::new(None), ffmpeg_path: ffmpeg_path.into() }
    }

    pub fn is_running(&self) -> bool {
        self.child.lock().unwrap().is_some()
    }

    /// Build the ffmpeg arg vector. Kept pure so it can be unit-tested.
    pub fn build_args(
        settings: &Settings,
        encoder: &EncoderInfo,
        target: &CaptureTarget,
        phone_ip: &str,
        video_port: u16,
    ) -> Vec<String> {
        let (w, h) = settings.dimensions();
        let fps = settings.fps;
        let gop = fps * 2; // 2-second keyframe interval
        let br = format!("{}k", settings.bitrate_kbps);

        let mut a: Vec<String> = vec!["-hide_banner".into(), "-loglevel".into(), "warning".into()];

        if target.kind == "monitor" {
            a.extend([
                "-f".into(), "lavfi".into(), "-i".into(),
                format!("ddagrab=output_idx={}:framerate={fps}", target.handle),
                "-vf".into(), format!("hwdownload,format=bgra,scale={w}:{h}"),
            ]);
        } else {
            a.extend([
                "-f".into(), "gdigrab".into(), "-framerate".into(), fps.to_string(),
                "-i".into(), format!("hwnd={}", target.handle),
                "-vf".into(), format!("scale={w}:{h}"),
            ]);
        }

        // Encoder-specific low-latency, CBR, no B-frames.
        a.extend(["-c:v".into(), encoder.name.clone()]);
        a.extend(encoder_tuning(&encoder.name, &br, gop));
        a.extend(["-pix_fmt".into(), "yuv420p".into()]);

        // MPEG-TS over TCP to the phone (phone listens; we connect).
        a.extend(["-f".into(), "mpegts".into()]);
        a.push(format!("tcp://{phone_ip}:{video_port}"));
        a
    }

    pub fn start(
        &self,
        settings: &Settings,
        encoder: &EncoderInfo,
        target: &CaptureTarget,
        phone_ip: &str,
        video_port: u16,
    ) -> anyhow::Result<()> {
        self.stop();
        let args = Self::build_args(settings, encoder, target, phone_ip, video_port);
        let mut child = Command::new(&self.ffmpeg_path)
            .args(&args)
            .stdin(Stdio::null())
            .stdout(Stdio::null())
            .stderr(Stdio::piped())
            .spawn()?;
        std::thread::sleep(std::time::Duration::from_millis(500));
        if let Some(status) = child.try_wait()? {
            let output = child.wait_with_output()?;
            let message = String::from_utf8_lossy(&output.stderr);
            anyhow::bail!("FFmpeg exited ({status}). {}", message.trim());
        }
        if let Some(stderr) = child.stderr.take() {
            std::thread::spawn(move || {
                use std::io::BufRead;
                for line in std::io::BufReader::new(stderr).lines().map_while(Result::ok) {
                    tracing::warn!(%line, "FFmpeg");
                }
            });
        }
        *self.child.lock().unwrap() = Some(child);
        tracing::info!(?args, "ffmpeg sidecar started");
        Ok(())
    }

    pub fn stop(&self) {
        if let Some(mut c) = self.child.lock().unwrap().take() {
            let _ = c.kill();
            let _ = c.wait();
            tracing::info!("ffmpeg sidecar stopped");
        }
    }
}

fn encoder_tuning(encoder: &str, bitrate: &str, gop: u32) -> Vec<String> {
    let common = |extra: &[&str]| -> Vec<String> {
        let mut v = vec![
            "-b:v".into(), bitrate.into(),
            "-maxrate".into(), bitrate.into(),
            "-bufsize".into(), bitrate.into(),
            "-g".into(), gop.to_string(),
            "-bf".into(), "0".into(),
        ];
        v.extend(extra.iter().map(|s| s.to_string()));
        v
    };
    match encoder {
        "h264_nvenc" => common(&["-preset", "p1", "-tune", "ll", "-rc", "cbr", "-zerolatency", "1"]),
        "h264_amf" => common(&["-usage", "lowlatency", "-rc", "cbr", "-quality", "speed"]),
        "h264_mf" => common(&[]),
        "h264_qsv" => common(&["-preset", "veryfast", "-low_power", "1"]),
        _ => common(&["-preset", "ultrafast", "-tune", "zerolatency"]),
    }
}
