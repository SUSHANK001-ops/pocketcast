package com.sushanka.pocketcast.stream

import kotlin.math.min
import kotlin.math.pow

/**
 * Exponential backoff for the laptop link and each destination.
 * base * 2^attempt, capped, with ±20% jitter. Reset on success.
 */
class ReconnectController(
    private val baseMs: Long = 1000,
    private val maxMs: Long = 30_000,
) {
    private var attempt = 0

    fun nextDelayMs(): Long {
        val raw = (baseMs * 2.0.pow(attempt)).toLong()
        val capped = min(raw, maxMs)
        attempt++
        val jitter = (capped * 0.2 * (Math.random() * 2 - 1)).toLong()
        return (capped + jitter).coerceAtLeast(baseMs)
    }

    fun reset() { attempt = 0 }
    fun attempts() = attempt
}
