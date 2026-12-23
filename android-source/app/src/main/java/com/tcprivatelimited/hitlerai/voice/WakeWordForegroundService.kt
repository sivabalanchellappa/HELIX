package com.tcprivatelimited.hitlerai.voice

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.tcprivatelimited.hitlerai.MainActivity
import com.tcprivatelimited.hitlerai.R
import com.tcprivatelimited.hitlerai.data.local.WorkspacePreferences
import com.tcprivatelimited.hitlerai.data.model.AgentVoiceSelection
import com.tcprivatelimited.hitlerai.data.model.AiVoicePreset
import com.tcprivatelimited.hitlerai.data.model.VoiceGender
import com.tcprivatelimited.hitlerai.data.model.WorkspaceCatalog
import java.util.Locale
import java.util.concurrent.Executors

private const val SERVICE_TAG = "WakeWordService"

/**
 * Invisible, resilient background foreground microphone service using Android's [SpeechRecognizer]
 * (preferring on-device recognition on Android 12+ with automatic standard fallback) to listen
 * silently for: 'AgentX', 'Mobius', 'AgentX', 'Mobius', 'Hitler', 'Vision', 'Ultron', 'Jarvis', 'Friday', and 'Edith'.
 *
 * Reliability improvements:
 * - Reuses the SpeechRecognizer instance across normal cycles instead of thrashing destroy/create.
 * - Passes EXTRA_CALLING_PACKAGE, EXTRA_MAX_RESULTS=5, and generous silence windows.
 * - Includes a 15s listening watchdog to self-heal if the platform recognizer silently stalls.
 * - Uses IMPORTANCE_MIN silent ongoing notification (Android 14+ foregroundServiceType="microphone"
 *   compliant) and stays completely invisible in the UI until a wake word actually triggers.
 */
class WakeWordForegroundService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val voiceIndexExecutor = Executors.newSingleThreadExecutor()
    private lateinit var preferences: WorkspacePreferences

    private var speechRecognizer: SpeechRecognizer? = null
    private var recognizerListenerAttached = false
    private var preferOnDeviceRecognizer = true
    private var tts: TextToSpeech? = null

    @Volatile
    private var ttsReady = false
    @Volatile
    private var isDestroyed = false
    @Volatile
    private var isSpeaking = false
    @Volatile
    private var micPausedByUi = false

    private var pendingCommandAgent: String? = null
    private var pendingCouncilCommand = false
    private var partialWakeHandled = false
    private var consecutiveErrors = 0
    private var isRecognizerActive = false

    @Volatile
    private var voicesByLocaleAndGender: Map<String, List<Voice>> = emptyMap()
    @Volatile
    private var maleVoices: List<Voice> = emptyList()
    @Volatile
    private var femaleVoices: List<Voice> = emptyList()

    private var activeUtteranceId: String? = null
    private var afterSpeechCallback: (() -> Unit)? = null
    private var restartRunnable: Runnable? = null
    private var partialCommitRunnable: Runnable? = null
    private var afterSpeechFallbackRunnable: Runnable? = null
    private var watchdogRunnable: Runnable? = null
    private var hideOverlayRunnable: Runnable? = null

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            consecutiveErrors = 0
            isRecognizerActive = true
            WakeWordEventBus.setListening(true)
            updateActivePhaseLabel()
            scheduleListeningWatchdog()
        }

        override fun onBeginningOfSpeech() {
            isRecognizerActive = true
            WakeWordEventBus.setListening(true)
            scheduleListeningWatchdog()
        }

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            WakeWordEventBus.setVoiceAmplitude(normalized)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            WakeWordEventBus.setListening(false)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (isDestroyed || micPausedByUi) return
            val partials = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            if (partials.isEmpty()) return

            // If we are actively listening to Boss's follow-up command, stream transcript live into the ambient overlay
            if (pendingCommandAgent != null || pendingCouncilCommand) {
                WakeWordEventBus.updateOverlayTranscript(partials.first())
                scheduleListeningWatchdog()
                return
            }

            if (partialWakeHandled) return

            val match = WakeWordDetector.detect(partials) ?: return

            // Wait 650ms so single-breath commands ("Hey Jarvis open YouTube play sad song")
            // complete cleanly, while solo triggers ("Jarvis") react briskly.
            cancelPartialCommit()
            val runnable = Runnable {
                if (isDestroyed || micPausedByUi || partialWakeHandled) return@Runnable
                partialWakeHandled = true
                cancelListeningWatchdog()
                cancelRecognizerSession()
                WakeWordEventBus.setListening(false)
                handleWakeTrigger(match)
            }
            partialCommitRunnable = runnable
            mainHandler.postDelayed(runnable, 650L)
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        override fun onError(error: Int) {
            isRecognizerActive = false
            cancelPartialCommit()
            cancelListeningWatchdog()
            WakeWordEventBus.setListening(false)

            if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                WakeWordEventBus.postStatusToast("Microphone permission revoked. Background wake stopped.")
                stopServiceGracefully()
                return
            }

            // If on-device recognizer isn't supported for this locale/device, seamlessly switch to standard recognizer
            val isOnDeviceUnsupported = preferOnDeviceRecognizer && (
                error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                    error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
                    error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED ||
                    error == SpeechRecognizer.ERROR_CLIENT
                )
            if (isOnDeviceUnsupported) {
                Log.i(SERVICE_TAG, "Falling back from on-device to standard SpeechRecognizer (error=$error)")
                preferOnDeviceRecognizer = false
                destroyRecognizer()
            }

            val isHardError = error == SpeechRecognizer.ERROR_CLIENT ||
                error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                error == SpeechRecognizer.ERROR_SERVER ||
                error == SpeechRecognizer.ERROR_AUDIO ||
                error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED

            if (isHardError) {
                destroyRecognizer()
                consecutiveErrors++
            } else if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                consecutiveErrors++
            } else {
                consecutiveErrors = 0
            }

            if (!isDestroyed && !isSpeaking && !micPausedByUi) {
                // If Boss stayed silent after greeting, gracefully return overlay to invisible standby
                if ((pendingCommandAgent != null || pendingCouncilCommand) &&
                    (error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT || error == SpeechRecognizer.ERROR_NO_MATCH)
                ) {
                    pendingCommandAgent = null
                    pendingCouncilCommand = false
                    WakeWordEventBus.hideOverlay()
                    updateIdlePhaseAndNotification()
                }

                val delayMs = when {
                    error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 280L
                    error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 950L
                    error == SpeechRecognizer.ERROR_AUDIO ||
                        error == SpeechRecognizer.ERROR_NETWORK ||
                        error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> 1400L
                    else -> (500L * consecutiveErrors.coerceIn(1, 4))
                }
                scheduleListeningRestart(delayMs)
            }
        }

        override fun onResults(results: Bundle?) {
            isRecognizerActive = false
            consecutiveErrors = 0
            cancelPartialCommit()
            cancelListeningWatchdog()
            WakeWordEventBus.setListening(false)

            if (partialWakeHandled) {
                partialWakeHandled = false
                return
            }

            val matches = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            val phrase = matches.firstOrNull().orEmpty()

            // Follow-up command after "Hitler" greeted Boss
            if (pendingCouncilCommand) {
                pendingCouncilCommand = false
                if (phrase.isNotEmpty()) {
                    showExecutingOverlay(agentName = "Head", isCouncil = true, command = phrase)
                    initiateSession(agentName = "Head", isCouncil = true, command = phrase, alreadyGreeted = true)
                } else if (!isDestroyed && !isSpeaking && !micPausedByUi) {
                    WakeWordEventBus.hideOverlay()
                    updateIdlePhaseAndNotification()
                    scheduleListeningRestart(320L)
                }
                return
            }

            // Follow-up command after Vision/Ultron/Jarvis/Friday/Edith greeted Boss
            val awaitingAgent = pendingCommandAgent
            if (awaitingAgent != null) {
                pendingCommandAgent = null
                if (phrase.isNotEmpty()) {
                    showExecutingOverlay(agentName = awaitingAgent, isCouncil = false, command = phrase)
                    initiateSession(agentName = awaitingAgent, isCouncil = false, command = phrase, alreadyGreeted = true)
                } else if (!isDestroyed && !isSpeaking && !micPausedByUi) {
                    WakeWordEventBus.hideOverlay()
                    updateIdlePhaseAndNotification()
                    scheduleListeningRestart(320L)
                }
                return
            }

            // Standard silent background wake-word scan
            val match = WakeWordDetector.detect(matches)
            if (match != null) {
                handleWakeTrigger(match)
                return
            }

            if (!isDestroyed && !isSpeaking && !micPausedByUi) {
                scheduleListeningRestart(260L)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        preferences = WorkspacePreferences(applicationContext)
        createNotificationChannels()
        initTts()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START

        if (action == ACTION_STOP) {
            stopServiceGracefully()
            return START_NOT_STICKY
        }

        if (!hasRecordAudioPermission()) {
            WakeWordEventBus.postStatusToast("Microphone permission is required for background wake listening.")
            stopServiceGracefully()
            return START_NOT_STICKY
        }

        val hasAnyRecognizer = SpeechRecognizer.isRecognitionAvailable(applicationContext) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(applicationContext))

        if (!hasAnyRecognizer) {
            WakeWordEventBus.postStatusToast("Speech recognition is not available on this device.")
            stopServiceGracefully()
            return START_NOT_STICKY
        }

        // Must enter foreground immediately on Android 14+ with FOREGROUND_SERVICE_TYPE_MICROPHONE
        if (!promoteToForeground(DEFAULT_LISTENING_STATUS)) {
            stopServiceGracefully()
            return START_NOT_STICKY
        }

        WakeWordEventBus.setServiceRunning(true)

        when (action) {
            ACTION_PAUSE_MIC -> {
                micPausedByUi = true
                cancelPendingRestart()
                cancelPartialCommit()
                cancelListeningWatchdog()
                cancelRecognizerSession()
                WakeWordEventBus.setListening(false)
                WakeWordEventBus.setPhaseText("Standby paused while voice input is active")
            }

            ACTION_RESUME_MIC -> {
                micPausedByUi = false
                if (!isSpeaking) {
                    updateIdlePhaseAndNotification()
                    scheduleListeningRestart(300L)
                }
            }

            ACTION_DISMISS_OVERLAY -> {
                pendingCommandAgent = null
                pendingCouncilCommand = false
                cancelHideOverlayTimer()
                try {
                    tts?.stop()
                } catch (_: Exception) {
                    // Ignore
                }
                isSpeaking = false
                WakeWordEventBus.setSpeaking(false)
                WakeWordEventBus.hideOverlay()
                updateIdlePhaseAndNotification()
                if (!micPausedByUi) {
                    scheduleListeningRestart(280L)
                }
            }

            else -> {
                micPausedByUi = false
                pendingCommandAgent = null
                pendingCouncilCommand = false
                cancelHideOverlayTimer()
                WakeWordEventBus.hideOverlay()
                updateIdlePhaseAndNotification()
                if (!isSpeaking) {
                    scheduleListeningRestart(180L)
                }
            }
        }

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun promoteToForeground(statusLine: String): Boolean {
        return try {
            val notification = buildOngoingNotification(statusLine)
            val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
            true
        } catch (e: Exception) {
            Log.e(SERVICE_TAG, "Failed to start microphone foreground service", e)
            WakeWordEventBus.postStatusToast("Could not start background wake-word service.")
            false
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val ongoingChannel = NotificationChannel(
                CHANNEL_ID_ONGOING,
                getString(R.string.wake_service_channel_name),
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = getString(R.string.wake_service_channel_desc)
                setShowBadge(false)
                setSound(null, null)
                enableLights(false)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_SECRET
            }
            nm.createNotificationChannel(ongoingChannel)

            val triggerChannel = NotificationChannel(
                CHANNEL_ID_TRIGGER,
                getString(R.string.wake_trigger_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.wake_trigger_channel_desc)
                setShowBadge(false)
                setSound(null, null)
            }
            nm.createNotificationChannel(triggerChannel)
        }
    }

    private fun buildOngoingNotification(statusText: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val openAppPending = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, WakeWordForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            REQ_STOP_SERVICE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID_ONGOING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.wake_service_notif_title))
            .setContentText(statusText)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setContentIntent(openAppPending)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.wake_service_action_stop),
                stopPending
            )
            .build()
    }

    private fun updateForegroundNotification(statusText: String) {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.notify(NOTIFICATION_ID, buildOngoingNotification(statusText))
        } catch (_: Exception) {
            // Safe ignore if notifications are disabled by user
        }
    }

    private fun postSessionActivatedNotification(
        eventId: Long,
        agentName: String,
        isCouncil: Boolean,
        command: String?
    ) {
        val label = if (isCouncil) "Hitler AI Council" else agentName
        val launchIntent = buildLaunchSessionIntent(eventId, agentName, isCouncil, command)
        val pendingLaunch = PendingIntent.getActivity(
            this,
            REQ_LAUNCH_SESSION,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = if (!command.isNullOrBlank()) {
            "Command: \"$command\""
        } else {
            "\"How can I help you Boss?\" Tap to open $label."
        }
        try {
            val nm = getSystemService(NotificationManager::class.java)
            val notif = NotificationCompat.Builder(this, CHANNEL_ID_TRIGGER)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("$label activated")
                .setContentText(body)
                .setAutoCancel(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingLaunch)
                .build()
            nm?.notify(TRIGGER_NOTIFICATION_ID, notif)
        } catch (_: Exception) {
            // Ignore if POST_NOTIFICATIONS not granted
        }
    }

    private fun buildLaunchSessionIntent(
        eventId: Long,
        agentName: String,
        isCouncil: Boolean,
        command: String?
    ): Intent {
        return Intent(this, MainActivity::class.java).apply {
            action = ACTION_WAKE_TRIGGER_LAUNCH
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
            putExtra(EXTRA_WAKE_EVENT_ID, eventId)
            putExtra(EXTRA_WAKE_AGENT, agentName)
            putExtra(EXTRA_WAKE_IS_COUNCIL, isCouncil)
            if (!command.isNullOrBlank()) {
                putExtra(EXTRA_WAKE_COMMAND, command)
            }
        }
    }

    private fun initTts() {
        tts = TextToSpeech(applicationContext) { status ->
            if (isDestroyed) return@TextToSpeech
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        mainHandler.post {
                            isSpeaking = true
                            WakeWordEventBus.setSpeaking(true)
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
                voiceIndexExecutor.execute {
                    if (!isDestroyed) indexDeviceVoices()
                }
            }
        }
    }

    private fun handleSpeechFinished(utteranceId: String?) {
        if (utteranceId != null && activeUtteranceId != null && utteranceId != activeUtteranceId) {
            return
        }
        cancelAfterSpeechFallback()
        isSpeaking = false
        WakeWordEventBus.setSpeaking(false)
        val callback = afterSpeechCallback
        afterSpeechCallback = null
        activeUtteranceId = null

        if (callback != null) {
            callback.invoke()
        } else if (!isDestroyed && !micPausedByUi) {
            updateIdlePhaseAndNotification()
            scheduleListeningRestart(320L)
        }
    }

    private fun speakGreeting(agentKey: String, text: String, onDone: () -> Unit) {
        mainHandler.post {
            cancelPendingRestart()
            cancelPartialCommit()
            cancelListeningWatchdog()
            cancelRecognizerSession()
            WakeWordEventBus.setListening(false)

            val engine = tts
            if (!ttsReady || engine == null) {
                onDone()
                return@post
            }

            val selection = try {
                preferences.loadAgentVoiceSelection(agentKey)
            } catch (_: Exception) {
                AgentVoiceSelection(WorkspaceCatalog.defaultVoicePresetIdForAgent(agentKey))
            }
            val preset = WorkspaceCatalog.voicePresetById(selection.voiceId)
            applyPreset(engine, preset, selection.pitchOffset, selection.rateOffset)

            val utteranceId = "wake_svc_${agentKey.lowercase()}_${System.nanoTime()}"
            activeUtteranceId = utteranceId
            afterSpeechCallback = onDone
            isSpeaking = true
            WakeWordEventBus.setSpeaking(true)

            val fallbackMs = ((text.length * 75L) + 2500L).coerceIn(3000L, 9000L)
            scheduleAfterSpeechFallback(utteranceId, fallbackMs)

            val res = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            if (res == TextToSpeech.ERROR) {
                handleSpeechFinished(utteranceId)
            }
        }
    }

    private fun applyPreset(
        engine: TextToSpeech,
        preset: AiVoicePreset,
        pitchOffset: Float,
        rateOffset: Float
    ) {
        val localeTag = preset.region.localeTag.lowercase(Locale.US)
        val langCode = localeTag.substringBefore("-")
        val genderKey = preset.gender.name

        val pool = voicesByLocaleAndGender["${localeTag}_$genderKey"]?.takeIf { it.isNotEmpty() }
            ?: voicesByLocaleAndGender[localeTag]?.takeIf { it.isNotEmpty() }
            ?: voicesByLocaleAndGender["${langCode}_$genderKey"]?.takeIf { it.isNotEmpty() }
            ?: if (preset.gender == VoiceGender.MALE) maleVoices else femaleVoices

        var applied = false
        if (pool.isNotEmpty()) {
            try {
                if (engine.setVoice(pool[preset.slotIndex % pool.size]) == TextToSpeech.SUCCESS) {
                    applied = true
                }
            } catch (_: Exception) {
                applied = false
            }
        }
        if (!applied) {
            try {
                engine.language = Locale.forLanguageTag(preset.region.localeTag)
            } catch (_: Exception) {
                engine.language = Locale.US
            }
        }
        engine.setPitch((preset.basePitch + pitchOffset).coerceIn(0.55f, 1.65f))
        engine.setSpeechRate((preset.baseRate + rateOffset).coerceIn(0.65f, 1.55f))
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
            "en-in-x-ena", "en-in-x-enc", "en-au-x-afa", "hi-in-x-hia", "hi-in-x-hic"
        )
        val maleHints = listOf(
            "male", "man", "sfd", "tpd", "iom", "iog", "gbb", "gbd",
            "en-us-x-tpd", "en-us-x-iom", "en-us-x-iog", "en-gb-x-gbb", "en-gb-x-gbd",
            "en-in-x-end", "en-in-x-ene", "en-au-x-afb", "hi-in-x-hid", "hi-in-x-hie"
        )

        val buckets = mutableMapOf<String, MutableList<Voice>>()
        val enMale = mutableListOf<Voice>()
        val enFemale = mutableListOf<Voice>()
        val enOther = mutableListOf<Voice>()

        allVoices.sortedWith(compareBy<Voice> { it.isNetworkConnectionRequired }.thenBy { it.name })
            .forEach { voice ->
                val lower = voice.name.lowercase(Locale.US)
                val features = try {
                    voice.features?.joinToString(" ")?.lowercase(Locale.US).orEmpty()
                } catch (_: Exception) {
                    ""
                }
                val combined = "$lower $features"
                val gender = when {
                    femaleHints.any { combined.contains(it) } -> VoiceGender.FEMALE
                    maleHints.any { combined.contains(it) } -> VoiceGender.MALE
                    else -> null
                }
                val lang = voice.locale.language.lowercase(Locale.US)
                val country = voice.locale.country.lowercase(Locale.US)
                val tag = if (country.isNotBlank()) "$lang-$country" else lang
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
                        null -> enOther.add(voice)
                    }
                }
            }

        voicesByLocaleAndGender = buckets.mapValues { it.value.distinctBy { v -> v.name } }
        maleVoices = (enMale + enOther).distinctBy { it.name }
        femaleVoices = (enFemale + enOther.reversed()).distinctBy { it.name }
    }

    private fun ensureRecognizer(): SpeechRecognizer? {
        speechRecognizer?.let { existing ->
            if (!recognizerListenerAttached) {
                existing.setRecognitionListener(recognitionListener)
                recognizerListenerAttached = true
            }
            return existing
        }

        val created = try {
            if (preferOnDeviceRecognizer &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(applicationContext)
            ) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(applicationContext)
            } else {
                preferOnDeviceRecognizer = false
                SpeechRecognizer.createSpeechRecognizer(applicationContext)
            }
        } catch (e: Exception) {
            Log.w(SERVICE_TAG, "Unable to create preferred SpeechRecognizer, falling back", e)
            preferOnDeviceRecognizer = false
            try {
                SpeechRecognizer.createSpeechRecognizer(applicationContext)
            } catch (fallbackEx: Exception) {
                Log.w(SERVICE_TAG, "Unable to create fallback SpeechRecognizer", fallbackEx)
                null
            }
        }

        if (created != null) {
            created.setRecognitionListener(recognitionListener)
            speechRecognizer = created
            recognizerListenerAttached = true
        }
        return created
    }

    private fun startListeningInternal() {
        mainHandler.post {
            if (isDestroyed || isSpeaking || micPausedByUi) return@post
            if (!hasRecordAudioPermission()) {
                stopServiceGracefully()
                return@post
            }

            cancelPendingRestart()
            cancelPartialCommit()
            partialWakeHandled = false

            val recognizer = ensureRecognizer()
            if (recognizer == null) {
                scheduleListeningRestart(1500L)
                return@post
            }

            if (isRecognizerActive) {
                try {
                    recognizer.cancel()
                } catch (_: Exception) {
                    // Ignore
                }
                isRecognizerActive = false
            }

            val dictationLocale = try {
                preferences.loadDictationLanguage().localeTag ?: Locale.getDefault().toLanguageTag()
            } catch (_: Exception) {
                Locale.getDefault().toLanguageTag()
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, applicationContext.packageName)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, dictationLocale)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 3500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
            }

            try {
                recognizer.startListening(intent)
                isRecognizerActive = true
                scheduleListeningWatchdog()
            } catch (e: Exception) {
                Log.w(SERVICE_TAG, "SpeechRecognizer.startListening failed", e)
                isRecognizerActive = false
                destroyRecognizer()
                WakeWordEventBus.setListening(false)
                scheduleListeningRestart(1100L)
            }
        }
    }

    private fun handleWakeTrigger(match: WakeTriggerMatch) {
        cancelHideOverlayTimer()
        val label = if (match.isCouncil) "Hitler AI Council" else match.agentName

        if (match.inlineCommand.isNotEmpty()) {
            // Boss spoke wake trigger + command in one breath ("Hey Jarvis open YouTube play sad song")
            showExecutingOverlay(
                agentName = match.agentName,
                isCouncil = match.isCouncil,
                command = match.inlineCommand
            )
            initiateSession(
                agentName = match.agentName,
                isCouncil = match.isCouncil,
                command = match.inlineCommand,
                alreadyGreeted = false
            )
            return
        }

        // Boss called the AI name solo ("AgentX", "Mobius", "Hitler", "Jarvis", "Vision", "Ultron", "Friday", "Edith")
        // 1. Surface the luminous ambient edge-glow overlay immediately!
        WakeWordEventBus.showOverlay(
            phase = WakeOverlayPhase.GREETING,
            agentName = match.agentName,
            isCouncil = match.isCouncil,
            liveTranscript = "",
            statusLine = "How can I help you Boss?"
        )

        // 2. Focus the assistant session in the app
        initiateSession(
            agentName = match.agentName,
            isCouncil = match.isCouncil,
            command = null,
            alreadyGreeted = true
        )

        // 3. Greet Boss aloud in that AI's customized voice, then open follow-up command mic onDone!
        val greeting = if (match.isCouncil) {
            "AI Council activated. How can I help you Boss?"
        } else {
            "How can I help you Boss?"
        }
        val greetStatus = "$label · How can I help you Boss?"
        WakeWordEventBus.setPhaseText(greetStatus)
        updateForegroundNotification(greetStatus)

        if (match.isCouncil) {
            pendingCouncilCommand = true
            pendingCommandAgent = null
        } else {
            pendingCommandAgent = match.agentName
            pendingCouncilCommand = false
        }

        speakGreeting(match.agentName, greeting) {
            if (!isDestroyed && !micPausedByUi) {
                WakeWordEventBus.showOverlay(
                    phase = WakeOverlayPhase.LISTENING_COMMAND,
                    agentName = match.agentName,
                    isCouncil = match.isCouncil,
                    liveTranscript = "",
                    statusLine = "Ask anything…"
                )
                val followStatus = "$label · Listening to Boss…"
                WakeWordEventBus.setPhaseText(followStatus)
                updateForegroundNotification(followStatus)
                scheduleListeningRestart(180L)
            }
        }
    }

    private fun showExecutingOverlay(agentName: String, isCouncil: Boolean, command: String) {
        val label = if (isCouncil) "Hitler AI Council" else agentName
        WakeWordEventBus.showOverlay(
            phase = WakeOverlayPhase.EXECUTING,
            agentName = agentName,
            isCouncil = isCouncil,
            liveTranscript = command,
            statusLine = "$label · On it, Boss"
        )
        WakeWordEventBus.setPhaseText("$label · \"$command\"")
        scheduleHideOverlay(1850L)
    }

    private fun initiateSession(
        agentName: String,
        isCouncil: Boolean,
        command: String?,
        alreadyGreeted: Boolean
    ) {
        val event = WakeTriggerEvent(
            agentName = agentName,
            isCouncil = isCouncil,
            command = command?.takeIf { it.isNotBlank() },
            alreadyGreeted = alreadyGreeted
        )
        // Deliver directly to active Compose UI via event bus (deduplicated by event.id)
        WakeWordEventBus.emitTrigger(event)

        // Also notify & bring MainActivity forward when triggered while app is backgrounded
        postSessionActivatedNotification(event.id, agentName, isCouncil, command)
        try {
            startActivity(buildLaunchSessionIntent(event.id, agentName, isCouncil, command))
        } catch (_: Exception) {
            // Android 10+ may restrict background activity launches; notification handles tap-to-open
        }

        if (!command.isNullOrBlank() && !isDestroyed && !isSpeaking && !micPausedByUi) {
            // Resume silent invisible wake standby shortly after dispatching command
            scheduleListeningRestart(1300L)
        }
    }

    private fun updateIdlePhaseAndNotification() {
        WakeWordEventBus.setPhaseText(DEFAULT_LISTENING_STATUS)
        updateForegroundNotification(DEFAULT_LISTENING_STATUS)
    }

    private fun updateActivePhaseLabel() {
        val label = when {
            pendingCouncilCommand -> "Hitler AI Council · Listening to Boss…"
            pendingCommandAgent != null -> "$pendingCommandAgent · Listening to Boss…"
            else -> DEFAULT_LISTENING_STATUS
        }
        WakeWordEventBus.setPhaseText(label)
    }

    private fun scheduleListeningRestart(delayMs: Long) {
        cancelPendingRestart()
        val runnable = Runnable {
            if (!isDestroyed && !isSpeaking && !micPausedByUi) {
                startListeningInternal()
            }
        }
        restartRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun scheduleListeningWatchdog() {
        cancelListeningWatchdog()
        val runnable = Runnable {
            if (!isDestroyed && !isSpeaking && !micPausedByUi) {
                Log.w(SERVICE_TAG, "SpeechRecognizer watchdog expired — resetting recognizer cleanly")
                isRecognizerActive = false
                destroyRecognizer()
                WakeWordEventBus.setListening(false)
                if (pendingCommandAgent != null || pendingCouncilCommand) {
                    pendingCommandAgent = null
                    pendingCouncilCommand = false
                    WakeWordEventBus.hideOverlay()
                }
                scheduleListeningRestart(350L)
            }
        }
        watchdogRunnable = runnable
        mainHandler.postDelayed(runnable, 15_000L)
    }

    private fun cancelListeningWatchdog() {
        watchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        watchdogRunnable = null
    }

    private fun scheduleHideOverlay(delayMs: Long) {
        cancelHideOverlayTimer()
        val runnable = Runnable {
            if (pendingCommandAgent == null && !pendingCouncilCommand) {
                WakeWordEventBus.hideOverlay()
                updateIdlePhaseAndNotification()
            }
        }
        hideOverlayRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun cancelHideOverlayTimer() {
        hideOverlayRunnable?.let { mainHandler.removeCallbacks(it) }
        hideOverlayRunnable = null
    }

    private fun cancelPendingRestart() {
        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        restartRunnable = null
    }

    private fun cancelPartialCommit() {
        partialCommitRunnable?.let { mainHandler.removeCallbacks(it) }
        partialCommitRunnable = null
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

    private fun cancelRecognizerSession() {
        isRecognizerActive = false
        try {
            speechRecognizer?.cancel()
        } catch (_: Exception) {
            // Ignore
        }
    }

    private fun destroyRecognizer() {
        isRecognizerActive = false
        recognizerListenerAttached = false
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
            // Ignore cleanup errors
        }
        speechRecognizer = null
    }

    private fun stopServiceGracefully() {
        cancelPendingRestart()
        cancelPartialCommit()
        cancelAfterSpeechFallback()
        cancelListeningWatchdog()
        cancelHideOverlayTimer()
        destroyRecognizer()
        try {
            tts?.stop()
        } catch (_: Exception) {
            // Ignore
        }
        WakeWordEventBus.setServiceRunning(false)
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
            // Ignore
        }
        stopSelf()
    }

    override fun onDestroy() {
        isDestroyed = true
        cancelPendingRestart()
        cancelPartialCommit()
        cancelAfterSpeechFallback()
        cancelListeningWatchdog()
        cancelHideOverlayTimer()
        mainHandler.removeCallbacksAndMessages(null)
        voiceIndexExecutor.shutdownNow()
        destroyRecognizer()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
            // Ignore
        }
        tts = null
        WakeWordEventBus.setServiceRunning(false)
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.tcprivatelimited.hitlerai.action.WAKE_START"
        const val ACTION_STOP = "com.tcprivatelimited.hitlerai.action.WAKE_STOP"
        const val ACTION_PAUSE_MIC = "com.tcprivatelimited.hitlerai.action.WAKE_PAUSE_MIC"
        const val ACTION_RESUME_MIC = "com.tcprivatelimited.hitlerai.action.WAKE_RESUME_MIC"
        const val ACTION_DISMISS_OVERLAY = "com.tcprivatelimited.hitlerai.action.WAKE_DISMISS_OVERLAY"
        const val ACTION_WAKE_TRIGGER_LAUNCH = "com.tcprivatelimited.hitlerai.action.WAKE_TRIGGER_LAUNCH"

        const val EXTRA_WAKE_EVENT_ID = "extra_wake_event_id"
        const val EXTRA_WAKE_AGENT = "extra_wake_agent"
        const val EXTRA_WAKE_IS_COUNCIL = "extra_wake_is_council"
        const val EXTRA_WAKE_COMMAND = "extra_wake_command"

        private const val CHANNEL_ID_ONGOING = "hitler_ai_wake_service_silent_v2"
        private const val CHANNEL_ID_TRIGGER = "hitler_ai_wake_trigger_channel_v2"
        private const val NOTIFICATION_ID = 4101
        private const val TRIGGER_NOTIFICATION_ID = 4102
        private const val REQ_OPEN_APP = 4103
        private const val REQ_STOP_SERVICE = 4104
        private const val REQ_LAUNCH_SESSION = 4105

        private const val DEFAULT_LISTENING_STATUS =
            "Silent standby · Hitler, Vision, Ultron, Jarvis, Friday, Edith"

        fun start(context: Context): Boolean {
            return try {
                val intent = Intent(context.applicationContext, WakeWordForegroundService::class.java).apply {
                    action = ACTION_START
                }
                ContextCompat.startForegroundService(context.applicationContext, intent)
                true
            } catch (e: Exception) {
                Log.e(SERVICE_TAG, "Could not start WakeWordForegroundService", e)
                false
            }
        }

        fun stop(context: Context) {
            try {
                val intent = Intent(context.applicationContext, WakeWordForegroundService::class.java).apply {
                    action = ACTION_STOP
                }
                context.applicationContext.stopService(intent)
            } catch (_: Exception) {
                // Ignore
            }
            WakeWordEventBus.setServiceRunning(false)
        }

        fun pauseMic(context: Context) {
            if (!WakeWordEventBus.isServiceRunning.value) return
            try {
                val intent = Intent(context.applicationContext, WakeWordForegroundService::class.java).apply {
                    action = ACTION_PAUSE_MIC
                }
                context.applicationContext.startService(intent)
            } catch (_: Exception) {
                // Safe ignore if service is no longer running
            }
        }

        fun resumeMic(context: Context) {
            if (!WakeWordEventBus.isServiceRunning.value) return
            try {
                val intent = Intent(context.applicationContext, WakeWordForegroundService::class.java).apply {
                    action = ACTION_RESUME_MIC
                }
                context.applicationContext.startService(intent)
            } catch (_: Exception) {
                // Safe ignore if service is no longer running
            }
        }

        fun dismissOverlay(context: Context) {
            WakeWordEventBus.hideOverlay()
            if (!WakeWordEventBus.isServiceRunning.value) return
            try {
                val intent = Intent(context.applicationContext, WakeWordForegroundService::class.java).apply {
                    action = ACTION_DISMISS_OVERLAY
                }
                context.applicationContext.startService(intent)
            } catch (_: Exception) {
                // Safe ignore
            }
        }
    }
}
