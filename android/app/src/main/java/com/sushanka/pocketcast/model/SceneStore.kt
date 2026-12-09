package com.sushanka.pocketcast.model

import com.sushanka.pocketcast.net.Scene
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** Scene store with last-write-wins by version. Mirrors the desktop SceneStore. */
class SceneStore {
    private val _scenes = MutableStateFlow<List<Scene>>(emptyList())
    val scenes: StateFlow<List<Scene>> = _scenes
    private val _active = MutableStateFlow<String?>(null)
    val active: StateFlow<String?> = _active

    /** Apply an incoming scene; returns true if newer/new and thus applied. */
    fun apply(scene: Scene): Boolean {
        var applied = false
        _scenes.update { list ->
            val existing = list.find { it.id == scene.id }
            if (existing == null) {
                applied = true
                list + scene
            } else if (scene.version > existing.version) {
                applied = true
                list.map { if (it.id == scene.id) scene else it }
            } else list
        }
        if (_active.value == null && applied) _active.value = scene.id
        return applied
    }

    /** Local edit: bump version past the max and store. Returns the stored scene. */
    fun localEdit(scene: Scene): Scene {
        val next = (_scenes.value.maxOfOrNull { it.version } ?: 0L) + 1
        val bumped = scene.copy(version = next)
        _scenes.update { list ->
            if (list.any { it.id == bumped.id }) list.map { if (it.id == bumped.id) bumped else it }
            else list + bumped
        }
        return bumped
    }

    fun switch(id: String) { if (_scenes.value.any { it.id == id }) _active.value = id }

    fun replaceAll(list: List<Scene>, activeId: String?) {
        _scenes.value = list
        _active.value = activeId ?: list.firstOrNull()?.id
    }
}
