package com.sushanka.pocketcast.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sushanka.pocketcast.StudioViewModel

/** Full drag/resize editor arrives in Phase 6; this lists and switches scenes. */
@Composable
fun ScenesScreen(vm: StudioViewModel, modifier: Modifier = Modifier) {
    val scenes by vm.scenes.scenes.collectAsState()
    val active by vm.scenes.active.collectAsState()

    Column(modifier.padding(16.dp)) {
        Text("Scenes", fontSize = 20.sp)
        Spacer(Modifier.height(12.dp))
        if (scenes.isEmpty()) {
            Text("No scenes yet. Create them here or on the laptop — they sync both ways.")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(scenes) { s ->
                Card(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(16.dp).fillMaxWidth(),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(s.name)
                            Text("${s.sources.size} sources · v${s.version}", fontSize = 12.sp)
                        }
                        if (active == s.id) AssistChip({}, { Text("Program") })
                        else Button(onClick = { vm.scenes.switch(s.id) }) { Text("Switch") }
                    }
                }
            }
        }
    }
}
