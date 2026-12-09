//! Capture source enumeration (monitors + windows) via Win32.
//! Frames themselves are captured by FFmpeg (ddagrab/gfxcapture) to keep
//! them on the GPU; this module only lists what the user can pick.

use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct CaptureSource {
    pub id: String,
    pub kind: String, // "monitor" | "window"
    pub title: String,
    pub width: u32,
    pub height: u32,
    /// Monitor index for ddagrab, or HWND for gfxcapture (as string).
    pub handle: String,
}

#[cfg(windows)]
pub fn list_sources() -> Vec<CaptureSource> {
    windows_impl::list()
}

#[cfg(not(windows))]
pub fn list_sources() -> Vec<CaptureSource> {
    // Non-Windows dev hosts: return an empty list so the UI still loads.
    Vec::new()
}

#[cfg(windows)]
mod windows_impl {
    use super::CaptureSource;
    use std::cell::RefCell;
    use windows::core::BOOL;
    use windows::Win32::Foundation::{LPARAM, RECT};
    use windows::Win32::Graphics::Gdi::{
        EnumDisplayMonitors, GetMonitorInfoW, HDC, HMONITOR, MONITORINFO,
    };
    use windows::Win32::UI::WindowsAndMessaging::{
        EnumWindows, GetWindowRect, GetWindowTextW, IsWindowVisible,
    };
    use windows::Win32::Foundation::HWND;

    thread_local! {
        static MONITORS: RefCell<Vec<CaptureSource>> = RefCell::new(Vec::new());
        static WINDOWS: RefCell<Vec<CaptureSource>> = RefCell::new(Vec::new());
    }

    pub fn list() -> Vec<CaptureSource> {
        let mut out = Vec::new();
        out.extend(list_monitors());
        out.extend(list_windows());
        out
    }

    fn list_monitors() -> Vec<CaptureSource> {
        MONITORS.with(|m| m.borrow_mut().clear());
        unsafe {
            let _ = EnumDisplayMonitors(None, None, Some(monitor_proc), LPARAM(0));
        }
        MONITORS.with(|m| m.borrow().clone())
    }

    unsafe extern "system" fn monitor_proc(
        hmon: HMONITOR,
        _hdc: HDC,
        _rc: *mut RECT,
        _lp: LPARAM,
    ) -> BOOL {
        let mut info = MONITORINFO {
            cbSize: std::mem::size_of::<MONITORINFO>() as u32,
            ..Default::default()
        };
        if GetMonitorInfoW(hmon, &mut info).as_bool() {
            let r = info.rcMonitor;
            let w = (r.right - r.left).max(0) as u32;
            let h = (r.bottom - r.top).max(0) as u32;
            MONITORS.with(|m| {
                let idx = m.borrow().len();
                m.borrow_mut().push(CaptureSource {
                    id: format!("monitor-{idx}"),
                    kind: "monitor".into(),
                    title: format!("Display {}", idx + 1),
                    width: w,
                    height: h,
                    handle: idx.to_string(),
                });
            });
        }
        BOOL(1)
    }

    fn list_windows() -> Vec<CaptureSource> {
        WINDOWS.with(|w| w.borrow_mut().clear());
        unsafe {
            let _ = EnumWindows(Some(window_proc), LPARAM(0));
        }
        WINDOWS.with(|w| w.borrow().clone())
    }

    unsafe extern "system" fn window_proc(hwnd: HWND, _lp: LPARAM) -> BOOL {
        if !IsWindowVisible(hwnd).as_bool() {
            return BOOL(1);
        }
        let mut buf = [0u16; 256];
        let len = GetWindowTextW(hwnd, &mut buf);
        if len == 0 {
            return BOOL(1);
        }
        let title = String::from_utf16_lossy(&buf[..len as usize]);
        let mut rc = RECT::default();
        let _ = GetWindowRect(hwnd, &mut rc);
        let w = (rc.right - rc.left).max(0) as u32;
        let h = (rc.bottom - rc.top).max(0) as u32;
        if w < 100 || h < 100 {
            return BOOL(1);
        }
        WINDOWS.with(|list| {
            list.borrow_mut().push(CaptureSource {
                id: format!("window-{}", hwnd.0 as isize),
                kind: "window".into(),
                title,
                width: w,
                height: h,
                handle: (hwnd.0 as isize).to_string(),
            });
        });
        BOOL(1)
    }
}
