package com.sushanka.pocketcast.service

import android.content.Context
import com.sushanka.pocketcast.model.Destination
import com.sushanka.pocketcast.model.DestinationRepository
import com.sushanka.pocketcast.model.DestinationState
import com.sushanka.pocketcast.model.StreamMode
import com.sushanka.pocketcast.net.VideoReceiver
import com.sushanka.pocketcast.stream.RelayStreamer
import com.sushanka.pocketcast.stream.RtmpFanout
import com.sushanka.pocketcast.stream.StudioStreamer

/**
 * Process-wide owner of the active streaming pipeline, started/stopped by the
 * foreground service so it survives Activity teardown. Holds the Channel A
 * receiver, the current streamer (RELAY by default), and the fan-out.
 *
 * RELAY is the guaranteed baseline wired here; STUDIO swaps the streamer in
 * Phase 7 while reusing the same RtmpFanout and receiver.
 */
object StreamingController {
    @Volatile var mode: StreamMode = StreamMode.RELAY
    @Volatile var videoPort: Int = 7778

    private var receiver: VideoReceiver? = null
    private var relay: RelayStreamer? = null
    private var studio: StudioStreamer? = null
    private var fanout: RtmpFanout? = null
    private var destinations: List<Destination> = emptyList()

    // Target encode params for STUDIO; adjusted by the thermal guard.
    @Volatile var width = 1920
    @Volatile var height = 1080
    @Volatile var fps = 60
    @Volatile var bitrate = 8_000_000

    val stateByDest = HashMap<String, DestinationState>()

    fun configure(destinations: List<Destination>, mode: StreamMode, videoPort: Int) {
        this.destinations = destinations
        this.mode = mode
        this.videoPort = videoPort
    }

    fun start(context: Context) {
        if (destinations.isEmpty()) destinations = DestinationRepository(context).load()

        val fo = RtmpFanout(
            onStateChange = { destId, state -> stateByDest[destId] = state },
        )
        fanout = fo

        when (mode) {
            StreamMode.RELAY -> {
                val r = RelayStreamer(fo)
                relay = r
                r.start(destinations)
                receiver = VideoReceiver(
                    port = videoPort,
                    onBytes = { data, len -> r.feed(data, len) },
                    onDisconnected = { /* ReconnectController-driven restart handled by service */ },
                ).also { it.start() }
            }
            StreamMode.STUDIO -> {
                val s = StudioStreamer(fo, width, height, fps, bitrate)
                studio = s
                s.start(destinations)
                receiver = VideoReceiver(
                    port = videoPort,
                    onBytes = { data, len -> s.feed(data, len) },
                ).also { it.start() }
            }
        }
    }

    fun stop() {
        receiver?.stop(); receiver = null
        relay?.stop(); relay = null
        studio?.stop(); studio = null
        fanout?.stop(); fanout = null
    }
}
