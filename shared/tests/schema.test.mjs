// Schema + protocol tests. Run: node --test shared/tests
import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { resolve, dirname } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const shared = resolve(here, "..");

const read = (p) => JSON.parse(readFileSync(resolve(shared, p), "utf8"));

function validateScene(s) {
  const kinds = ["monitor", "window", "camera", "image", "text", "color"];
  assert.equal(typeof s.id, "string");
  assert.equal(typeof s.name, "string");
  assert.ok(Number.isInteger(s.version));
  assert.ok(Array.isArray(s.sources));
  for (const src of s.sources) {
    assert.ok(kinds.includes(src.kind), `bad kind ${src.kind}`);
    for (const k of ["x", "y", "w", "h"]) {
      assert.ok(src.rect[k] >= 0 && src.rect[k] <= 1, `rect.${k} out of range`);
    }
    assert.ok(Number.isInteger(src.z));
  }
}

test("example scenes validate against the scene schema shape", () => {
  validateScene(read("examples/scene-gaming.json"));
  validateScene(read("examples/scene-brb.json"));
});

test("control schema lists every required message type", () => {
  const schema = read("schemas/control.schema.json");
  const types = schema.properties.type.enum;
  for (const t of ["hello", "welcome", "error", "ping", "pong", "scene.list", "scene.update", "scene.switch", "source.list", "settings.update", "stats"]) {
    assert.ok(types.includes(t), `control schema missing ${t}`);
  }
});

test("pairing payload requires ip/ports/token", () => {
  const schema = read("schemas/pairing.schema.json");
  for (const k of ["ip", "ctrl", "video", "audio", "token"]) {
    assert.ok(schema.required.includes(k), `pairing schema missing required ${k}`);
  }
});

test("last-write-wins: higher version replaces, lower is ignored", () => {
  // Simulates the SceneStore.apply rule shared by both apps.
  const store = new Map();
  const apply = (scene) => {
    const cur = store.get(scene.id);
    if (!cur || scene.version > cur.version) { store.set(scene.id, scene); return true; }
    return false;
  };
  assert.equal(apply({ id: "a", version: 1, name: "x", sources: [] }), true);
  assert.equal(apply({ id: "a", version: 3, name: "y", sources: [] }), true);
  assert.equal(apply({ id: "a", version: 2, name: "stale", sources: [] }), false);
  assert.equal(store.get("a").name, "y");
});
