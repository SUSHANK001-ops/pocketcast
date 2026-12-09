package com.sushanka.pocketcast.net

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

const val PROTOCOL_VERSION = 1

val protocolJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    isLenient = true
}

@Serializable
data class PairingPayload(
    val v: Int = PROTOCOL_VERSION,
    val ip: String,
    val ctrl: Int,
    val video: Int,
    val audio: Int,
    val token: String,
)

@Serializable
data class Rect(val x: Float, val y: Float, val w: Float, val h: Float)

@Serializable
data class SceneSource(
    val id: String,
    val kind: String,
    val rect: Rect,
    val crop: Rect? = null,
    val z: Int,
    val opacity: Float = 1f,
    val visible: Boolean = true,
    val props: JsonObject = JsonObject(emptyMap()),
)

@Serializable
data class Scene(
    val id: String,
    val name: String,
    val version: Long,
    val sources: List<SceneSource>,
)

/**
 * Control messages are parsed loosely: the `type` string drives handling and the
 * raw JSON object is kept for field access. This avoids a brittle sealed hierarchy
 * while still matching shared/schemas/control.schema.json.
 */
data class ControlEnvelope(val type: String, val obj: JsonObject) {
    fun str(key: String): String? = (obj[key] as? JsonPrimitive)?.contentOrNull
    fun int(key: String): Int? = (obj[key] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
    fun element(key: String): JsonElement? = obj[key]

    companion object {
        fun parse(text: String): ControlEnvelope? {
            val obj = runCatching { protocolJson.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
            val type = obj["type"]?.jsonPrimitive?.contentOrNull ?: return null
            return ControlEnvelope(type, obj)
        }
    }
}

object Messages {
    fun welcome(sessionId: String, videoPort: Int, audioPort: Int, serverVersion: String): String =
        """{"v":$PROTOCOL_VERSION,"type":"welcome","sessionId":"$sessionId","ports":{"video":$videoPort,"audio":$audioPort},"serverVersion":"$serverVersion"}"""

    fun error(code: String, message: String): String =
        """{"v":$PROTOCOL_VERSION,"type":"error","code":"$code","message":"$message"}"""

    fun pong(t: Long): String = """{"v":$PROTOCOL_VERSION,"type":"pong","t":$t}"""

    fun sceneUpdate(scene: Scene): String {
        val body = protocolJson.encodeToString(Scene.serializer(), scene)
        return """{"v":$PROTOCOL_VERSION,"type":"scene.update","scene":$body}"""
    }

    fun sceneSwitch(sceneId: String): String =
        """{"v":$PROTOCOL_VERSION,"type":"scene.switch","sceneId":"$sceneId"}"""
}
