package com.sushanka.pocketcast.stream

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.sushanka.pocketcast.model.ThermalInfo

/**
 * Watches PowerManager thermal status and battery. When the phone gets hot it
 * recommends lowering fps/bitrate or dropping to RELAY, and surfaces the state
 * so the UI can warn. Callers apply the recommendation.
 */
class ThermalGuard(private val context: Context) {

    data class Recommendation(
        val suggestRelay: Boolean,
        val fpsCap: Int?,       // null = no change
        val bitrateScale: Float, // multiply target bitrate by this
        val warn: Boolean,
    )

    fun interface Listener { fun onThermal(info: ThermalInfo, rec: Recommendation) }

    private val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private var pmListener: PowerManager.OnThermalStatusChangedListener? = null

    fun start(listener: Listener) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val l = PowerManager.OnThermalStatusChangedListener { status ->
                listener.onThermal(info(status), recommend(status))
            }
            pmListener = l
            pm.addThermalStatusListener(l)
            // Emit the current state immediately.
            listener.onThermal(info(pm.currentThermalStatus), recommend(pm.currentThermalStatus))
        } else {
            listener.onThermal(info(PowerManager.THERMAL_STATUS_NONE), recommend(PowerManager.THERMAL_STATUS_NONE))
        }
    }

    fun stop() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            pmListener?.let { pm.removeThermalStatusListener(it) }
        }
        pmListener = null
    }

    private fun info(status: Int): ThermalInfo {
        val battery = batteryPct()
        return ThermalInfo(status = statusName(status), batteryPct = battery, temperatureC = batteryTempC())
    }

    private fun recommend(status: Int): Recommendation = when (status) {
        PowerManager.THERMAL_STATUS_NONE, PowerManager.THERMAL_STATUS_LIGHT ->
            Recommendation(false, null, 1.0f, false)
        PowerManager.THERMAL_STATUS_MODERATE ->
            Recommendation(false, 30, 0.8f, true)
        PowerManager.THERMAL_STATUS_SEVERE ->
            Recommendation(true, 30, 0.6f, true)
        else -> Recommendation(true, 30, 0.5f, true) // critical / emergency / shutdown
    }

    private fun statusName(status: Int) = when (status) {
        PowerManager.THERMAL_STATUS_NONE -> "none"
        PowerManager.THERMAL_STATUS_LIGHT -> "light"
        PowerManager.THERMAL_STATUS_MODERATE -> "moderate"
        PowerManager.THERMAL_STATUS_SEVERE -> "severe"
        PowerManager.THERMAL_STATUS_CRITICAL -> "critical"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "emergency"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "shutdown"
        else -> "unknown"
    }

    private fun batteryPct(): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    private fun batteryTempC(): Float {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        return tenths / 10f
    }
}
