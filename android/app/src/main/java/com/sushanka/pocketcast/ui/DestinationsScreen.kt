package com.sushanka.pocketcast.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sushanka.pocketcast.StudioViewModel
import com.sushanka.pocketcast.model.Destination
import java.util.UUID

/** Full status wiring arrives in Phase 5; this manages the destination list. */
@Composable
fun DestinationsScreen(vm: StudioViewModel, modifier: Modifier = Modifier) {
    val destinations by vm.destinations.collectAsState()
    var showAdd by remember { mutableStateOf(false) }

    Column(modifier.padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Destinations", fontSize = 20.sp, modifier = Modifier.weight(1f))
            Button(onClick = { showAdd = true }) { Text("Add") }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(destinations) { d ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(d.name)
                            Text("${d.url}  ·  ${d.state}", fontSize = 12.sp)
                            Text("${d.bitrateKbps} kbps · ${d.droppedFrames} dropped", fontSize = 11.sp)
                        }
                        Switch(checked = d.enabled, onCheckedChange = { vm.toggleDestination(d.id, it) })
                        IconButton(onClick = { vm.removeDestination(d.id) }) { Text("✕") }
                    }
                }
            }
        }
    }

    if (showAdd) AddDestinationDialog(
        onDismiss = { showAdd = false },
        onSave = { name, url, key ->
            vm.saveDestination(Destination(UUID.randomUUID().toString(), name, url, key))
            showAdd = false
        },
    )
}

@Composable
private fun AddDestinationDialog(onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("rtmp://") }
    var key by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onSave(name, url, key) }, enabled = name.isNotBlank() && url.length > 7) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text("Add destination") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Name (e.g. YouTube)") })
                OutlinedTextField(url, { url = it }, label = { Text("RTMP/RTMPS URL") })
                OutlinedTextField(key, { key = it }, label = { Text("Stream key (stored encrypted)") })
            }
        },
    )
}
