import "./styles.css";
import { api, type CaptureSource, type EncoderInfo, type Settings, type MixerChannel } from "./api";
import { renderSceneEditor } from "./scenes";
import { aboutHtml } from "./about";
import { listen } from "@tauri-apps/api/event";

type Tab = "connect" | "sources" | "audio" | "quality" | "scenes" | "about";

const app = document.getElementById("app")!;
let tab: Tab = "connect";
let sources: CaptureSource[] = [];
let selectedSource: CaptureSource | null = null;
let encoder: EncoderInfo | null = null;
let settings: Settings | null = null;
let mixer: MixerChannel[] = [];
let streaming = false;
let paired = false;

const PRESETS: Record<string, Partial<Settings>> = {
  low: { resolution: "720p", fps: 30, bitrateKbps: 3500 },
  balanced: { resolution: "1080p", fps: 60, bitrateKbps: 8000 },
  max: { resolution: "1440p", fps: 60, bitrateKbps: 18000 },
};

async function boot() {
  settings = (await api.getSettings()) ?? defaultSettings();
  render();
}

function defaultSettings(): Settings {
  return { resolution: "1080p", fps: 60, bitrateKbps: 8000, encoder: null, preset: "balanced", avOffsetMs: 0, mode: "relay", lastSourceId: null, audioSources: [] };
}

function nav() {
  const tabs: [Tab, string][] = [
    ["connect", "Connect"], ["sources", "Sources"], ["audio", "Audio mixer"],
    ["quality", "Quality"], ["scenes", "Scenes"], ["about", "About"],
  ];
  return `<nav>
    <div class="brand">● PocketCast Studio</div>
    ${tabs.map(([t, l]) => `<button class="${tab === t ? "active" : ""}" data-tab="${t}">${l}</button>`).join("")}
    <div style="flex:1"></div>
    <button class="primary ${streaming ? "stop" : ""}" id="toggle">${streaming ? "Stop streaming" : "Start streaming"}</button>
  </nav>`;
}

function connectView() {
  return `<main><h1>Connect to your phone</h1>
    <div class="card">
      <p class="stat">The phone shows a QR / 6-digit code. Scan it, paste the JSON, or auto-discover on your LAN. USB tethering works automatically.</p>
      <div class="row"><label>Pairing code</label><input id="code" placeholder='{"v":1,"ip":"192.168.49.1","ctrl":7777,...}' style="flex:1"/></div>
      <div class="row"><button class="primary" id="pair">Pair</button><button class="ghost" id="discover">Auto-discover</button>
      <span class="badge ${paired ? "ok" : "warn"}">${paired ? "Paired" : "Not paired"}</span></div>
      <div id="discovered"></div>
    </div></main>`;
}

function sourcesView() {
  return `<main><h1>Capture source</h1>
    <div class="row"><button class="ghost" id="refresh">Refresh list</button></div>
    <div class="grid">${sources.map(s => `
      <div class="src ${selectedSource?.id === s.id ? "sel" : ""}" data-src="${s.id}">
        <div class="thumb">${s.kind === "monitor" ? "🖵" : "🗔"} ${s.width}×${s.height}</div>
        <div>${s.title}</div><div class="stat">${s.kind}</div>
      </div>`).join("") || '<p class="stat">No sources yet — click Refresh.</p>'}</div></main>`;
}

function audioView() {
  return `<main><h1>Audio mixer</h1>
    <div class="row"><button class="ghost" id="addsrc">Add source</button>
    <span class="stat">Per-app loopback and devices. Each becomes its own Opus track.</span></div>
    <div class="card">${mixer.map(c => `
      <div class="row" data-ch="${c.id}">
        <label>${c.label}</label>
        <button class="ghost mute">${c.muted ? "Unmute" : "Mute"}</button>
        <input type="range" min="0" max="1" step="0.01" value="${c.volume}" class="vol"/>
        <div class="meter"><span style="width:${Math.round(c.level * 100)}%"></span></div>
      </div>`).join("") || '<p class="stat">No audio sources added.</p>'}</div></main>`;
}

function qualityView() {
  const s = settings!;
  return `<main><h1>Quality</h1>
    <div class="card">
      <h2>Presets</h2>
      <div class="presets">
        <button class="ghost" data-preset="low">Low load</button>
        <button class="ghost" data-preset="balanced">Balanced</button>
        <button class="ghost" data-preset="max">Max quality</button>
      </div>
      <div class="row"><label>Resolution</label><select id="res">${["720p","1080p","1440p"].map(r=>`<option ${s.resolution===r?"selected":""}>${r}</option>`).join("")}</select></div>
      <div class="row"><label>FPS</label><select id="fps">${[30,60].map(f=>`<option ${s.fps===f?"selected":""}>${f}</option>`).join("")}</select></div>
      <div class="row"><label>Bitrate (kbps)</label><input id="br" type="number" value="${s.bitrateKbps}"/></div>
      <div class="row"><label>A/V offset (ms)</label><input id="av" type="range" min="-500" max="500" value="${s.avOffsetMs}"/><span class="stat" id="avval">${s.avOffsetMs} ms</span></div>
    </div>
    <div class="card">
      <h2>Encoder</h2>
      <div class="row"><button class="ghost" id="detect">Detect encoder</button>
      ${encoder ? `<span class="badge ${encoder.fallbackWarning ? "warn" : "ok"}">${encoder.name} ${encoder.hardware ? "(GPU)" : "(software)"}</span>` : '<span class="stat">Not detected yet</span>'}
      ${encoder?.fallbackWarning ? '<span class="stat">⚠ No hardware encoder — using libx264, higher CPU load.</span>' : ""}</div>
    </div></main>`;
}

function render() {
  app.innerHTML = nav() + routeView();
  wire();
}

function routeView(): string {
  switch (tab) {
    case "connect": return connectView();
    case "sources": return sourcesView();
    case "audio": return audioView();
    case "quality": return qualityView();
    case "scenes": return `<main><h1>Scenes</h1><div id="scene-editor"></div></main>`;
    case "about": return `<main>${aboutHtml()}</main>`;
  }
}

function wire() {
  document.querySelectorAll<HTMLButtonElement>("nav [data-tab]").forEach(b =>
    b.onclick = () => { tab = b.dataset.tab as Tab; render(); postRender(); });
  document.getElementById("toggle")!.onclick = toggleStream;

  if (tab === "connect") {
    document.getElementById("pair")!.onclick = async () => {
      const code = (document.getElementById("code") as HTMLInputElement).value;
      try { await api.pair(code); paired = true; } catch (e) { alert("Pairing failed: " + e); }
      render();
    };
    document.getElementById("discover")!.onclick = async () => {
      const phones = (await api.discoverPhones()) ?? [];
      document.getElementById("discovered")!.innerHTML =
        phones.map(p => `<div class="stat">${p.name} — ${p.ip}:${p.ctrlPort}</div>`).join("") || '<div class="stat">No phones found.</div>';
    };
  }
  if (tab === "sources") {
    document.getElementById("refresh")!.onclick = async () => { sources = (await api.listCaptureSources()) ?? []; render(); };
    document.querySelectorAll<HTMLElement>("[data-src]").forEach(el =>
      el.onclick = () => { selectedSource = sources.find(s => s.id === el.dataset.src) ?? null; render(); });
  }
  if (tab === "audio") {
    document.getElementById("addsrc")!.onclick = async () => {
      const list = (await api.listAudio()) ?? [];
      mixer = list.map(a => ({ ...a, volume: 1, muted: false, level: 0 }));
      await api.setMixer(mixer); render();
    };
    document.querySelectorAll<HTMLElement>("[data-ch]").forEach(row => {
      const id = row.dataset.ch!;
      const ch = mixer.find(c => c.id === id)!;
      row.querySelector<HTMLButtonElement>(".mute")!.onclick = async () => { ch.muted = !ch.muted; await api.setChannelVolume(id, ch.volume, ch.muted); render(); };
      row.querySelector<HTMLInputElement>(".vol")!.oninput = (e) => { ch.volume = +(e.target as HTMLInputElement).value; api.setChannelVolume(id, ch.volume, ch.muted); };
    });
  }
  if (tab === "quality") {
    document.querySelectorAll<HTMLElement>("[data-preset]").forEach(b =>
      b.onclick = async () => { Object.assign(settings!, PRESETS[b.dataset.preset!], { preset: b.dataset.preset }); await api.saveSettings(settings!); render(); });
    const bind = (id: string, key: keyof Settings, num = false) => {
      const el = document.getElementById(id) as HTMLInputElement | HTMLSelectElement;
      if (el) el.onchange = async () => { (settings as any)[key] = num ? +el.value : el.value; await api.saveSettings(settings!); };
    };
    bind("res", "resolution"); bind("fps", "fps", true); bind("br", "bitrateKbps", true);
    const av = document.getElementById("av") as HTMLInputElement;
    if (av) av.oninput = async () => { settings!.avOffsetMs = +av.value; document.getElementById("avval")!.textContent = av.value + " ms"; await api.saveSettings(settings!); };
    document.getElementById("detect")!.onclick = async () => { encoder = (await api.detectEncoder()) ?? null; render(); };
  }
  postRender();
}

function postRender() {
  if (tab === "scenes") renderSceneEditor(document.getElementById("scene-editor")!);
}

async function toggleStream() {
  if (streaming) { await api.stopStream(); streaming = false; }
  else {
    if (!selectedSource) { alert("Pick a capture source first (Sources tab)."); return; }
    try { await api.startStream(selectedSource); streaming = true; } catch (e) { alert("Start failed: " + e); }
  }
  render();
}

boot();

// Two-way scene sync: re-render the editor when the phone pushes a change.
listen("scene-sync", () => { if (tab === "scenes") postRender(); });
