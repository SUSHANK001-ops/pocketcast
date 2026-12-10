//! WebSocket control client. The phone is the server; we connect, authenticate
//! with the one-time token, then pump messages both ways.

use super::protocol::{ControlMessage, PairingPayload, Ports, PROTOCOL_VERSION};
use futures_util::{SinkExt, StreamExt};
use std::sync::Arc;
use tokio::sync::mpsc;
use tokio::sync::Mutex;
use tokio_tungstenite::connect_async;
use tokio_tungstenite::tungstenite::Message;

pub struct ControlClient {
    tx: Mutex<Option<mpsc::UnboundedSender<ControlMessage>>>,
    ports: Mutex<Option<Ports>>,
}

impl Default for ControlClient {
    fn default() -> Self {
        ControlClient { tx: Mutex::new(None), ports: Mutex::new(None) }
    }
}

impl ControlClient {
    /// Connect, send hello, await welcome. On success, returns negotiated ports.
    pub async fn connect<F>(
        self: &Arc<Self>,
        payload: &PairingPayload,
        app_version: &str,
        mut on_message: F,
    ) -> anyhow::Result<Ports>
    where
        F: FnMut(ControlMessage) + Send + 'static,
    {
        let url = format!("ws://{}:{}/control", payload.ip, payload.ctrl);
        let (ws, _resp) = tokio::time::timeout(std::time::Duration::from_secs(5), connect_async(&url)).await??;
        let (mut write, mut read) = ws.split();

        let hello = ControlMessage::Hello {
            v: PROTOCOL_VERSION,
            token: payload.token.clone(),
            role: "desktop".into(),
            app: "PocketCast Studio".into(),
            version: app_version.into(),
        };
        write.send(Message::Text(serde_json::to_string(&hello)?)).await?;

        // Wait for welcome or error.
        let deadline = tokio::time::Instant::now() + std::time::Duration::from_secs(5);
        let ports = loop {
            match tokio::time::timeout_at(deadline, read.next()).await? {
                Some(Ok(Message::Text(txt))) => {
                    match serde_json::from_str::<ControlMessage>(&txt)? {
                        ControlMessage::Welcome { ports, .. } => break ports,
                        ControlMessage::Error { code, message, .. } => {
                            anyhow::bail!("pairing rejected [{code}]: {message}");
                        }
                        other => on_message(other),
                    }
                }
                Some(Ok(_)) => {}
                Some(Err(e)) => anyhow::bail!("ws error: {e}"),
                None => anyhow::bail!("connection closed before welcome"),
            }
        };

        *self.ports.lock().await = Some(ports.clone());

        // Outbound channel.
        let (out_tx, mut out_rx) = mpsc::unbounded_channel::<ControlMessage>();
        *self.tx.lock().await = Some(out_tx);

        // Writer task.
        tokio::spawn(async move {
            while let Some(msg) = out_rx.recv().await {
                if let Ok(txt) = serde_json::to_string(&msg) {
                    if write.send(Message::Text(txt)).await.is_err() {
                        break;
                    }
                }
            }
        });

        // Reader task.
        let me = Arc::clone(self);
        tokio::spawn(async move {
            while let Some(Ok(msg)) = read.next().await {
                if let Message::Text(txt) = msg {
                    if let Ok(parsed) = serde_json::from_str::<ControlMessage>(&txt) {
                        // Auto-respond to ping.
                        if let ControlMessage::Ping { t, .. } = &parsed {
                            me.send(ControlMessage::Pong { v: PROTOCOL_VERSION, t: *t }).await;
                        }
                        on_message(parsed);
                    }
                }
            }
            // Link dropped — clear sender so callers know.
            *me.tx.lock().await = None;
        });

        Ok(ports)
    }

    pub async fn send(&self, msg: ControlMessage) {
        if let Some(tx) = self.tx.lock().await.as_ref() {
            let _ = tx.send(msg);
        }
    }

    pub async fn is_connected(&self) -> bool {
        self.tx.lock().await.is_some()
    }

    pub async fn disconnect(&self) {
        *self.tx.lock().await = None;
        *self.ports.lock().await = None;
    }
}
