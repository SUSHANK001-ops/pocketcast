package com.sushanka.pocketcast.stream

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.view.Surface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.nio.ByteBuffer

/**
 * Single H.264 surface-input encoder. The GL compositor renders into [inputSurface];
 * encoded access units are drained and handed to the fan-out, which writes the SAME
 * frames to every destination. CBR, 2s keyframes, no B-frames (surface mode) for
 * low latency, matching the desktop encoder settings.
 */
class StudioEncoder(
    private val width: Int,
    private val height: Int,
    private val fps: Int,
    private val bitrate: Int,
    private val onFormat: (MediaFormat) -> Unit,
    private val onFrame: (ByteBuffer, MediaCodec.BufferInfo) -> Unit,
) {
    private lateinit var codec: MediaCodec
    lateinit var inputSurface: Surface private set
    private val scope = CoroutineScope(Dispatchers.Default + Job())
    @Volatile private var running = false

    fun start() {
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            setInteger(MediaFormat.KEY_BITRATE_MODE, MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR)
            setInteger(MediaFormat.KEY_LATENCY, 0)
        }
        codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        inputSurface = codec.createInputSurface()
        codec.start()
        running = true
        scope.launch { drain() }
    }

    private fun drain() {
        val info = MediaCodec.BufferInfo()
        while (running) {
            val idx = codec.dequeueOutputBuffer(info, 10_000)
            when {
                idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> onFormat(codec.outputFormat)
                idx >= 0 -> {
                    val buf = codec.getOutputBuffer(idx)
                    if (buf != null && info.size > 0) onFrame(buf, info)
                    codec.releaseOutputBuffer(idx, false)
                }
            }
        }
    }

    fun stop() {
        running = false
        runCatching { codec.signalEndOfInputStream() }
        runCatching { codec.stop(); codec.release() }
        runCatching { inputSurface.release() }
    }
}
