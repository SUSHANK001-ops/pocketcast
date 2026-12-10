package com.sushanka.pocketcast.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.sushanka.pocketcast.StudioViewModel

class MainActivity : ComponentActivity() {
    private val vm: StudioViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App(vm) }
    }
}

private enum class Tab(val label: String) {
    LIVE("Live"), SCENES("Scenes"), DESTINATIONS("Destinations"), PAIR("Pair")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(vm: StudioViewModel) {
    val darkColors = darkColorScheme(
        onPrimary = Color(0xFF112820),
        primary = Color(0xFF9DE3CC),
        secondary = Color(0xFFACCAC0),
        background = Color(0xFF111518),
        surface = Color(0xFF191F23),
    )
    MaterialTheme(colorScheme = darkColors) {
        var onboarded by rememberSaveable { mutableStateOf(false) }
        var tab by rememberSaveable { mutableStateOf(Tab.PAIR) }
        var showAbout by rememberSaveable { mutableStateOf(false) }

        val permLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { onboarded = true }

        if (!onboarded) {
            OnboardingScreen {
                val perms = buildList {
                    add(Manifest.permission.CAMERA)
                    add(Manifest.permission.RECORD_AUDIO)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                        add(Manifest.permission.POST_NOTIFICATIONS)
                }.toTypedArray()
                permLauncher.launch(perms)
            }
            return@MaterialTheme
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("PocketCast Studio") },
                    actions = {
                        IconButton(onClick = { showAbout = true }) {
                            Icon(Icons.Filled.Info, contentDescription = "About")
                        }
                    },
                )
            },
            bottomBar = {
                NavigationBar {
                    val icons = mapOf(
                        Tab.LIVE to Icons.Filled.PlayCircle,
                        Tab.SCENES to Icons.Filled.Dashboard,
                        Tab.DESTINATIONS to Icons.Filled.Podcasts,
                        Tab.PAIR to Icons.Filled.Link,
                    )
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = { Icon(icons[t]!!, t.label) },
                            label = { Text(t.label) },
                        )
                    }
                }
            }
        ) { padding ->
            when (tab) {
                Tab.LIVE -> LiveScreen(vm, Modifier.padding(padding).fillMaxSize())
                Tab.SCENES -> ScenesScreen(vm, Modifier.padding(padding).fillMaxSize())
                Tab.DESTINATIONS -> DestinationsScreen(vm, Modifier.padding(padding).fillMaxSize())
                Tab.PAIR -> PairingScreen(vm, Modifier.padding(padding).fillMaxSize())
            }
        }
        if (showAbout) AboutDialog(onDismiss = { showAbout = false })
    }
}
