package com.sushanka.pocketcast.ui

import android.view.SurfaceView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.sushanka.pocketcast.StudioViewModel
import com.sushanka.pocketcast.model.ConnType
import com.sushanka.pocketcast.model.StreamMode

@Composable
fun LiveScreen(vm: StudioViewModel, modifier: Modifier = Modifier) {
    val stats by vm.stats.collectAsState()
    val thermal by vm.thermal.collectAsState()
    val mode by vm.mode.collectAsState()
    val linkUp by vm.linkUp.collectAsState()
    val streaming by vm.streaming.collectAsState()

    Column(modifier.padding(16.dp)) {
        // Live preview surface — the TsVideoDecoder renders the laptop feed here.
        Card(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
            AndroidView(factory = { ctx -> SurfaceView(ctx) }, modifier = Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatChip("Link", if (linkUp) "up" else "down")
            StatChip("Type", stats.connType.badge())
            StatChip("Latency", "${stats.latencyMs.toInt()} ms")
            StatChip("Bitrate", "${stats.bitrateKbps.toInt()} kbps")
            StatChip("Loss", "${"%.1f".format(stats.packetLossPct)}%")
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatChip("Temp", thermal.status)
            StatChip("Battery", "${thermal.batteryPct}%")
        }
        Spacer(Modifier.height(16.dp))

        Text("Mode", fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(mode == StreamMode.RELAY, { vm.setMode(StreamMode.RELAY) }, { Text("Relay") })
            FilterChip(mode == StreamMode.STUDIO, { vm.setMode(StreamMode.STUDIO) }, { Text("Studio") })
        }
        Text(
            if (mode == StreamMode.RELAY)
                "Relay: forwards the laptop H.264 straight to all platforms. Lowest phone load, no overlays."
            else "Studio: composites scenes, encodes once, fans out to all platforms.",
            fontSize = 12.sp,
        )

        if (thermal.status == "severe" || thermal.status == "critical" || thermal.status == "emergency") {
            Spacer(Modifier.height(8.dp))
            Card { Text("⚠ Phone is hot (${thermal.status}). Lowered to Relay / reduced quality to protect the device.", Modifier.padding(12.dp), fontSize = 12.sp) }
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { if (streaming) vm.stopStreaming() else vm.startStreaming() },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (streaming) "Stop streaming" else "Go live") }
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    AssistChip(onClick = {}, label = { Text("$label: $value", fontSize = 12.sp) })
}

private fun ConnType.badge() = when (this) {
    ConnType.USB -> "USB"; ConnType.WIFI -> "Wi-Fi"; ConnType.NONE -> "—"
}
