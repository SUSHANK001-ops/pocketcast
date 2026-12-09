package com.sushanka.pocketcast.model

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject

/**
 * Stores destinations with stream keys encrypted at rest via Jetpack Security
 * (AES-256 over a Keystore-backed master key). Nothing is ever logged in clear.
 */
class DestinationRepository(context: Context) {
    private val prefs: SharedPreferences = run {
        val key = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "pocketcast_destinations",
            key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun load(): List<Destination> {
        val raw = prefs.getString("list", null) ?: return emptyList()
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Destination(
                id = o.getString("id"),
                name = o.getString("name"),
                url = o.getString("url"),
                streamKey = o.getString("streamKey"),
                enabled = o.optBoolean("enabled", true),
            )
        }
    }

    fun save(list: List<Destination>) {
        val arr = JSONArray()
        list.forEach { d ->
            arr.put(JSONObject().apply {
                put("id", d.id); put("name", d.name); put("url", d.url)
                put("streamKey", d.streamKey); put("enabled", d.enabled)
            })
        }
        prefs.edit().putString("list", arr.toString()).apply()
    }
}
