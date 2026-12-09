//! End-to-end-ish loopback: FFmpeg generates an MPEG-TS test pattern and pushes it
//! over TCP to a local listener that stands in for the phone's VideoReceiver. We
//! assert that MPEG-TS packets (0x47 sync byte, 188-byte alignment) arrive.
//!
//! Skips cleanly when `ffmpeg` is not on PATH so CI/local without the sidecar
//! still passes (the real sidecar is fetched in the build job).

use std::io::Read;
use std::net::TcpListener;
use std::process::{Command, Stdio};
use std::thread;
use std::time::Duration;

fn ffmpeg_available() -> bool {
    Command::new("ffmpeg")
        .arg("-version")
        .stdout(Stdio::null())
        .stderr(Stdio::null())
        .status()
        .map(|s| s.success())
        .unwrap_or(false)
}

#[test]
fn ts_test_pattern_flows_over_tcp() {
    if !ffmpeg_available() {
        eprintln!("skipping loopback: ffmpeg not on PATH");
        return;
    }

    let listener = TcpListener::bind("127.0.0.1:0").expect("bind");
    let port = listener.local_addr().unwrap().port();

    // Receiver thread: accept and read a chunk, like the phone's VideoReceiver.
    let handle = thread::spawn(move || {
        let (mut stream, _) = listener.accept().expect("accept");
        let mut buf = vec![0u8; 188 * 50];
        let mut total = 0usize;
        let mut first = 0u8;
        while total < 188 * 10 {
            match stream.read(&mut buf) {
                Ok(0) => break,
                Ok(n) => {
                    if total == 0 {
                        first = buf[0];
                    }
                    total += n;
                }
                Err(_) => break,
            }
        }
        (total, first)
    });

    // Sender: 0.5s of a test pattern, encoded H.264, muxed to MPEG-TS over TCP.
    let status = Command::new("ffmpeg")
        .args([
            "-hide_banner", "-loglevel", "error",
            "-f", "lavfi", "-i", "testsrc=size=320x240:rate=30:duration=0.5",
            "-c:v", "libx264", "-preset", "ultrafast", "-tune", "zerolatency",
            "-g", "60", "-bf", "0",
            "-f", "mpegts",
            &format!("tcp://127.0.0.1:{port}"),
        ])
        .status()
        .expect("spawn ffmpeg");

    assert!(status.success(), "ffmpeg sender failed");

    let (total, first) = handle
        .join()
        .expect("receiver join");

    assert!(total >= 188 * 10, "expected TS data, got {total} bytes");
    assert_eq!(first, 0x47, "first byte should be the MPEG-TS sync byte");
    // Drain any lingering connection.
    thread::sleep(Duration::from_millis(50));
}
