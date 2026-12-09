package com.sushanka.pocketcast.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sushanka.pocketcast.StudioViewModel
import com.sushanka.pocketcast.net.Pairing

@Composable
fun PairingScreen(vm: StudioViewModel, modifier: Modifier = Modifier) {
    val pairing by vm.pairing.collectAsState()
    val linkUp by vm.linkUp.collectAsState()

    LaunchedEffect(Unit) { if (pairing == null) vm.startPairing() }

    Column(
        modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Pair with your laptop", fontSize = 22.sp)
        Spacer(Modifier.height(8.dp))
        Text("Scan this in PocketCast Studio on your PC, or type the code.")
        Spacer(Modifier.height(24.dp))

        val content = vm.qrContent()
        if (content.isNotEmpty()) {
            val bmp = remember(content) { Pairing.qrBitmap(content, 640) }
            Image(bmp.asImageBitmap(), "Pairing QR", Modifier.size(240.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("Code: ${vm.shortCode}", fontSize = 20.sp)
        pairing?.let {
            Spacer(Modifier.height(8.dp))
            Text("${it.ip}  ·  ctrl ${it.ctrl} / video ${it.video} / audio ${it.audio}")
        }
        Spacer(Modifier.height(24.dp))
        AssistChip(
            onClick = {},
            label = { Text(if (linkUp) "Waiting for laptop…" else "Not listening") },
        )
    }
}
