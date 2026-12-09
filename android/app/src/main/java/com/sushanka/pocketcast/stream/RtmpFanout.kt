package com.sushanka.pocketcast.stream

import android.media.MediaCodec
import android.media.MediaFormat
import com.pedro.common.ConnectChecker
import com.pedro.rtmp.rtmp.RtmpClient
import com.sushanka.pocketcast.model.Destination
import com.sushanka.pocketcast.model.DestinationState
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap

/**
 * Fan-out core shared by RELAY and STUDIO: one RootEncoder [RtmpClient] per
 * enabled destination (RootEncoder 2.8.x API). The SAME encoded H.264/AAC frames
 * are written to every client, so the phone encodes (or forwards) once and sends
 * to N platforms. RTMPS is selected automatically from an `rtmps://` URL.
 */
class RtmpFanout(
    private val onStateChange: (destId: String, state: DestinationState) -> Unit = { _, _ -> },
    private val onBitrate: (destId: String, kbps: Int) -> Unit = { _, _ -> },
) {
    private data class Client(val dest: Destination, val client: RtmpClient)

    private val clients = ConcurrentHashMap<String, Client>()
    @Volatile private var videoConfigured = false

    fun start(destinations: List<Destination>, width: Int, height: Int, fps: Int) {
        stop()
        destinations.filter { it.enabled }.forEach { dest ->
            val checker = object : ConnectChecker {
                override fun onConnectionStarted(url: String) = onStateChange(dest.id, DestinationState.CONNECTING)
                override fun onConnectionSuccess() = onStateChange(dest.id, DestinationState.CONNECTED)
                override fun onConnectionFailed(reason: String) = onStateChange(dest.id, DestinationState.ERROR)
                override fun onDisconnect() = onStateChange(dest.id, DestinationState.IDLE)
                override fun onAuthError() = onStateChange(dest.id, DestinationState.ERROR)
                override fun onAuthSuccess() {}
                override fun onNewBitrate(bitrate: Long) = onBitrate(dest.id, (bitrate / 1000).toInt())
            }
            val client = RtmpClient(checker).apply {
                setVideoResolution(width, height)
                setFps(fps)
                setReTries(Int.MAX_VALUE) // library-level auto-retry; see ReconnectController for link-level
            }
            onStateChange(dest.id, DestinationState.CONNECTING)
            client.connect(buildUrl(dest))
            clients[dest.id] = Client(dest, client)
        }
    }

    /** Provide SPS/PPS (and optional VPS for HEVC) once the codec format is known. */
    fun setVideoInfo(sps: ByteBuffer, pps: ByteBuffer, vps: ByteBuffer? = null) {
        clients.values.forEach { it.client.setVideoInfo(sps.duplicate(), pps.duplicate(), vps?.duplicate()) }
        videoConfigured = true
    }

    fun setAudioInfo(sampleRate: Int, isStereo: Boolean) {
        clients.values.forEach { it.client.setAudioInfo(sampleRate, isStereo) }
    }

    /** Write one encoded H.264 access unit to every connected destination. */
    fun sendVideo(buffer: ByteBuffer, info: MediaCodec.BufferInfo) {
        if (!videoConfigured) return
        clients.values.forEach { c ->
            if (c.client.isStreaming) c.client.sendVideo(buffer.duplicate(), info)
        }
    }

    fun sendAudio(buffer: ByteBuffer, info: MediaCodec.BufferInfo) {
        clients.values.forEach { c ->
            if (c.client.isStreaming) c.client.sendAudio(buffer.duplicate(), info)
        }
    }

    fun droppedFrames(destId: String): Long = clients[destId]?.client?.droppedVideoFrames ?: 0L

    fun stop() {
        clients.values.forEach { runCatching { it.client.disconnect() } }
        clients.clear()
        videoConfigured = false
    }

    private fun buildUrl(dest: Destination): String {
        val base = dest.url.trimEnd('/')
        return if (dest.streamKey.isBlank()) base else "$base/${dest.streamKey}"
    }

    companion object {
        /** Extract SPS/PPS from a decoder/extractor MediaFormat (csd-0 / csd-1). */
        fun spsPpsFrom(format: MediaFormat): Pair<ByteBuffer, ByteBuffer>? {
            val sps = format.getByteBuffer("csd-0") ?: return null
            val pps = format.getByteBuffer("csd-1") ?: return null
            return sps to pps
        }
    }
}
