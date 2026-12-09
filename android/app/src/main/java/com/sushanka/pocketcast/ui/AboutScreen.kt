package com.sushanka.pocketcast.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sushanka.pocketcast.R

@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        icon = { Icon(painterResource(R.mipmap.ic_launcher), contentDescription = null, modifier = Modifier.size(48.dp)) },
        title = { Text("PocketCast Studio") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Version 0.1.0", fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Text("Capture on your PC. Compose scenes and stream to many platforms from your phone.", textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text("© Sushanka · MIT License", fontSize = 12.sp)
                Text("Nothing is collected. No data leaves your devices except the streams you send.", fontSize = 11.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text("github.com/SUSHANK001-ops/pocketcast", fontSize = 11.sp)
            }
        },
    )
}
