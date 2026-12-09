package com.sushanka.pocketcast

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.sushanka.pocketcast.model.ConnType
import com.sushanka.pocketcast.model.Destination
import com.sushanka.pocketcast.model.DestinationRepository
import com.sushanka.pocketcast.model.LinkStats
import com.sushanka.pocketcast.model.SceneStore
import com.sushanka.pocketcast.model.StreamMode
import com.sushanka.pocketcast.model.ThermalInfo
import com.sushanka.pocketcast.net.ControlServer
import com.sushanka.pocketcast.net.MdnsAdvertiser
import com.sushanka.pocketcast.net.Messages
import com.sushanka.pocketcast.net.Pairing
import com.sushanka.pocketcast.net.PairingPayload
import com.sushanka.pocketcast.net.Scene
import com.sushanka.pocketcast.net.protocolJson
import com.sushanka.pocketcast.service.StreamingController
import com.sushanka.pocketcast.service.StreamingService
import com.sushanka.pocketcast.stream.ThermalGuard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.jsonObject

/** Ports are fixed defaults; the phone advertises them in the pairing payload. */
private const val CTRL_PORT = 7777
private const val VIDEO_PORT = 7778
private const val AUDIO_PORT = 7779

class StudioViewModel(app: Application) : AndroidViewModel(app) {
    val scenes = SceneStore()
    private val destRepo = DestinationRepository(app)
    private val mdns = MdnsAdvertiser(app)

    private val _token = MutableStateFlow(Pairing.mintToken())
    private val _pairing = MutableStateFlow<PairingPayload?>(null)
    val pairing: StateFlow<PairingPayload?> = _pairing

    private val _linkUp = MutableStateFlow(false)
    val linkUp: StateFlow<Boolean> = _linkUp

    private val _stats = MutableStateFlow(LinkStats())
    val stats: StateFlow<LinkStats> = _stats

    private val _thermal = MutableStateFlow(ThermalInfo())
    val thermal: StateFlow<ThermalInfo> = _thermal

    private val _mode = MutableStateFlow(StreamMode.RELAY)
    val mode: StateFlow<StreamMode> = _mode

    private val _destinations = MutableStateFlow(destRepo.load())
    val destinations: StateFlow<List<Destination>> = _destinations

    private var controlServer: ControlServer? = null
    private val thermalGuard = ThermalGuard(app)

    private val _streaming = MutableStateFlow(false)
    val streaming: StateFlow<Boolean> = _streaming

    init {
        thermalGuard.start { info, rec ->
            _thermal.value = info
            // Auto-protect: drop to RELAY and reduce encode params when hot.
            if (rec.suggestRelay && _mode.value == StreamMode.STUDIO) _mode.value = StreamMode.RELAY
            rec.fpsCap?.let { StreamingController.fps = minOf(StreamingController.fps, it) }
            StreamingController.bitrate = (StreamingController.bitrate * rec.bitrateScale).toInt().coerceAtLeast(1_000_000)
        }
    }

    /** Start the RELAY (or STUDIO) pipeline via the foreground service. */
    fun startStreaming() {
        StreamingController.configure(_destinations.value, _mode.value, VIDEO_PORT)
        StreamingService.start(getApplication())
        _streaming.value = true
    }

    fun stopStreaming() {
        StreamingService.stop(getApplication())
        _streaming.value = false
    }

    val shortCode: String get() = Pairing.shortCode(_token.value)
    fun qrContent(): String = _pairing.value?.let { Pairing.payloadJson(it) } ?: ""

    /** Start the pairing server + mDNS. Called from the onboarding/pairing screen. */
    fun startPairing() {
        val payload = Pairing.payload(CTRL_PORT, VIDEO_PORT, AUDIO_PORT, _token.value)
        _pairing.value = payload
        mdns.advertise(CTRL_PORT)

        controlServer = ControlServer(
            port = CTRL_PORT,
            token = _token.value,
            videoPort = VIDEO_PORT,
            audioPort = AUDIO_PORT,
            serverVersion = "0.1.0",
            onMessage = ::onControl,
        ).also { it.start() }
        _linkUp.value = true
        _stats.update { it.copy(connType = detectConnType()) }
    }

    private fun onControl(env: com.sushanka.pocketcast.net.ControlEnvelope, reply: (String) -> Unit) {
        when (env.type) {
            "scene.update" -> env.element("scene")?.let { el ->
                runCatching { protocolJson.decodeFromJsonElement(Scene.serializer(), el) }
                    .getOrNull()?.let { scenes.apply(it) }
            }
            "scene.switch" -> env.str("sceneId")?.let { scenes.switch(it) }
            "scene.list" -> {
                // Laptop asked for our scenes; echo current set.
                scenes.scenes.value.forEach { reply(Messages.sceneUpdate(it)) }
            }
            "source.list", "settings.update", "stats" -> { /* handled by streaming controller */ }
            else -> {}
        }
    }

    /** Broadcast a locally-edited scene back to the laptop (two-way sync). */
    fun editScene(scene: Scene): Scene {
        val stored = scenes.localEdit(scene)
        controlServer?.broadcast(Messages.sceneUpdate(stored))
        return stored
    }

    fun switchScene(sceneId: String) {
        scenes.switch(sceneId)
        controlServer?.broadcast(Messages.sceneSwitch(sceneId))
    }

    fun setMode(m: StreamMode) { _mode.value = m }

    fun saveDestination(d: Destination) {
        _destinations.update { list ->
            (if (list.any { it.id == d.id }) list.map { if (it.id == d.id) d else it } else list + d)
                .also { destRepo.save(it) }
        }
    }

    fun removeDestination(id: String) {
        _destinations.update { it.filterNot { d -> d.id == id }.also { l -> destRepo.save(l) } }
    }

    fun toggleDestination(id: String, enabled: Boolean) {
        _destinations.update { it.map { d -> if (d.id == id) d.copy(enabled = enabled) else d }.also { l -> destRepo.save(l) } }
    }

    fun updateThermal(info: ThermalInfo) { _thermal.value = info }
    fun updateStats(s: LinkStats) { _stats.value = s }

    private fun detectConnType(): ConnType {
        val ip = Pairing.localIpv4() ?: return ConnType.NONE
        return if (ip.startsWith("192.168.42.") || ip.startsWith("192.168.49.")) ConnType.USB else ConnType.WIFI
    }

    override fun onCleared() {
        controlServer?.stop()
        mdns.unregister()
        thermalGuard.stop()
        super.onCleared()
    }
}
