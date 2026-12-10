package com.sushanka.pocketcast.net

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.SecureRandom

/**
 * The phone is the pairing SERVER. It mints a one-time token and exposes the
 * QR payload + a 6-digit short code (last 6 hex digits of the token).
 */
object Pairing {

    fun mintToken(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun shortCode(token: String): String = token.takeLast(6).uppercase()

    fun payload(ctrlPort: Int, videoPort: Int, audioPort: Int, token: String): PairingPayload =
        PairingPayload(PROTOCOL_VERSION, localIpv4() ?: "0.0.0.0", ctrlPort, videoPort, audioPort, token)

    fun payloadJson(p: PairingPayload): String = protocolJson.encodeToString(PairingPayload.serializer(), p)

    /** Prefer a USB-tether / Wi-Fi IPv4 address; USB tether interfaces are checked first. */
    fun localIpv4(): String? {
        val ifaces = runCatching { NetworkInterface.getNetworkInterfaces().toList() }.getOrNull() ?: return null
        val ordered = ifaces.sortedBy {
            when {
                it.name.startsWith("rndis") || it.name.startsWith("usb") -> 0
                it.name.startsWith("wlan") || it.name.startsWith("eth") -> 1
                else -> 2
            }
        }
        for (nif in ordered) {
            if (!nif.isUp || nif.isLoopback) continue
            for (addr in nif.inetAddresses) {
                if (addr is Inet4Address && !addr.isLoopbackAddress) return addr.hostAddress
            }
        }
        return null
    }

    fun qrBitmap(content: String, size: Int = 640): Bitmap {
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
        for (x in 0 until size) {
            for (y in 0 until size) {
                bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
            }
        }
        return bmp
    }

    /** Constant-time compare so token checks don't leak timing. */
    fun tokenMatches(expected: String, got: String?): Boolean {
        if (got == null || got.length != expected.length) return false
        var diff = 0
        for (i in expected.indices) diff = diff or (expected[i].code xor got[i].code)
        return diff == 0
    }
}
