package com.tcprivatelimited.hitlerai.voice

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class WakeTriggerEvent(
    val id: Long = System.nanoTime(),
    val agentName: String,
    val isCouncil: Boolean,
    val command: String? = null,
    val alreadyGreeted: Boolean = false
)

enum class WakeOverlayPhase {
    HIDDEN,
    GREETING,
    LISTENING_COMMAND,
    EXECUTING
}

data class WakeOverlayState(
    val phase: WakeOverlayPhase = WakeOverlayPhase.HIDDEN,
    val agentName: String = "HELIX",
    val isCouncil: Boolean = false,
    val liveTranscript: String = "",
    val statusLine: String = ""
) {
    val isVisible: Boolean
        get() = phase != WakeOverlayPhase.HIDDEN
}

/**
 * Process-wide reactive bridge between [WakeWordForegroundService] and the Compose UI layer.
 * Keeps background wake listening completely invisible during idle standby, and surfaces the
 * ambient edge-glow assistant overlay only when a wake word is actively triggered.
 */
object WakeWordEventBus {

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _voiceAmplitude = MutableStateFlow(0f)
    val voiceAmplitude: StateFlow<Float> = _voiceAmplitude.asStateFlow()

    private val _phaseText = MutableStateFlow<String?>(null)
    val phaseText: StateFlow<String?> = _phaseText.asStateFlow()

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    private val _pendingTrigger = MutableStateFlow<WakeTriggerEvent?>(null)
    val pendingTrigger: StateFlow<WakeTriggerEvent?> = _pendingTrigger.asStateFlow()

    private val _overlayState = MutableStateFlow(WakeOverlayState())
    val overlayState: StateFlow<WakeOverlayState> = _overlayState.asStateFlow()

    @Volatile
    private var lastDispatchedTriggerId: Long = -1L

    fun setServiceRunning(running: Boolean) {
        _isServiceRunning.value = running
        if (!running) {
            _isListening.value = false
            _isSpeaking.value = false
            _voiceAmplitude.value = 0f
            _phaseText.value = null
            _overlayState.value = WakeOverlayState()
        }
    }

    fun setListening(listening: Boolean) {
        _isListening.value = listening
        if (!listening) {
            _voiceAmplitude.value = 0f
        }
    }

    fun setSpeaking(speaking: Boolean) {
        _isSpeaking.value = speaking
    }

    fun setVoiceAmplitude(amplitude: Float) {
        _voiceAmplitude.value = amplitude.coerceIn(0f, 1f)
    }

    fun setPhaseText(phase: String?) {
        _phaseText.value = phase
    }

    fun showOverlay(
        phase: WakeOverlayPhase,
        agentName: String,
        isCouncil: Boolean,
        liveTranscript: String = "",
        statusLine: String = ""
    ) {
        _overlayState.value = WakeOverlayState(
            phase = phase,
            agentName = agentName,
            isCouncil = isCouncil,
            liveTranscript = liveTranscript,
            statusLine = statusLine
        )
    }

    fun updateOverlayTranscript(transcript: String) {
        val current = _overlayState.value
        if (current.isVisible) {
            _overlayState.value = current.copy(liveTranscript = transcript)
        }
    }

    fun hideOverlay() {
        _overlayState.value = WakeOverlayState(phase = WakeOverlayPhase.HIDDEN)
    }

    fun postStatusToast(message: String?) {
        _statusToast.value = message
    }

    fun consumeStatusToast() {
        _statusToast.value = null
    }

    fun emitTrigger(event: WakeTriggerEvent) {
        if (event.id == lastDispatchedTriggerId) return
        lastDispatchedTriggerId = event.id
        _pendingTrigger.value = event
    }

    fun consumeTrigger(eventId: Long) {
        if (_pendingTrigger.value?.id == eventId) {
            _pendingTrigger.value = null
        }
    }
}
