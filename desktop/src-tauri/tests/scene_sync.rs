//! Scene sync + protocol tests against the library crate.

use pocketcast_lib::scene::{Rect, Scene, SceneStore, Source};
use serde_json::json;

fn sample(id: &str, version: u64) -> Scene {
    Scene {
        id: id.into(),
        name: "s".into(),
        version,
        sources: vec![Source {
            id: "src".into(),
            kind: "monitor".into(),
            rect: Rect { x: 0.0, y: 0.0, w: 1.0, h: 1.0 },
            crop: None,
            z: 0,
            opacity: 1.0,
            visible: true,
            props: json!({}),
        }],
    }
}

#[test]
fn last_write_wins_applies_newer_only() {
    let store = SceneStore::default();
    assert!(store.apply(sample("a", 1)));
    assert!(store.apply(sample("a", 3))); // newer
    assert!(!store.apply(sample("a", 2))); // stale, rejected
    let (scenes, _) = store.list();
    assert_eq!(scenes.len(), 1);
    assert_eq!(scenes[0].version, 3);
}

#[test]
fn local_edit_bumps_past_max() {
    let store = SceneStore::default();
    store.apply(sample("a", 5));
    let edited = store.local_edit(sample("a", 0));
    assert_eq!(edited.version, 6);
}

#[test]
fn switch_only_to_known_scene() {
    let store = SceneStore::default();
    store.apply(sample("a", 1));
    assert!(store.switch("a"));
    assert!(!store.switch("missing"));
    let (_, active) = store.list();
    assert_eq!(active.as_deref(), Some("a"));
}

#[test]
fn scene_round_trips_through_json() {
    let s = sample("a", 1);
    let txt = serde_json::to_string(&s).unwrap();
    let back: Scene = serde_json::from_str(&txt).unwrap();
    assert_eq!(back.id, "a");
    assert_eq!(back.sources[0].kind, "monitor");
}
