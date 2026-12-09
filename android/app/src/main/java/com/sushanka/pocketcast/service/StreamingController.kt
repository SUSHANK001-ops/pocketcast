package com.sushanka.pocketcast.service

import android.content.Context
import com.sushanka.pocketcast.model.Destination
import com.sushanka.pocketcast.model.DestinationRepository
import com.sushanka.pocketcast.model.DestinationState
import com.sushanka.pocketcast.model.StreamMode
import com.sushanka.pocketcast.net.VideoReceiver
import com.sushanka.pocketcast.stream.RelayStreamer
import com.sushanka.pocketcast.stream.RtmpFanout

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
    private var fanout: RtmpFanout? = null
    private var destinations: List<Destination> = emptyList()

    val stateByDest = HashMap<String, DestinationState>()

    fun configure(destinations: List<Destination>, mode: StreamMode, videoPort: Int) {
        this.destinations = destinations
        this.mode = mode
        this.videoPort = videoPort
    }

    fun start(context: Context) {
        if (destinations.isEmpty()) destinations = DestinationRepository(context).load()

        val fo = RtmpFanout { destId, state -> stateByDest[destId] = state }
        fanout = fo

        when (mode) {
            StreamMode.RELAY -> {
                val r = RelayStreamer(fo)
                relay = r
                r.start(destinations)
                receiver = VideoReceiver(
                    port = videoPort,
                    onBytes = { data, len -> r.feed(data, len) },
                ).also { it.start() }
            }
            StreamMode.STUDIO -> {
                // Studio pipeline is attached in Phase 7 (decode -> GL -> encode -> fo).
                receiver = VideoReceiver(port = videoPort, onBytes = { _, _ -> }).also { it.start() }
            }
        }
    }

    fun stop() {
        receiver?.stop(); receiver = null
        relay?.stop(); relay = null
        fanout?.stop(); fanout = null
    }
}
