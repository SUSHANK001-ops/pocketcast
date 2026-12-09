package com.sushanka.pocketcast.net

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.net.ServerSocket
import java.net.Socket

/**
 * Channel A server: the phone listens; the laptop connects and pushes an
 * MPEG-TS/H.264 stream. Raw TS bytes are handed to a sink (the TS demuxer that
 * feeds either the RELAY RTMP muxer or the STUDIO decoder).
 */
class VideoReceiver(
    private val port: Int,
    private val onBytes: (ByteArray, Int) -> Unit,
    private val onConnected: () -> Unit = {},
    private val onDisconnected: () -> Unit = {},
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
                onConnected()
                scope.launch { pump(socket) }
            }
        }
    }

    private fun pump(socket: Socket) {
        socket.use { s ->
            val input = s.getInputStream()
            val buf = ByteArray(32 * 1024)
            while (active) {
                val n = runCatching { input.read(buf) }.getOrDefault(-1)
                if (n <= 0) break
                onBytes(buf, n)
            }
        }
        onDisconnected()
    }

    fun stop() {
        active = false
        runCatching { serverSocket?.close() }
    }
}
