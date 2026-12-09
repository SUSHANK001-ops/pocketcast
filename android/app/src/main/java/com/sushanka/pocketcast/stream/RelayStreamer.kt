package com.sushanka.pocketcast.stream

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import com.sushanka.pocketcast.media.PipeDataSource
import com.sushanka.pocketcast.model.Destination
import com.sushanka.pocketcast.model.DestinationState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.nio.ByteBuffer

/**
 * RELAY mode (guaranteed baseline): the incoming MPEG-TS/H.264 is demuxed and the
 * elementary access units are forwarded to all destinations WITHOUT decoding or
 * re-encoding. Lowest possible phone load; no overlays.
 */
class RelayStreamer(
    private val fanout: RtmpFanout,
    private val onState: (DestinationState) -> Unit = {},
) {
    private val pipeOut = PipedOutputStream()
    private val pipeIn = PipedInputStream(pipeOut, 1 shl 20)
    private val scope = CoroutineScope(Dispatchers.Default + Job())
    @Volatile private var running = false

    fun start(destinations: List<Destination>) {
        running = true
        scope.launch { demuxLoop(destinations) }
    }

    /** Feed raw TS bytes received on Channel A. */
    fun feed(data: ByteArray, len: Int) {
        if (running) runCatching { pipeOut.write(data, 0, len); pipeOut.flush() }
    }

    private fun demuxLoop(destinations: List<Destination>) {
        val extractor = MediaExtractor()
        extractor.setDataSource(PipeDataSource(pipeIn))

        var videoTrack = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            if (f.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true) {
                videoTrack = i; format = f; break
            }
        }
        if (videoTrack < 0 || format == null) { onState(DestinationState.ERROR); return }
        extractor.selectTrack(videoTrack)

        val width = format.getInteger(MediaFormat.KEY_WIDTH, 1920)
        val height = format.getInteger(MediaFormat.KEY_HEIGHT, 1080)
        val fps = if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) format.getInteger(MediaFormat.KEY_FRAME_RATE) else 60

        fanout.start(destinations, width, height, fps)
        RtmpFanout.spsPpsFrom(format)?.let { (sps, pps) -> fanout.setVideoInfo(sps, pps) }

        val buffer = ByteBuffer.allocate(1 shl 21)
        val info = MediaCodec.BufferInfo()
        while (running) {
            buffer.clear()
            val size = extractor.readSampleData(buffer, 0)
            if (size < 0) break
            info.set(0, size, extractor.sampleTime, flagsFor(extractor.sampleFlags))
            fanout.sendVideo(buffer, info)
            extractor.advance()
        }
        extractor.release()
    }

    private fun flagsFor(sampleFlags: Int): Int =
        if (sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0

    fun stop() {
        running = false
        runCatching { pipeOut.close() }
        fanout.stop()
    }
}
