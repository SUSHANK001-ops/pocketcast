package com.sushanka.pocketcast.net

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.Base64

/**
 * Minimal WebSocket server for Channel C (control). The phone is the server.
 * Rejects any client that does not present the one-time token in `hello`.
 * Implements just enough of RFC 6455 (text frames, no fragmentation) to carry
 * the JSON control protocol over LAN/USB.
 */
class ControlServer(
    private val port: Int,
    private val token: String,
    private val videoPort: Int,
    private val audioPort: Int,
    private val serverVersion: String,
    private val onMessage: (ControlEnvelope, (String) -> Unit) -> Unit,
) {
    private var serverSocket: ServerSocket? = null
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    @Volatile var authedClients = 0; private set
    // Senders for each authed client, so the phone can push scene edits to the laptop.
    private val senders = java.util.concurrent.CopyOnWriteArrayList<(String) -> Unit>()

    /** Broadcast a message to every authenticated laptop (scene sync out). */
    fun broadcast(message: String) {
        senders.forEach { runCatching { it(message) } }
    }

    fun start() {
        val ss = ServerSocket(port)
        serverSocket = ss
        scope.launch {
            while (!ss.isClosed) {
                val client = runCatching { ss.accept() }.getOrNull() ?: break
                scope.launch { handle(client) }
            }
        }
    }

    fun stop() {
        runCatching { serverSocket?.close() }
    }

    private fun handle(socket: Socket) {
        socket.use { s ->
            val reader = BufferedReader(InputStreamReader(s.getInputStream()))
            val out = s.getOutputStream()
            if (!doHandshake(reader, out)) return
            var authed = false
            while (!s.isClosed) {
                val text = readTextFrame(s.getInputStream()) ?: break
                val env = ControlEnvelope.parse(text) ?: continue
                if (!authed) {
                    if (env.type != "hello" || !Pairing.tokenMatches(token, env.str("token"))) {
                        send(out, Messages.error("auth", "invalid or missing token"))
                        break
                    }
                    authed = true
                    authedClients++
                    val sender: (String) -> Unit = { msg -> send(out, msg) }
                    senders.add(sender)
                    send(out, Messages.welcome(randomSession(), videoPort, audioPort, serverVersion))
                    continue
                }
                if (env.type == "ping") {
                    send(out, Messages.pong(env.int("t")?.toLong() ?: 0L))
                    continue
                }
                onMessage(env) { reply -> send(out, reply) }
            }
            authedClients = (authedClients - 1).coerceAtLeast(0)
            senders.clear() // best-effort: drop stale senders on any disconnect
        }
    }

    private fun doHandshake(reader: BufferedReader, out: OutputStream): Boolean {
        var line = reader.readLine() ?: return false
        var key: String? = null
        while (line.isNotEmpty()) {
            if (line.startsWith("Sec-WebSocket-Key:", true)) {
                key = line.substringAfter(":").trim()
            }
            line = reader.readLine() ?: break
        }
        if (key == null) return false
        val accept = Base64.getEncoder().encodeToString(
            MessageDigest.getInstance("SHA-1")
                .digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray())
        )
        val resp = "HTTP/1.1 101 Switching Protocols\r\n" +
            "Upgrade: websocket\r\n" +
            "Connection: Upgrade\r\n" +
            "Sec-WebSocket-Accept: $accept\r\n\r\n"
        out.write(resp.toByteArray()); out.flush()
        return true
    }

    private fun readTextFrame(input: java.io.InputStream): String? {
        val b0 = input.read(); if (b0 == -1) return null
        val opcode = b0 and 0x0F
        if (opcode == 0x8) return null // close
        val b1 = input.read(); if (b1 == -1) return null
        val masked = (b1 and 0x80) != 0
        var len = (b1 and 0x7F).toLong()
        when (len.toInt()) {
            126 -> len = (input.read().toLong() shl 8) or input.read().toLong()
            127 -> { len = 0; repeat(8) { len = (len shl 8) or input.read().toLong() } }
        }
        val mask = ByteArray(4)
        if (masked) repeat(4) { mask[it] = input.read().toByte() }
        val payload = ByteArray(len.toInt())
        var read = 0
        while (read < payload.size) {
            val r = input.read(payload, read, payload.size - read); if (r == -1) return null; read += r
        }
        if (masked) for (i in payload.indices) payload[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
        return if (opcode == 0x1) String(payload, Charsets.UTF_8) else ""
    }

    private fun send(out: OutputStream, text: String) {
        val data = text.toByteArray(Charsets.UTF_8)
        val header = ArrayList<Byte>()
        header.add(0x81.toByte()) // FIN + text
        when {
            data.size <= 125 -> header.add(data.size.toByte())
            data.size <= 65535 -> {
                header.add(126.toByte())
                header.add((data.size shr 8).toByte()); header.add(data.size.toByte())
            }
            else -> {
                header.add(127.toByte())
                for (i in 7 downTo 0) header.add((data.size.toLong() shr (8 * i)).toByte())
            }
        }
        synchronized(out) {
            out.write(header.toByteArray()); out.write(data); out.flush()
        }
    }

    private fun randomSession() = java.util.UUID.randomUUID().toString()
}
