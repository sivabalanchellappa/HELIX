package com.tcprivatelimited.hitlerai.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.io.File
import java.io.FileOutputStream
import com.tcprivatelimited.hitlerai.data.local.CouncilSessionEntity
import com.tcprivatelimited.hitlerai.data.local.WorkspacePreferences
import com.tcprivatelimited.hitlerai.data.model.AgentApiConfig
import com.tcprivatelimited.hitlerai.data.model.AgentVoiceSelection
import com.tcprivatelimited.hitlerai.data.model.AiCapabilityProfile
import com.tcprivatelimited.hitlerai.data.model.AiIntelligenceTier
import com.tcprivatelimited.hitlerai.data.model.AiSpecialist
import com.tcprivatelimited.hitlerai.data.model.ChatMessage
import com.tcprivatelimited.hitlerai.data.model.Conversation
import com.tcprivatelimited.hitlerai.data.model.DictationLanguageOption
import com.tcprivatelimited.hitlerai.data.model.LibraryItem
import com.tcprivatelimited.hitlerai.data.model.MobilePluginId
import com.tcprivatelimited.hitlerai.data.model.PluginsTab
import com.tcprivatelimited.hitlerai.data.model.RemoteDesktopDevice
import com.tcprivatelimited.hitlerai.data.model.VoiceLanguageOption
import com.tcprivatelimited.hitlerai.data.model.VoiceSpeedOption
import com.tcprivatelimited.hitlerai.data.model.VoiceStyleMode
import com.tcprivatelimited.hitlerai.data.model.WorkspaceCatalog
import com.tcprivatelimited.hitlerai.data.model.WorkspaceDestination
import com.tcprivatelimited.hitlerai.data.model.WorkspaceProject
import com.tcprivatelimited.hitlerai.data.repository.AiRepository
import com.tcprivatelimited.hitlerai.data.repository.CouncilHistoryRepository
import com.tcprivatelimited.hitlerai.data.repository.CouncilProgress
import com.tcprivatelimited.hitlerai.data.repository.WorkspaceRepository
import com.tcprivatelimited.hitlerai.firebase.AppUpdateInfo
import com.tcprivatelimited.hitlerai.firebase.AppVersionCheckManager
import com.tcprivatelimited.hitlerai.plugins.MobilePluginCommand
import com.tcprivatelimited.hitlerai.plugins.MobilePluginController
import com.tcprivatelimited.hitlerai.ui.screens.ShieldCategory
import com.tcprivatelimited.hitlerai.ui.screens.adBlockerShieldShortcuts
import com.tcprivatelimited.hitlerai.ui.theme.WorkspaceBackgroundPreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val VM_TAG = "WorkspaceViewModel"

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

data class SpokenUtteranceEvent(
    val id: Long = System.nanoTime(),
    val agentName: String,
    val text: String
)

data class PendingPluginEvent(
    val id: Long = System.nanoTime(),
    val command: MobilePluginCommand,
    val speakingAgent: String
)

data class WorkspaceUiState(
    val destination: WorkspaceDestination = WorkspaceDestination.CHAT,
    val activeConversationId: String? = null,
    val activeSpecialist: AiSpecialist? = null,
    val activeProject: WorkspaceProject? = null,
    val isTemporaryChat: Boolean = false,
    val temporaryMessages: List<ChatMessage> = emptyList(),
    val drawerSearchQuery: String = "",
    val promptInput: String = "",
    val isSendingChat: Boolean = false,
    val streamingReply: String = "",
    val chatError: String? = null,
    val isCouncilRunning: Boolean = false,
    val liveCouncilProgress: CouncilProgress? = null,
    val selectedCouncilSession: CouncilSessionEntity? = null,
    val councilSearchQuery: String = "",
    val councilError: String? = null,
    val backgroundPreset: WorkspaceBackgroundPreset = WorkspaceBackgroundPreset.OBSIDIAN,
    val intelligenceTier: AiIntelligenceTier = AiIntelligenceTier.ASI,
    val capabilityProfile: AiCapabilityProfile = AiCapabilityProfile.AUTO,
    val ambientGlowEnabled: Boolean = true,
    val autoSpeakReplies: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val activePluginsTab: PluginsTab = PluginsTab.ALL,
    val enabledPluginIds: Set<String> = MobilePluginId.entries.map { it.id }.toSet(),
    val disabledShieldServiceIds: Set<String> = emptySet(),
    val totalBlockedAdsCount: Int = 0,
    val agentApiConfigs: Map<String, AgentApiConfig> = emptyMap(),
    val agentVoiceSelections: Map<String, AgentVoiceSelection> = emptyMap(),
    val voiceStyleMode: VoiceStyleMode = VoiceStyleMode.GLASSY,
    val voiceLanguage: VoiceLanguageOption = VoiceLanguageOption.ENGLISH_INDIA,
    val voiceSpeed: VoiceSpeedOption = VoiceSpeedOption.NORMAL,
    val dictationLanguage: DictationLanguageOption = DictationLanguageOption.AUTO,
    val voicePickerTargetAgent: String = "Jarvis",
    val previousDestinationBeforeVoicePicker: WorkspaceDestination = WorkspaceDestination.SETTINGS,
    val wakeWordEnabled: Boolean = false,
    val wakePhaseText: String? = null,
    val isVoiceListening: Boolean = false,
    val isVoiceSpeaking: Boolean = false,
    val voiceAmplitude: Float = 0f,
    val customOrbGifPaths: Map<String, String> = emptyMap(),
    val voiceInfoCardDismissed: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val adBlockerBrowserUrl: String? = null,
    val localRemoteDeskAddress: String = "482 915 630",
    val remoteSetupCompleted: Boolean = false,
    val remoteDevices: List<RemoteDesktopDevice> = emptyList(),
    val connectedRemoteDevice: RemoteDesktopDevice? = null,
    val pendingPluginEvent: PendingPluginEvent? = null,
    val pendingSpokenEvent: SpokenUtteranceEvent? = null,
    val statusMessage: String? = null,
    val userDisplayName: String = "Workspace User",
    val userEmail: String = "",
    val userEmailOnly: String = "",
    val userPhoneNumber: String = "",
    val userAgeLabel: String = "18 or older",
    val userProfilePhotoPath: String? = null,
    val appUpdateInfo: AppUpdateInfo = AppUpdateInfo(),
    val isCheckingForUpdate: Boolean = false,
    val showUpdateDialog: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class WorkspaceViewModel(
    private val workspaceRepository: WorkspaceRepository,
    private val councilHistoryRepository: CouncilHistoryRepository,
    private val aiRepository: AiRepository,
    private val preferences: WorkspacePreferences,
    private val versionCheckManager: AppVersionCheckManager = AppVersionCheckManager()
) : ViewModel() {

    private val currentUser = Firebase.auth.currentUser
    private val currentUserId = currentUser?.uid.orEmpty()

    private val _uiState = MutableStateFlow(
        WorkspaceUiState(
            userDisplayName = currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: currentUser?.phoneNumber?.takeIf { it.isNotBlank() }
                ?: "TC Workspace",
            userEmail = listOfNotNull(
                currentUser?.phoneNumber?.takeIf { it.isNotBlank() },
                currentUser?.email?.takeIf { it.isNotBlank() }
            ).distinct().joinToString(" · "),
            userEmailOnly = currentUser?.email?.takeIf { it.isNotBlank() }.orEmpty(),
            userPhoneNumber = currentUser?.phoneNumber?.takeIf { it.isNotBlank() }.orEmpty()
        )
    )
    val uiState: StateFlow<WorkspaceUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                LoadedPrefsSnapshot(
                    backgroundPreset = preferences.loadBackgroundPreset(),
                    intelligenceTier = preferences.loadIntelligenceTier(),
                    capabilityProfile = preferences.loadCapabilityProfile(),
                    ambientGlowEnabled = preferences.isAmbientGlowEnabled(),
                    autoSpeakReplies = preferences.isAutoSpeakRepliesEnabled(),
                    hapticFeedbackEnabled = preferences.isHapticFeedbackEnabled(),
                    enabledPluginIds = preferences.loadEnabledPlugins(),
                    disabledShieldServiceIds = preferences.loadDisabledShieldServiceIds(),
                    totalBlockedAdsCount = preferences.loadTotalBlockedAdsCount(),
                    agentApiConfigs = preferences.loadAllAgentApiConfigs(),
                    agentVoiceSelections = preferences.loadAllAgentVoiceSelections(),
                    voiceStyleMode = preferences.loadVoiceStyleMode(),
                    voiceLanguage = preferences.loadVoiceLanguage(),
                    voiceSpeed = preferences.loadVoiceSpeed(),
                    dictationLanguage = preferences.loadDictationLanguage(),
                    customOrbGifPaths = preferences.loadAllAgentOrbGifPaths(),
                    voiceInfoCardDismissed = preferences.isVoiceInfoCardDismissed(),
                    preferredName = preferences.loadUserPreferredName(currentUserId),
                    mobileNumber = preferences.loadUserMobileNumber(currentUserId),
                    emailHint = preferences.loadUserEmailHint(currentUserId),
                    ageLabel = preferences.loadUserAgeLabel(currentUserId),
                    profilePhotoPath = preferences.loadUserProfilePhotoPath(currentUserId),
                    localRemoteDeskAddress = preferences.loadOrCreateLocalRemoteAddress(),
                    remoteSetupCompleted = preferences.isRemoteSetupCompleted(),
                    remoteDevices = preferences.loadRemoteDevices()
                )
            }
            val resolvedPhone = loaded.mobileNumber.takeIf { it.isNotBlank() }
                ?: currentUser?.phoneNumber?.takeIf { it.isNotBlank() }.orEmpty()
            val resolvedEmail = currentUser?.email?.takeIf { it.isNotBlank() }
                ?: loaded.emailHint.takeIf { it.isNotBlank() }.orEmpty()
            _uiState.update { current ->
                current.copy(
                    backgroundPreset = loaded.backgroundPreset,
                    intelligenceTier = loaded.intelligenceTier,
                    capabilityProfile = loaded.capabilityProfile,
                    ambientGlowEnabled = loaded.ambientGlowEnabled,
                    autoSpeakReplies = loaded.autoSpeakReplies,
                    hapticFeedbackEnabled = loaded.hapticFeedbackEnabled,
                    enabledPluginIds = loaded.enabledPluginIds,
                    disabledShieldServiceIds = loaded.disabledShieldServiceIds,
                    totalBlockedAdsCount = loaded.totalBlockedAdsCount,
                    agentApiConfigs = loaded.agentApiConfigs,
                    agentVoiceSelections = loaded.agentVoiceSelections,
                    voiceStyleMode = loaded.voiceStyleMode,
                    voiceLanguage = loaded.voiceLanguage,
                    voiceSpeed = loaded.voiceSpeed,
                    dictationLanguage = loaded.dictationLanguage,
                    customOrbGifPaths = loaded.customOrbGifPaths,
                    voiceInfoCardDismissed = loaded.voiceInfoCardDismissed,
                    localRemoteDeskAddress = loaded.localRemoteDeskAddress,
                    remoteSetupCompleted = loaded.remoteSetupCompleted,
                    remoteDevices = loaded.remoteDevices,
                    userDisplayName = loaded.preferredName.takeIf { it.isNotBlank() }
                        ?: currentUser?.displayName?.takeIf { it.isNotBlank() }
                        ?: currentUser?.phoneNumber?.takeIf { it.isNotBlank() }
                        ?: loaded.mobileNumber.takeIf { it.isNotBlank() }
                        ?: "TC Workspace",
                    userEmail = listOfNotNull(
                        resolvedPhone.takeIf { it.isNotBlank() },
                        resolvedEmail.takeIf { it.isNotBlank() }
                    ).distinct().joinToString(" · "),
                    userEmailOnly = resolvedEmail,
                    userPhoneNumber = resolvedPhone,
                    userAgeLabel = loaded.ageLabel,
                    userProfilePhotoPath = loaded.profilePhotoPath
                )
            }
        }
        // Pre-warm Firebase AI client & check Firebase Remote Config for app updates gently after startup frames
        viewModelScope.launch(Dispatchers.IO) {
            delay(2500L)
            val snap = _uiState.value
            aiRepository.warmUp(
                intelligenceTier = snap.intelligenceTier,
                capabilityProfile = snap.capabilityProfile
            )
            checkForAppUpdates(manual = false)
        }
    }

    private data class LoadedPrefsSnapshot(
        val backgroundPreset: WorkspaceBackgroundPreset,
        val intelligenceTier: AiIntelligenceTier,
        val capabilityProfile: AiCapabilityProfile,
        val ambientGlowEnabled: Boolean,
        val autoSpeakReplies: Boolean,
        val hapticFeedbackEnabled: Boolean,
        val enabledPluginIds: Set<String>,
        val disabledShieldServiceIds: Set<String>,
        val totalBlockedAdsCount: Int,
        val agentApiConfigs: Map<String, AgentApiConfig>,
        val agentVoiceSelections: Map<String, AgentVoiceSelection>,
        val voiceStyleMode: VoiceStyleMode,
        val voiceLanguage: VoiceLanguageOption,
        val voiceSpeed: VoiceSpeedOption,
        val dictationLanguage: DictationLanguageOption,
        val customOrbGifPaths: Map<String, String>,
        val voiceInfoCardDismissed: Boolean,
        val preferredName: String,
        val mobileNumber: String,
        val emailHint: String,
        val ageLabel: String,
        val profilePhotoPath: String?,
        val localRemoteDeskAddress: String,
        val remoteSetupCompleted: Boolean,
        val remoteDevices: List<RemoteDesktopDevice>
    )

    private data class PendingOptimisticMessage(
        val minSyncedIndex: Int,
        val message: ChatMessage
    )

    private val activeConversationIdFlow = MutableStateFlow<String?>(null)
    private val pendingOptimisticMessagesFlow = MutableStateFlow<List<PendingOptimisticMessage>>(emptyList())
    private val councilSearchQueryFlow = MutableStateFlow("")
    private var chatJob: Job? = null
    private var councilJob: Job? = null

    val conversationsState: StateFlow<DataUiState<List<Conversation>>> =
        workspaceRepository.observeConversations()
            .map<List<Conversation>, DataUiState<List<Conversation>>> { DataUiState.Success(it) }
            .catch { error ->
                val fsError = WorkspaceRepository.unwrapFirestoreException(error)
                if (fsError == null && error is CancellationException) throw error
                emit(DataUiState.Error((fsError ?: error).message ?: "Unable to load conversations."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    private val remoteMessagesState: StateFlow<DataUiState<List<ChatMessage>>> =
        activeConversationIdFlow
            .flatMapLatest { convId ->
                if (convId.isNullOrBlank()) {
                    flowOf<DataUiState<List<ChatMessage>>>(DataUiState.Success(emptyList()))
                } else {
                    workspaceRepository.observeMessages(convId)
                        .map<List<ChatMessage>, DataUiState<List<ChatMessage>>> { DataUiState.Success(it) }
                        .catch { error ->
                            val fsError = WorkspaceRepository.unwrapFirestoreException(error)
                            if (fsError == null && error is CancellationException) throw error
                            emit(DataUiState.Error((fsError ?: error).message ?: "Unable to load messages."))
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Success(emptyList()))

    val messagesState: StateFlow<DataUiState<List<ChatMessage>>> =
        combine(remoteMessagesState, pendingOptimisticMessagesFlow) { remote, pending ->
            when (remote) {
                is DataUiState.Success -> {
                    val synced = remote.data
                    val stillPending = pending.filter { item ->
                        synced.drop(item.minSyncedIndex.coerceAtMost(synced.size)).none {
                            it.role == item.message.role && it.content == item.message.content
                        }
                    }.map { it.message }
                    DataUiState.Success(if (stillPending.isEmpty()) synced else synced + stillPending)
                }
                is DataUiState.Error -> {
                    if (pending.isNotEmpty()) DataUiState.Success(pending.map { it.message }) else remote
                }
                DataUiState.Loading -> {
                    if (pending.isNotEmpty()) DataUiState.Success(pending.map { it.message }) else remote
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Success(emptyList()))

    val localCouncilSessionsState: StateFlow<List<CouncilSessionEntity>> =
        councilSearchQueryFlow
            .flatMapLatest { query ->
                if (currentUserId.isBlank()) {
                    flowOf(emptyList())
                } else {
                    councilHistoryRepository.observeSessions(currentUserId, query)
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val projectsState: StateFlow<DataUiState<List<WorkspaceProject>>> =
        workspaceRepository.observeProjects()
            .map<List<WorkspaceProject>, DataUiState<List<WorkspaceProject>>> { DataUiState.Success(it) }
            .catch { error ->
                val fsError = WorkspaceRepository.unwrapFirestoreException(error)
                if (fsError == null && error is CancellationException) throw error
                emit(DataUiState.Error((fsError ?: error).message ?: "Unable to load Projects."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val libraryItemsState: StateFlow<DataUiState<List<LibraryItem>>> =
        workspaceRepository.observeLibraryItems()
            .map<List<LibraryItem>, DataUiState<List<LibraryItem>>> { DataUiState.Success(it) }
            .catch { error ->
                val fsError = WorkspaceRepository.unwrapFirestoreException(error)
                if (fsError == null && error is CancellationException) throw error
                emit(DataUiState.Error((fsError ?: error).message ?: "Unable to load Library."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    fun selectDestination(destination: WorkspaceDestination) {
        _uiState.update { it.copy(destination = destination) }
    }

    fun updatePromptInput(text: String) {
        _uiState.update { it.copy(promptInput = text) }
    }

    fun updateDrawerSearchQuery(query: String) {
        _uiState.update { it.copy(drawerSearchQuery = query) }
    }

    fun appendDictatedText(spoken: String) {
        val trimmed = spoken.trim()
        if (trimmed.isEmpty()) return

        // If the dictated phrase is a direct mobile control command, run it right away
        val pluginCmd = MobilePluginController.parseCommand(trimmed, _uiState.value.enabledPluginIds)
        if (pluginCmd != null && !pluginCmd.shouldAlsoAskAi) {
            dispatchPluginCommand(pluginCmd)
            return
        }

        _uiState.update { current ->
            val updated = if (current.promptInput.isBlank()) trimmed else "${current.promptInput} $trimmed"
            current.copy(promptInput = updated)
        }
    }

    fun toggleTemporaryChat() {
        chatJob?.cancel()
        pendingOptimisticMessagesFlow.value = emptyList()
        val enteringTemp = !_uiState.value.isTemporaryChat
        if (enteringTemp) {
            activeConversationIdFlow.value = null
        }
        _uiState.update {
            it.copy(
                destination = WorkspaceDestination.CHAT,
                isTemporaryChat = enteringTemp,
                activeConversationId = if (enteringTemp) null else it.activeConversationId,
                temporaryMessages = emptyList(),
                isSendingChat = false,
                streamingReply = "",
                chatError = null
            )
        }
    }

    fun startNewConversation() {
        chatJob?.cancel()
        pendingOptimisticMessagesFlow.value = emptyList()
        activeConversationIdFlow.value = null
        _uiState.update {
            it.copy(
                destination = WorkspaceDestination.CHAT,
                isTemporaryChat = false,
                temporaryMessages = emptyList(),
                activeConversationId = null,
                activeSpecialist = null,
                isSendingChat = false,
                streamingReply = "",
                chatError = null
            )
        }
    }

    fun openConversation(conversation: Conversation) {
        chatJob?.cancel()
        pendingOptimisticMessagesFlow.value = emptyList()
        activeConversationIdFlow.value = conversation.id
        _uiState.update {
            it.copy(
                destination = WorkspaceDestination.CHAT,
                isTemporaryChat = false,
                temporaryMessages = emptyList(),
                activeConversationId = conversation.id,
                activeSpecialist = WorkspaceCatalog.specialistByName(conversation.activeAgent),
                isSendingChat = false,
                streamingReply = "",
                chatError = null
            )
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            val result = workspaceRepository.deleteConversation(conversationId)
            result.onSuccess {
                if (activeConversationIdFlow.value == conversationId) {
                    startNewConversation()
                }
                showStatus("Conversation removed.")
            }.onFailure { err ->
                showStatus(err.localizedMessage ?: "Failed to delete conversation.")
            }
        }
    }

    fun selectSpecialist(
        specialist: AiSpecialist?,
        prefillPrompt: Boolean = false,
        greetAloud: Boolean = false,
        stayInVoiceMode: Boolean = false
    ) {
        _uiState.update { current ->
            val targetDest = if (stayInVoiceMode || current.destination == WorkspaceDestination.VOICE_ASSISTANT) {
                WorkspaceDestination.VOICE_ASSISTANT
            } else {
                WorkspaceDestination.CHAT
            }
            current.copy(
                destination = targetDest,
                activeSpecialist = specialist,
                promptInput = if (prefillPrompt && specialist != null) specialist.promptPrefix else current.promptInput,
                pendingSpokenEvent = if (greetAloud && specialist != null) {
                    SpokenUtteranceEvent(
                        agentName = specialist.name,
                        text = "How can I help you Boss?"
                    )
                } else current.pendingSpokenEvent
            )
        }
    }

    fun onAgentCalledByVoice(agentName: String) {
        val specialist = WorkspaceCatalog.specialistByName(agentName)
        if (specialist == null && agentName.equals("AgentX", ignoreCase = true)) {
            _uiState.update { current ->
                current.copy(
                    destination = WorkspaceDestination.AGENTX,
                    activeSpecialist = null,
                    statusMessage = "AGENTX planner ready. What should the team accomplish?"
                )
            }
            return
        }
        if (specialist == null && agentName.equals("Mobius", ignoreCase = true)) {
            _uiState.update { current ->
                current.copy(
                    destination = if (current.destination == WorkspaceDestination.VOICE_ASSISTANT) {
                        WorkspaceDestination.VOICE_ASSISTANT
                    } else {
                        WorkspaceDestination.CHAT
                    },
                    activeSpecialist = null,
                    statusMessage = "Mobius is listening. How can I help you?"
                )
            }
            return
        }
        if (specialist == null) return
        _uiState.update { current ->
            val targetDest = if (current.destination == WorkspaceDestination.VOICE_ASSISTANT) {
                WorkspaceDestination.VOICE_ASSISTANT
            } else {
                WorkspaceDestination.CHAT
            }
            current.copy(
                destination = targetDest,
                activeSpecialist = specialist,
                statusMessage = "${specialist.name}: \"How can I help you Boss?\""
            )
        }
    }

    fun launchTemplatePrompt(promptPrefix: String) {
        _uiState.update {
            it.copy(
                destination = WorkspaceDestination.CHAT,
                promptInput = promptPrefix
            )
        }
    }

    fun submitLiveVoicePrompt(spokenText: String) {
        val trimmed = spokenText.trim()
        if (trimmed.isEmpty()) return
        sendPrompt(trimmed)
    }

    fun submitWakeCommand(agentName: String, command: String) {
        val specialist = WorkspaceCatalog.specialistByName(agentName)
        _uiState.update { current ->
            val targetDest = if (current.destination == WorkspaceDestination.VOICE_ASSISTANT) {
                WorkspaceDestination.VOICE_ASSISTANT
            } else {
                WorkspaceDestination.CHAT
            }
            current.copy(
                destination = targetDest,
                activeSpecialist = specialist
            )
        }
        sendPrompt(command)
    }

    fun submitCouncilWakeCommand(command: String?) {
        _uiState.update {
            it.copy(
                destination = WorkspaceDestination.COUNCIL,
                statusMessage = "AI Council activated (Vision → Ultron → Jarvis → Friday → Edith)"
            )
        }
        val prompt = command?.trim().orEmpty()
        if (prompt.isNotEmpty()) {
            runCouncil(prompt)
        }
    }

    fun sendPrompt(overrideText: String? = null) {
        val rawText = (overrideText ?: _uiState.value.promptInput).trim()
        if (rawText.isEmpty()) return

        // 1. Typing "Helix ..." activates the Five-AI Council; keep the legacy alias for compatibility.
        val helixPrefix = Regex("^(?:hey\\s+|ok\\s+|hi\\s+)?(?:helix|hitler)\\b[,.:!\\s]*", RegexOption.IGNORE_CASE)
        val remainder = rawText.replaceFirst(helixPrefix, "").trim()
        if (helixPrefix.containsMatchIn(rawText)) {
            val remainder = rawText.replaceFirst(hitlerPrefix, "").trim()
            _uiState.update {
                it.copy(
                    destination = WorkspaceDestination.COUNCIL,
                    promptInput = "",
                    pendingSpokenEvent = SpokenUtteranceEvent(
                        agentName = "Head",
                        text = "AI Council activated. How can I help you Boss?"
                    )
                )
            }
            if (remainder.isNotEmpty()) {
                runCouncil(remainder)
            }
            return
        }

        // 2. Typing an AI's name first (e.g. "Jarvis open YouTube" or "Friday")
        var text = rawText
        var targetedSpecialist = _uiState.value.activeSpecialist
        val matchedPrefixAgent = WorkspaceCatalog.specialists.firstOrNull { agent ->
            Regex("^(?:hey\\s+|ok\\s+|hi\\s+)?${Regex.escape(agent.name)}\\b[,.:!\\s]*", RegexOption.IGNORE_CASE)
                .containsMatchIn(rawText)
        }
        if (matchedPrefixAgent != null) {
            targetedSpecialist = matchedPrefixAgent
            val remainder = rawText.replaceFirst(
                Regex("^(?:hey\\s+|ok\\s+|hi\\s+)?${Regex.escape(matchedPrefixAgent.name)}\\b[,.:!\\s]*", RegexOption.IGNORE_CASE),
                ""
            ).trim()
            _uiState.update { current ->
                current.copy(
                    activeSpecialist = matchedPrefixAgent,
                    destination = if (current.destination == WorkspaceDestination.VOICE_ASSISTANT) {
                        WorkspaceDestination.VOICE_ASSISTANT
                    } else {
                        WorkspaceDestination.CHAT
                    }
                )
            }
            if (remainder.isEmpty()) {
                _uiState.update {
                    it.copy(
                        promptInput = "",
                        statusMessage = "${matchedPrefixAgent.name}: \"How can I help you Boss?\"",
                        pendingSpokenEvent = SpokenUtteranceEvent(
                            agentName = matchedPrefixAgent.name,
                            text = "How can I help you Boss?"
                        )
                    )
                }
                return
            }
            text = remainder
        }

        // 2b. Check voice/text intelligence tier switching (e.g. "switch to ASI", "activate AGI mode", "enable ANI")
        val requestedTier = parseIntelligenceTierSwitchCommand(text)
        if (requestedTier != null) {
            selectIntelligenceTier(requestedTier, speakConfirmation = true)
            _uiState.update { it.copy(promptInput = "") }
            return
        }

        // 2c. Check voice/text capability engine switching (e.g. "switch to coding mode", "use all-rounder mode")
        val requestedProfile = parseCapabilityProfileSwitchCommand(text)
        if (requestedProfile != null) {
            selectCapabilityProfile(requestedProfile, speakConfirmation = true)
            _uiState.update { it.copy(promptInput = "") }
            return
        }

        // 3. Check Mobile Plugin Commands (Camera, Chrome, Google, Cloud, ChatGPT, Claude, Gemini, YouTube, CapCut)
        val pluginCmd = MobilePluginController.parseCommand(text, _uiState.value.enabledPluginIds)
        if (pluginCmd != null) {
            dispatchPluginCommand(pluginCmd, speakingAgent = targetedSpecialist?.name ?: "Jarvis")
            if (!pluginCmd.shouldAlsoAskAi) {
                _uiState.update { it.copy(promptInput = "") }
                return
            }
        }

        // 4. Council destination runs Five-AI Council
        if (_uiState.value.destination == WorkspaceDestination.COUNCIL) {
            runCouncil(text)
            return
        }

        if (_uiState.value.isSendingChat) return
        val specialist = targetedSpecialist
        val activeProject = _uiState.value.activeProject
        val agentConfig = specialist?.let { _uiState.value.agentApiConfigs[it.name] }
        val isTemp = _uiState.value.isTemporaryChat

        if (isTemp) {
            sendTemporaryPrompt(text, specialist, agentConfig, activeProject)
            return
        }

        val priorMessages = (messagesState.value as? DataUiState.Success)?.data.orEmpty()
        val baseIndex = priorMessages.size
        val optimisticUserMsg = ChatMessage(
            id = "opt_u_${System.nanoTime()}",
            userId = currentUserId,
            role = "user",
            senderLabel = "YOU",
            content = text
        )
        pendingOptimisticMessagesFlow.update {
            it + PendingOptimisticMessage(minSyncedIndex = baseIndex, message = optimisticUserMsg)
        }

        _uiState.update {
            it.copy(
                promptInput = "",
                isSendingChat = true,
                streamingReply = "",
                chatError = null
            )
        }

        chatJob = viewModelScope.launch {
            val existingConvId = activeConversationIdFlow.value
            val currentCount = baseIndex.toLong()

            // Persist user turn to Firestore IN PARALLEL so AI starts streaming at 0ms with zero DB wait!
            val persistUserDeferred = async(Dispatchers.IO) {
                try {
                    var convId = existingConvId
                    if (convId.isNullOrBlank()) {
                        val created = workspaceRepository.createConversation(
                            title = text.take(60),
                            activeAgent = specialist?.name,
                            firstPreview = text.take(180)
                        )
                        convId = created.getOrNull()
                        if (!convId.isNullOrBlank()) {
                            activeConversationIdFlow.value = convId
                            _uiState.update { it.copy(activeConversationId = convId) }
                        }
                    }
                    if (!convId.isNullOrBlank()) {
                        workspaceRepository.appendMessage(
                            conversationId = convId,
                            role = "user",
                            senderLabel = "YOU",
                            content = text,
                            newMessageCount = currentCount + 1L
                        )
                    }
                    convId
                } catch (err: Exception) {
                    Log.w(VM_TAG, "Background user message sync failed: ${err.localizedMessage}")
                    existingConvId
                }
            }

            try {
                var finalReply = ""
                val activeTier = _uiState.value.intelligenceTier
                val activeProfile = _uiState.value.capabilityProfile
                aiRepository.streamChatReply(
                    history = priorMessages,
                    userPrompt = text,
                    activeSpecialist = specialist,
                    agentApiConfig = agentConfig,
                    activeProject = activeProject,
                    intelligenceTier = activeTier,
                    capabilityProfile = activeProfile
                ).collect { partial ->
                    finalReply = partial
                    _uiState.update { it.copy(streamingReply = partial) }
                }

                val assistantLabel = specialist?.name?.uppercase() ?: "HITLER AI"
                val optimisticAssistantMsg = ChatMessage(
                    id = "opt_a_${System.nanoTime()}",
                    userId = currentUserId,
                    role = "assistant",
                    senderLabel = assistantLabel,
                    content = finalReply
                )
                pendingOptimisticMessagesFlow.update {
                    it + PendingOptimisticMessage(minSyncedIndex = baseIndex + 1, message = optimisticAssistantMsg)
                }

                val shouldSpeak = _uiState.value.autoSpeakReplies ||
                    _uiState.value.wakeWordEnabled ||
                    _uiState.value.destination == WorkspaceDestination.VOICE_ASSISTANT
                _uiState.update {
                    it.copy(
                        isSendingChat = false,
                        streamingReply = "",
                        pendingSpokenEvent = if (shouldSpeak) {
                            SpokenUtteranceEvent(
                                agentName = specialist?.name ?: "Jarvis",
                                text = finalReply.take(400)
                            )
                        } else it.pendingSpokenEvent
                    )
                }

                // Finish Firestore assistant message sync asynchronously without blocking UI responsiveness
                viewModelScope.launch(Dispatchers.IO) {
                    val syncedConvId = persistUserDeferred.await()
                    if (!syncedConvId.isNullOrBlank()) {
                        workspaceRepository.appendMessage(
                            conversationId = syncedConvId,
                            role = "assistant",
                            senderLabel = assistantLabel,
                            content = finalReply,
                            newMessageCount = currentCount + 2L
                        ).onFailure { err ->
                            Log.w(VM_TAG, "Background assistant sync failed: ${err.localizedMessage}")
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Chat request failed", e)
                _uiState.update {
                    it.copy(
                        isSendingChat = false,
                        streamingReply = "",
                        chatError = e.localizedMessage ?: "Unable to complete AI request."
                    )
                }
            }
        }
    }

    private fun sendTemporaryPrompt(
        text: String,
        specialist: AiSpecialist?,
        agentConfig: AgentApiConfig?,
        activeProject: WorkspaceProject?
    ) {
        val priorMessages = _uiState.value.temporaryMessages
        val userMsg = ChatMessage(
            id = "temp_u_${System.currentTimeMillis()}",
            userId = currentUserId,
            role = "user",
            senderLabel = "YOU",
            content = text
        )

        _uiState.update {
            it.copy(
                promptInput = "",
                temporaryMessages = priorMessages + userMsg,
                isSendingChat = true,
                streamingReply = "",
                chatError = null
            )
        }

        chatJob = viewModelScope.launch {
            try {
                var finalReply = ""
                val activeTier = _uiState.value.intelligenceTier
                val activeProfile = _uiState.value.capabilityProfile
                aiRepository.streamChatReply(
                    history = priorMessages,
                    userPrompt = text,
                    activeSpecialist = specialist,
                    agentApiConfig = agentConfig,
                    activeProject = activeProject,
                    intelligenceTier = activeTier,
                    capabilityProfile = activeProfile
                ).collect { partial ->
                    finalReply = partial
                    _uiState.update { it.copy(streamingReply = partial) }
                }

                val assistantLabel = specialist?.name?.uppercase() ?: "HITLER AI"
                val assistantMsg = ChatMessage(
                    id = "temp_a_${System.currentTimeMillis()}",
                    userId = currentUserId,
                    role = "assistant",
                    senderLabel = assistantLabel,
                    content = finalReply
                )

                _uiState.update {
                    it.copy(
                        temporaryMessages = it.temporaryMessages + assistantMsg,
                        isSendingChat = false,
                        streamingReply = ""
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Temporary chat request failed", e)
                _uiState.update {
                    it.copy(
                        isSendingChat = false,
                        streamingReply = "",
                        chatError = e.localizedMessage ?: "Unable to complete AI request."
                    )
                }
            }
        }
    }

    private fun runCouncil(prompt: String) {
        if (_uiState.value.isCouncilRunning) return
        val configs = _uiState.value.agentApiConfigs
        val project = _uiState.value.activeProject

        _uiState.update {
            it.copy(
                promptInput = "",
                isCouncilRunning = true,
                selectedCouncilSession = null,
                councilError = null,
                liveCouncilProgress = CouncilProgress(
                    prompt = prompt,
                    activeSpecialist = WorkspaceCatalog.councilOrder.first().name,
                    turns = emptyMap(),
                    synthesis = "",
                    isComplete = false
                )
            )
        }

        councilJob = viewModelScope.launch {
            try {
                val activeTier = _uiState.value.intelligenceTier
                val activeProfile = _uiState.value.capabilityProfile
                val result = aiRepository.runCouncilSession(
                    prompt = prompt,
                    agentApiConfigs = configs,
                    activeProject = project,
                    intelligenceTier = activeTier,
                    capabilityProfile = activeProfile
                ) { progress ->
                    _uiState.update { it.copy(liveCouncilProgress = progress) }
                }

                val savedLocal = if (currentUserId.isNotBlank()) {
                    councilHistoryRepository.saveSession(
                        userId = currentUserId,
                        prompt = result.prompt,
                        turns = result.turns,
                        synthesis = result.synthesis
                    )
                } else null

                workspaceRepository.saveCouncilSession(
                    prompt = result.prompt,
                    turns = result.turns,
                    synthesis = result.synthesis
                ).onFailure { err ->
                    Log.w(VM_TAG, "Cloud backup of council session failed: ${err.localizedMessage}")
                }

                _uiState.update {
                    it.copy(
                        isCouncilRunning = false,
                        selectedCouncilSession = savedLocal,
                        pendingSpokenEvent = if (it.autoSpeakReplies) {
                            SpokenUtteranceEvent(
                                agentName = "Head",
                                text = "Council synthesis ready, Boss. ${result.synthesis.take(320)}"
                            )
                        } else it.pendingSpokenEvent
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Council execution failed", e)
                _uiState.update {
                    it.copy(
                        isCouncilRunning = false,
                        councilError = e.localizedMessage ?: "Five-AI Council failed."
                    )
                }
            }
        }
    }

    fun dispatchPluginCommand(
        command: MobilePluginCommand,
        speakingAgent: String = _uiState.value.activeSpecialist?.name ?: "Jarvis"
    ) {
        _uiState.update {
            it.copy(
                pendingPluginEvent = PendingPluginEvent(
                    command = command,
                    speakingAgent = speakingAgent
                )
            )
        }
    }

    fun consumePendingPluginEvent() {
        _uiState.update { it.copy(pendingPluginEvent = null) }
    }

    fun consumePendingSpokenEvent() {
        _uiState.update { it.copy(pendingSpokenEvent = null) }
    }

    fun togglePlugin(plugin: MobilePluginId) {
        val current = _uiState.value.enabledPluginIds.toMutableSet()
        if (current.contains(plugin.id)) {
            current.remove(plugin.id)
        } else {
            current.add(plugin.id)
        }
        preferences.saveEnabledPlugins(current)
        _uiState.update { it.copy(enabledPluginIds = current) }
    }

    fun saveAgentApiConfig(config: AgentApiConfig) {
        preferences.saveAgentApiConfig(config)
        val updated = _uiState.value.agentApiConfigs.toMutableMap()
        updated[config.agentName] = config
        _uiState.update {
            it.copy(
                agentApiConfigs = updated,
                statusMessage = if (config.isUsingCustomKey) {
                    "${config.agentName} connected to ${config.provider.displayName}."
                } else {
                    "${config.agentName} set to built-in HELIX Neural Core."
                }
            )
        }
    }

    fun openAdBlockerBrowser(url: String = "hub://shield") {
        _uiState.update { it.copy(adBlockerBrowserUrl = url) }
    }

    fun closeAdBlockerBrowser() {
        _uiState.update { it.copy(adBlockerBrowserUrl = null) }
    }

    fun setGlobalShieldEnabled(enabled: Boolean) {
        val current = _uiState.value.enabledPluginIds.toMutableSet()
        if (enabled) {
            current.add(MobilePluginId.AD_BLOCKER.id)
        } else {
            current.remove(MobilePluginId.AD_BLOCKER.id)
        }
        preferences.saveEnabledPlugins(current)
        _uiState.update { it.copy(enabledPluginIds = current) }
    }

    fun setShieldServiceEnabled(serviceId: String, enabled: Boolean) {
        val updatedDisabled = _uiState.value.disabledShieldServiceIds.toMutableSet()
        if (enabled) {
            updatedDisabled.remove(serviceId)
        } else {
            updatedDisabled.add(serviceId)
        }
        preferences.saveDisabledShieldServiceIds(updatedDisabled)
        _uiState.update { it.copy(disabledShieldServiceIds = updatedDisabled) }
    }

    fun setAllShieldServicesEnabled(enabled: Boolean) {
        val updatedDisabled = if (enabled) {
            emptySet()
        } else {
            adBlockerShieldShortcuts.map { it.id }.toSet()
        }
        preferences.saveDisabledShieldServiceIds(updatedDisabled)
        val updatedPlugins = _uiState.value.enabledPluginIds.toMutableSet()
        if (enabled) {
            updatedPlugins.add(MobilePluginId.AD_BLOCKER.id)
            preferences.saveEnabledPlugins(updatedPlugins)
        }
        _uiState.update {
            it.copy(
                enabledPluginIds = updatedPlugins,
                disabledShieldServiceIds = updatedDisabled,
                statusMessage = if (enabled) {
                    "Global Shield enabled for all ${adBlockerShieldShortcuts.size} services."
                } else {
                    "Paused ad blocking across all individual services."
                }
            )
        }
    }

    fun setCategoryShieldServicesEnabled(category: ShieldCategory, enabled: Boolean) {
        val categoryIds = adBlockerShieldShortcuts.filter { it.category == category }.map { it.id }
        val updatedDisabled = _uiState.value.disabledShieldServiceIds.toMutableSet()
        if (enabled) {
            updatedDisabled.removeAll(categoryIds.toSet())
        } else {
            updatedDisabled.addAll(categoryIds)
        }
        preferences.saveDisabledShieldServiceIds(updatedDisabled)
        _uiState.update { it.copy(disabledShieldServiceIds = updatedDisabled) }
    }

    fun recordAdBlocked() {
        val next = _uiState.value.totalBlockedAdsCount + 1
        preferences.saveTotalBlockedAdsCount(next)
        _uiState.update { it.copy(totalBlockedAdsCount = next) }
    }

    fun createProject(
        title: String,
        description: String,
        instructions: String,
        preferredAgent: String,
        linkedPlugins: List<String>
    ) {
        viewModelScope.launch {
            workspaceRepository.createProject(
                title = title,
                description = description,
                instructions = instructions,
                preferredAgent = preferredAgent,
                linkedPlugins = linkedPlugins
            ).onSuccess {
                showStatus("Project \"$title\" created and synced.")
            }.onFailure { err ->
                showStatus(err.localizedMessage ?: "Could not create project.")
            }
        }
    }

    fun openProject(project: WorkspaceProject) {
        val specialist = WorkspaceCatalog.specialistByName(project.preferredAgent)
        val targetDest = if (project.preferredAgent.equals("Council", ignoreCase = true)) {
            WorkspaceDestination.COUNCIL
        } else {
            WorkspaceDestination.CHAT
        }
        _uiState.update {
            it.copy(
                activeProject = project,
                activeSpecialist = specialist,
                destination = targetDest,
                statusMessage = "Active project: ${project.title}"
            )
        }
    }

    fun clearActiveProject() {
        _uiState.update { it.copy(activeProject = null) }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            workspaceRepository.deleteProject(projectId).onSuccess {
                _uiState.update { current ->
                    current.copy(
                        activeProject = if (current.activeProject?.id == projectId) null else current.activeProject
                    )
                }
                showStatus("Project removed.")
            }.onFailure { err ->
                showStatus(err.localizedMessage ?: "Could not delete project.")
            }
        }
    }

    fun openLocalCouncilSession(session: CouncilSessionEntity) {
        _uiState.update {
            it.copy(
                destination = WorkspaceDestination.COUNCIL,
                selectedCouncilSession = session,
                liveCouncilProgress = null,
                councilError = null
            )
        }
    }

    fun startNewCouncilSession() {
        councilJob?.cancel()
        _uiState.update {
            it.copy(
                isCouncilRunning = false,
                selectedCouncilSession = null,
                liveCouncilProgress = null,
                councilError = null
            )
        }
    }

    fun updateCouncilSearchQuery(query: String) {
        councilSearchQueryFlow.value = query
        _uiState.update { it.copy(councilSearchQuery = query) }
    }

    fun deleteLocalCouncilSession(sessionId: Long) {
        if (currentUserId.isBlank()) return
        viewModelScope.launch {
            try {
                councilHistoryRepository.deleteSession(sessionId, currentUserId)
                _uiState.update { current ->
                    val clearSelection = current.selectedCouncilSession?.id == sessionId
                    current.copy(
                        selectedCouncilSession = if (clearSelection) null else current.selectedCouncilSession,
                        liveCouncilProgress = if (clearSelection) null else current.liveCouncilProgress
                    )
                }
                showStatus("Council session deleted from local history.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Failed to delete local council session", e)
                showStatus("Could not delete council session.")
            }
        }
    }

    fun saveToLibrary(title: String, category: String, content: String) {
        viewModelScope.launch {
            workspaceRepository.saveLibraryItem(title, category, content).onSuccess {
                showStatus("Saved to Library.")
            }.onFailure { err ->
                showStatus(err.localizedMessage ?: "Could not save item.")
            }
        }
    }

    fun deleteLibraryItem(itemId: String) {
        viewModelScope.launch {
            workspaceRepository.deleteLibraryItem(itemId).onSuccess {
                showStatus("Removed from Library.")
            }.onFailure { err ->
                showStatus(err.localizedMessage ?: "Could not remove item.")
            }
        }
    }

    fun selectBackgroundPreset(preset: WorkspaceBackgroundPreset) {
        preferences.saveBackgroundPreset(preset)
        _uiState.update { it.copy(backgroundPreset = preset) }
    }

    fun selectIntelligenceTier(tier: AiIntelligenceTier, speakConfirmation: Boolean = false) {
        preferences.saveIntelligenceTier(tier)
        _uiState.update { current ->
            current.copy(
                intelligenceTier = tier,
                statusMessage = "${tier.shortCode} mode active — ${tier.fullName}",
                pendingSpokenEvent = if (speakConfirmation) {
                    SpokenUtteranceEvent(
                        agentName = current.activeSpecialist?.name ?: "Jarvis",
                        text = "${tier.fullName} mode activated, Boss."
                    )
                } else current.pendingSpokenEvent
            )
        }
    }

    private fun parseIntelligenceTierSwitchCommand(text: String): AiIntelligenceTier? {
        val regex = Regex(
            "^(?:please\\s+)?(?:switch|change|set|activate|enable|use|enter|turn\\s+on)\\s+(?:intelligence\\s+)?(?:tier\\s+|level\\s+|mode\\s+)?(?:to\\s+)?(ani|agi|asi|artificial\\s+narrow\\s+intelligence|artificial\\s+general\\s+intelligence|artificial\\s+super\\s*intelligence)(?:\\s+(?:mode|tier|level))?[.!?]*$",
            RegexOption.IGNORE_CASE
        )
        val match = regex.find(text.trim()) ?: return null
        val token = match.groupValues[1].lowercase().replace(Regex("\\s+"), " ").trim()
        return when {
            token == "ani" || token.contains("narrow") -> AiIntelligenceTier.ANI
            token == "agi" || token.contains("general") -> AiIntelligenceTier.AGI
            token == "asi" || token.contains("super") -> AiIntelligenceTier.ASI
            else -> null
        }
    }

    fun selectCapabilityProfile(profile: AiCapabilityProfile, speakConfirmation: Boolean = false) {
        preferences.saveCapabilityProfile(profile)
        _uiState.update { current ->
            current.copy(
                capabilityProfile = profile,
                statusMessage = "${profile.title} active",
                pendingSpokenEvent = if (speakConfirmation) {
                    SpokenUtteranceEvent(
                        agentName = current.activeSpecialist?.name ?: "Jarvis",
                        text = "${profile.title} engine activated, Boss."
                    )
                } else current.pendingSpokenEvent
            )
        }
    }

    private fun parseCapabilityProfileSwitchCommand(text: String): AiCapabilityProfile? {
        val regex = Regex(
            "^(?:please\\s+)?(?:switch|change|set|activate|enable|use)\\s+(?:engine\\s+|profile\\s+|mode\\s+)?(?:to\\s+)?(auto|auto[- ]apex|heavy\\s+reasoning|coding|code\\s*(?:and|&)\\s*logic|deep\\s+reasoning|all[- ]rounder|workspace|workspace\\s+apps|mail\\s*(?:and|&)\\s*docs)(?:\\s+(?:mode|engine|profile))?[.!?]*$",
            RegexOption.IGNORE_CASE
        )
        val match = regex.find(text.trim()) ?: return null
        val token = match.groupValues[1].lowercase().trim()
        return when {
            token.startsWith("auto") -> AiCapabilityProfile.AUTO
            token.contains("heavy") || token.contains("code") || token.contains("coding") || token.contains("deep") ->
                AiCapabilityProfile.DEEP_REASONING_CODE
            token.contains("all") -> AiCapabilityProfile.ALL_ROUNDER
            token.contains("workspace") || token.contains("mail") || token.contains("docs") ->
                AiCapabilityProfile.WORKSPACE_SUITE
            else -> null
        }
    }

    fun setAmbientGlowEnabled(enabled: Boolean) {
        preferences.setAmbientGlowEnabled(enabled)
        _uiState.update { it.copy(ambientGlowEnabled = enabled) }
    }

    fun setAutoSpeakReplies(enabled: Boolean) {
        preferences.setAutoSpeakRepliesEnabled(enabled)
        _uiState.update { it.copy(autoSpeakReplies = enabled) }
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        preferences.setHapticFeedbackEnabled(enabled)
        _uiState.update { it.copy(hapticFeedbackEnabled = enabled) }
    }

    fun setPluginsTab(tab: PluginsTab) {
        _uiState.update { it.copy(activePluginsTab = tab) }
    }

    fun openPluginsTab(tab: PluginsTab) {
        _uiState.update {
            it.copy(
                destination = WorkspaceDestination.PLUGINS,
                activePluginsTab = tab
            )
        }
    }

    fun updateUserDisplayName(newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        if (currentUserId.isNotBlank()) {
            preferences.saveUserPreferredName(currentUserId, trimmed)
        }
        _uiState.update {
            it.copy(
                userDisplayName = trimmed,
                statusMessage = "Profile name updated to $trimmed."
            )
        }
    }

    fun updateUserEmailHint(newEmail: String) {
        val trimmed = newEmail.trim()
        if (currentUserId.isNotBlank()) {
            preferences.saveUserEmailHint(currentUserId, trimmed)
        }
        _uiState.update { current ->
            val combined = listOfNotNull(
                current.userPhoneNumber.takeIf { it.isNotBlank() },
                trimmed.takeIf { it.isNotBlank() }
            ).distinct().joinToString(" · ")
            current.copy(
                userEmailOnly = trimmed,
                userEmail = combined,
                statusMessage = "Email updated."
            )
        }
    }

    fun updateUserPhoneNumber(newPhone: String) {
        val trimmed = newPhone.trim()
        if (currentUserId.isNotBlank()) {
            preferences.saveUserMobileNumber(currentUserId, trimmed)
        }
        _uiState.update { current ->
            val combined = listOfNotNull(
                trimmed.takeIf { it.isNotBlank() },
                current.userEmailOnly.takeIf { it.isNotBlank() }
            ).distinct().joinToString(" · ")
            current.copy(
                userPhoneNumber = trimmed,
                userEmail = combined,
                statusMessage = "Phone number updated."
            )
        }
    }

    fun updateUserAgeLabel(ageLabel: String) {
        val trimmed = ageLabel.trim()
        if (trimmed.isBlank()) return
        if (currentUserId.isNotBlank()) {
            preferences.saveUserAgeLabel(currentUserId, trimmed)
        }
        _uiState.update {
            it.copy(
                userAgeLabel = trimmed,
                statusMessage = "Age updated."
            )
        }
    }

    fun saveProfilePhotoFromUri(context: Context, uri: Uri) {
        val appCtx = context.applicationContext
        val uid = currentUserId.ifBlank { "default" }
        val previousPath = _uiState.value.userProfilePhotoPath
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                try {
                    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    appCtx.contentResolver.openInputStream(uri)?.use { input ->
                        BitmapFactory.decodeStream(input, null, boundsOpts)
                    }
                    val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
                    var sampleSize = 1
                    while (maxDim / sampleSize > 768) {
                        sampleSize *= 2
                    }
                    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    val raw = appCtx.contentResolver.openInputStream(uri)?.use { input ->
                        BitmapFactory.decodeStream(input, null, decodeOpts)
                    } ?: return@withContext null

                    persistSquareAvatarBitmap(appCtx, uid, raw, previousPath)
                } catch (e: Exception) {
                    Log.w(VM_TAG, "Unable to decode selected profile image", e)
                    null
                }
            }
            if (savedPath != null) {
                preferences.saveUserProfilePhotoPath(uid, savedPath)
                _uiState.update {
                    it.copy(
                        userProfilePhotoPath = savedPath,
                        statusMessage = "Profile photo updated."
                    )
                }
            } else {
                showStatus("Could not load that image. Please try another photo.")
            }
        }
    }

    fun saveProfilePhotoBitmap(context: Context, bitmap: Bitmap) {
        val appCtx = context.applicationContext
        val uid = currentUserId.ifBlank { "default" }
        val previousPath = _uiState.value.userProfilePhotoPath
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                try {
                    persistSquareAvatarBitmap(appCtx, uid, bitmap, previousPath)
                } catch (e: Exception) {
                    Log.w(VM_TAG, "Unable to save captured profile photo", e)
                    null
                }
            }
            if (savedPath != null) {
                preferences.saveUserProfilePhotoPath(uid, savedPath)
                _uiState.update {
                    it.copy(
                        userProfilePhotoPath = savedPath,
                        statusMessage = "Profile photo updated."
                    )
                }
            } else {
                showStatus("Could not save captured photo.")
            }
        }
    }

    fun removeProfilePhoto() {
        val uid = currentUserId.ifBlank { "default" }
        val oldPath = _uiState.value.userProfilePhotoPath
        preferences.saveUserProfilePhotoPath(uid, null)
        _uiState.update {
            it.copy(
                userProfilePhotoPath = null,
                statusMessage = "Profile photo removed."
            )
        }
        if (!oldPath.isNullOrBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    File(oldPath).delete()
                } catch (_: Exception) {
                    // Ignore cleanup errors
                }
            }
        }
    }

    private fun persistSquareAvatarBitmap(
        appCtx: Context,
        uid: String,
        source: Bitmap,
        previousPath: String?
    ): String? {
        val side = minOf(source.width, source.height).coerceAtLeast(1)
        val xOff = ((source.width - side) / 2).coerceAtLeast(0)
        val yOff = ((source.height - side) / 2).coerceAtLeast(0)
        val square = Bitmap.createBitmap(source, xOff, yOff, side, side)
        val targetSize = minOf(side, 512)
        val scaled = if (side > targetSize) {
            Bitmap.createScaledBitmap(square, targetSize, targetSize, true)
        } else {
            square
        }

        val dir = File(appCtx.filesDir, "profile_avatars").apply { mkdirs() }
        val outFile = File(dir, "avatar_${uid}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        if (scaled !== square) scaled.recycle()
        if (square !== source) square.recycle()

        if (!previousPath.isNullOrBlank() && previousPath != outFile.absolutePath) {
            try {
                File(previousPath).delete()
            } catch (_: Exception) {
                // Ignore old file deletion error
            }
        }
        return if (outFile.exists() && outFile.length() > 0L) outFile.absolutePath else null
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        _uiState.update {
            it.copy(
                wakeWordEnabled = enabled,
                wakePhaseText = if (enabled) it.wakePhaseText else null
            )
        }
    }

    fun setWakePhaseText(phase: String?) {
        _uiState.update { it.copy(wakePhaseText = phase) }
    }

    fun openVoicePicker(agentKey: String = _uiState.value.activeSpecialist?.name ?: "Jarvis") {
        _uiState.update { current ->
            val returnTo = if (current.destination == WorkspaceDestination.VOICE_PICKER) {
                current.previousDestinationBeforeVoicePicker
            } else {
                current.destination
            }
            current.copy(
                destination = WorkspaceDestination.VOICE_PICKER,
                voicePickerTargetAgent = agentKey,
                previousDestinationBeforeVoicePicker = returnTo
            )
        }
    }

    fun closeVoicePicker() {
        _uiState.update { current ->
            current.copy(destination = current.previousDestinationBeforeVoicePicker)
        }
    }

    fun saveAgentVoiceSelection(agentKey: String, selection: AgentVoiceSelection) {
        preferences.saveAgentVoiceSelection(agentKey, selection)
        _uiState.update { current ->
            val updated = current.agentVoiceSelections.toMutableMap()
            updated[agentKey] = selection
            current.copy(agentVoiceSelections = updated)
        }
    }

    fun applyVoiceSelectionToAll(selection: AgentVoiceSelection) {
        val updated = _uiState.value.agentVoiceSelections.toMutableMap()
        WorkspaceCatalog.voiceAgentKeys.forEach { key ->
            preferences.saveAgentVoiceSelection(key, selection)
            updated[key] = selection
        }
        val presetName = WorkspaceCatalog.voicePresetById(selection.voiceId).name
        _uiState.update {
            it.copy(
                agentVoiceSelections = updated,
                statusMessage = "Voice \"$presetName\" applied to all AIs."
            )
        }
    }

    fun selectVoiceStyleMode(mode: VoiceStyleMode) {
        preferences.saveVoiceStyleMode(mode)
        _uiState.update { it.copy(voiceStyleMode = mode) }
    }

    fun selectVoiceLanguage(language: VoiceLanguageOption) {
        preferences.saveVoiceLanguage(language)
        _uiState.update {
            it.copy(
                voiceLanguage = language,
                statusMessage = "Voice language set to ${language.displayName}."
            )
        }
    }

    fun selectVoiceSpeed(speed: VoiceSpeedOption) {
        preferences.saveVoiceSpeed(speed)
        _uiState.update {
            it.copy(
                voiceSpeed = speed,
                statusMessage = "Voice speed set to ${speed.displayName}."
            )
        }
    }

    fun selectDictationLanguage(language: DictationLanguageOption) {
        preferences.saveDictationLanguage(language)
        _uiState.update {
            it.copy(
                dictationLanguage = language,
                statusMessage = "Dictation language set to ${language.displayName}."
            )
        }
    }

    fun setRemoteSetupCompleted(completed: Boolean) {
        preferences.setRemoteSetupCompleted(completed)
        _uiState.update { it.copy(remoteSetupCompleted = completed) }
    }

    fun pairRemoteDevice(name: String, rawAddress: String, osLabel: String) {
        val digits = rawAddress.filter { it.isDigit() }.take(9)
        if (digits.length < 6) {
            showStatus("Enter a valid 9-digit Remote Desk ID.")
            return
        }
        val formatted = digits.chunked(3).joinToString(" ")
        val cleanName = name.trim().ifBlank { "Desktop $formatted" }
        val existing = _uiState.value.remoteDevices
        val newDevice = RemoteDesktopDevice(
            id = "desk_${System.currentTimeMillis()}",
            name = cleanName,
            deskAddress = formatted,
            osLabel = osLabel.ifBlank { "Windows" },
            lastConnectedLabel = "Ready"
        )
        val updated = listOf(newDevice) + existing.filterNot { it.deskAddress == formatted }
        preferences.saveRemoteDevices(updated)
        preferences.setRemoteSetupCompleted(true)
        _uiState.update {
            it.copy(
                remoteSetupCompleted = true,
                remoteDevices = updated,
                connectedRemoteDevice = newDevice,
                statusMessage = "Connected to $cleanName ($formatted)"
            )
        }
    }

    fun connectRemoteDevice(device: RemoteDesktopDevice) {
        val updated = _uiState.value.remoteDevices.map {
            if (it.id == device.id) it.copy(lastConnectedLabel = "Active now") else it
        }
        preferences.saveRemoteDevices(updated)
        preferences.setRemoteSetupCompleted(true)
        _uiState.update {
            it.copy(
                remoteSetupCompleted = true,
                remoteDevices = updated,
                connectedRemoteDevice = device.copy(lastConnectedLabel = "Active now"),
                statusMessage = "Remote session active: ${device.name} (${device.deskAddress})"
            )
        }
    }

    fun connectByDeskAddress(rawAddress: String) {
        val digits = rawAddress.filter { it.isDigit() }.take(9)
        if (digits.length < 6) {
            showStatus("Enter a valid Remote Desk ID (6–9 digits).")
            return
        }
        val formatted = digits.chunked(3).joinToString(" ")
        val existing = _uiState.value.remoteDevices.firstOrNull { it.deskAddress == formatted }
        if (existing != null) {
            connectRemoteDevice(existing)
        } else {
            pairRemoteDevice(name = "Remote PC", rawAddress = digits, osLabel = "Desktop")
        }
    }

    fun disconnectRemoteDevice() {
        val current = _uiState.value.connectedRemoteDevice ?: return
        _uiState.update {
            it.copy(
                connectedRemoteDevice = null,
                statusMessage = "Disconnected from ${current.name}."
            )
        }
    }

    fun removeRemoteDevice(deviceId: String) {
        val updated = _uiState.value.remoteDevices.filterNot { it.id == deviceId }
        preferences.saveRemoteDevices(updated)
        _uiState.update { current ->
            current.copy(
                remoteDevices = updated,
                connectedRemoteDevice = if (current.connectedRemoteDevice?.id == deviceId) null else current.connectedRemoteDevice,
                statusMessage = "Removed remote desktop device."
            )
        }
    }

    fun setVoiceListening(listening: Boolean) {
        _uiState.update { it.copy(isVoiceListening = listening) }
    }

    fun setVoiceSpeaking(speaking: Boolean) {
        _uiState.update { it.copy(isVoiceSpeaking = speaking) }
    }

    fun setVoiceAmplitude(amplitude: Float) {
        _uiState.update { it.copy(voiceAmplitude = amplitude) }
    }

    fun dismissVoiceInfoCard() {
        preferences.setVoiceInfoCardDismissed(true)
        _uiState.update { it.copy(voiceInfoCardDismissed = true) }
    }

    fun saveAgentOrbGif(agentKey: String, filePath: String) {
        preferences.saveAgentOrbGifPath(agentKey, filePath)
        _uiState.update { current ->
            val updated = current.customOrbGifPaths.toMutableMap()
            updated[agentKey] = filePath
            current.copy(
                customOrbGifPaths = updated,
                statusMessage = if (agentKey == "Council") {
                    "Custom GIF orb applied to all 5 AIs."
                } else {
                    "Custom GIF orb saved for $agentKey."
                }
            )
        }
    }

    fun clearAgentOrbGif(agentKey: String) {
        val oldPath = _uiState.value.customOrbGifPaths[agentKey]
        preferences.saveAgentOrbGifPath(agentKey, null)
        if (!oldPath.isNullOrBlank()) {
            try {
                java.io.File(oldPath).delete()
            } catch (_: Exception) {
                // Ignore cleanup errors
            }
        }
        _uiState.update { current ->
            val updated = current.customOrbGifPaths.toMutableMap()
            updated.remove(agentKey)
            current.copy(
                customOrbGifPaths = updated,
                statusMessage = "Restored holographic energy orb video."
            )
        }
    }

    fun setSettingsDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showSettingsDialog = visible) }
    }

    fun checkForAppUpdates(manual: Boolean = false) {
        if (_uiState.value.isCheckingForUpdate) return
        _uiState.update { it.copy(isCheckingForUpdate = true) }
        viewModelScope.launch {
            val result = versionCheckManager.checkForUpdate(forceRefresh = manual)
            result.onSuccess { info ->
                _uiState.update { current ->
                    current.copy(
                        appUpdateInfo = info,
                        isCheckingForUpdate = false,
                        showUpdateDialog = if (info.isUpdateAvailable) true else current.showUpdateDialog,
                        statusMessage = when {
                            manual && !info.isUpdateAvailable ->
                                "Hitler AI v${info.currentVersionName} is up to date."
                            else -> current.statusMessage
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update { current ->
                    current.copy(
                        isCheckingForUpdate = false,
                        statusMessage = if (manual) {
                            err.localizedMessage ?: "Unable to check for updates right now."
                        } else {
                            current.statusMessage
                        }
                    )
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update { current ->
            if (current.appUpdateInfo.isMandatory) current
            else current.copy(showUpdateDialog = false)
        }
    }

    fun showStatus(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appCtx = context.applicationContext
            return WorkspaceViewModel(
                workspaceRepository = WorkspaceRepository(appCtx),
                councilHistoryRepository = CouncilHistoryRepository(appCtx),
                aiRepository = AiRepository(),
                preferences = WorkspacePreferences(appCtx)
            ) as T
        }
    }
}
