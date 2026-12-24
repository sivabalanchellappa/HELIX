package com.tcprivatelimited.hitlerai.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.tcprivatelimited.hitlerai.data.model.AgentVoiceSelection
import com.tcprivatelimited.hitlerai.data.model.AiVoicePreset
import com.tcprivatelimited.hitlerai.data.model.DictationLanguageOption
import com.tcprivatelimited.hitlerai.data.model.VoiceGender
import com.tcprivatelimited.hitlerai.data.model.VoiceLanguageOption
import com.tcprivatelimited.hitlerai.data.model.VoiceRegion
import com.tcprivatelimited.hitlerai.data.model.VoiceSpeedOption
import com.tcprivatelimited.hitlerai.data.model.VoiceStyleMode
import com.tcprivatelimited.hitlerai.data.model.WorkspaceCatalog
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Manages foreground TTS playback, customizable voice presets, one-shot dictation,
 * and Live Voice conversation turns, while delegating continuous background wake-word
 * listening to [WakeWordForegroundService] with zero microphone contention.
 */
class VoiceAssistantController(
    private val context: Context,
    private val onDictationResult: (String) -> Unit,
    private val onVoiceConversationInput: (String) -> Unit = {},
    private val onWakeCommand: (agentName: String, command: String) -> Unit,
    private val onCouncilWakeCommand: (command: String?) -> Unit,
    private val onAgentCalled: (agentName: String) -> Unit,
    private val onStatusMessage: (String) -> Unit,
    private val onWakeStateChanged: (Boolean) -> Unit,
    private val onListeningStateChanged: (Boolean) -> Unit = {},
    private val onSpeakingStateChanged: (Boolean) -> Unit = {},
    private val onVoiceAmplitudeChanged: (Float) -> Unit = {},
    private val onWakePhaseChanged: (String?) -> Unit = {}
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val voiceIndexExecutor = Executors.newSingleThreadExecutor()

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null

    @Volatile
    private var ttsReady = false
    @Volatile
    private var ttsInitializing = false
    @Volatile
    private var destroyed = false
    @Volatile
    private var isSpeaking = false

    private var liveVoiceMode = false
    private var continuousLiveConversation = false
    private var singleShotMode = false
    private var pendingCommandAgent: String? = null
    private var pendingCouncilCommand = false

    @Volatile
    private var agentVoiceSelections: Map<String, AgentVoiceSelection> = emptyMap()

    @Volatile
    private var voiceStyleMode: VoiceStyleMode = VoiceStyleMode.GLASSY
    @Volatile
    private var voiceLanguageOption: VoiceLanguageOption = VoiceLanguageOption.ENGLISH_INDIA
    @Volatile
    private var voiceSpeedOption: VoiceSpeedOption = VoiceSpeedOption.NORMAL
    @Volatile
    private var dictationLanguageOption: DictationLanguageOption = DictationLanguageOption.AUTO

    @Volatile
    private var voicesByLocaleAndGender: Map<String, List<Voice>> = emptyMap()
    @Volatile
    private var maleVoices: List<Voice> = emptyList()
    @Volatile
    private var femaleVoices: List<Voice> = emptyList()

    @Volatile
    private var pendingUtterance: QueuedUtterance? = null

    private var activeUtteranceId: String? = null
    private var afterSpeechCallback: (() -> Unit)? = null
    private var restartRunnable: Runnable? = null
    private var afterSpeechFallbackRunnable: Runnable? = null

    private data class QueuedUtterance(
        val agentName: String,
        val text: String,
        val customPreset: AiVoicePreset? = null,
        val pitchOffset: Float = 0f,
        val rateOffset: Float = 0f,
        val onFinished: (() -> Unit)? = null
    )

    // TextToSpeech is initialized lazily off the main thread on first speak/preview so
    // MainActivity startup and SurfaceSyncGroup transactions never stall on Binder IPC.

    fun updateVoiceSelections(selections: Map<String, AgentVoiceSelection>) {
        agentVoiceSelections = selections
    }

    fun updateVoiceDictationSettings(
        style: VoiceStyleMode,
        language: VoiceLanguageOption,
        speed: VoiceSpeedOption,
        dictationLanguage: DictationLanguageOption
    ) {
        voiceStyleMode = style
        voiceLanguageOption = language
        voiceSpeedOption = speed
        dictationLanguageOption = dictationLanguage
    }

    fun previewVoiceStyleMode(
        style: VoiceStyleMode,
        language: VoiceLanguageOption,
        speed: VoiceSpeedOption
    ) {
        voiceStyleMode = style
        voiceLanguageOption = language
        voiceSpeedOption = speed
        val matchingPreset = WorkspaceCatalog.voicePresets.firstOrNull { it.region == language.region }
            ?: WorkspaceCatalog.voicePresets.first()
        val sampleText = when (language) {
            VoiceLanguageOption.HINDI -> "Namaste Boss, ${style.displayName} voice mode active hai. How can I help you?"
            else -> "How can I help you Boss? You are listening to ${style.displayName} voice mode."
        }
        speakInternal(
            QueuedUtterance(
                agentName = "Jarvis",
                text = sampleText,
                customPreset = matchingPreset,
                pitchOffset = 0f,
                rateOffset = 0f,
                onFinished = null
            )
        )
    }

    private fun ensureTtsInitialized() {
        if (destroyed || tts != null || ttsInitializing) return
        ttsInitializing = true
        voiceIndexExecutor.execute {
            if (destroyed || tts != null) {
                ttsInitializing = false
                return@execute
            }
            try {
                tts = TextToSpeech(context.applicationContext) { status ->
                    ttsInitializing = false
                    if (destroyed) return@TextToSpeech
                    if (status == TextToSpeech.SUCCESS) {
                        voiceIndexExecutor.execute {
                            if (destroyed) return@execute
                            try {
                                tts?.language = Locale.US
                                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                    override fun onStart(utteranceId: String?) {
                                        mainHandler.post {
                                            isSpeaking = true
                                            onSpeakingStateChanged(true)
                                        }
                                    }

                                    override fun onDone(utteranceId: String?) {
                                        mainHandler.post { handleSpeechFinished(utteranceId) }
                                    }

                                    @Deprecated("Deprecated in Java")
                                    override fun onError(utteranceId: String?) {
                                        mainHandler.post { handleSpeechFinished(utteranceId) }
                                    }

                                    override fun onError(utteranceId: String?, errorCode: Int) {
                                        mainHandler.post { handleSpeechFinished(utteranceId) }
                                    }
                                })
                                ttsReady = true
                                indexDeviceVoices()
                                val queued = pendingUtterance
                                pendingUtterance = null
                                if (queued != null && !destroyed) {
                                    executeUtterance(queued)
                                }
                            } catch (_: Exception) {
                                ttsReady = false
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                ttsInitializing = false
            }
        }
    }

    private fun handleSpeechFinished(utteranceId: String?) {
        if (utteranceId != null && activeUtteranceId != null && utteranceId != activeUtteranceId) {
            return
        }
        cancelAfterSpeechFallback()
        isSpeaking = false
        onSpeakingStateChanged(false)
        val callback = afterSpeechCallback
        afterSpeechCallback = null
        activeUtteranceId = null

        if (callback != null) {
            callback.invoke()
            return
        }

        if (!destroyed && continuousLiveConversation) {
            scheduleListeningRestart(400L)
        } else if (!destroyed) {
            // Release mic back to background wake-word service if active
            WakeWordForegroundService.resumeMic(context)
        }
    }

    private fun indexDeviceVoices() {
        val allVoices = try {
            tts?.voices?.toList().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        if (allVoices.isEmpty()) return

        val femaleHints = listOf(
            "female", "woman", "sfg", "sfb", "tpf", "iol", "iob", "gba", "gbc", "fis",
            "en-us-x-sfg", "en-us-x-tpc", "en-us-x-iob", "en-gb-x-gba", "en-gb-x-rjs",
            "en-in-x-ena", "en-in-x-enc", "en-au-x-afa", "hi-in-x-hia", "hi-in-x-hic",
            "samantha", "victoria", "karen", "moira", "tessa", "lekha", "heera", "kalpana"
        )
        val maleHints = listOf(
            "male", "man", "sfd", "tpd", "iom", "iog", "gbb", "gbd",
            "en-us-x-tpd", "en-us-x-iom", "en-us-x-iog", "en-gb-x-gbb", "en-gb-x-gbd",
            "en-in-x-end", "en-in-x-ene", "en-au-x-afb", "hi-in-x-hid", "hi-in-x-hie",
            "daniel", "alex", "fred", "oliver", "arthur", "rishi", "hemant"
        )

        fun classifyGender(voice: Voice): VoiceGender? {
            val lower = voice.name.lowercase(Locale.US)
            val features = try {
                voice.features?.joinToString(" ")?.lowercase(Locale.US).orEmpty()
            } catch (_: Exception) {
                ""
            }
            val combined = "$lower $features"
            return when {
                femaleHints.any { combined.contains(it) } -> VoiceGender.FEMALE
                maleHints.any { combined.contains(it) } -> VoiceGender.MALE
                else -> null
            }
        }

        val sorted = allVoices.sortedWith(
            compareBy<Voice> { it.isNetworkConnectionRequired }.thenBy { it.name }
        )

        val buckets = mutableMapOf<String, MutableList<Voice>>()
        val enMale = mutableListOf<Voice>()
        val enFemale = mutableListOf<Voice>()
        val enUnclassified = mutableListOf<Voice>()

        sorted.forEach { voice ->
            val lang = voice.locale.language.lowercase(Locale.US)
            val country = voice.locale.country.lowercase(Locale.US)
            val tag = if (country.isNotBlank()) "$lang-$country" else lang
            val gender = classifyGender(voice)

            if (gender != null) {
                buckets.getOrPut("${tag}_${gender.name}") { mutableListOf() }.add(voice)
                buckets.getOrPut("${lang}_${gender.name}") { mutableListOf() }.add(voice)
            }
            buckets.getOrPut(tag) { mutableListOf() }.add(voice)
            buckets.getOrPut(lang) { mutableListOf() }.add(voice)

            if (lang == "en") {
                when (gender) {
                    VoiceGender.MALE -> enMale.add(voice)
                    VoiceGender.FEMALE -> enFemale.add(voice)
                    null -> enUnclassified.add(voice)
                }
            }
        }

        voicesByLocaleAndGender = buckets.mapValues { it.value.distinctBy { v -> v.name } }
        maleVoices = (enMale + enUnclassified).distinctBy { it.name }
        femaleVoices = (enFemale + enUnclassified.reversed()).distinctBy { it.name }
    }

    fun isAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context))

    fun startOneShotDictation() {
        if (!isAvailable()) {
            onStatusMessage("Speech recognition is not available on this device.")
            return
        }
        cancelPendingRestart()
        stopSpeaking()
        WakeWordForegroundService.pauseMic(context)
        liveVoiceMode = false
        continuousLiveConversation = false
        singleShotMode = true
        pendingCommandAgent = null
        pendingCouncilCommand = false
        startListeningInternal()
    }

    fun startLiveVoiceTurn(continuous: Boolean = true) {
        if (!isAvailable()) {
            onStatusMessage("Speech recognition is not available on this device.")
            return
        }
        cancelPendingRestart()
        stopSpeaking()
        WakeWordForegroundService.pauseMic(context)
        liveVoiceMode = true
        continuousLiveConversation = continuous
        singleShotMode = false
        pendingCommandAgent = null
        pendingCouncilCommand = false
        startListeningInternal()
    }

    fun stopLiveVoiceListening(resumeBackgroundWake: Boolean = true) {
        liveVoiceMode = false
        continuousLiveConversation = false
        singleShotMode = false
        pendingCommandAgent = null
        pendingCouncilCommand = false
        cancelPendingRestart()
        stopRecognizer()
        onListeningStateChanged(false)
        onVoiceAmplitudeChanged(0f)
        if (resumeBackgroundWake) {
            WakeWordForegroundService.resumeMic(context)
        }
    }

    /**
     * Starts or stops [WakeWordForegroundService] for invisible background wake-word detection
     * of 'AgentX', 'Mobius', 'Helix', 'Ultron', 'Vision', 'Jarvis', 'Friday', and 'Edith'.
     */
    fun setWakeListening(enabled: Boolean) {
        if (!isAvailable()) {
            onStatusMessage("Speech recognition is not supported on this device.")
            onWakeStateChanged(false)
            onWakePhaseChanged(null)
            return
        }
        if (enabled) {
            stopLiveVoiceListening(resumeBackgroundWake = false)
            val started = WakeWordForegroundService.start(context)
            if (started) {
                WakeWordEventBus.setServiceRunning(true)
                onWakeStateChanged(true)
                onStatusMessage("Wake words ready — say AgentX, Mobius, Helix, Ultron, Vision, Jarvis, Friday or Edith.")
            } else {
                WakeWordEventBus.setServiceRunning(false)
                onWakeStateChanged(false)
                onStatusMessage("Could not start background wake service.")
            }
        } else {
            WakeWordForegroundService.stop(context)
            onWakeStateChanged(false)
            onWakePhaseChanged(null)
            onStatusMessage("Background wake word turned off.")
        }
    }

    fun previewVoicePreset(
        preset: AiVoicePreset,
        pitchOffset: Float = 0f,
        rateOffset: Float = 0f,
        agentName: String = "Boss"
    ) {
        val sampleText = when (preset.region) {
            VoiceRegion.HINDI -> "Namaste Boss, main ${preset.name} hoon. How can I help you Boss?"
            else -> "How can I help you Boss? This is ${preset.name}."
        }
        speakInternal(
            QueuedUtterance(
                agentName = agentName,
                text = sampleText,
                customPreset = preset,
                pitchOffset = pitchOffset,
                rateOffset = rateOffset,
                onFinished = null
            )
        )
    }

    fun speakAsAgent(
        agentName: String,
        text: String,
        onFinished: (() -> Unit)? = null
    ) {
        if (text.isBlank()) {
            onFinished?.invoke()
            return
        }
        speakInternal(
            QueuedUtterance(
                agentName = agentName,
                text = text,
                onFinished = onFinished
            )
        )
    }

    private fun speakInternal(utterance: QueuedUtterance) {
        val cleanText = utterance.text
            .replace(Regex("[*#`_]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(550)
        if (cleanText.isBlank()) {
            utterance.onFinished?.invoke()
            return
        }

        mainHandler.post {
            cancelPendingRestart()
            stopRecognizer()
            WakeWordForegroundService.pauseMic(context)
            onListeningStateChanged(false)
            onVoiceAmplitudeChanged(0f)

            if (!ttsReady) {
                pendingUtterance = utterance.copy(text = cleanText)
                ensureTtsInitialized()
                return@post
            }
            executeUtterance(utterance.copy(text = cleanText))
        }
    }

    private fun executeUtterance(utterance: QueuedUtterance) {
        val engine = tts ?: run {
            mainHandler.post { utterance.onFinished?.invoke() }
            return
        }

        val normalizedKey = when {
            utterance.agentName.equals("Helix", ignoreCase = true) ||
                utterance.agentName.equals("Council", ignoreCase = true) -> "Head"
            else -> WorkspaceCatalog.specialistByName(utterance.agentName)?.name ?: "Head"
        }

        val selection = agentVoiceSelections[normalizedKey]
        val preset = utterance.customPreset ?: WorkspaceCatalog.voicePresetById(
            selection?.voiceId ?: WorkspaceCatalog.defaultVoicePresetIdForAgent(normalizedKey)
        )
        val pitchOffset = if (utterance.customPreset != null) utterance.pitchOffset else (selection?.pitchOffset ?: 0f)
        val rateOffset = if (utterance.customPreset != null) utterance.rateOffset else (selection?.rateOffset ?: 0f)

        val utteranceId = "hitler_ai_${normalizedKey.lowercase()}_${System.nanoTime()}"
        mainHandler.post {
            activeUtteranceId = utteranceId
            afterSpeechCallback = utterance.onFinished
            isSpeaking = true
            onSpeakingStateChanged(true)
            val estimatedDurationMs = ((utterance.text.length * 75L) + 2600L).coerceIn(3200L, 14000L)
            scheduleAfterSpeechFallback(utteranceId, estimatedDurationMs)
        }

        voiceIndexExecutor.execute {
            if (destroyed) return@execute
            try {
                applyVoicePresetToEngine(engine, preset, pitchOffset, rateOffset)
                val result = engine.speak(utterance.text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
                if (result == TextToSpeech.ERROR) {
                    mainHandler.post { handleSpeechFinished(utteranceId) }
                }
            } catch (_: Exception) {
                mainHandler.post { handleSpeechFinished(utteranceId) }
            }
        }
    }

    private fun applyVoicePresetToEngine(
        engine: TextToSpeech,
        preset: AiVoicePreset,
        pitchOffset: Float,
        rateOffset: Float
    ) {
        val localeTag = preset.region.localeTag.lowercase(Locale.US)
        val langCode = localeTag.substringBefore("-")
        val genderKey = preset.gender.name

        val candidatePool = voicesByLocaleAndGender["${localeTag}_$genderKey"]
            ?.takeIf { it.isNotEmpty() }
            ?: voicesByLocaleAndGender[localeTag]?.takeIf { it.isNotEmpty() }
            ?: voicesByLocaleAndGender["${langCode}_$genderKey"]?.takeIf { it.isNotEmpty() }
            ?: if (preset.gender == VoiceGender.MALE) maleVoices else femaleVoices

        var voiceApplied = false
        if (candidatePool.isNotEmpty()) {
            val chosen = candidatePool[preset.slotIndex % candidatePool.size]
            try {
                if (engine.setVoice(chosen) == TextToSpeech.SUCCESS) {
                    voiceApplied = true
                }
            } catch (_: Exception) {
                voiceApplied = false
            }
        }

        if (!voiceApplied) {
            try {
                engine.language = Locale.forLanguageTag(preset.region.localeTag)
            } catch (_: Exception) {
                engine.language = Locale.US
            }
        }

        val finalPitch = (preset.basePitch + pitchOffset + voiceStyleMode.pitchDelta).coerceIn(0.55f, 1.65f)
        val finalRate = ((preset.baseRate + rateOffset + voiceStyleMode.rateDelta) * voiceSpeedOption.multiplier)
            .coerceIn(0.65f, 1.65f)
        engine.setPitch(finalPitch)
        engine.setSpeechRate(finalRate)
    }

    fun greetAsAgent(agentName: String, onFinished: (() -> Unit)? = null) {
        speakAsAgent(agentName, "How can I help you Boss?", onFinished)
    }

    fun greetCouncilActivated(onFinished: (() -> Unit)? = null) {
        speakAsAgent("Head", "AI Council activated. How can I help you Boss?", onFinished)
    }

    fun stopSpeaking() {
        cancelAfterSpeechFallback()
        afterSpeechCallback = null
        activeUtteranceId = null
        isSpeaking = false
        try {
            tts?.stop()
        } catch (_: Exception) {
            // Ignore cleanup errors
        }
        onSpeakingStateChanged(false)
        if (!liveVoiceMode && !singleShotMode) {
            WakeWordForegroundService.resumeMic(context)
        }
    }

    private fun startListeningInternal() {
        mainHandler.post {
            if (destroyed || isSpeaking) return@post
            cancelPendingRestart()
            stopRecognizer()

            val recognizer = try {
                SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
            } catch (_: Exception) {
                onStatusMessage("Voice recognizer unavailable.")
                return@post
            }
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onListeningStateChanged(true)
                }

                override fun onBeginningOfSpeech() {
                    onListeningStateChanged(true)
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    onVoiceAmplitudeChanged(normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    onListeningStateChanged(false)
                    onVoiceAmplitudeChanged(0f)
                }

                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit

                override fun onError(error: Int) {
                    onListeningStateChanged(false)
                    onVoiceAmplitudeChanged(0f)

                    if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        liveVoiceMode = false
                        continuousLiveConversation = false
                        singleShotMode = false
                        onStatusMessage("Microphone permission is required for voice features.")
                        return
                    }

                    if (liveVoiceMode) {
                        liveVoiceMode = false
                        if (continuousLiveConversation &&
                            (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                        ) {
                            scheduleListeningRestart(600L)
                        } else if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                            continuousLiveConversation = false
                            WakeWordForegroundService.resumeMic(context)
                            onStatusMessage("Could not hear speech. Tap the mic to talk again.")
                        }
                        return
                    }

                    if (singleShotMode) {
                        singleShotMode = false
                        if (error != SpeechRecognizer.ERROR_CLIENT) {
                            onStatusMessage("Could not hear speech. Please try again.")
                        }
                        WakeWordForegroundService.resumeMic(context)
                    }
                }

                override fun onResults(results: Bundle?) {
                    onListeningStateChanged(false)
                    onVoiceAmplitudeChanged(0f)

                    val matches = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        .orEmpty()
                    val phrase = matches.firstOrNull().orEmpty()

                    if (liveVoiceMode) {
                        liveVoiceMode = false
                        if (phrase.isNotEmpty()) {
                            handleDirectSpokenPhrase(matches, submitDirectly = true)
                        } else if (continuousLiveConversation && !isSpeaking) {
                            scheduleListeningRestart(550L)
                        }
                        return
                    }

                    if (singleShotMode) {
                        singleShotMode = false
                        if (phrase.isNotEmpty()) {
                            handleDirectSpokenPhrase(matches, submitDirectly = false)
                        }
                        WakeWordForegroundService.resumeMic(context)
                        return
                    }

                    if (pendingCouncilCommand) {
                        pendingCouncilCommand = false
                        if (phrase.isNotEmpty()) {
                            onCouncilWakeCommand(phrase)
                        }
                        return
                    }

                    val activePending = pendingCommandAgent
                    if (activePending != null) {
                        pendingCommandAgent = null
                        if (phrase.isNotEmpty()) {
                            onWakeCommand(activePending, phrase)
                        }
                    }
                }
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.applicationContext.packageName)
                val langTag = dictationLanguageOption.localeTag ?: Locale.getDefault().toLanguageTag()
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            }
            try {
                recognizer.startListening(intent)
            } catch (_: Exception) {
                onListeningStateChanged(false)
                WakeWordForegroundService.resumeMic(context)
                onStatusMessage("Voice input could not start.")
            }
        }
    }

    private fun handleDirectSpokenPhrase(candidates: List<String>, submitDirectly: Boolean) {
        val detected = WakeWordDetector.detect(candidates)
        if (detected != null) {
            if (detected.isCouncil) {
                if (detected.inlineCommand.isNotEmpty()) {
                    onCouncilWakeCommand(detected.inlineCommand)
                } else {
                    onCouncilWakeCommand(null)
                    greetCouncilActivated {
                        if (!destroyed && continuousLiveConversation) {
                            pendingCouncilCommand = true
                            scheduleListeningRestart(250L)
                        } else {
                            WakeWordForegroundService.resumeMic(context)
                        }
                    }
                }
                return
            }

            if (detected.inlineCommand.isNotEmpty()) {
                onWakeCommand(detected.agentName, detected.inlineCommand)
            } else {
                onAgentCalled(detected.agentName)
                greetAsAgent(detected.agentName) {
                    if (!destroyed && continuousLiveConversation) {
                        pendingCommandAgent = detected.agentName
                        scheduleListeningRestart(250L)
                    } else {
                        WakeWordForegroundService.resumeMic(context)
                    }
                }
            }
            return
        }

        val phrase = candidates.firstOrNull().orEmpty()
        if (phrase.isEmpty()) return

        if (submitDirectly) {
            onVoiceConversationInput(phrase)
        } else {
            onDictationResult(phrase)
        }
    }

    private fun scheduleListeningRestart(delayMs: Long) {
        cancelPendingRestart()
        val runnable = Runnable {
            if (destroyed || isSpeaking) return@Runnable
            if (continuousLiveConversation) {
                liveVoiceMode = true
                startListeningInternal()
            }
        }
        restartRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun cancelPendingRestart() {
        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        restartRunnable = null
    }

    private fun scheduleAfterSpeechFallback(utteranceId: String, delayMs: Long) {
        cancelAfterSpeechFallback()
        val runnable = Runnable {
            if (activeUtteranceId == utteranceId) {
                handleSpeechFinished(utteranceId)
            }
        }
        afterSpeechFallbackRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun cancelAfterSpeechFallback() {
        afterSpeechFallbackRunnable?.let { mainHandler.removeCallbacks(it) }
        afterSpeechFallbackRunnable = null
    }

    private fun stopRecognizer() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
            // Ignore cleanup errors
        }
        speechRecognizer = null
    }

    fun destroy() {
        destroyed = true
        liveVoiceMode = false
        continuousLiveConversation = false
        cancelPendingRestart()
        cancelAfterSpeechFallback()
        mainHandler.removeCallbacksAndMessages(null)
        voiceIndexExecutor.shutdownNow()
        stopRecognizer()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
            // Ignore cleanup errors
        }
        tts = null
        // Note: Intentionally do NOT stop WakeWordForegroundService here so background listening persists when app minimizes!
    }
}
