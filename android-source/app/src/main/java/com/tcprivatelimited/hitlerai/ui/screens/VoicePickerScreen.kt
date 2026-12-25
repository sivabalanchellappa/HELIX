package com.tcprivatelimited.hitlerai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tcprivatelimited.hitlerai.R
import com.tcprivatelimited.hitlerai.data.model.AgentVoiceSelection
import com.tcprivatelimited.hitlerai.data.model.AiVoicePreset
import com.tcprivatelimited.hitlerai.data.model.DictationLanguageOption
import com.tcprivatelimited.hitlerai.data.model.VoiceGender
import com.tcprivatelimited.hitlerai.data.model.VoiceLanguageOption
import com.tcprivatelimited.hitlerai.data.model.VoiceRegion
import com.tcprivatelimited.hitlerai.data.model.VoiceSpeedOption
import com.tcprivatelimited.hitlerai.data.model.VoiceStyleMode
import com.tcprivatelimited.hitlerai.data.model.WorkspaceCatalog
import com.tcprivatelimited.hitlerai.ui.theme.LocalWorkspacePreset
import com.tcprivatelimited.hitlerai.ui.theme.LogoViolet
import com.tcprivatelimited.hitlerai.ui.theme.StatusGreen
import com.tcprivatelimited.hitlerai.ui.theme.WorkspaceBackgroundCanvas
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val PickerSectionLabel = Color(0xFFA8ACB5)

@Composable
fun VoicePickerScreen(
    initialAgentKey: String,
    agentVoiceSelections: Map<String, AgentVoiceSelection>,
    voiceStyleMode: VoiceStyleMode,
    voiceLanguage: VoiceLanguageOption,
    voiceSpeed: VoiceSpeedOption,
    dictationLanguage: DictationLanguageOption,
    wakeWordEnabled: Boolean,
    autoSpeakReplies: Boolean,
    isSpeaking: Boolean,
    onSelectVoiceStyleMode: (VoiceStyleMode) -> Unit,
    onSelectVoiceLanguage: (VoiceLanguageOption) -> Unit,
    onSelectVoiceSpeed: (VoiceSpeedOption) -> Unit,
    onSelectDictationLanguage: (DictationLanguageOption) -> Unit,
    onToggleWakeWord: () -> Unit,
    onToggleAutoSpeakReplies: (Boolean) -> Unit,
    onSelectVoiceForAgent: (agentKey: String, selection: AgentVoiceSelection) -> Unit,
    onApplyVoiceToAll: (selection: AgentVoiceSelection) -> Unit,
    onPreviewVoice: (preset: AiVoicePreset, pitchOffset: Float, rateOffset: Float, agentKey: String) -> Unit,
    onPreviewStyleMode: (VoiceStyleMode) -> Unit,
    onNavigateBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val preset = LocalWorkspacePreset.current
    val cardSurface = preset.surfaceColor.copy(alpha = 0.88f)
    val cardBorder = preset.borderColor.copy(alpha = 0.8f)
    val dividerColor = preset.borderColor.copy(alpha = 0.65f)
    val styleModes = VoiceStyleMode.entries
    val initialStyleIndex = styleModes.indexOf(voiceStyleMode).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialStyleIndex, pageCount = { styleModes.size })

    var userInteractedWithPager by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.settledPage) {
        val settled = styleModes[pagerState.settledPage]
        if (settled != voiceStyleMode) {
            onSelectVoiceStyleMode(settled)
            if (userInteractedWithPager) {
                onPreviewStyleMode(settled)
            }
        }
        userInteractedWithPager = true
    }

    var selectedAgentKey by remember(initialAgentKey) {
        mutableStateOf(
            if (WorkspaceCatalog.voiceAgentKeys.contains(initialAgentKey)) initialAgentKey else "Jarvis"
        )
    }
    var genderFilter by remember { mutableStateOf<VoiceGender?>(null) }

    var showVoiceLanguageDialog by remember { mutableStateOf(false) }
    var showVoiceSpeedDialog by remember { mutableStateOf(false) }
    var showDictationLanguageDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    val currentSelection = agentVoiceSelections[selectedAgentKey] ?: AgentVoiceSelection(
        voiceId = WorkspaceCatalog.defaultVoicePresetIdForAgent(selectedAgentKey)
    )
    val activePreset = WorkspaceCatalog.voicePresetById(currentSelection.voiceId)

    val groupedVoices = remember(genderFilter) {
        VoiceRegion.entries.mapNotNull { region ->
            val items = WorkspaceCatalog.voicePresets.filter { presetItem ->
                presetItem.region == region && (genderFilter == null || presetItem.gender == genderFilter)
            }
            if (items.isEmpty()) null else region to items
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        WorkspaceBackgroundCanvas(
            preset = preset,
            ambientGlowEnabled = true
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            // Top bar matching Reference Screenshot: Back arrow left + centered "Voice and dictation"
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(48.dp)
                        .testTag("voice_picker_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.cd_navigate_back),
                        tint = Color.White,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.voice_picker_title),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 19.sp
                    ),
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center)
                )

                if (isSpeaking) {
                    Surface(
                        shape = CircleShape,
                        color = StatusGreen.copy(alpha = 0.18f),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.GraphicEq,
                                contentDescription = null,
                                tint = StatusGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Live",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = StatusGreen
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // "Voice mode" label
                item {
                    Text(
                        text = "Voice mode",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = PickerSectionLabel,
                        modifier = Modifier.padding(start = 22.dp, top = 8.dp)
                    )
                }

                // Interactive Horizontal Voice Mode Carousel (Mellow · Glassy · Rounded · Crisp · Deep)
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            contentPadding = PaddingValues(horizontal = 100.dp),
                            pageSpacing = 18.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(188.dp)
                                .testTag("voice_style_carousel")
                        ) { pageIndex ->
                            val mode = styleModes[pageIndex]
                            val isCentered = pagerState.currentPage == pageIndex
                            val cardHeight = if (isCentered) 182.dp else 150.dp
                            val borderColor = if (isCentered) {
                                mode.glowColor.copy(alpha = 0.62f)
                            } else {
                                Color(0xFF26272B)
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(188.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(cardHeight)
                                        .clip(RoundedCornerShape(28.dp))
                                        .background(
                                            if (isCentered) preset.surfaceColor.copy(alpha = 0.90f)
                                            else preset.surfaceColor.copy(alpha = 0.56f)
                                        )
                                        .drawBehind {
                                            if (isCentered) {
                                                drawCircle(
                                                    brush = Brush.radialGradient(
                                                        colors = listOf(
                                                            mode.glowColor.copy(alpha = 0.30f),
                                                            mode.glowColor.copy(alpha = 0.10f),
                                                            Color.Transparent
                                                        ),
                                                        center = Offset(size.width * 0.5f, size.height * 1.02f),
                                                        radius = size.width * 0.85f
                                                    )
                                                )
                                            }
                                        }
                                        .border(
                                            width = if (isCentered) 1.dp else 0.8.dp,
                                            color = if (isCentered) mode.glowColor.copy(alpha = 0.65f) else cardBorder,
                                            shape = RoundedCornerShape(28.dp)
                                        )
                                        .clickable {
                                            userInteractedWithPager = true
                                            scope.launch { pagerState.animateScrollToPage(pageIndex) }
                                            onSelectVoiceStyleMode(mode)
                                            onPreviewStyleMode(mode)
                                        }
                                        .testTag("voice_mode_card_${mode.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.displayName,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontSize = if (isCentered) 20.sp else 16.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = if (isCentered) Color.White else Color(0xFFD6D8DE)
                                    )
                                }
                            }
                        }

                        // 5 Carousel Indicator Dots
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            styleModes.forEachIndexed { idx, _ ->
                                val active = idx == pagerState.currentPage
                                Box(
                                    modifier = Modifier
                                        .size(if (active) 7.dp else 6.dp)
                                        .clip(CircleShape)
                                        .background(if (active) Color.White else Color(0xFF3E4046))
                                )
                            }
                        }
                    }
                }

                // Voice Language Row (with Beta pill badge + ↕ icon)
                item {
                    VoiceSettingPillRow(
                        title = "Language",
                        badgeText = "Beta",
                        valueText = voiceLanguage.displayName,
                        trailingIcon = Icons.Outlined.UnfoldMore,
                        onClick = { showVoiceLanguageDialog = true },
                        tag = "voice_language_row",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // Voice Speed Row (with ↕ icon)
                item {
                    VoiceSettingPillRow(
                        title = "Speed",
                        badgeText = null,
                        valueText = voiceSpeed.displayName,
                        trailingIcon = Icons.Outlined.UnfoldMore,
                        onClick = { showVoiceSpeedDialog = true },
                        tag = "voice_speed_row",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // "Dictation" Section Header
                item {
                    Text(
                        text = "Dictation",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = PickerSectionLabel,
                        modifier = Modifier.padding(start = 22.dp, top = 8.dp)
                    )
                }

                // Dictation Language Row ("Auto >")
                item {
                    VoiceSettingPillRow(
                        title = "Language",
                        badgeText = null,
                        valueText = dictationLanguage.displayName,
                        trailingIcon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        onClick = { showDictationLanguageDialog = true },
                        tag = "dictation_language_row",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // Privacy Settings Row (Shield-lock icon left)
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cardSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                            .clickable { showPrivacyDialog = true }
                            .testTag("voice_privacy_settings_row")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Privacy settings",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.Normal
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Divider before Per-Agent Customizable Voice Library
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HorizontalDivider(color = dividerColor, thickness = 1.dp)
                        Text(
                            text = "Assistant voices · ${WorkspaceCatalog.voicePresets.size} studio presets",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = PickerSectionLabel
                        )

                        // Agent Tabs (Helix Head, Vision, Ultron, Jarvis, Friday, Edith)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WorkspaceCatalog.voiceAgentKeys.forEach { agentKey ->
                                val isSelected = agentKey == selectedAgentKey
                                val specialist = WorkspaceCatalog.specialistByName(agentKey)
                                val accent = specialist?.accentColor ?: LogoViolet
                                val displayLabel = if (agentKey == "Head") "Helix (Head)" else agentKey
                                val assignedName = WorkspaceCatalog.voicePresetById(
                                    agentVoiceSelections[agentKey]?.voiceId
                                        ?: WorkspaceCatalog.defaultVoicePresetIdForAgent(agentKey)
                                ).name

                                Surface(
                                    shape = CircleShape,
                                    color = if (isSelected) accent.copy(alpha = 0.22f) else cardSurface,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .border(
                                            width = 1.dp,
                                            color = if (isSelected) accent else cardBorder,
                                            shape = CircleShape
                                        )
                                        .clickable { selectedAgentKey = agentKey }
                                        .testTag("voice_agent_tab_${agentKey.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(accent)
                                        )
                                        Text(
                                            text = "$displayLabel · $assignedName",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                            ),
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        // Tone Filter Pills
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VoiceFilterPill(
                                label = "All (${WorkspaceCatalog.voicePresets.size})",
                                selected = genderFilter == null,
                                onClick = { genderFilter = null },
                                tag = "voice_filter_all"
                            )
                            VoiceFilterPill(
                                label = "Deep (${WorkspaceCatalog.voicePresets.count { it.gender == VoiceGender.MALE }})",
                                selected = genderFilter == VoiceGender.MALE,
                                onClick = { genderFilter = VoiceGender.MALE },
                                tag = "voice_filter_deep"
                            )
                            VoiceFilterPill(
                                label = "Warm (${WorkspaceCatalog.voicePresets.count { it.gender == VoiceGender.FEMALE }})",
                                selected = genderFilter == VoiceGender.FEMALE,
                                onClick = { genderFilter = VoiceGender.FEMALE },
                                tag = "voice_filter_warm"
                            )
                        }
                    }
                }

                // Grouped Regional Voices
                groupedVoices.forEach { (region, presets) ->
                    item(key = "region_${region.name}") {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = region.displayName,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.5.sp
                                ),
                                color = PickerSectionLabel,
                                modifier = Modifier.padding(start = 8.dp)
                            )

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = cardSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    presets.forEachIndexed { index, voicePreset ->
                                        val isSelected = voicePreset.id.equals(currentSelection.voiceId, ignoreCase = true)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    val next = currentSelection.copy(voiceId = voicePreset.id)
                                                    onSelectVoiceForAgent(selectedAgentKey, next)
                                                    onPreviewVoice(
                                                        voicePreset,
                                                        next.pitchOffset,
                                                        next.rateOffset,
                                                        selectedAgentKey
                                                    )
                                                }
                                                .padding(horizontal = 18.dp, vertical = 14.dp)
                                                .testTag("voice_option_${voicePreset.id}"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = voicePreset.name,
                                                    style = MaterialTheme.typography.bodyLarge.copy(
                                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                        fontSize = 16.sp
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = voicePreset.toneDescription,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Check,
                                                    contentDescription = "Selected voice",
                                                    tint = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                        }

                                        if (index < presets.lastIndex) {
                                            HorizontalDivider(
                                                color = dividerColor,
                                                thickness = 0.8.dp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Fine Pitch & Speed Tuning Card for Selected Assistant
                item {
                    val effectivePitch = (activePreset.basePitch + currentSelection.pitchOffset + voiceStyleMode.pitchDelta)
                        .coerceIn(0.55f, 1.65f)
                    val effectiveRate = ((activePreset.baseRate + currentSelection.rateOffset + voiceStyleMode.rateDelta) * voiceSpeed.multiplier)
                        .coerceIn(0.65f, 1.65f)
                    val agentDisplay = if (selectedAgentKey == "Head") "Helix (Head)" else selectedAgentKey

                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Fine-tune $agentDisplay (${activePreset.name})",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.5.sp
                            ),
                            color = PickerSectionLabel,
                            modifier = Modifier.padding(start = 8.dp)
                        )

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = cardSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Voice Pitch", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                        Text("${(effectivePitch * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Slider(
                                        value = currentSelection.pitchOffset,
                                        onValueChange = { offset ->
                                            onSelectVoiceForAgent(selectedAgentKey, currentSelection.copy(pitchOffset = offset))
                                        },
                                        valueRange = -0.30f..0.30f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = Color.White,
                                            activeTrackColor = Color.White,
                                            inactiveTrackColor = dividerColor
                                        ),
                                        modifier = Modifier.testTag("voice_pitch_slider")
                                    )
                                }

                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Fine Speed Offset", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                        Text("${(effectiveRate * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Slider(
                                        value = currentSelection.rateOffset,
                                        onValueChange = { offset ->
                                            onSelectVoiceForAgent(selectedAgentKey, currentSelection.copy(rateOffset = offset))
                                        },
                                        valueRange = -0.25f..0.30f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = Color.White,
                                            activeTrackColor = Color.White,
                                            inactiveTrackColor = dividerColor
                                        ),
                                        modifier = Modifier.testTag("voice_speed_slider")
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            onPreviewVoice(
                                                activePreset,
                                                currentSelection.pitchOffset,
                                                currentSelection.rateOffset,
                                                selectedAgentKey
                                            )
                                        },
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = Color.Black
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("voice_preview_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.VolumeUp,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Preview", fontWeight = FontWeight.SemiBold)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            onSelectVoiceForAgent(
                                                selectedAgentKey,
                                                currentSelection.copy(pitchOffset = 0f, rateOffset = 0f)
                                            )
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("voice_reset_tuning_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Refresh,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Reset", color = Color.White)
                                    }
                                }

                                OutlinedButton(
                                    onClick = { onApplyVoiceToAll(currentSelection) },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .testTag("voice_apply_all_button")
                                ) {
                                    Text("Use ${activePreset.name} for all AIs", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    // Dialog: Voice Language
    if (showVoiceLanguageDialog) {
        VoiceOptionPickerDialog(
            title = "Voice language",
            options = VoiceLanguageOption.entries.map { it.displayName },
            selectedLabel = voiceLanguage.displayName,
            onSelect = { idx ->
                val chosen = VoiceLanguageOption.entries[idx]
                onSelectVoiceLanguage(chosen)
                showVoiceLanguageDialog = false
                onPreviewStyleMode(voiceStyleMode)
            },
            onDismiss = { showVoiceLanguageDialog = false }
        )
    }

    // Dialog: Voice Speed
    if (showVoiceSpeedDialog) {
        VoiceOptionPickerDialog(
            title = "Speaking speed",
            options = VoiceSpeedOption.entries.map { "${it.displayName} (${(it.multiplier * 100).roundToInt()}%)" },
            selectedLabel = "${voiceSpeed.displayName} (${(voiceSpeed.multiplier * 100).roundToInt()}%)",
            onSelect = { idx ->
                val chosen = VoiceSpeedOption.entries[idx]
                onSelectVoiceSpeed(chosen)
                showVoiceSpeedDialog = false
                onPreviewStyleMode(voiceStyleMode)
            },
            onDismiss = { showVoiceSpeedDialog = false }
        )
    }

    // Dialog: Dictation Language
    if (showDictationLanguageDialog) {
        VoiceOptionPickerDialog(
            title = "Dictation language",
            options = DictationLanguageOption.entries.map { it.displayName },
            selectedLabel = dictationLanguage.displayName,
            onSelect = { idx ->
                onSelectDictationLanguage(DictationLanguageOption.entries[idx])
                showDictationLanguageDialog = false
            },
            onDismiss = { showDictationLanguageDialog = false }
        )
    }

    // Dialog: Voice Privacy Settings
    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = preset.surfaceColor,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Voice privacy settings", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "Control when HELIX uses your microphone and speaks answers aloud.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Background wake words", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                            Text(
                                "Listen for AgentX, Mobius, Helix, Ultron, Vision, Jarvis, Friday & Edith",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = wakeWordEnabled,
                            onCheckedChange = { onToggleWakeWord() }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Speak AI replies aloud", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                            Text(
                                "Automatically read responses using your chosen voice mode",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = autoSpeakReplies,
                            onCheckedChange = onToggleAutoSpeakReplies
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text("Done", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        )
    }
}

@Composable
private fun VoiceSettingPillRow(
    title: String,
    badgeText: String?,
    valueText: String,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val preset = LocalWorkspacePreset.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = preset.surfaceColor.copy(alpha = 0.88f),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, preset.borderColor.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = preset.elevatedSurfaceColor
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun VoiceOptionPickerDialog(
    title: String,
    options: List<String>,
    selectedLabel: String,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val preset = LocalWorkspacePreset.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = preset.surfaceColor,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEachIndexed { idx, label ->
                    val selected = label == selectedLabel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) preset.elevatedSurfaceColor else Color.Transparent)
                            .clickable { onSelect(idx) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = MaterialTheme.colorScheme.onSurface)
            }
        }
    )
}

@Composable
private fun VoiceFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val preset = LocalWorkspacePreset.current
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.onBackground else preset.surfaceColor.copy(alpha = 0.85f),
        modifier = Modifier
            .clip(CircleShape)
            .border(1.dp, if (selected) MaterialTheme.colorScheme.onBackground else preset.borderColor, CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}
