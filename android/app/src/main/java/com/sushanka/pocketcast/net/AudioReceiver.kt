package com.sushanka.pocketcast.net

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.DataInputStream
import java.net.ServerSocket

/**
 * Channel B server: length-prefixed Opus frames, multiplexed by trackId.
 * Wire format (big-endian), see shared/PROTOCOL.md:
 *   u32 frameLen | u8 trackId | u8 flags | i64 ptsMicros | u16 opusLen | opusData
 */
class AudioReceiver(
    private val port: Int,
    private val onFrame: (trackId: Int, ptsMicros: Long, opus: ByteArray) -> Unit,
) {
    private var serverSocket: ServerSocket? = null
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    @Volatile private var active = false

    fun start() {
        val ss = ServerSocket(port)
        serverSocket = ss
        active = true
        scope.launch {
            while (active && !ss.isClosed) {
                val socket = runCatching { ss.accept() }.getOrNull() ?: break
                scope.launch { read(socket) }
            }
        }
    }

    private fun read(socket: java.net.Socket) {
        socket.use { s ->
            val input = DataInputStream(s.getInputStream().buffered())
            while (active) {
                val frameLen = runCatching { input.readInt() }.getOrNull() ?: break
                if (frameLen <= 0 || frameLen > 1 shl 20) break
                val trackId = input.readUnsignedByte()
                input.readUnsignedByte() // flags
                val pts = input.readLong()
                val opusLen = input.readUnsignedShort()
                val opus = ByteArray(opusLen)
                input.readFully(opus)
                onFrame(trackId, pts, opus)
            }
        }
    }

    fun stop() {
        active = false
        runCatching { serverSocket?.close() }
    }
}
