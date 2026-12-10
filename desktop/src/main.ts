import "./styles.css";
import { api, type CaptureSource, type EncoderInfo, type Settings } from "./api";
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
let streaming = false;
let paired = false;
let busy = false;
let notice = "";

function escapeHtml(value: string): string {
  const node = document.createElement("span");
  node.textContent = value;
  return node.innerHTML.replaceAll('"', "&quot;");
}

const PRESETS: Record<string, Partial<Settings>> = {
  low: { resolution: "720p", fps: 30, bitrateKbps: 3500 },
  balanced: { resolution: "1080p", fps: 60, bitrateKbps: 8000 },
  max: { resolution: "1440p", fps: 60, bitrateKbps: 18000 },
};

async function boot() {
  settings = defaultSettings();
  try {
    settings = (await api.getSettings()) ?? settings;
    streaming = (await api.isStreaming()) ?? false;
  } catch (error) {
    notice = "Could not load studio settings. " + error;
  }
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
    <div class="brand">PocketCast Studio</div>
    ${tabs.map(([t, l]) => `<button class="${tab === t ? "active" : ""}" data-tab="${t}" ${tab === t ? 'aria-current="page"' : ""}>${l}</button>`).join("")}
    <div style="flex:1"></div>
    <button class="primary ${streaming ? "stop" : ""}" id="toggle" ${busy || (!streaming && (!paired || !selectedSource)) ? "disabled" : ""}>${streaming ? "Stop capture" : "Start capture"}</button>
  </nav>`;
}

function connectView() {
  return `<main><h1>Connect your phone</h1>
    <p class="intro">PocketCast sends your Windows capture to your Android phone.</p>
    <form class="card pairing" id="pair-form">
      <h2>Phone pairing</h2>
      <p class="stat">Connect both devices to the same network. On Android, open Pair and use Share pairing details to transfer the text to this PC.</p>
      <label for="code">Pairing details</label>
      <textarea id="code" rows="3" required spellcheck="false" autocomplete="off" placeholder="Paste the full text from your phone"></textarea>
      <div class="row"><button class="primary" type="submit" ${busy ? "disabled" : ""}>Pair phone</button>
      <span class="badge ${paired ? "ok" : "warn"}">${paired ? "Paired" : "Disconnected"}</span></div>
    </form>
  </main>`;
}

function sourcesView() {
  return `<main><h1>Capture source</h1>
    <div class="row"><button class="ghost" id="refresh">Refresh list</button></div>
    <div class="grid">${sources.map(s => `
      <button type="button" class="src ${selectedSource?.id === s.id ? "sel" : ""}" data-src="${escapeHtml(s.id)}" aria-pressed="${selectedSource?.id === s.id}">
        <div class="thumb">${s.width} ? ${s.height}</div>
        <strong>${escapeHtml(s.title)}</strong><span class="stat">${s.kind === "monitor" ? "Display" : "Window"}</span>
      </button>`).join("") || '<p class="stat">No capture sources found.</p>'}</div></main>`;
}

function audioView() {
  return `<main><h1>PC audio</h1><div class="card"><p class="stat">This build sends video from Windows. PC audio capture is still in development.</p></div></main>`;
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
      ${encoder?.fallbackWarning ? '<span class="stat">Software encoder selected. CPU load may increase.</span>' : ""}</div>
    </div></main>`;
}

function render() {
  app.innerHTML = nav() + routeView();
  document.querySelector("main")?.insertAdjacentHTML("afterbegin", notice ? `<p class="notice" role="status">${escapeHtml(notice)}</p>` : "");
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
    b.onclick = async () => {
      tab = b.dataset.tab as Tab;
      notice = "";
      render();
      if (tab === "sources" && sources.length === 0) await refreshSources();
    });
  document.getElementById("toggle")!.onclick = toggleStream;

  if (tab === "connect") {
    document.querySelector<HTMLFormElement>("#pair-form")!.onsubmit = async event => {
      event.preventDefault();
      if (busy) return;
      const input = document.querySelector<HTMLTextAreaElement>("#code")!;
      const code = input.value.trim();
      busy = true;
      notice = "Connecting to your phone?";
      render();
      try {
        await api.pair(code);
        paired = true;
        tab = "sources";
        notice = "Phone paired. Choose what to capture, then go live on Android before starting capture here.";
        await refreshSources();
      } catch (error) {
        notice = "Pairing failed. " + error;
      } finally {
        busy = false;
        render();
        const retry = document.querySelector<HTMLTextAreaElement>("#code");
        if (retry) retry.value = code;
      }
    };
  }
  if (tab === "sources") {
    document.getElementById("refresh")!.onclick = refreshSources;
    document.querySelectorAll<HTMLElement>("[data-src]").forEach(el =>
      el.onclick = () => { selectedSource = sources.find(s => s.id === el.dataset.src) ?? null; render(); });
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
    document.getElementById("detect")!.onclick = async () => {
      try {
        encoder = (await api.detectEncoder()) ?? null;
      } catch (error) {
        notice = String(error);
      }
      render();
    };
  }
  postRender();
}

function postRender() {
  if (tab === "scenes") renderSceneEditor(document.getElementById("scene-editor")!);
}

async function refreshSources() {
  try {
    sources = (await api.listCaptureSources()) ?? [];
    selectedSource = sources.find(source => source.id === selectedSource?.id) ?? null;
  } catch (error) {
    notice = "Could not list capture sources. " + error;
  }
  render();
}

async function toggleStream() {
  if (busy) return;
  busy = true;
  notice = "";
  render();
  try {
    if (streaming) {
      await api.stopStream();
      streaming = false;
    } else if (paired && selectedSource) {
      await api.startStream(selectedSource);
      streaming = true;
    }
  } catch (error) {
    notice = "Could not change capture state. " + error;
  } finally {
    busy = false;
    render();
  }
}

boot();

// Two-way scene sync: re-render the editor when the phone pushes a change.
if ("__TAURI_INTERNALS__" in window) {
  void listen("scene-sync", () => { if (tab === "scenes") postRender(); });
}
