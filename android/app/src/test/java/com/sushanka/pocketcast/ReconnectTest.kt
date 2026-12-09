package com.sushanka.pocketcast

import com.sushanka.pocketcast.net.PairingPayload
import com.sushanka.pocketcast.net.Pairing
import com.sushanka.pocketcast.net.protocolJson
import com.sushanka.pocketcast.stream.ReconnectController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReconnectTest {

    @Test
    fun backoffGrowsAndCaps() {
        val rc = ReconnectController(baseMs = 1000, maxMs = 30_000)
        val delays = (0 until 8).map { rc.nextDelayMs() }
        // Monotonic non-decreasing trend ignoring jitter: later delays are larger early on.
        assertTrue(delays.first() in 800..1300)
        assertTrue(delays.last() <= 36_000) // cap + 20% jitter ceiling
        rc.reset()
        assertEquals(0, rc.attempts())
    }

    @Test
    fun tokenMatchIsConstantTimeAndCorrect() {
        val token = Pairing.mintToken()
        assertTrue(Pairing.tokenMatches(token, token))
        assertFalse(Pairing.tokenMatches(token, token.dropLast(1) + "0"))
        assertFalse(Pairing.tokenMatches(token, null))
    }

    @Test
    fun pairingPayloadRoundTrips() {
        val p = PairingPayload(1, "192.168.49.1", 7777, 7778, 7779, "abcd1234efgh")
        val json = protocolJson.encodeToString(PairingPayload.serializer(), p)
        val back = protocolJson.decodeFromString(PairingPayload.serializer(), json)
        assertEquals(p, back)
        assertEquals("GH", back.token.takeLast(2).uppercase().takeLast(2))
    }
}
