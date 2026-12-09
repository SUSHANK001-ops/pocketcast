// Scene editor: list + switch + a drag/resize/layer canvas. Edits are saved via
// update_scene, which bumps the version and broadcasts scene.update to the phone
// (two-way last-write-wins sync). Incoming phone edits arrive via the scene-sync
// event and refresh this view.
import { api, type Scene, type SceneSource } from "./api";

let scenes: Scene[] = [];
let activeId: string | null = null;
let editingId: string | null = null;
let rootRef: HTMLElement | null = null;

const KINDS: SceneSource["kind"][] = ["monitor", "window", "camera", "image", "text", "color"];

export async function renderSceneEditor(root: HTMLElement) {
  rootRef = root;
  const data = (await api.listScenes()) ?? { scenes: [], activeSceneId: null };
  scenes = data.scenes;
  activeId = data.activeSceneId;
  if (!editingId && scenes.length) editingId = scenes[0].id;
  draw(root);
}

function draw(root: HTMLElement) {
  root.innerHTML = "";
  const layout = document.createElement("div");
  layout.style.display = "grid";
  layout.style.gridTemplateColumns = "240px 1fr";
  layout.style.gap = "16px";

  layout.appendChild(sceneList());
  layout.appendChild(editor(root));
  root.appendChild(layout);
}

function sceneList(): HTMLElement {
  const panel = document.createElement("div");
  panel.className = "card";
  panel.innerHTML = `<h2>Scenes</h2>`;
  scenes.forEach((s) => {
    const row = document.createElement("div");
    row.className = "row";
    const name = document.createElement("button");
    name.className = "ghost";
    name.style.flex = "1";
    name.textContent = s.name + (editingId === s.id ? "  ✎" : "");
    name.onclick = () => { editingId = s.id; redraw(); };
    const badge = document.createElement("span");
    badge.className = "badge " + (activeId === s.id ? "ok" : "warn");
    badge.textContent = activeId === s.id ? "Program" : "v" + s.version;
    const go = document.createElement("button");
    go.className = "ghost"; go.textContent = "▶";
    go.title = "Switch to program";
    go.onclick = () => api.switchScene(s.id);
    row.append(name, badge, go);
    panel.appendChild(row);
  });
  const add = document.createElement("button");
  add.className = "primary"; add.textContent = "New scene";
  add.onclick = async () => {
    const id = "scene-" + Date.now().toString(36);
    const saved = await api.updateScene({ id, name: "New scene", version: 0, sources: [] });
    if (saved) { editingId = saved.id; await reload(); }
  };
  panel.appendChild(add);
  return panel;
}

function editor(root: HTMLElement): HTMLElement {
  const panel = document.createElement("div");
  panel.className = "card";
  const scene = scenes.find((s) => s.id === editingId);
  if (!scene) { panel.innerHTML = '<p class="stat">Select or create a scene.</p>'; return panel; }

  panel.innerHTML = `<h2>${scene.name}</h2>`;

  // Canvas (16:9). Sources draw as draggable/resizable boxes in normalized coords.
  const canvas = document.createElement("div");
  canvas.style.position = "relative";
  canvas.style.aspectRatio = "16/9";
  canvas.style.background = "#110d1a";
  canvas.style.borderRadius = "8px";
  canvas.style.overflow = "hidden";
  canvas.style.userSelect = "none";

  const sorted = [...scene.sources].sort((a, b) => a.z - b.z);
  sorted.forEach((src) => canvas.appendChild(sourceBox(scene, src, canvas, root)));
  panel.appendChild(canvas);

  // Add-source controls.
  const bar = document.createElement("div");
  bar.className = "row";
  const sel = document.createElement("select");
  KINDS.forEach((k) => { const o = document.createElement("option"); o.value = k; o.textContent = k; sel.appendChild(o); });
  const addBtn = document.createElement("button");
  addBtn.className = "ghost"; addBtn.textContent = "Add source";
  addBtn.onclick = async () => {
    const kind = sel.value as SceneSource["kind"];
    const src: SceneSource = {
      id: kind + "-" + Date.now().toString(36),
      kind,
      rect: { x: 0.3, y: 0.3, w: 0.4, h: 0.4 },
      z: (scene.sources.length ? scene.sources[scene.sources.length - 1].z : 0) + 1,
      opacity: 1, visible: true,
      props: kind === "text" ? { text: "Text", color: "#ffffff" } : kind === "color" ? { color: "#4b0082" } : {},
    };
    await api.updateScene({ ...scene, sources: [...scene.sources, src] });
    await reload();
  };
  bar.append(sel, addBtn);
  panel.appendChild(bar);
  return panel;
}

function sourceBox(scene: Scene, src: SceneSource, canvas: HTMLElement, root: HTMLElement): HTMLElement {
  const box = document.createElement("div");
  box.style.position = "absolute";
  box.style.left = src.rect.x * 100 + "%";
  box.style.top = src.rect.y * 100 + "%";
  box.style.width = src.rect.w * 100 + "%";
  box.style.height = src.rect.h * 100 + "%";
  box.style.border = "2px solid var(--accent)";
  box.style.boxSizing = "border-box";
  box.style.opacity = String(src.opacity ?? 1);
  box.style.background = src.kind === "color" ? String((src.props as any)?.color ?? "#4b0082") : "rgba(124,77,255,0.12)";
  box.style.cursor = "move";
  box.style.fontSize = "12px";
  box.style.color = "#fff";
  box.style.padding = "2px 4px";
  box.textContent = src.kind === "text" ? String((src.props as any)?.text ?? "Text") : src.kind;

  // Resize handle.
  const handle = document.createElement("div");
  handle.style.position = "absolute";
  handle.style.right = "0"; handle.style.bottom = "0";
  handle.style.width = "12px"; handle.style.height = "12px";
  handle.style.background = "var(--accent)";
  handle.style.cursor = "nwse-resize";
  box.appendChild(handle);

  const commit = debounce(async () => {
    await api.updateScene(scene);
    await reloadSilent(root);
  }, 120);

  dragMove(box, handle, canvas, src, commit);
  return box;
}

function dragMove(
  box: HTMLElement, handle: HTMLElement, canvas: HTMLElement,
  src: SceneSource, commit: () => void,
) {
  const onDrag = (e: PointerEvent, resize: boolean) => {
    e.preventDefault();
    const rect = canvas.getBoundingClientRect();
    const startX = e.clientX, startY = e.clientY;
    const s0 = { ...src.rect };
    const move = (ev: PointerEvent) => {
      const dx = (ev.clientX - startX) / rect.width;
      const dy = (ev.clientY - startY) / rect.height;
      if (resize) {
        src.rect.w = clamp(s0.w + dx, 0.05, 1 - src.rect.x);
        src.rect.h = clamp(s0.h + dy, 0.05, 1 - src.rect.y);
        box.style.width = src.rect.w * 100 + "%";
        box.style.height = src.rect.h * 100 + "%";
      } else {
        src.rect.x = clamp(s0.x + dx, 0, 1 - src.rect.w);
        src.rect.y = clamp(s0.y + dy, 0, 1 - src.rect.h);
        box.style.left = src.rect.x * 100 + "%";
        box.style.top = src.rect.y * 100 + "%";
      }
    };
    const up = () => {
      window.removeEventListener("pointermove", move);
      window.removeEventListener("pointerup", up);
      commit();
    };
    window.addEventListener("pointermove", move);
    window.addEventListener("pointerup", up);
  };
  box.addEventListener("pointerdown", (e) => { if (e.target !== handle) onDrag(e, false); });
  handle.addEventListener("pointerdown", (e) => onDrag(e, true));
}

function clamp(v: number, lo: number, hi: number) { return Math.max(lo, Math.min(hi, v)); }
function debounce(fn: () => void, ms: number) { let t: number; return () => { clearTimeout(t); t = setTimeout(fn, ms) as unknown as number; }; }

async function reload() { if (rootRef) await renderSceneEditor(rootRef); }
async function reloadSilent(root: HTMLElement) { rootRef = root; const d = await api.listScenes(); if (d) { scenes = d.scenes; activeId = d.activeSceneId; } }
function redraw() { if (rootRef) draw(rootRef); }
