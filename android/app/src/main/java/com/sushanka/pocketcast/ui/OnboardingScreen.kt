package com.sushanka.pocketcast.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun OnboardingScreen(onGrant: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("PocketCast Studio", fontSize = 26.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            "Capture on your PC. Compose scenes and stream to many platforms from your phone.",
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Text(
            "We need camera, microphone and notification access so you can add your webcam, mic and keep streaming with the screen off. Nothing is collected or uploaded except the streams you choose.",
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        Button(onClick = onGrant) { Text("Grant permissions & continue") }
    }
}
