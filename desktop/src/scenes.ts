// Scene editor — fleshed out in Phase 6 with drag/resize/layer + two-way sync.
import { api, type Scene } from "./api";

export async function renderSceneEditor(root: HTMLElement) {
  root.innerHTML = '<p class="stat">Loading scenes…</p>';
  const data = (await api.listScenes()) ?? { scenes: [], activeSceneId: null };
  root.innerHTML = "";
  const list = document.createElement("div");
  list.className = "card";
  list.innerHTML = `<h2>Scenes</h2>`;
  (data.scenes as Scene[]).forEach((s) => {
    const row = document.createElement("div");
    row.className = "row";
    row.innerHTML = `<label>${s.name}</label>
      <span class="badge ${data.activeSceneId === s.id ? "ok" : "warn"}">${data.activeSceneId === s.id ? "Program" : "v" + s.version}</span>`;
    const go = document.createElement("button");
    go.className = "ghost"; go.textContent = "Switch";
    go.onclick = () => api.switchScene(s.id);
    row.appendChild(go);
    list.appendChild(row);
  });
  if ((data.scenes as Scene[]).length === 0) list.innerHTML += '<p class="stat">No scenes yet.</p>';
  root.appendChild(list);
}
