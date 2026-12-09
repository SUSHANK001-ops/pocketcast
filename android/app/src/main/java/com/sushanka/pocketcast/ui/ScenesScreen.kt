package com.sushanka.pocketcast.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sushanka.pocketcast.StudioViewModel
import com.sushanka.pocketcast.net.Rect
import com.sushanka.pocketcast.net.Scene
import com.sushanka.pocketcast.net.SceneSource
import kotlinx.serialization.json.JsonObject

/**
 * Scene editor mirroring the desktop one: a 16:9 canvas with draggable/resizable
 * source boxes, a scene switcher, and add/new controls. Edits call vm.editScene,
 * which bumps the version and broadcasts scene.update to the laptop (two-way sync).
 */
@Composable
fun ScenesScreen(vm: StudioViewModel, modifier: Modifier = Modifier) {
    val scenes by vm.scenes.scenes.collectAsState()
    val active by vm.scenes.active.collectAsState()
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(scenes) { if (editingId == null) editingId = scenes.firstOrNull()?.id }
    val scene = scenes.find { it.id == editingId }

    Column(modifier.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Scenes", fontSize = 20.sp, modifier = Modifier.weight(1f))
            Button(onClick = {
                val id = "scene-" + System.currentTimeMillis().toString(36)
                val created = vm.editScene(Scene(id, "New scene", 0, emptyList()))
                editingId = created.id
            }) { Text("New") }
        }
        Spacer(Modifier.height(8.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(scenes) { s ->
                FilterChip(
                    selected = editingId == s.id,
                    onClick = { editingId = s.id },
                    label = { Text(s.name + if (active == s.id) " ●" else "") },
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        if (scene == null) {
            Text("No scenes yet. Create one here or on the laptop — they sync both ways.")
            return@Column
        }

        SceneCanvas(scene) { updated -> vm.editScene(updated) }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("camera", "text", "image", "color").forEach { kind ->
                AssistChip(
                    onClick = {
                        val src = SceneSource(
                            id = "$kind-${System.currentTimeMillis().toString(36)}",
                            kind = kind,
                            rect = Rect(0.3f, 0.3f, 0.4f, 0.4f),
                            z = (scene.sources.maxOfOrNull { it.z } ?: 0) + 1,
                            props = JsonObject(emptyMap()),
                        )
                        vm.editScene(scene.copy(sources = scene.sources + src))
                    },
                    label = { Text("+ $kind") },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { vm.switchScene(scene.id) },
            enabled = active != scene.id,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (active == scene.id) "On program" else "Switch to program") }
    }
}

@Composable
private fun SceneCanvas(scene: Scene, onChange: (Scene) -> Unit) {
    var canvasW by remember { mutableStateOf(1) }
    var canvasH by remember { mutableStateOf(1) }
    val density = LocalDensity.current

    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color(0xFF110D1A))
            .onSizeChanged { canvasW = it.width; canvasH = it.height },
    ) {
        scene.sources.sortedBy { it.z }.forEach { src ->
            var rect by remember(src.id, scene.version) { mutableStateOf(src.rect) }
            val xDp = with(density) { (rect.x * canvasW).toDp() }
            val yDp = with(density) { (rect.y * canvasH).toDp() }
            val wDp = with(density) { (rect.w * canvasW).toDp() }
            val hDp = with(density) { (rect.h * canvasH).toDp() }

            Box(
                Modifier
                    .offset(xDp, yDp)
                    .size(wDp, hDp)
                    .border(2.dp, Color(0xFF7C4DFF))
                    .background(if (src.kind == "color") Color(0xFF4B0082) else Color(0x207C4DFF))
                    .pointerInput(src.id) {
                        detectDragGestures(
                            onDragEnd = { onChange(scene.copy(sources = scene.sources.map { if (it.id == src.id) it.copy(rect = rect) else it })) },
                        ) { change, drag ->
                            change.consume()
                            val nx = (rect.x + drag.x / canvasW).coerceIn(0f, 1f - rect.w)
                            val ny = (rect.y + drag.y / canvasH).coerceIn(0f, 1f - rect.h)
                            rect = rect.copy(x = nx, y = ny)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(src.kind, color = Color.White, fontSize = 11.sp)
            }
        }
    }
}
