// Thin wrapper over Tauri IPC with graceful no-op fallback when run in a plain browser.
import { invoke as tauriInvoke } from "@tauri-apps/api/core";

export interface CaptureSource {
  id: string; kind: string; title: string; width: number; height: number; handle: string;
}
export interface AudioSourceInfo { id: string; kind: string; target: string; label: string; }
export interface MixerChannel {
  id: string; kind: string; target: string; label: string; volume: number; muted: boolean; level: number;
}
export interface EncoderInfo { name: string; hardware: boolean; fallbackWarning: boolean; }
export interface Settings {
  resolution: string; fps: number; bitrateKbps: number; encoder: string | null;
  preset: string; avOffsetMs: number; mode: string; lastSourceId: string | null; audioSources: unknown[];
}
export interface Scene { id: string; name: string; version: number; sources: SceneSource[]; }
export interface SceneSource {
  id: string; kind: string; rect: { x: number; y: number; w: number; h: number };
  z: number; opacity?: number; visible?: boolean; props?: Record<string, unknown>;
}

const inTauri = typeof (window as any).__TAURI_INTERNALS__ !== "undefined";

async function invoke<T>(cmd: string, args?: Record<string, unknown>): Promise<T> {
  if (!inTauri) return undefined as unknown as T;
  return tauriInvoke<T>(cmd, args);
}

export const api = {
  getSettings: () => invoke<Settings>("get_settings"),
  saveSettings: (settings: Settings) => invoke<void>("save_settings", { settings }),
  listCaptureSources: () => invoke<CaptureSource[]>("list_capture_sources"),
  listAudio: () => invoke<AudioSourceInfo[]>("list_audio"),
  getMixer: () => invoke<MixerChannel[]>("get_mixer"),
  setMixer: (channels: MixerChannel[]) => invoke<void>("set_mixer", { channels }),
  setChannelVolume: (id: string, volume: number, muted: boolean) =>
    invoke<void>("set_channel_volume", { id, volume, muted }),
  detectEncoder: () => invoke<EncoderInfo>("detect_encoder"),
  discoverPhones: () => invoke<{ name: string; ip: string; ctrlPort: number }[]>("discover_phones"),
  pair: (code: string) => invoke<void>("pair", { code }),
  startStream: (source: CaptureSource) => invoke<void>("start_stream", { source }),
  stopStream: () => invoke<void>("stop_stream"),
  isStreaming: () => invoke<boolean>("is_streaming"),
  listScenes: () => invoke<{ scenes: Scene[]; activeSceneId: string | null }>("list_scenes"),
  updateScene: (scene: Scene) => invoke<Scene>("update_scene", { scene }),
  switchScene: (sceneId: string) => invoke<void>("switch_scene", { sceneId }),
};
