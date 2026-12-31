package com.tcprivatelimited.hitlerai.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tcprivatelimited.hitlerai.R
import com.tcprivatelimited.hitlerai.data.model.AiCapabilityProfile
import com.tcprivatelimited.hitlerai.data.model.AiIntelligenceTier
import com.tcprivatelimited.hitlerai.data.model.Conversation
import com.tcprivatelimited.hitlerai.data.model.MobilePluginId
import com.tcprivatelimited.hitlerai.data.model.PluginsTab
import com.tcprivatelimited.hitlerai.data.model.WorkspaceCatalog
import com.tcprivatelimited.hitlerai.data.model.WorkspaceDestination
import com.tcprivatelimited.hitlerai.firebase.AppVersionCheckManager
import com.tcprivatelimited.hitlerai.firebase.uploadChatAttachment
import com.tcprivatelimited.hitlerai.firebase.signOutUser
import com.tcprivatelimited.hitlerai.plugins.MobilePluginCommand
import com.tcprivatelimited.hitlerai.plugins.MobilePluginController
import com.tcprivatelimited.hitlerai.ui.screens.AdBlockerBrowserDialog
import com.tcprivatelimited.hitlerai.ui.screens.AgentXScreen
import com.tcprivatelimited.hitlerai.ui.screens.AgentsScreen
import com.tcprivatelimited.hitlerai.ui.screens.AppUpdateDialog
import com.tcprivatelimited.hitlerai.ui.screens.ChatWorkspaceScreen
import com.tcprivatelimited.hitlerai.ui.screens.CouncilScreen
import com.tcprivatelimited.hitlerai.ui.screens.CustomizeScreen
import com.tcprivatelimited.hitlerai.ui.screens.LibraryScreen
import com.tcprivatelimited.hitlerai.ui.screens.PluginsScreen
import com.tcprivatelimited.hitlerai.ui.screens.ProfileScreen
import com.tcprivatelimited.hitlerai.ui.screens.ProjectsScreen
import com.tcprivatelimited.hitlerai.ui.screens.SettingsScreen
import com.tcprivatelimited.hitlerai.ui.screens.StudioHubScreen
import com.tcprivatelimited.hitlerai.ui.screens.UserProfileAvatar
import com.tcprivatelimited.hitlerai.ui.screens.VoiceAssistantScreen
import com.tcprivatelimited.hitlerai.ui.screens.VoicePickerScreen
import com.tcprivatelimited.hitlerai.ui.screens.WakeAmbientOverlay
import com.tcprivatelimited.hitlerai.ui.theme.HelixTheme
import com.tcprivatelimited.hitlerai.ui.theme.LocalWorkspacePreset
import com.tcprivatelimited.hitlerai.ui.theme.LogoCoral
import com.tcprivatelimited.hitlerai.ui.theme.LogoViolet
import com.tcprivatelimited.hitlerai.ui.theme.WorkspaceBackgroundCanvas
import com.tcprivatelimited.hitlerai.voice.VoiceAssistantController
import com.tcprivatelimited.hitlerai.voice.WakeWordEventBus
import com.tcprivatelimited.hitlerai.voice.WakeWordForegroundService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceShell(
    currentUserId: String,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val vm: WorkspaceViewModel = viewModel(
        key = currentUserId,
        factory = WorkspaceViewModel.Factory(context)
    )

    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val conversationsState by vm.conversationsState.collectAsStateWithLifecycle()
    val messagesState by vm.messagesState.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val promptFocusRequester = remember { FocusRequester() }

    var showQuickActionsSheet by remember { mutableStateOf(false) }

    val voiceController = remember(context) {
        VoiceAssistantController(
            context = context,
            onDictationResult = { spoken -> vm.appendDictatedText(spoken) },
            onVoiceConversationInput = { spoken -> vm.submitLiveVoicePrompt(spoken) },
            onWakeCommand = { agent, command -> vm.submitWakeCommand(agent, command) },
            onCouncilWakeCommand = { command -> vm.submitCouncilWakeCommand(command) },
            onAgentCalled = { agent -> vm.onAgentCalledByVoice(agent) },
            onStatusMessage = { msg -> vm.showStatus(msg) },
            onWakeStateChanged = { enabled -> vm.setWakeWordEnabled(enabled) },
            onListeningStateChanged = { listening -> vm.setVoiceListening(listening) },
            onSpeakingStateChanged = { speaking -> vm.setVoiceSpeaking(speaking) },
            onVoiceAmplitudeChanged = { amp -> vm.setVoiceAmplitude(amp) },
            onWakePhaseChanged = { phase -> vm.setWakePhaseText(phase) }
        )
    }

    LaunchedEffect(uiState.agentVoiceSelections) {
        voiceController.updateVoiceSelections(uiState.agentVoiceSelections)
    }

    LaunchedEffect(
        uiState.voiceStyleMode,
        uiState.voiceLanguage,
        uiState.voiceSpeed,
        uiState.dictationLanguage
    ) {
        voiceController.updateVoiceDictationSettings(
            style = uiState.voiceStyleMode,
            language = uiState.voiceLanguage,
            speed = uiState.voiceSpeed,
            dictationLanguage = uiState.dictationLanguage
        )
    }

    // Observe background WakeWordForegroundService live state & wake triggers
    val bgServiceRunning by WakeWordEventBus.isServiceRunning.collectAsStateWithLifecycle()
    val bgListening by WakeWordEventBus.isListening.collectAsStateWithLifecycle()
    val bgSpeaking by WakeWordEventBus.isSpeaking.collectAsStateWithLifecycle()
    val bgAmplitude by WakeWordEventBus.voiceAmplitude.collectAsStateWithLifecycle()
    val bgPhaseText by WakeWordEventBus.phaseText.collectAsStateWithLifecycle()
    val bgStatusToast by WakeWordEventBus.statusToast.collectAsStateWithLifecycle()
    val pendingWakeTrigger by WakeWordEventBus.pendingTrigger.collectAsStateWithLifecycle()
    val wakeOverlayState by WakeWordEventBus.overlayState.collectAsStateWithLifecycle()

    LaunchedEffect(bgServiceRunning) {
        vm.setWakeWordEnabled(bgServiceRunning)
    }

    LaunchedEffect(bgPhaseText) {
        vm.setWakePhaseText(bgPhaseText)
    }

    LaunchedEffect(bgStatusToast) {
        val toast = bgStatusToast
        if (!toast.isNullOrBlank()) {
            vm.showStatus(toast)
            WakeWordEventBus.consumeStatusToast()
        }
    }

    LaunchedEffect(pendingWakeTrigger?.id) {
        val trigger = pendingWakeTrigger ?: return@LaunchedEffect
        WakeWordEventBus.consumeTrigger(trigger.id)
        if (trigger.isCouncil) {
            vm.submitCouncilWakeCommand(trigger.command)
        } else if (!trigger.command.isNullOrBlank()) {
            vm.submitWakeCommand(trigger.agentName, trigger.command)
        } else {
            vm.onAgentCalledByVoice(trigger.agentName)
        }
    }

    DisposableEffect(voiceController) {
        onDispose { voiceController.destroy() }
    }

    // Play-Policy compliant zero-permission GIF picker for custom AI Voice Orbs
    var pendingGifTargetKey by remember { mutableStateOf("Vision") }
    val gifPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val targetKey = pendingGifTargetKey
            scope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    try {
                        val dir = File(context.filesDir, "agent_orbs").apply { mkdirs() }
                        val outFile = File(dir, "${targetKey.lowercase()}_${System.currentTimeMillis()}.gif")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            outFile.outputStream().use { output ->
                                input.copyTo(output)
                            }
                        }
                        if (outFile.exists() && outFile.length() > 0L) outFile.absolutePath else null
                    } catch (_: Exception) {
                        null
                    }
                }
                if (savedPath != null) {
                    vm.saveAgentOrbGif(targetKey, savedPath)
                } else {
                    vm.showStatus("Could not load the selected GIF file.")
                }
            }
        }
    }

    // Play-Policy compliant zero-permission Android Photo Picker for Profile Photo
    val profilePhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            vm.saveProfilePhotoFromUri(context, uri)
        }
    }

    // Camera capture launcher for Profile Photo ("Take a photo")
    val profileCameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            vm.saveProfilePhotoBitmap(context, bitmap)
        }
    }

    val profileCameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            profileCameraCaptureLauncher.launch(null)
        } else {
            vm.showStatus("Camera permission is needed to take a profile photo.")
        }
    }

    fun launchProfileCameraCapture() {
        val hasCamera = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCamera) {
            profileCameraCaptureLauncher.launch(null)
        } else {
            profileCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Native Home Chat attachment picker; uploads use the same private Firebase-connected GCS bucket.
    val chatAttachmentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                vm.showStatus("Uploading attachment to HELIX…")
                try {
                    val uploaded = withContext(Dispatchers.IO) { uploadChatAttachment(context, currentUserId, uri) }
                    vm.appendDictatedText("\\n\\n[Attachment: ${uploaded.fileName}](${uploaded.downloadUrl})")
                    vm.showStatus("Uploaded ${uploaded.fileName}. Add your question and send.")
                } catch (error: Exception) {
                    val detail = error.message ?: "Please try again."
                    vm.showStatus("Attachment upload failed: $detail")
                }
            }
        }
    }
    // Play-Policy compliant Android Photo Picker for CapCut Video Editing (zero storage permissions!)
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val result = MobilePluginController.shareVideoToCapCut(context, uri)
            vm.showStatus(result.statusMessage)
            voiceController.speakAsAgent(
                uiState.activeSpecialist?.name ?: "Friday",
                result.spokenConfirmation
            )
        }
    }

    // Runtime CAMERA permission launcher (for Camera plugin)
    var pendingCameraRecordVideo by remember { mutableStateOf(false) }
    var pendingCameraAgent by remember { mutableStateOf("Jarvis") }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val result = MobilePluginController.launchCamera(context, pendingCameraRecordVideo)
            vm.showStatus(result.statusMessage)
            voiceController.speakAsAgent(pendingCameraAgent, result.spokenConfirmation)
        } else {
            vm.showStatus("Camera permission is needed to open the camera.")
        }
    }

    fun executePluginCommand(cmd: MobilePluginCommand, speakingAgent: String) {
        if (cmd.deviceAction != null) {
            val result = MobilePluginController.executeCommand(context, cmd)
            vm.showStatus(result.statusMessage)
            voiceController.speakAsAgent(speakingAgent, result.spokenConfirmation)
            return
        }

        if (cmd.plugin == MobilePluginId.AD_BLOCKER || cmd.openInAdBlocker) {
            val url = cmd.query?.trim()?.takeIf { it.isNotEmpty() } ?: "hub://shield"
            vm.openAdBlockerBrowser(url)
            vm.showStatus("Opening Ad Blocker Shield…")
            voiceController.speakAsAgent(speakingAgent, "Opening inside Ad Blocker Shield, Boss.")
            return
        }

        if (cmd.plugin == MobilePluginId.CAPCUT && cmd.pickVideoForCapCut) {
            voiceController.speakAsAgent(speakingAgent, "Select a video clip to send to CapCut, Boss.")
            videoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
            )
            return
        }

        if (cmd.plugin == MobilePluginId.CAMERA) {
            val hasCamera = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            if (hasCamera) {
                val result = MobilePluginController.launchCamera(context, cmd.recordVideo)
                vm.showStatus(result.statusMessage)
                voiceController.speakAsAgent(speakingAgent, result.spokenConfirmation)
            } else {
                pendingCameraRecordVideo = cmd.recordVideo
                pendingCameraAgent = speakingAgent
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
            return
        }

        val result = MobilePluginController.executeCommand(context, cmd)
        vm.showStatus(result.statusMessage)
        voiceController.speakAsAgent(speakingAgent, result.spokenConfirmation)
    }

    // Observe one-shot mobile plugin launch events from voice/text commands
    LaunchedEffect(uiState.pendingPluginEvent?.id) {
        val event = uiState.pendingPluginEvent ?: return@LaunchedEffect
        executePluginCommand(event.command, event.speakingAgent)
        vm.consumePendingPluginEvent()
    }

    // Observe one-shot spoken utterances (greetings + AI replies)
    LaunchedEffect(uiState.pendingSpokenEvent?.id) {
        val event = uiState.pendingSpokenEvent ?: return@LaunchedEffect
        voiceController.speakAsAgent(event.agentName, event.text)
        vm.consumePendingSpokenEvent()
    }

    var pendingVoiceAction by remember { mutableStateOf<String?>(null) }
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val micGranted = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (micGranted) {
            when (pendingVoiceAction) {
                "wake" -> voiceController.setWakeListening(true)
                "dictate" -> voiceController.startOneShotDictation()
                "live_voice" -> voiceController.startLiveVoiceTurn()
            }
        } else {
            vm.showStatus("Microphone permission is required for voice features.")
        }
        pendingVoiceAction = null
    }

    fun requestAudioAndRun(action: String) {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val needsNotifPerm = action == "wake" &&
            !uiState.wakeWordEnabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED

        if (hasMic && !needsNotifPerm) {
            when (action) {
                "wake" -> voiceController.setWakeListening(!uiState.wakeWordEnabled)
                "live_voice" -> {
                    if (uiState.isVoiceListening) {
                        voiceController.stopLiveVoiceListening()
                    } else {
                        voiceController.startLiveVoiceTurn()
                    }
                }
                else -> voiceController.startOneShotDictation()
            }
        } else {
            pendingVoiceAction = action
            val permsToRequest = buildList {
                if (!hasMic) add(Manifest.permission.RECORD_AUDIO)
                if (needsNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()
            audioPermissionLauncher.launch(permsToRequest)
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearStatus()
        }
    }

    BackHandler(enabled = uiState.destination != WorkspaceDestination.CHAT) {
        when (uiState.destination) {
            WorkspaceDestination.VOICE_PICKER -> {
                voiceController.stopSpeaking()
                vm.closeVoicePicker()
            }
            WorkspaceDestination.PROFILE -> {
                vm.selectDestination(WorkspaceDestination.SETTINGS)
            }
            WorkspaceDestination.CUSTOMIZE -> {
                vm.selectDestination(WorkspaceDestination.SETTINGS)
            }
            else -> {
                vm.selectDestination(WorkspaceDestination.CHAT)
            }
        }
    }

    HelixTheme(backgroundPreset = uiState.backgroundPreset) {
        val preset = uiState.backgroundPreset
        val allConversations = (conversationsState as? DataUiState.Success)?.data.orEmpty()
        val filteredConversations = remember(allConversations, uiState.drawerSearchQuery) {
            val q = uiState.drawerSearchQuery.trim()
            if (q.isEmpty()) allConversations
            else allConversations.filter { it.title.contains(q, ignoreCase = true) }
        }
        val activeMessagesCount = if (uiState.isTemporaryChat) {
            uiState.temporaryMessages.size
        } else {
            (messagesState as? DataUiState.Success)?.data?.size ?: 0
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 840.dp
            val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

            val drawerBody: @Composable () -> Unit = {
                MinimalDrawerContent(
                    drawerBg = preset.drawerColor,
                    activeDestination = uiState.destination,
                    conversations = filteredConversations,
                    activeConversationId = uiState.activeConversationId,
                    searchQuery = uiState.drawerSearchQuery,
                    userName = uiState.userDisplayName,
                    profilePhotoPath = uiState.userProfilePhotoPath,
                    onSearchQueryChange = { vm.updateDrawerSearchQuery(it) },
                    onNewChat = {
                        vm.startNewConversation()
                        if (!isWideScreen) scope.launch { drawerState.close() }
                    },
                    onSelectDestination = { dest ->
                        if (dest == WorkspaceDestination.PLUGINS) {
                            vm.openPluginsTab(PluginsTab.ALL)
                        } else {
                            vm.selectDestination(dest)
                        }
                        if (!isWideScreen) scope.launch { drawerState.close() }
                    },
                    onSelectConversation = { conv ->
                        vm.openConversation(conv)
                        if (!isWideScreen) scope.launch { drawerState.close() }
                    },
                    onDeleteConversation = { convId -> vm.deleteConversation(convId) },
                    onOpenAccountSettings = {
                        vm.selectDestination(WorkspaceDestination.SETTINGS)
                        if (!isWideScreen) scope.launch { drawerState.close() }
                    }
                )
            }

            val mainContent: @Composable () -> Unit = {
                val isVoiceMode = uiState.destination == WorkspaceDestination.VOICE_ASSISTANT
                val isVoicePicker = uiState.destination == WorkspaceDestination.VOICE_PICKER
                val showInputDock = uiState.destination == WorkspaceDestination.CHAT ||
                    uiState.destination == WorkspaceDestination.COUNCIL

                if (isVoicePicker) {
                    VoicePickerScreen(
                        initialAgentKey = uiState.voicePickerTargetAgent,
                        agentVoiceSelections = uiState.agentVoiceSelections,
                        voiceStyleMode = uiState.voiceStyleMode,
                        voiceLanguage = uiState.voiceLanguage,
                        voiceSpeed = uiState.voiceSpeed,
                        dictationLanguage = uiState.dictationLanguage,
                        wakeWordEnabled = uiState.wakeWordEnabled,
                        autoSpeakReplies = uiState.autoSpeakReplies,
                        isSpeaking = uiState.isVoiceSpeaking,
                        onSelectVoiceStyleMode = { mode -> vm.selectVoiceStyleMode(mode) },
                        onSelectVoiceLanguage = { lang -> vm.selectVoiceLanguage(lang) },
                        onSelectVoiceSpeed = { speed -> vm.selectVoiceSpeed(speed) },
                        onSelectDictationLanguage = { lang -> vm.selectDictationLanguage(lang) },
                        onToggleWakeWord = { requestAudioAndRun("wake") },
                        onToggleAutoSpeakReplies = { vm.setAutoSpeakReplies(it) },
                        onSelectVoiceForAgent = { agentKey, selection ->
                            vm.saveAgentVoiceSelection(agentKey, selection)
                        },
                        onApplyVoiceToAll = { selection ->
                            vm.applyVoiceSelectionToAll(selection)
                        },
                        onPreviewVoice = { voicePreset, pitchOffset, rateOffset, agentKey ->
                            voiceController.previewVoicePreset(
                                preset = voicePreset,
                                pitchOffset = pitchOffset,
                                rateOffset = rateOffset,
                                agentName = agentKey
                            )
                        },
                        onPreviewStyleMode = { style ->
                            voiceController.previewVoiceStyleMode(
                                style = style,
                                language = uiState.voiceLanguage,
                                speed = uiState.voiceSpeed
                            )
                        },
                        onNavigateBack = {
                            voiceController.stopSpeaking()
                            vm.closeVoicePicker()
                        }
                    )
                } else if (isVoiceMode) {
                    val activeVoiceMessages = if (uiState.isTemporaryChat) {
                        uiState.temporaryMessages
                    } else {
                        (messagesState as? DataUiState.Success)?.data.orEmpty()
                    }
                    Box(modifier = Modifier.fillMaxSize()) {
                        VoiceAssistantScreen(
                            messages = activeVoiceMessages,
                            streamingReply = uiState.streamingReply,
                            isSending = uiState.isSendingChat,
                            promptInput = uiState.promptInput,
                            activeSpecialist = uiState.activeSpecialist,
                            isListening = uiState.isVoiceListening || bgListening,
                            isSpeaking = uiState.isVoiceSpeaking || bgSpeaking,
                            voiceAmplitude = maxOf(uiState.voiceAmplitude, bgAmplitude),
                            wakeWordEnabled = uiState.wakeWordEnabled,
                            autoSpeakReplies = uiState.autoSpeakReplies,
                            voiceInfoCardDismissed = uiState.voiceInfoCardDismissed,
                            customOrbGifPaths = uiState.customOrbGifPaths,
                            showMenuButton = !isWideScreen,
                            onMenuClick = { scope.launch { drawerState.open() } },
                            onSelectSpecialist = { specialist ->
                                vm.selectSpecialist(
                                    specialist = specialist,
                                    greetAloud = true,
                                    stayInVoiceMode = true
                                )
                            },
                            onActivateCouncil = {
                                voiceController.stopLiveVoiceListening()
                                voiceController.greetCouncilActivated()
                                vm.selectDestination(WorkspaceDestination.COUNCIL)
                            },
                            onPromptChange = { vm.updatePromptInput(it) },
                            onSendPrompt = { vm.sendPrompt() },
                            onToggleMic = { requestAudioAndRun("live_voice") },
                            onExitVoiceMode = {
                                voiceController.stopLiveVoiceListening()
                                voiceController.stopSpeaking()
                                vm.selectDestination(WorkspaceDestination.CHAT)
                            },
                            onDismissInfoCard = { vm.dismissVoiceInfoCard() },
                            onToggleAutoSpeak = { vm.setAutoSpeakReplies(it) },
                            onToggleWakeWord = { requestAudioAndRun("wake") },
                            onPickCustomGifForAgent = { key ->
                                pendingGifTargetKey = key
                                gifPickerLauncher.launch(arrayOf("image/gif"))
                            },
                            onClearCustomGifForAgent = { key -> vm.clearAgentOrbGif(key) },
                            onOpenVoicePicker = { key -> vm.openVoicePicker(key) },
                            onSpeakMessage = { agent, text -> voiceController.speakAsAgent(agent, text) },
                            onStopSpeaking = { voiceController.stopSpeaking() },
                            onShowStatus = { msg -> vm.showStatus(msg) }
                        )
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 84.dp)
                        )
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        WorkspaceBackgroundCanvas(
                            preset = uiState.backgroundPreset,
                            ambientGlowEnabled = uiState.ambientGlowEnabled
                        )

                        val usesCustomTopBar = uiState.destination == WorkspaceDestination.SETTINGS ||
                            uiState.destination == WorkspaceDestination.PROFILE ||
                            uiState.destination == WorkspaceDestination.PLUGINS

                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = Color.Transparent,
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            topBar = {
                                if (!usesCustomTopBar) {
                                    MinimalWorkspaceTopBar(
                                        showMenuButton = !isWideScreen,
                                        destination = uiState.destination,
                                        isTemporaryChat = uiState.isTemporaryChat,
                                        showComposeButton = uiState.destination == WorkspaceDestination.CHAT &&
                                            (activeMessagesCount > 0 || uiState.activeConversationId != null),
                                        onMenuClick = { scope.launch { drawerState.open() } },
                                        onCouncilPillClick = {
                                            voiceController.greetCouncilActivated()
                                            vm.selectDestination(WorkspaceDestination.COUNCIL)
                                        },
                                        onNewChatClick = { vm.startNewConversation() },
                                        onToggleTemporaryChat = { vm.toggleTemporaryChat() }
                                    )
                                }
                            },
                            bottomBar = {
                                if (showInputDock) {
                                    FloatingCapsuleComposer(
                                        value = uiState.promptInput,
                                        placeholder = when {
                                            uiState.destination == WorkspaceDestination.COUNCIL ->
                                                stringResource(R.string.prompt_placeholder_council)
                                            uiState.isTemporaryChat ->
                                                stringResource(R.string.prompt_placeholder_temporary)
                                            else ->
                                                stringResource(R.string.prompt_placeholder_chat)
                                        },
                                        isTemporaryChat = uiState.isTemporaryChat &&
                                            uiState.destination == WorkspaceDestination.CHAT,
                                        isBusy = uiState.isSendingChat || uiState.isCouncilRunning,
                                        focusRequester = promptFocusRequester,
                                        onValueChange = { vm.updatePromptInput(it) },
                                        onOpenQuickActions = { showQuickActionsSheet = true },
                                        onPickAttachment = { chatAttachmentPickerLauncher.launch(arrayOf("*/*")) },
                                        onVoiceDictate = { requestAudioAndRun("dictate") },
                                        onOpenLiveVoice = {
                                            val defaultAgent = uiState.activeSpecialist ?: WorkspaceCatalog.specialists.first()
                                            vm.selectSpecialist(
                                                specialist = defaultAgent,
                                                greetAloud = true,
                                                stayInVoiceMode = true
                                            )
                                        },
                                        onSend = { vm.sendPrompt() }
                                    )
                                }
                            }
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    .let { mod ->
                                        if (!showInputDock && !usesCustomTopBar) mod.navigationBarsPadding() else mod
                                    }
                            ) {
                                when (uiState.destination) {
                                    WorkspaceDestination.CHAT -> ChatWorkspaceScreen(
                                        messagesState = messagesState,
                                        isTemporaryChat = uiState.isTemporaryChat,
                                        temporaryMessages = uiState.temporaryMessages,
                                        activeSpecialist = uiState.activeSpecialist,
                                        activeProject = uiState.activeProject,
                                        isSending = uiState.isSendingChat,
                                        streamingReply = uiState.streamingReply,
                                        chatError = uiState.chatError,
                                        onGoToCouncil = {
                                            voiceController.greetCouncilActivated()
                                            vm.selectDestination(WorkspaceDestination.COUNCIL)
                                        },
                                        onSelectQuickPrompt = { prefix ->
                                            vm.launchTemplatePrompt(prefix)
                                            promptFocusRequester.requestFocus()
                                        },
                                        onSelectSpecialist = { specialist ->
                                            vm.selectSpecialist(specialist, greetAloud = specialist != null)
                                        },
                                        onClearSpecialist = { vm.selectSpecialist(null) },
                                        onClearProject = { vm.clearActiveProject() },
                                        onSpeakMessage = { agent, content ->
                                            voiceController.speakAsAgent(agent, content)
                                        },
                                        onSaveMessageToLibrary = { title, content ->
                                            vm.saveToLibrary(title, "chat", content)
                                        }
                                    )

                                    WorkspaceDestination.VOICE_ASSISTANT -> Unit

                                WorkspaceDestination.COUNCIL -> {
                                    val localCouncilSessions by vm.localCouncilSessionsState.collectAsStateWithLifecycle()
                                    CouncilScreen(
                                        liveProgress = uiState.liveCouncilProgress,
                                        selectedSession = uiState.selectedCouncilSession,
                                        isRunning = uiState.isCouncilRunning,
                                        councilError = uiState.councilError,
                                        searchQuery = uiState.councilSearchQuery,
                                        localSessions = localCouncilSessions,
                                        onSearchQueryChange = { query -> vm.updateCouncilSearchQuery(query) },
                                        onSelectSession = { session -> vm.openLocalCouncilSession(session) },
                                        onStartNewSession = { vm.startNewCouncilSession() },
                                        onDeleteSession = { sessionId -> vm.deleteLocalCouncilSession(sessionId) },
                                        onSpeakAgentText = { agent, content ->
                                            voiceController.speakAsAgent(agent, content)
                                        },
                                        onSaveSynthesisToLibrary = { title, content ->
                                            vm.saveToLibrary(title, "council", content)
                                        }
                                    )
                                }

                                WorkspaceDestination.PROJECTS -> {
                                    val projectsState by vm.projectsState.collectAsStateWithLifecycle()
                                    ProjectsScreen(
                                        projectsState = projectsState,
                                        activeProjectId = uiState.activeProject?.id,
                                        onCreateProject = { title, desc, instructions, agent, plugins ->
                                            vm.createProject(title, desc, instructions, agent, plugins)
                                        },
                                        onOpenProject = { project -> vm.openProject(project) },
                                        onDeleteProject = { projectId -> vm.deleteProject(projectId) }
                                    )
                                }

                                WorkspaceDestination.PLUGINS -> PluginsScreen(
                                    activeTab = uiState.activePluginsTab,
                                    showMenuButton = !isWideScreen,
                                    userEmail = uiState.userEmail,
                                    intelligenceTier = uiState.intelligenceTier,
                                    capabilityProfile = uiState.capabilityProfile,
                                    enabledPluginIds = uiState.enabledPluginIds,
                                    disabledShieldServiceIds = uiState.disabledShieldServiceIds,
                                    totalBlockedAdsCount = uiState.totalBlockedAdsCount,
                                    agentApiConfigs = uiState.agentApiConfigs,
                                    localDeskAddress = uiState.localRemoteDeskAddress,
                                    remoteSetupCompleted = uiState.remoteSetupCompleted,
                                    remoteDevices = uiState.remoteDevices,
                                    connectedRemoteDevice = uiState.connectedRemoteDevice,
                                    onSelectTab = { tab -> vm.setPluginsTab(tab) },
                                    onMenuClick = { scope.launch { drawerState.open() } },
                                    onNavigateHome = { vm.selectDestination(WorkspaceDestination.CHAT) },
                                    onSelectIntelligenceTier = { tier -> vm.selectIntelligenceTier(tier) },
                                    onSelectCapabilityProfile = { profile -> vm.selectCapabilityProfile(profile) },
                                    onSetGlobalShield = { enabled -> vm.setGlobalShieldEnabled(enabled) },
                                    onToggleServiceShield = { serviceId, enabled ->
                                        vm.setShieldServiceEnabled(serviceId, enabled)
                                    },
                                    onSetAllShieldServices = { enabled ->
                                        vm.setAllShieldServicesEnabled(enabled)
                                    },
                                    onSetCategoryShieldServices = { category, enabled ->
                                        vm.setCategoryShieldServicesEnabled(category, enabled)
                                    },
                                    onTogglePlugin = { plugin -> vm.togglePlugin(plugin) },
                                    onLaunchPlugin = { plugin ->
                                        executePluginCommand(
                                            MobilePluginCommand(plugin = plugin),
                                            uiState.activeSpecialist?.name ?: "Jarvis"
                                        )
                                    },
                                    onOpenAdBlockerBrowser = { url ->
                                        vm.openAdBlockerBrowser(url)
                                    },
                                    onPickVideoForCapCut = {
                                        executePluginCommand(
                                            MobilePluginCommand(
                                                plugin = MobilePluginId.CAPCUT,
                                                pickVideoForCapCut = true
                                            ),
                                            "Friday"
                                        )
                                    },
                                    onLaunchVideoEditAssistant = {
                                        val friday = WorkspaceCatalog.specialistByName("Friday")
                                        vm.selectSpecialist(friday, greetAloud = true)
                                        vm.launchTemplatePrompt(
                                            "Act as my friendly CapCut video editor assistant. Build a complete edit timeline, cuts, transitions, text captions, and music beats for: "
                                        )
                                    },
                                    onCompleteRemoteSetup = { vm.setRemoteSetupCompleted(true) },
                                    onReopenRemoteSetupGuide = { vm.setRemoteSetupCompleted(false) },
                                    onConnectRemoteByAddress = { addr -> vm.connectByDeskAddress(addr) },
                                    onPairRemoteDevice = { name, addr, os -> vm.pairRemoteDevice(name, addr, os) },
                                    onConnectRemoteDevice = { device -> vm.connectRemoteDevice(device) },
                                    onDisconnectRemoteDevice = { vm.disconnectRemoteDevice() },
                                    onRemoveRemoteDevice = { id -> vm.removeRemoteDevice(id) },
                                    onLaunchRemoteAiPrompt = { prefix -> vm.launchTemplatePrompt(prefix) },
                                    onShowStatus = { msg -> vm.showStatus(msg) },
                                    onTestAgentVoice = { agentName ->
                                        voiceController.greetAsAgent(agentName)
                                        vm.showStatus("$agentName: \"How can I help you Boss?\"")
                                    },
                                    onSaveAgentApiConfig = { config -> vm.saveAgentApiConfig(config) }
                                )

                                WorkspaceDestination.AGENTX -> AgentXScreen(currentUserId = currentUserId)

                                WorkspaceDestination.AGENTS -> AgentsScreen(
                                    onWorkWithSpecialist = { specialist ->
                                        vm.selectSpecialist(
                                            specialist = specialist,
                                            prefillPrompt = false,
                                            greetAloud = true
                                        )
                                    },
                                    onTestAgentVoice = { specialist ->
                                        voiceController.greetAsAgent(specialist.name)
                                        vm.showStatus("${specialist.name}: \"How can I help you Boss?\"")
                                    }
                                )

                                WorkspaceDestination.STUDIO -> StudioHubScreen(
                                    onLaunchPrompt = { prefix -> vm.launchTemplatePrompt(prefix) }
                                )

                                WorkspaceDestination.LIBRARY -> {
                                    val libraryItemsState by vm.libraryItemsState.collectAsStateWithLifecycle()
                                    LibraryScreen(
                                        libraryState = libraryItemsState,
                                        onDeleteItem = { itemId -> vm.deleteLibraryItem(itemId) }
                                    )
                                }

                                    WorkspaceDestination.CUSTOMIZE -> CustomizeScreen(
                                        selectedPreset = uiState.backgroundPreset,
                                        ambientGlowEnabled = uiState.ambientGlowEnabled,
                                        autoSpeakReplies = uiState.autoSpeakReplies,
                                        wakeWordEnabled = uiState.wakeWordEnabled,
                                        onSelectPreset = { vm.selectBackgroundPreset(it) },
                                        onToggleAmbientGlow = { vm.setAmbientGlowEnabled(it) },
                                        onToggleAutoSpeakReplies = { vm.setAutoSpeakReplies(it) },
                                        onToggleWakeWord = { requestAudioAndRun("wake") },
                                        onNavigateBack = { vm.selectDestination(WorkspaceDestination.SETTINGS) }
                                    )

                                    WorkspaceDestination.PROFILE -> ProfileScreen(
                                        userName = uiState.userDisplayName,
                                        userEmail = uiState.userEmailOnly,
                                        userPhoneNumber = uiState.userPhoneNumber,
                                        userAgeLabel = uiState.userAgeLabel,
                                        profilePhotoPath = uiState.userProfilePhotoPath,
                                        selectedPreset = uiState.backgroundPreset,
                                        onNavigateBack = { vm.selectDestination(WorkspaceDestination.SETTINGS) },
                                        onPickPhotoFromGallery = {
                                            profilePhotoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        onTakePhotoWithCamera = { launchProfileCameraCapture() },
                                        onRemoveProfilePhoto = { vm.removeProfilePhoto() },
                                        onUpdateDisplayName = { name -> vm.updateUserDisplayName(name) },
                                        onUpdateEmailHint = { email -> vm.updateUserEmailHint(email) },
                                        onUpdatePhoneNumber = { phone -> vm.updateUserPhoneNumber(phone) },
                                        onUpdateAgeLabel = { age -> vm.updateUserAgeLabel(age) },
                                        onOpenCustomize = { vm.selectDestination(WorkspaceDestination.CUSTOMIZE) }
                                    )

                                    WorkspaceDestination.SETTINGS -> SettingsScreen(
                                        showMenuButton = !isWideScreen,
                                        userName = uiState.userDisplayName,
                                        userEmail = uiState.userEmail,
                                        profilePhotoPath = uiState.userProfilePhotoPath,
                                        selectedPreset = uiState.backgroundPreset,
                                        capabilityProfile = uiState.capabilityProfile,
                                        voiceStyleMode = uiState.voiceStyleMode,
                                        voiceLanguage = uiState.voiceLanguage,
                                        voiceSpeed = uiState.voiceSpeed,
                                        hapticFeedbackEnabled = uiState.hapticFeedbackEnabled,
                                        wakeWordEnabled = uiState.wakeWordEnabled,
                                        autoSpeakReplies = uiState.autoSpeakReplies,
                                        appUpdateInfo = uiState.appUpdateInfo,
                                        isCheckingForUpdate = uiState.isCheckingForUpdate,
                                        onMenuClick = { scope.launch { drawerState.open() } },
                                        onOpenProfile = { vm.selectDestination(WorkspaceDestination.PROFILE) },
                                        onSelectBackgroundPreset = { presetItem -> vm.selectBackgroundPreset(presetItem) },
                                        onOpenCustomize = {
                                            vm.selectDestination(WorkspaceDestination.CUSTOMIZE)
                                        },
                                        onOpenCapabilitiesInPlugins = {
                                            vm.openPluginsTab(PluginsTab.ENGINES)
                                        },
                                        onOpenConnectorsInPlugins = {
                                            vm.openPluginsTab(PluginsTab.ALL)
                                        },
                                        onOpenVoicePicker = {
                                            vm.openVoicePicker(uiState.activeSpecialist?.name ?: "Jarvis")
                                        },
                                        onCheckForUpdates = {
                                            vm.checkForAppUpdates(manual = true)
                                        },
                                        onToggleHapticFeedback = { enabled -> vm.setHapticFeedbackEnabled(enabled) },
                                        onToggleWakeWord = { requestAudioAndRun("wake") },
                                        onToggleAutoSpeakReplies = { vm.setAutoSpeakReplies(it) },
                                        onSignOut = {
                                            voiceController.setWakeListening(false)
                                            signOutUser(CredentialManager.create(context), scope, onSignedOut)
                                        }
                                    )

                                    WorkspaceDestination.VOICE_PICKER -> Unit
                                }
                            }
                        }
                    }
                }
            }

            if (isWideScreen) {
                PermanentNavigationDrawer(
                    drawerContent = {
                        PermanentDrawerSheet(
                            modifier = Modifier.width(292.dp),
                            drawerContainerColor = preset.drawerColor
                        ) {
                            drawerBody()
                        }
                    },
                    content = mainContent
                )
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            modifier = Modifier.width(304.dp),
                            drawerContainerColor = preset.drawerColor
                        ) {
                            drawerBody()
                        }
                    },
                    content = mainContent
                )
            }
        }

        if (showQuickActionsSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showQuickActionsSheet = false },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                QuickActionsBottomSheetContent(
                    intelligenceTier = uiState.intelligenceTier,
                    capabilityProfile = uiState.capabilityProfile,
                    wakeWordEnabled = uiState.wakeWordEnabled,
                    onOpenCapabilityEngines = {
                        showQuickActionsSheet = false
                        vm.openPluginsTab(PluginsTab.ENGINES)
                    },
                    onGoToCouncil = {
                        showQuickActionsSheet = false
                        voiceController.greetCouncilActivated()
                        vm.selectDestination(WorkspaceDestination.COUNCIL)
                    },
                    onOpenShieldInPlugins = {
                        showQuickActionsSheet = false
                        vm.openPluginsTab(PluginsTab.SHIELD)
                    },
                    onOpenPlugins = {
                        showQuickActionsSheet = false
                        vm.openPluginsTab(PluginsTab.ALL)
                    },
                    onOpenProjects = {
                        showQuickActionsSheet = false
                        vm.selectDestination(WorkspaceDestination.PROJECTS)
                    },
                    onPickVideoForCapCut = {
                        showQuickActionsSheet = false
                        executePluginCommand(
                            MobilePluginCommand(
                                plugin = MobilePluginId.CAPCUT,
                                pickVideoForCapCut = true
                            ),
                            "Friday"
                        )
                    },
                    onOpenCustomize = {
                        showQuickActionsSheet = false
                        vm.selectDestination(WorkspaceDestination.CUSTOMIZE)
                    },
                    onOpenVoicePicker = {
                        showQuickActionsSheet = false
                        vm.openVoicePicker(uiState.activeSpecialist?.name ?: "Jarvis")
                    },
                    onToggleWakeWord = {
                        showQuickActionsSheet = false
                        requestAudioAndRun("wake")
                    },
                    onSelectSpecialist = { specialist ->
                        showQuickActionsSheet = false
                        vm.selectSpecialist(specialist, greetAloud = true)
                        promptFocusRequester.requestFocus()
                    }
                )
            }
        }

        val adBlockUrl = uiState.adBlockerBrowserUrl
        if (adBlockUrl != null) {
            AdBlockerBrowserDialog(
                initialUrl = adBlockUrl,
                adShieldEnabled = uiState.enabledPluginIds.contains(MobilePluginId.AD_BLOCKER.id),
                disabledShieldServiceIds = uiState.disabledShieldServiceIds,
                onToggleAdShield = { enabled -> vm.setGlobalShieldEnabled(enabled) },
                onToggleServiceShield = { serviceId, enabled ->
                    vm.setShieldServiceEnabled(serviceId, enabled)
                },
                onAdBlocked = { vm.recordAdBlocked() },
                onOpenGlobalShieldSettings = {
                    vm.openPluginsTab(PluginsTab.SHIELD)
                },
                onDismiss = { vm.closeAdBlockerBrowser() }
            )
        }

        if (uiState.showUpdateDialog && uiState.appUpdateInfo.isUpdateAvailable) {
            AppUpdateDialog(
                updateInfo = uiState.appUpdateInfo,
                onUpdateNow = {
                    val opened = AppVersionCheckManager.openDistributionUrl(
                        context = context,
                        url = uiState.appUpdateInfo.storeUrl
                    )
                    if (!opened) {
                        vm.showStatus("Unable to open update link.")
                    }
                    if (!uiState.appUpdateInfo.isMandatory) {
                        vm.dismissUpdateDialog()
                    }
                },
                onOpenOtherChannels = {
                    val opened = AppVersionCheckManager.openDistributionUrl(
                        context = context,
                        url = uiState.appUpdateInfo.otherChannelsUrl
                    )
                    if (!opened) {
                        vm.showStatus("Unable to open download page.")
                    }
                },
                onDismissLater = { vm.dismissUpdateDialog() }
            )
        }

        // Invisible during idle background standby; blooms with luminous edge glow + bottom pill when triggered!
        WakeAmbientOverlay(
            overlayState = wakeOverlayState,
            amplitude = maxOf(uiState.voiceAmplitude, bgAmplitude),
            isListening = bgListening || uiState.isVoiceListening,
            isSpeaking = bgSpeaking || uiState.isVoiceSpeaking,
            onOpenLiveVoice = {
                WakeWordForegroundService.dismissOverlay(context)
                val targetAgent = WorkspaceCatalog.specialistByName(wakeOverlayState.agentName)
                    ?: uiState.activeSpecialist
                    ?: WorkspaceCatalog.specialists.first()
                vm.selectSpecialist(
                    specialist = targetAgent,
                    greetAloud = false,
                    stayInVoiceMode = true
                )
            },
            onFocusTextPrompt = {
                WakeWordForegroundService.dismissOverlay(context)
                if (wakeOverlayState.isCouncil) {
                    vm.selectDestination(WorkspaceDestination.COUNCIL)
                } else {
                    vm.selectDestination(WorkspaceDestination.CHAT)
                }
                promptFocusRequester.requestFocus()
            },
            onDismiss = {
                WakeWordForegroundService.dismissOverlay(context)
            }
        )
    }
}

@Composable
private fun MinimalWorkspaceTopBar(
    showMenuButton: Boolean,
    destination: WorkspaceDestination,
    isTemporaryChat: Boolean,
    showComposeButton: Boolean,
    onMenuClick: () -> Unit,
    onCouncilPillClick: () -> Unit,
    onNewChatClick: () -> Unit,
    onToggleTemporaryChat: () -> Unit
) {
    val preset = LocalWorkspacePreset.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (showMenuButton) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onMenuClick)
                        .testTag("drawer_menu_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(preset.pillContainerColor.copy(alpha = 0.85f))
                            .border(1.dp, preset.borderColor.copy(alpha = 0.65f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val barColor = MaterialTheme.colorScheme.onBackground
                        Canvas(modifier = Modifier.size(18.dp)) {
                            val stroke = 2.dp.toPx()
                            drawLine(
                                color = barColor,
                                start = Offset(2.dp.toPx(), size.height * 0.34f),
                                end = Offset(size.width - 2.dp.toPx(), size.height * 0.34f),
                                strokeWidth = stroke,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = barColor,
                                start = Offset(2.dp.toPx(), size.height * 0.66f),
                                end = Offset(size.width * 0.62f, size.height * 0.66f),
                                strokeWidth = stroke,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }

            if (destination == WorkspaceDestination.CHAT) {
                if (isTemporaryChat) {
                    Text(
                        text = stringResource(R.string.temporary_chat_badge),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = preset.pillContainerColor.copy(alpha = 0.9f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(1.dp, preset.borderColor.copy(alpha = 0.7f), CircleShape)
                            .clickable(onClick = onCouncilPillClick)
                            .testTag("top_council_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = LogoViolet,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.pill_five_ai_council),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = destination.label,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (showComposeButton) {
                IconButton(
                    onClick = onNewChatClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("top_new_chat_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(preset.pillContainerColor.copy(alpha = 0.85f))
                            .border(1.dp, preset.borderColor.copy(alpha = 0.65f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.cd_new_chat),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleTemporaryChat,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("temporary_chat_toggle_button")
            ) {
                val circleBg = if (isTemporaryChat) {
                    MaterialTheme.colorScheme.onBackground
                } else {
                    preset.pillContainerColor.copy(alpha = 0.85f)
                }
                val iconTint = if (isTemporaryChat) {
                    MaterialTheme.colorScheme.background
                } else {
                    MaterialTheme.colorScheme.onBackground
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(circleBg)
                        .border(
                            width = 1.dp,
                            color = if (isTemporaryChat) circleBg else preset.borderColor.copy(alpha = 0.65f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = stringResource(R.string.cd_toggle_temporary_chat),
                        tint = iconTint,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingCapsuleComposer(
    value: String,
    placeholder: String,
    isTemporaryChat: Boolean,
    isBusy: Boolean,
    focusRequester: FocusRequester,
    onValueChange: (String) -> Unit,
    onOpenQuickActions: () -> Unit,
    onPickAttachment: () -> Unit,
    onVoiceDictate: () -> Unit,
    onOpenLiveVoice: () -> Unit,
    onSend: () -> Unit
) {
    val preset = LocalWorkspacePreset.current
    val dashColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val solidBorderColor = preset.borderColor.copy(alpha = 0.75f)
    val hasText = value.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val pillShape = RoundedCornerShape(30.dp)
        Surface(
            shape = pillShape,
            color = preset.pillContainerColor.copy(alpha = 0.92f),
            modifier = Modifier
                .fillMaxWidth()
                .drawWithContent {
                    drawContent()
                    val strokeWidth = 1.25.dp.toPx()
                    val radius = 30.dp.toPx()
                    drawRoundRect(
                        color = if (isTemporaryChat) dashColor else solidBorderColor,
                        cornerRadius = CornerRadius(radius, radius),
                        style = if (isTemporaryChat) {
                            Stroke(
                                width = strokeWidth,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                            )
                        } else {
                            Stroke(width = strokeWidth)
                        }
                    )
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenQuickActions,
                    enabled = !isBusy,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("quick_actions_plus_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(preset.elevatedSurfaceColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = stringResource(R.string.cd_open_quick_actions),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onPickAttachment,
                    enabled = !isBusy,
                    modifier = Modifier.size(44.dp).testTag("chat_attachment_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AttachFile,
                        contentDescription = "Attach image, video, document, code, audio or archive",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(19.dp)
                    )
                }

                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    placeholder = {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedTextColor = MaterialTheme.colorScheme.onBackground,
                        unfocusedTextColor = MaterialTheme.colorScheme.onBackground
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { if (!isBusy && hasText) onSend() }),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .testTag("prompt_text_input")
                )

                IconButton(
                    onClick = onVoiceDictate,
                    enabled = !isBusy,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("voice_dictate_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(preset.elevatedSurfaceColor.copy(alpha = 0.7f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = stringResource(R.string.cd_voice_dictation),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        if (hasText) {
                            onSend()
                        } else {
                            onOpenLiveVoice()
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(if (hasText) "send_prompt_button" else "wake_word_toggle_button")
                ) {
                    val bgColor = MaterialTheme.colorScheme.onBackground
                    val iconColor = MaterialTheme.colorScheme.background
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(bgColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (hasText) Icons.Outlined.ArrowUpward else Icons.Outlined.GraphicEq,
                            contentDescription = if (hasText) {
                                stringResource(R.string.cd_send_message)
                            } else {
                                stringResource(R.string.cd_toggle_wake)
                            },
                            tint = iconColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalDrawerContent(
    drawerBg: Color,
    activeDestination: WorkspaceDestination,
    conversations: List<Conversation>,
    activeConversationId: String?,
    searchQuery: String,
    userName: String,
    profilePhotoPath: String?,
    onSearchQueryChange: (String) -> Unit,
    onNewChat: () -> Unit,
    onSelectDestination: (WorkspaceDestination) -> Unit,
    onSelectConversation: (Conversation) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onOpenAccountSettings: () -> Unit
) {
    val preset = LocalWorkspacePreset.current
    var showSearchField by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .background(drawerBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.app_logo),
                    contentDescription = stringResource(R.string.cd_app_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 21.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            IconButton(
                onClick = {
                    showSearchField = !showSearchField
                    if (!showSearchField) onSearchQueryChange("")
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("drawer_search_toggle_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(preset.pillContainerColor)
                        .border(1.dp, preset.borderColor.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (showSearchField) Icons.Outlined.Close else Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.cd_search_chats),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = showSearchField) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text(stringResource(R.string.drawer_search_hint)) },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 6.dp)
                    .testTag("drawer_search_input")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                item {
                    DrawerFlatItem(
                        label = stringResource(R.string.nav_voice_assistant),
                        icon = Icons.Outlined.GraphicEq,
                        badge = "LIVE",
                        selected = activeDestination == WorkspaceDestination.VOICE_ASSISTANT,
                        onClick = { onSelectDestination(WorkspaceDestination.VOICE_ASSISTANT) }
                    )
                }
                item {
                    DrawerFlatItem(
                        label = stringResource(R.string.nav_council),
                        icon = Icons.Outlined.AutoAwesome,
                        badge = "5",
                        selected = activeDestination == WorkspaceDestination.COUNCIL,
                        onClick = { onSelectDestination(WorkspaceDestination.COUNCIL) }
                    )
                }
                item {
                    DrawerFlatItem(
                        label = "AGENTX",
                        icon = Icons.Outlined.Psychology,
                        badge = "NEW",
                        selected = activeDestination == WorkspaceDestination.AGENTX,
                        onClick = { onSelectDestination(WorkspaceDestination.AGENTX) }
                    )
                }
                item {
                    DrawerFlatItem(
                        label = stringResource(R.string.nav_plugins),
                        icon = Icons.Outlined.Extension,
                        badge = "HUB",
                        selected = activeDestination == WorkspaceDestination.PLUGINS,
                        onClick = { onSelectDestination(WorkspaceDestination.PLUGINS) }
                    )
                }
                item {
                    DrawerFlatItem(
                        label = stringResource(R.string.nav_projects),
                        icon = Icons.Outlined.FolderOpen,
                        selected = activeDestination == WorkspaceDestination.PROJECTS,
                        onClick = { onSelectDestination(WorkspaceDestination.PROJECTS) }
                    )
                }
                item {
                    DrawerFlatItem(
                        label = stringResource(R.string.nav_studio),
                        icon = Icons.Outlined.Explore,
                        selected = activeDestination == WorkspaceDestination.STUDIO,
                        onClick = { onSelectDestination(WorkspaceDestination.STUDIO) }
                    )
                }
                item {
                    DrawerFlatItem(
                        label = stringResource(R.string.nav_library),
                        icon = Icons.Outlined.Bookmarks,
                        selected = activeDestination == WorkspaceDestination.LIBRARY,
                        onClick = { onSelectDestination(WorkspaceDestination.LIBRARY) }
                    )
                }
                item {
                    DrawerFlatItem(
                        label = stringResource(R.string.nav_agents),
                        icon = Icons.Outlined.SmartToy,
                        selected = activeDestination == WorkspaceDestination.AGENTS,
                        onClick = { onSelectDestination(WorkspaceDestination.AGENTS) }
                    )
                }

                if (conversations.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.drawer_section_chats),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 8.dp)
                        )
                    }
                    items(conversations, key = { it.id }) { conv ->
                        val isSelected = conv.id == activeConversationId &&
                            activeDestination == WorkspaceDestination.CHAT
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) preset.elevatedSurfaceColor else Color.Transparent
                                )
                                .clickable { onSelectConversation(conv) }
                                .padding(start = 10.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = conv.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onDeleteConversation(conv.id) },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete_item),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Soft bottom fade scrim + floating footer matching reference layout:
            // Profile circular avatar on bottom-left, "+ New chat" high-contrast pill on bottom-right
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                drawerBg.copy(alpha = 0.86f),
                                drawerBg
                            )
                        )
                    )
                    .padding(top = 22.dp, bottom = 2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val isProfileActive = activeDestination == WorkspaceDestination.SETTINGS ||
                        activeDestination == WorkspaceDestination.PROFILE ||
                        activeDestination == WorkspaceDestination.CUSTOMIZE
                    val profileContentDesc = stringResource(R.string.cd_open_profile_settings)
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .border(
                                width = if (isProfileActive) 2.5.dp else 1.5.dp,
                                color = if (isProfileActive) Color.White else preset.borderColor.copy(alpha = 0.85f),
                                shape = CircleShape
                            )
                            .semantics { contentDescription = profileContentDesc }
                            .clickable(role = Role.Button, onClick = onOpenAccountSettings)
                            .testTag("sidebar_settings_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        UserProfileAvatar(
                            userName = userName,
                            photoPath = profilePhotoPath,
                            size = 50.dp,
                            initialsFontSize = 15.sp
                        )
                    }

                    val newChatContainer = if (preset.isDark) Color.White else Color(0xFF14161D)
                    val newChatContent = if (preset.isDark) Color(0xFF111318) else Color.White
                    Button(
                        onClick = onNewChat,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = newChatContainer,
                            contentColor = newChatContent
                        ),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 4.dp,
                            pressedElevation = 1.dp
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("sidebar_new_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.drawer_action_chat),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.5.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerFlatItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badge: String? = null,
    onClick: () -> Unit
) {
    val preset = LocalWorkspacePreset.current
    val bgColor = if (selected) preset.elevatedSurfaceColor else Color.Transparent
    val textColor = MaterialTheme.colorScheme.onBackground

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp)
            .testTag("nav_item_${label.lowercase().replace(" ", "_")}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) LogoViolet else textColor.copy(alpha = 0.88f),
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = textColor,
            modifier = Modifier.weight(1f)
        )
        if (badge != null) {
            Surface(
                shape = CircleShape,
                color = preset.pillContainerColor
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickActionsBottomSheetContent(
    intelligenceTier: AiIntelligenceTier,
    capabilityProfile: AiCapabilityProfile,
    wakeWordEnabled: Boolean,
    onOpenCapabilityEngines: () -> Unit,
    onGoToCouncil: () -> Unit,
    onOpenShieldInPlugins: () -> Unit,
    onOpenPlugins: () -> Unit,
    onOpenProjects: () -> Unit,
    onPickVideoForCapCut: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenVoicePicker: () -> Unit,
    onToggleWakeWord: () -> Unit,
    onSelectSpecialist: (com.tcprivatelimited.hitlerai.data.model.AiSpecialist) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.quick_sheet_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        SheetActionRow(
            icon = Icons.Outlined.Psychology,
            title = "HELIX Capability Engines · ${intelligenceTier.shortCode}",
            subtitle = "${capabilityProfile.title} — Configure inside Plugins",
            onClick = onOpenCapabilityEngines
        )
        SheetActionRow(
            icon = Icons.Outlined.AutoAwesome,
            title = "Open AI Council (HELIX)",
            subtitle = "Ultron → Vision → Jarvis → Friday → Edith → AgentX",
            onClick = onGoToCouncil
        )
        SheetActionRow(
            icon = Icons.Outlined.GraphicEq,
            title = "Voice and dictation",
            subtitle = "Customize British, Hindi, Indian, American & pitch/speed",
            onClick = onOpenVoicePicker
        )
        SheetActionRow(
            icon = Icons.Outlined.Shield,
            title = "Global Shield Status",
            subtitle = "Netflix, Prime, Disney+, ZEE5, Sun Next, MX Player, YT, Spotify…",
            onClick = onOpenShieldInPlugins
        )
        SheetActionRow(
            icon = Icons.Outlined.MovieCreation,
            title = "Edit Video in CapCut",
            subtitle = "Pick a clip from your phone to open in CapCut",
            onClick = onPickVideoForCapCut
        )
        SheetActionRow(
            icon = Icons.Outlined.Extension,
            title = "Plugins Hub",
            subtitle = "Engines, Global Shield, Remote Desktop & mobile connectors",
            onClick = onOpenPlugins
        )
        SheetActionRow(
            icon = Icons.Outlined.FolderOpen,
            title = "Projects",
            subtitle = "Dedicated AI workspaces with linked mobile plugins",
            onClick = onOpenProjects
        )
        SheetActionRow(
            icon = Icons.Outlined.Palette,
            title = "Customize Background",
            subtitle = "Switch studio themes and ambient logo glow",
            onClick = onOpenCustomize
        )
        SheetActionRow(
            icon = Icons.Outlined.RecordVoiceOver,
            title = if (wakeWordEnabled) "Turn off wake word" else "Enable hands-free wake word",
            subtitle = "Say AgentX, Mobius, Helix, Ultron, Vision, Jarvis, Friday, or Edith",
            onClick = onToggleWakeWord
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Text(
            text = "Call an AI assistant",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WorkspaceCatalog.councilOrder.forEach { specialist ->
                Surface(
                    shape = CircleShape,
                    color = specialist.accentColor.copy(alpha = 0.16f),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(CircleShape)
                        .border(1.dp, specialist.accentColor.copy(alpha = 0.45f), CircleShape)
                        .clickable { onSelectSpecialist(specialist) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = specialist.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

