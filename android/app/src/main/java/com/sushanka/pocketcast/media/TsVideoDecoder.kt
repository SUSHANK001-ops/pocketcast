package com.sushanka.pocketcast.media

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.view.Surface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.PipedInputStream
import java.io.PipedOutputStream

/**
 * Decodes the incoming MPEG-TS/H.264 to a Surface for the live preview (STUDIO
 * also reuses the decoded Surface as a compositor input). TS bytes are fed in via
 * [feed]; a MediaExtractor reads from a pipe and drives a MediaCodec decoder.
 */
class TsVideoDecoder(private val outputSurface: Surface) {
    private val pipeOut = PipedOutputStream()
    private val pipeIn = PipedInputStream(pipeOut, 1 shl 20)
    private val scope = CoroutineScope(Dispatchers.Default + Job())
    @Volatile private var running = false
    private var codec: MediaCodec? = null

    fun start() {
        running = true
        scope.launch { loop() }
    }

    fun feed(data: ByteArray, len: Int) {
        if (!running) return
        runCatching { pipeOut.write(data, 0, len); pipeOut.flush() }
    }

    private fun loop() {
        val extractor = MediaExtractor()
        // MediaExtractor needs a MediaDataSource over the pipe; on API 23+ we wrap it.
        extractor.setDataSource(PipeDataSource(pipeIn))
        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            if (f.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true) {
                trackIndex = i; format = f; break
            }
        }
        if (trackIndex < 0 || format == null) return
        extractor.selectTrack(trackIndex)

        val mime = format.getString(MediaFormat.KEY_MIME)!!
        val dec = MediaCodec.createDecoderByType(mime).also { codec = it }
        dec.configure(format, outputSurface, null, 0)
        dec.start()

        val info = MediaCodec.BufferInfo()
        while (running) {
            val inIdx = dec.dequeueInputBuffer(10_000)
            if (inIdx >= 0) {
                val buf = dec.getInputBuffer(inIdx)!!
                val size = extractor.readSampleData(buf, 0)
                if (size < 0) {
                    dec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                } else {
                    dec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                    extractor.advance()
                }
            }
            val outIdx = dec.dequeueOutputBuffer(info, 10_000)
            if (outIdx >= 0) dec.releaseOutputBuffer(outIdx, true) // render to Surface
        }
        runCatching { dec.stop(); dec.release() }
        extractor.release()
    }

    fun stop() {
        running = false
        runCatching { pipeOut.close() }
        runCatching { codec?.stop() }
    }
}
