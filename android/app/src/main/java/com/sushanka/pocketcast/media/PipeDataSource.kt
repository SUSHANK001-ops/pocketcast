package com.sushanka.pocketcast.media

import android.media.MediaDataSource
import java.io.InputStream

/**
 * Adapts a streaming InputStream (the TS pipe) to MediaExtractor's MediaDataSource.
 * The stream is forward-only; getSize() is unknown so we report -1.
 */
class PipeDataSource(private val input: InputStream) : MediaDataSource() {
    private var pos = 0L

    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        // Forward-only source; MediaExtractor reads sequentially for TS.
        val skip = position - pos
        if (skip > 0) { input.skip(skip); pos += skip }
        val n = input.read(buffer, offset, size)
        if (n > 0) pos += n
        return n
    }

    override fun getSize(): Long = -1
    override fun close() = input.close()
}
