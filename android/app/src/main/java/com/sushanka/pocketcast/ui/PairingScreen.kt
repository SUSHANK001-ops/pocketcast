package com.sushanka.pocketcast.ui

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sushanka.pocketcast.StudioViewModel
import com.sushanka.pocketcast.net.Pairing

@Composable
fun PairingScreen(vm: StudioViewModel, modifier: Modifier = Modifier) {
    val pairing by vm.pairing.collectAsState()
    val linkUp by vm.linkUp.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(Unit) { if (pairing == null) vm.startPairing() }

    Column(
        modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Connect your PC", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Connect both devices to the same network. Share the pairing details, then paste them into PocketCast Studio on Windows.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val content = vm.qrContent()
        if (content.isNotEmpty()) {
            Button(onClick = {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, content)
                }
                context.startActivity(Intent.createChooser(share, "Share pairing details"))
            }) {
                Text("Share pairing details")
            }
            val bitmap = remember(content) { Pairing.qrBitmap(content, 640).asImageBitmap() }
            Image(
                bitmap,
                contentDescription = "Pairing details QR code",
                modifier = Modifier.size(176.dp).background(Color.White).padding(8.dp),
            )
        }
        if (linkUp) {
            pairing?.let { Text("Listening on ${it.ip}", style = MaterialTheme.typography.bodySmall) }
        }
    }
}
