package com.sushanka.pocketcast.stream

import android.media.MediaCodec
import com.sushanka.pocketcast.media.TsVideoDecoder
import com.sushanka.pocketcast.model.Destination
import com.sushanka.pocketcast.model.DestinationState
import java.nio.ByteBuffer

/**
 * STUDIO mode: decode the laptop feed to a Surface, composite scenes in GL, encode
 * ONCE, and fan the encoded frames out to all destinations. The compositor renders
 * into the encoder's input Surface; the decoder renders into the compositor's OES
 * SurfaceTexture, so the data path stays on the GPU until the single encode.
 */
class StudioStreamer(
    private val fanout: RtmpFanout,
    private val width: Int,
    private val height: Int,
    private val fps: Int,
    private val bitrate: Int,
    private val onState: (DestinationState) -> Unit = {},
) {
    private var encoder: StudioEncoder? = null
    private var compositor: GlCompositor? = null
    private var decoder: TsVideoDecoder? = null
    @Volatile private var running = false

    fun start(destinations: List<Destination>) {
        running = true
        fanout.start(destinations, width, height, fps)

        val enc = StudioEncoder(
            width, height, fps, bitrate,
            onFormat = { fmt ->
                // Encoder emitted csd (SPS/PPS) — configure every destination once.
                RtmpFanout.spsPpsFrom(fmt)?.let { (sps, pps) -> fanout.setVideoInfo(sps, pps) }
            },
            onFrame = { buf: ByteBuffer, info: MediaCodec.BufferInfo -> fanout.sendVideo(buf, info) },
        )
        enc.start()
        encoder = enc

        val comp = GlCompositor(enc.inputSurface, width, height).also { it.setup() }
        compositor = comp
        comp.inputSurfaceTexture.setOnFrameAvailableListener {
            if (running) comp.drawFrame(System.nanoTime())
        }

        // Decoder renders the laptop feed into the compositor's OES surface.
        decoder = TsVideoDecoder(comp.inputSurface).also { it.start() }
    }

    /** Feed raw TS bytes received on Channel A. */
    fun feed(data: ByteArray, len: Int) {
        if (running) decoder?.feed(data, len)
    }

    fun stop() {
        running = false
        decoder?.stop(); decoder = null
        compositor?.release(); compositor = null
        encoder?.stop(); encoder = null
        fanout.stop()
    }
}
