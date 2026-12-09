package com.sushanka.pocketcast.model

/** Streaming mode: RELAY forwards H.264 untouched; STUDIO composites + re-encodes. */
enum class StreamMode { RELAY, STUDIO }

enum class DestinationState { IDLE, CONNECTING, CONNECTED, ERROR, RETRYING }

data class Destination(
    val id: String,
    val name: String,
    val url: String,       // rtmp(s)://host/app
    val streamKey: String, // stored encrypted at rest
    val enabled: Boolean = true,
    val state: DestinationState = DestinationState.IDLE,
    val bitrateKbps: Int = 0,
    val droppedFrames: Int = 0,
)

enum class ConnType { USB, WIFI, NONE }

data class LinkStats(
    val connType: ConnType = ConnType.NONE,
    val latencyMs: Double = 0.0,
    val bitrateKbps: Double = 0.0,
    val packetLossPct: Double = 0.0,
    val fps: Double = 0.0,
)

data class ThermalInfo(
    val status: String = "none",   // none|light|moderate|severe|critical|emergency|shutdown
    val batteryPct: Int = 100,
    val temperatureC: Float = 0f,
)
