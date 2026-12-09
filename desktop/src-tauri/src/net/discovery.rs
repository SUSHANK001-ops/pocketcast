//! mDNS discovery of phones advertising `_pocketcast._tcp`.

use mdns_sd::{ServiceDaemon, ServiceEvent};
use serde::Serialize;
use std::time::Duration;

const SERVICE: &str = "_pocketcast._tcp.local.";

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct DiscoveredPhone {
    pub name: String,
    pub ip: String,
    pub ctrl_port: u16,
}

/// Browse for a short window and return whatever phones responded.
pub fn browse(timeout: Duration) -> Vec<DiscoveredPhone> {
    let mut found = Vec::new();
    let daemon = match ServiceDaemon::new() {
        Ok(d) => d,
        Err(_) => return found,
    };
    let recv = match daemon.browse(SERVICE) {
        Ok(r) => r,
        Err(_) => return found,
    };
    let deadline = std::time::Instant::now() + timeout;
    while std::time::Instant::now() < deadline {
        if let Ok(event) = recv.recv_timeout(Duration::from_millis(200)) {
            if let ServiceEvent::ServiceResolved(info) = event {
                let ip = info
                    .get_addresses()
                    .iter()
                    .next()
                    .map(|a| a.to_string())
                    .unwrap_or_default();
                let ctrl = info
                    .get_properties()
                    .get_property_val_str("ctrl")
                    .and_then(|s| s.parse().ok())
                    .unwrap_or(info.get_port());
                found.push(DiscoveredPhone {
                    name: info.get_fullname().to_string(),
                    ip,
                    ctrl_port: ctrl,
                });
            }
        }
    }
    let _ = daemon.shutdown();
    found
}
