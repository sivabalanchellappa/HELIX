package com.tcprivatelimited.hitlerai.ui.screens

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tcprivatelimited.hitlerai.R
import com.tcprivatelimited.hitlerai.data.model.AiCapabilityProfile
import com.tcprivatelimited.hitlerai.data.model.VoiceLanguageOption
import com.tcprivatelimited.hitlerai.data.model.VoiceSpeedOption
import com.tcprivatelimited.hitlerai.data.model.VoiceStyleMode
import com.tcprivatelimited.hitlerai.firebase.AppUpdateInfo
import com.tcprivatelimited.hitlerai.ui.theme.LocalWorkspacePreset
import com.tcprivatelimited.hitlerai.ui.theme.LogoCoral
import com.tcprivatelimited.hitlerai.ui.theme.LogoViolet
import com.tcprivatelimited.hitlerai.ui.theme.StatusGreen
import com.tcprivatelimited.hitlerai.ui.theme.WorkspaceBackgroundPreset

private val SignOutCoral = Color(0xFFE06C65)
private val ActiveBlueAccent = Color(0xFF4F8FF7)

/**
 * Clean Settings screen following reference layout & strict order:
 * Settings -> Account (Profile -> Customize -> Notifications -> Privacy -> Sharing)
 * -> App (Capabilities -> Connectors -> Voice and dictation -> Haptic feedback -> Voice toggles)
 * -> Appearance (Color mode -> Studio theme)
 * -> Ends cleanly with Sign out.
 */
@Composable
fun SettingsScreen(
    showMenuButton: Boolean,
    userName: String,
    userEmail: String,
    profilePhotoPath: String?,
    selectedPreset: WorkspaceBackgroundPreset,
    capabilityProfile: AiCapabilityProfile,
    voiceStyleMode: VoiceStyleMode,
    voiceLanguage: VoiceLanguageOption,
    voiceSpeed: VoiceSpeedOption,
    hapticFeedbackEnabled: Boolean,
    wakeWordEnabled: Boolean,
    autoSpeakReplies: Boolean,
    appUpdateInfo: AppUpdateInfo,
    isCheckingForUpdate: Boolean,
    onMenuClick: () -> Unit,
    onOpenProfile: () -> Unit,
    onSelectBackgroundPreset: (WorkspaceBackgroundPreset) -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenCapabilitiesInPlugins: () -> Unit,
    onOpenConnectorsInPlugins: () -> Unit,
    onOpenVoicePicker: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onToggleHapticFeedback: (Boolean) -> Unit,
    onToggleWakeWord: () -> Unit,
    onToggleAutoSpeakReplies: (Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val preset = LocalWorkspacePreset.current

    var showAboutDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    val cardBg = preset.surfaceColor.copy(alpha = 0.9f)
    val cardBorder = preset.borderColor.copy(alpha = 0.72f)
    val dividerColor = preset.borderColor.copy(alpha = 0.52f)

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
                .widthIn(max = 660.dp)
        ) {
            // Top Header: Menu icon left + centered "Settings" + Info icon right
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (showMenuButton) {
                    IconButton(
                        onClick = onMenuClick,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(48.dp)
                            .testTag("settings_menu_button")
                    ) {
                        val barColor = MaterialTheme.colorScheme.onBackground
                        Canvas(modifier = Modifier.size(19.dp)) {
                            val stroke = 2.dp.toPx()
                            drawLine(
                                color = barColor,
                                start = Offset(1.dp.toPx(), size.height * 0.34f),
                                end = Offset(size.width - 1.dp.toPx(), size.height * 0.34f),
                                strokeWidth = stroke,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = barColor,
                                start = Offset(1.dp.toPx(), size.height * 0.66f),
                                end = Offset(size.width * 0.62f, size.height * 0.66f),
                                strokeWidth = stroke,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 19.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.align(Alignment.Center)
                )

                IconButton(
                    onClick = { showAboutDialog = true },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(48.dp)
                        .testTag("settings_about_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "About Hitler AI",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Top Account Identity Pill (Email + Active badge)
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                            .clickable(onClick = onOpenProfile)
                            .testTag("settings_account_identity_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            UserProfileAvatar(
                                userName = userName,
                                photoPath = profilePhotoPath,
                                size = 38.dp,
                                initialsFontSize = 13.sp
                            )
                            Text(
                                text = userEmail.ifBlank { userName },
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = CircleShape,
                                color = Color.White
                            ) {
                                Text(
                                    text = "Core",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    ),
                                    color = Color(0xFF121318),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // Workspace Feature Banner Card (functional jump to Plugins)
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = cardBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Hitler AI Workspace",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 19.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Configure Capability Engines, Global Shield Status, and Remote Desktop inside Plugins.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = onOpenConnectorsInPlugins,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color(0xFF121318)
                                ),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("settings_open_plugins_cta")
                            ) {
                                Text(
                                    text = "Open Plugins",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }

                // SECTION: Account (strict order: Profile -> Customize -> Notifications -> Privacy -> Sharing)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsSectionLabel("Account")
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = cardBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                SettingsActionRow(
                                    icon = Icons.Outlined.PersonOutline,
                                    title = "Profile",
                                    subtitle = userName,
                                    onClick = onOpenProfile,
                                    tag = "settings_row_profile"
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                SettingsActionRow(
                                    icon = Icons.Outlined.Palette,
                                    title = "Customize",
                                    subtitle = selectedPreset.displayName,
                                    onClick = onOpenCustomize,
                                    tag = "settings_customize_background_button"
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                SettingsActionRow(
                                    icon = Icons.Outlined.Notifications,
                                    title = "Notifications",
                                    subtitle = if (wakeWordEnabled) "Wake alerts active" else "Standard alerts",
                                    onClick = { showNotificationsDialog = true },
                                    tag = "settings_row_notifications"
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                SettingsActionRow(
                                    icon = Icons.Outlined.AdminPanelSettings,
                                    title = "Privacy",
                                    onClick = { showPrivacyDialog = true },
                                    tag = "settings_row_privacy"
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                SettingsActionRow(
                                    icon = Icons.Outlined.Share,
                                    title = "Sharing",
                                    onClick = {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "Hitler AI by TC Private Limited")
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                "Hitler AI by TC Private Limited — Five-AI Personal Workspace with Voice Assistant, Global Shield & Remote Desktop."
                                            )
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Hitler AI"))
                                    },
                                    tag = "settings_row_sharing"
                                )
                            }
                        }
                    }
                }

                // SECTION: App (Capabilities -> Connectors -> Voice and dictation -> Haptic -> Wake -> Auto-speak)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsSectionLabel("App")
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = cardBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                SettingsActionRow(
                                    icon = Icons.Outlined.Tune,
                                    title = "Capabilities",
                                    subtitle = capabilityProfile.title,
                                    onClick = onOpenCapabilitiesInPlugins,
                                    tag = "settings_row_capabilities"
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                SettingsActionRow(
                                    icon = Icons.Outlined.Extension,
                                    title = "Connectors",
                                    subtitle = "Plugins, Shield & Remote Desktop",
                                    onClick = onOpenConnectorsInPlugins,
                                    tag = "settings_row_connectors"
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                SettingsActionRow(
                                    icon = Icons.Outlined.GraphicEq,
                                    title = "Voice and dictation",
                                    subtitle = "${voiceStyleMode.displayName} · ${voiceLanguage.displayName} · ${voiceSpeed.displayName}",
                                    onClick = onOpenVoicePicker,
                                    tag = "settings_choose_voice_button"
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                SettingsActionRow(
                                    icon = Icons.Outlined.AdminPanelSettings,
                                    title = "Skydive device control",
                                    subtitle = "Enable accessibility permission for gestures and navigation",
                                    onClick = {
                                        runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                                    },
                                    tag = "settings_skydive_accessibility"
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                SettingsToggleRow(
                                    icon = Icons.Outlined.Vibration,
                                    title = "Haptic feedback",
                                    checked = hapticFeedbackEnabled,
                                    onCheckedChange = { enabled ->
                                        if (enabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        onToggleHapticFeedback(enabled)
                                    },
                                    tag = "settings_haptic_switch"
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                SettingsToggleRow(
                                    icon = Icons.Outlined.RecordVoiceOver,
                                    title = "Background wake word",
                                    subtitle = if (wakeWordEnabled) {
                                        "Invisible standby · Hitler, Vision, Ultron, Jarvis, Friday, Edith"
                                    } else {
                                        "Off"
                                    },
                                    iconTint = if (wakeWordEnabled) StatusGreen else MaterialTheme.colorScheme.onSurface,
                                    checked = wakeWordEnabled,
                                    onCheckedChange = { onToggleWakeWord() },
                                    tag = "settings_wake_switch"
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                SettingsToggleRow(
                                    icon = Icons.Outlined.VolumeUp,
                                    title = "Speak AI replies aloud",
                                    checked = autoSpeakReplies,
                                    onCheckedChange = onToggleAutoSpeakReplies,
                                    tag = "settings_auto_speak_switch"
                                )
                                HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                                SettingsActionRow(
                                    icon = Icons.Outlined.SystemUpdate,
                                    title = stringResource(R.string.settings_row_app_updates),
                                    subtitle = when {
                                        isCheckingForUpdate -> stringResource(R.string.update_checking_status)
                                        appUpdateInfo.isUpdateAvailable ->
                                            "Update available · v${appUpdateInfo.latestVersionName} (${appUpdateInfo.channelLabel})"
                                        else -> "v${appUpdateInfo.currentVersionName} · Up to date"
                                    },
                                    onClick = onCheckForUpdates,
                                    tag = "settings_row_app_updates"
                                )
                            }
                        }
                    }
                }

                // SECTION: Appearance (Color mode visual selector + Studio theme row)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsSectionLabel("Appearance")
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = cardBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DarkMode,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(21.dp)
                                        )
                                        Text(
                                            text = "Color mode",
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ColorModePreviewTile(
                                            label = "Light",
                                            modeType = ColorModeType.LIGHT,
                                            selected = !selectedPreset.isDark,
                                            onClick = { onSelectBackgroundPreset(WorkspaceBackgroundPreset.CLEAN_DAYLIGHT) },
                                            modifier = Modifier.weight(1f),
                                            tag = "settings_color_mode_light"
                                        )
                                        ColorModePreviewTile(
                                            label = "Dark",
                                            modeType = ColorModeType.DARK,
                                            selected = selectedPreset == WorkspaceBackgroundPreset.OBSIDIAN ||
                                                selectedPreset == WorkspaceBackgroundPreset.WARM_CHARCOAL,
                                            onClick = { onSelectBackgroundPreset(WorkspaceBackgroundPreset.OBSIDIAN) },
                                            modifier = Modifier.weight(1f),
                                            tag = "settings_color_mode_dark"
                                        )
                                        ColorModePreviewTile(
                                            label = "Studio",
                                            modeType = ColorModeType.SYSTEM,
                                            selected = selectedPreset.isDark &&
                                                selectedPreset != WorkspaceBackgroundPreset.OBSIDIAN &&
                                                selectedPreset != WorkspaceBackgroundPreset.WARM_CHARCOAL,
                                            onClick = { onSelectBackgroundPreset(WorkspaceBackgroundPreset.MIDNIGHT_NEBULA) },
                                            modifier = Modifier.weight(1f),
                                            tag = "settings_color_mode_studio"
                                        )
                                    }
                                }

                                HorizontalDivider(color = dividerColor, thickness = 0.8.dp)

                                SettingsActionRow(
                                    icon = Icons.Outlined.Palette,
                                    title = "Studio theme",
                                    subtitle = selectedPreset.displayName,
                                    onClick = onOpenCustomize,
                                    tag = "settings_appearance_customize_row"
                                )
                            }
                        }
                    }
                }

                // FINAL ITEM — Settings ends cleanly with Sign out (matching Reference Screenshot 2)
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                            .clickable(onClick = onSignOut)
                            .testTag("settings_sign_out_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Logout,
                                contentDescription = null,
                                tint = SignOutCoral,
                                modifier = Modifier.size(21.dp)
                            )
                            Text(
                                text = stringResource(R.string.action_sign_out),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = SignOutCoral
                            )
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (showNotificationsDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            containerColor = preset.elevatedSurfaceColor,
            title = { Text("Notifications") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Control wake-word foreground alerts and spoken confirmations for your assistants.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Wake-word listening alerts", style = MaterialTheme.typography.titleSmall)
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
                        Text("Spoken reply alerts", style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = autoSpeakReplies,
                            onCheckedChange = onToggleAutoSpeakReplies
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotificationsDialog = false }) {
                    Text("Done")
                }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = preset.elevatedSurfaceColor,
            title = { Text(stringResource(R.string.settings_voice_title)) },
            text = {
                Text(
                    text = stringResource(R.string.settings_voice_body) +
                        "\n\nTemporary chats are kept in memory only and never synced to cloud history.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text("Got it")
                }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = preset.elevatedSurfaceColor,
            title = { Text("${stringResource(R.string.app_name)} ${stringResource(R.string.brand_byline)}") },
            text = {
                Text(
                    text = stringResource(R.string.settings_provider_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

private enum class ColorModeType { LIGHT, DARK, SYSTEM }

@Composable
private fun ColorModePreviewTile(
    label: String,
    modeType: ColorModeType,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String
) {
    val preset = LocalWorkspacePreset.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) ActiveBlueAccent else preset.borderColor,
                    shape = RoundedCornerShape(14.dp)
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                when (modeType) {
                    ColorModeType.LIGHT -> {
                        drawRect(color = Color(0xFFFAFAFC))
                        drawLine(
                            color = Color(0xFFB5B9C4),
                            start = Offset(w * 0.16f, h * 0.28f),
                            end = Offset(w * 0.54f, h * 0.28f),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = Color(0xFFD0D4DF),
                            start = Offset(w * 0.16f, h * 0.42f),
                            end = Offset(w * 0.42f, h * 0.42f),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = LogoCoral,
                            radius = 5.dp.toPx(),
                            center = Offset(w * 0.80f, h * 0.74f)
                        )
                    }
                    ColorModeType.DARK -> {
                        drawRect(color = Color(0xFF17181E))
                        drawLine(
                            color = Color(0xFF555966),
                            start = Offset(w * 0.16f, h * 0.28f),
                            end = Offset(w * 0.54f, h * 0.28f),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = Color(0xFF3C3F4A),
                            start = Offset(w * 0.16f, h * 0.42f),
                            end = Offset(w * 0.42f, h * 0.42f),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = LogoCoral,
                            radius = 5.dp.toPx(),
                            center = Offset(w * 0.80f, h * 0.74f)
                        )
                    }
                    ColorModeType.SYSTEM -> {
                        // Split diagonal preview with purple-and-coral studio aura
                        drawRect(color = Color(0xFFFAFAFC))
                        val darkTriangle = Path().apply {
                            moveTo(w, 0f)
                            lineTo(w, h)
                            lineTo(0f, h)
                            close()
                        }
                        drawPath(path = darkTriangle, color = Color(0xFF161B2B))
                        drawLine(
                            color = Color(0xFF9EA4B3),
                            start = Offset(w * 0.16f, h * 0.28f),
                            end = Offset(w * 0.50f, h * 0.28f),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = Color(0xFFBEC3D0),
                            start = Offset(w * 0.16f, h * 0.42f),
                            end = Offset(w * 0.36f, h * 0.42f),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = LogoCoral,
                            radius = 5.dp.toPx(),
                            center = Offset(w * 0.80f, h * 0.74f)
                        )
                    }
                }
            }
        }

        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 13.sp
            ),
            color = if (selected) ActiveBlueAccent else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp)
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(21.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(21.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
