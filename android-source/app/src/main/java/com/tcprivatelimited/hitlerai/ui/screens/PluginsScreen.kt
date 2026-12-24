package com.tcprivatelimited.hitlerai.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Launch
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DesignServices
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tcprivatelimited.hitlerai.R
import com.tcprivatelimited.hitlerai.data.model.AgentApiConfig
import com.tcprivatelimited.hitlerai.data.model.AgentApiProvider
import com.tcprivatelimited.hitlerai.data.model.AiCapabilityProfile
import com.tcprivatelimited.hitlerai.data.model.AiIntelligenceTier
import com.tcprivatelimited.hitlerai.data.model.AiSpecialist
import com.tcprivatelimited.hitlerai.data.model.MobilePluginId
import com.tcprivatelimited.hitlerai.data.model.PluginsTab
import com.tcprivatelimited.hitlerai.data.model.RemoteDesktopDevice
import com.tcprivatelimited.hitlerai.data.model.WorkspaceCatalog
import com.tcprivatelimited.hitlerai.plugins.MobilePluginController
import com.tcprivatelimited.hitlerai.ui.theme.LocalWorkspacePreset
import com.tcprivatelimited.hitlerai.ui.theme.LogoCoral
import com.tcprivatelimited.hitlerai.ui.theme.LogoViolet
import com.tcprivatelimited.hitlerai.ui.theme.StatusGreen

private val ShieldGreenAccent = Color(0xFF10B981)
private val RemoteCyanAccent = Color(0xFF38BDF8)

@Composable
fun PluginsScreen(
    activeTab: PluginsTab,
    showMenuButton: Boolean,
    userEmail: String,
    intelligenceTier: AiIntelligenceTier,
    capabilityProfile: AiCapabilityProfile,
    enabledPluginIds: Set<String>,
    disabledShieldServiceIds: Set<String>,
    totalBlockedAdsCount: Int,
    agentApiConfigs: Map<String, AgentApiConfig>,
    localDeskAddress: String,
    remoteSetupCompleted: Boolean,
    remoteDevices: List<RemoteDesktopDevice>,
    connectedRemoteDevice: RemoteDesktopDevice?,
    onSelectTab: (PluginsTab) -> Unit,
    onMenuClick: () -> Unit,
    onNavigateHome: () -> Unit,
    onSelectIntelligenceTier: (AiIntelligenceTier) -> Unit,
    onSelectCapabilityProfile: (AiCapabilityProfile) -> Unit,
    onSetGlobalShield: (Boolean) -> Unit,
    onToggleServiceShield: (String, Boolean) -> Unit,
    onSetAllShieldServices: (Boolean) -> Unit,
    onSetCategoryShieldServices: (ShieldCategory, Boolean) -> Unit,
    onTogglePlugin: (MobilePluginId) -> Unit,
    onLaunchPlugin: (MobilePluginId) -> Unit,
    onOpenAdBlockerBrowser: (String) -> Unit,
    onPickVideoForCapCut: () -> Unit,
    onLaunchVideoEditAssistant: () -> Unit,
    onCompleteRemoteSetup: () -> Unit,
    onReopenRemoteSetupGuide: () -> Unit,
    onConnectRemoteByAddress: (String) -> Unit,
    onPairRemoteDevice: (name: String, address: String, osLabel: String) -> Unit,
    onConnectRemoteDevice: (RemoteDesktopDevice) -> Unit,
    onDisconnectRemoteDevice: () -> Unit,
    onRemoveRemoteDevice: (String) -> Unit,
    onLaunchRemoteAiPrompt: (String) -> Unit,
    onShowStatus: (String) -> Unit,
    onTestAgentVoice: (String) -> Unit,
    onSaveAgentApiConfig: (AgentApiConfig) -> Unit
) {
    val context = LocalContext.current
    val preset = LocalWorkspacePreset.current

    var searchQuery by remember { mutableStateOf("") }
    var showTabDropdown by remember { mutableStateOf(false) }
    var editingSpecialist by remember { mutableStateOf<AiSpecialist?>(null) }
    var inspectingPlugin by remember { mutableStateOf<MobilePluginId?>(null) }

    val globalShieldEnabled = enabledPluginIds.contains(MobilePluginId.AD_BLOCKER.id)
    val totalShieldServices = adBlockerShieldShortcuts.size
    val activeShieldCount = if (globalShieldEnabled) {
        adBlockerShieldShortcuts.count { !disabledShieldServiceIds.contains(it.id) }
    } else 0

    val connectorPlugins = remember {
        MobilePluginId.entries.filter { it != MobilePluginId.AD_BLOCKER }
    }
    val popularConnectorIds = remember {
        listOf(MobilePluginId.GITHUB, MobilePluginId.CANVA, MobilePluginId.FIGMA, MobilePluginId.CHROME)
    }
    val noteworthyConnectorIds = remember {
        connectorPlugins.filter { it !in popularConnectorIds }
    }

    val query = searchQuery.trim()
    val filteredPopularConnectors = remember(query) {
        popularConnectorIds.filter { plugin ->
            query.isEmpty() ||
                plugin.title.contains(query, ignoreCase = true) ||
                plugin.subtitle.contains(query, ignoreCase = true) ||
                plugin.category.contains(query, ignoreCase = true)
        }
    }
    val filteredNoteworthyConnectors = remember(query) {
        noteworthyConnectorIds.filter { plugin ->
            query.isEmpty() ||
                plugin.title.contains(query, ignoreCase = true) ||
                plugin.subtitle.contains(query, ignoreCase = true) ||
                plugin.category.contains(query, ignoreCase = true)
        }
    }

    BackHandler(enabled = activeTab != PluginsTab.ALL) {
        onSelectTab(PluginsTab.ALL)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // Top Bar modeled on reference Plugins UI: circular back/menu + centered "Plugins v" selector
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                IconButton(
                    onClick = {
                        when {
                            activeTab != PluginsTab.ALL -> onSelectTab(PluginsTab.ALL)
                            showMenuButton -> onMenuClick()
                            else -> onNavigateHome()
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(48.dp)
                        .testTag("plugins_top_nav_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(preset.pillContainerColor.copy(alpha = 0.88f))
                            .border(1.dp, preset.borderColor.copy(alpha = 0.72f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (activeTab != PluginsTab.ALL || !showMenuButton) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.cd_navigate_back),
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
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

                Box(modifier = Modifier.align(Alignment.Center)) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showTabDropdown = true }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("plugins_category_dropdown_trigger"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = activeTab.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 19.sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = "Switch plugins view",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showTabDropdown,
                        onDismissRequest = { showTabDropdown = false },
                        containerColor = preset.elevatedSurfaceColor
                    ) {
                        PluginsTab.entries.forEach { tab ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = tab.title,
                                        fontWeight = if (tab == activeTab) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (tab == activeTab) LogoViolet else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                trailingIcon = if (tab == activeTab) {
                                    {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = LogoViolet,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    showTabDropdown = false
                                    onSelectTab(tab)
                                }
                            )
                        }
                    }
                }
            }

            // Quick filter strip for 1-tap switching across All, Engines, Shield, Remote, Connectors, Channels
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PluginsTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    val label = when (tab) {
                        PluginsTab.ALL -> "All"
                        PluginsTab.ENGINES -> "Capability Engines"
                        PluginsTab.SHIELD -> "Shield ($activeShieldCount/$totalShieldServices)"
                        PluginsTab.REMOTE -> if (connectedRemoteDevice != null) "Remote · Live" else "Remote"
                        PluginsTab.CONNECTORS -> "Connectors"
                        PluginsTab.CHANNELS -> "AI Channels"
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onBackground
                        } else {
                            preset.surfaceColor.copy(alpha = 0.8f)
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(
                                width = 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.onBackground else preset.borderColor.copy(alpha = 0.7f),
                                shape = CircleShape
                            )
                            .clickable { onSelectTab(tab) }
                            .testTag("plugins_tab_${tab.name.lowercase()}")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) {
                                MaterialTheme.colorScheme.background
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            // Main scrollable body
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (activeTab) {
                    PluginsTab.ALL -> {
                        // Installed > horizontal squircle icon dock (matches Screenshot 1)
                        if (query.isEmpty()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    PluginSectionHeader(
                                        title = "Installed",
                                        onClick = { onSelectTab(PluginsTab.CONNECTORS) }
                                    )
                                    val activeConnectorList = connectorPlugins.filter { enabledPluginIds.contains(it.id) }
                                    val visibleConnectors = activeConnectorList.take(2)
                                    val overflowCount = (activeConnectorList.size - visibleConnectors.size).coerceAtLeast(0)

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        InstalledSquircleTile(
                                            icon = Icons.Outlined.Psychology,
                                            accent = capabilityProfile.accentColor,
                                            contentDescription = "Capability Engines",
                                            onClick = { onSelectTab(PluginsTab.ENGINES) },
                                            tag = "installed_tile_engines"
                                        )
                                        InstalledSquircleTile(
                                            icon = Icons.Outlined.Shield,
                                            accent = ShieldGreenAccent,
                                            contentDescription = "Global Shield Status",
                                            onClick = { onSelectTab(PluginsTab.SHIELD) },
                                            tag = "installed_tile_shield"
                                        )
                                        InstalledSquircleTile(
                                            icon = Icons.Outlined.Computer,
                                            accent = RemoteCyanAccent,
                                            contentDescription = "Remote Desktop",
                                            onClick = { onSelectTab(PluginsTab.REMOTE) },
                                            tag = "installed_tile_remote"
                                        )
                                        visibleConnectors.forEach { plugin ->
                                            InstalledSquircleTile(
                                                icon = iconForPlugin(plugin),
                                                accent = plugin.accentColor,
                                                contentDescription = plugin.title,
                                                onClick = { onLaunchPlugin(plugin) },
                                                tag = "installed_tile_${plugin.id}"
                                            )
                                        }
                                        if (overflowCount > 0) {
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                color = preset.elevatedSurfaceColor.copy(alpha = 0.88f),
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .border(1.dp, preset.borderColor, RoundedCornerShape(16.dp))
                                                    .clickable { onSelectTab(PluginsTab.CONNECTORS) }
                                                    .testTag("installed_tile_more")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "+$overflowCount",
                                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Popular > Core Hitler AI Modules + Flagship Connectors
                        val showEnginesInSearch = query.isEmpty() ||
                            "hitler ai capability engines".contains(query, ignoreCase = true) ||
                            capabilityProfile.title.contains(query, ignoreCase = true)
                        val showShieldInSearch = query.isEmpty() ||
                            "global shield ad blocker netflix prime disney spotify youtube".contains(query, ignoreCase = true)
                        val showRemoteInSearch = query.isEmpty() ||
                            "remote desktop anydesk pc control".contains(query, ignoreCase = true)

                        if (showEnginesInSearch || showShieldInSearch || showRemoteInSearch || filteredPopularConnectors.isNotEmpty()) {
                            item {
                                PluginSectionHeader(
                                    title = "Popular",
                                    onClick = { onSelectTab(PluginsTab.CONNECTORS) }
                                )
                            }

                            if (showEnginesInSearch) {
                                item(key = "core_capability_engines") {
                                    PluginCatalogRow(
                                        icon = Icons.Outlined.Psychology,
                                        accent = capabilityProfile.accentColor,
                                        title = "Hitler AI Capability Engines",
                                        subtitle = "${capabilityProfile.title} · ${intelligenceTier.fullName}",
                                        isActive = true,
                                        onRowClick = { onSelectTab(PluginsTab.ENGINES) },
                                        onTrailingClick = { onSelectTab(PluginsTab.ENGINES) },
                                        tag = "plugin_row_capability_engines"
                                    )
                                }
                            }

                            if (showShieldInSearch) {
                                item(key = "core_global_shield") {
                                    PluginCatalogRow(
                                        icon = Icons.Outlined.Shield,
                                        accent = ShieldGreenAccent,
                                        title = "Global Shield Status",
                                        subtitle = if (globalShieldEnabled) {
                                            "$activeShieldCount/$totalShieldServices services protected · Ad-free hub"
                                        } else {
                                            "Shield paused · Tap to configure per-service toggles"
                                        },
                                        isActive = globalShieldEnabled,
                                        onRowClick = { onSelectTab(PluginsTab.SHIELD) },
                                        onTrailingClick = { onSelectTab(PluginsTab.SHIELD) },
                                        tag = "plugin_row_global_shield"
                                    )
                                }
                            }

                            if (showRemoteInSearch) {
                                item(key = "core_remote_desktop") {
                                    PluginCatalogRow(
                                        icon = Icons.Outlined.Computer,
                                        accent = RemoteCyanAccent,
                                        title = "Remote Desktop",
                                        subtitle = if (connectedRemoteDevice != null) {
                                            "Connected to ${connectedRemoteDevice.name} · ${connectedRemoteDevice.deskAddress}"
                                        } else {
                                            "AnyDesk-style PC control · Desk ID $localDeskAddress"
                                        },
                                        isActive = connectedRemoteDevice != null || remoteDevices.isNotEmpty(),
                                        onRowClick = { onSelectTab(PluginsTab.REMOTE) },
                                        onTrailingClick = { onSelectTab(PluginsTab.REMOTE) },
                                        tag = "plugin_row_remote_desktop"
                                    )
                                }
                            }

                            items(filteredPopularConnectors, key = { "pop_${it.id}" }) { plugin ->
                                val isEnabled = enabledPluginIds.contains(plugin.id)
                                PluginCatalogRow(
                                    icon = iconForPlugin(plugin),
                                    accent = plugin.accentColor,
                                    title = plugin.title,
                                    subtitle = plugin.subtitle,
                                    isActive = isEnabled,
                                    onRowClick = {
                                        if (isEnabled) onLaunchPlugin(plugin) else inspectingPlugin = plugin
                                    },
                                    onTrailingClick = {
                                        if (isEnabled) inspectingPlugin = plugin else onTogglePlugin(plugin)
                                    },
                                    tag = "plugin_row_${plugin.id}"
                                )
                            }
                        }

                        // New & Noteworthy > Remaining Connectors + AI Engine Channels
                        if (filteredNoteworthyConnectors.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(2.dp))
                                PluginSectionHeader(
                                    title = "New & Noteworthy",
                                    onClick = { onSelectTab(PluginsTab.CONNECTORS) }
                                )
                            }

                            items(filteredNoteworthyConnectors, key = { "new_${it.id}" }) { plugin ->
                                val isEnabled = enabledPluginIds.contains(plugin.id)
                                PluginCatalogRow(
                                    icon = iconForPlugin(plugin),
                                    accent = plugin.accentColor,
                                    title = plugin.title,
                                    subtitle = plugin.subtitle,
                                    isActive = isEnabled,
                                    onRowClick = {
                                        if (isEnabled) onLaunchPlugin(plugin) else inspectingPlugin = plugin
                                    },
                                    onTrailingClick = {
                                        if (isEnabled) inspectingPlugin = plugin else onTogglePlugin(plugin)
                                    },
                                    tag = "plugin_row_${plugin.id}"
                                )
                            }
                        }

                        if (query.isEmpty() || "channels vision ultron jarvis friday edith".contains(query, ignoreCase = true)) {
                            item {
                                Spacer(modifier = Modifier.height(2.dp))
                                PluginSectionHeader(
                                    title = "Five-AI Engine Channels",
                                    onClick = { onSelectTab(PluginsTab.CHANNELS) }
                                )
                            }
                            item(key = "channels_entry_row") {
                                PluginCatalogRow(
                                    icon = Icons.Outlined.Tune,
                                    accent = LogoViolet,
                                    title = "Custom Agent Channels",
                                    subtitle = "Configure built-in Neural Core or custom endpoints for Vision, Ultron, Jarvis, Friday & Edith",
                                    isActive = true,
                                    onRowClick = { onSelectTab(PluginsTab.CHANNELS) },
                                    onTrailingClick = { onSelectTab(PluginsTab.CHANNELS) },
                                    tag = "plugin_row_agent_channels"
                                )
                            }
                        }
                    }

                    PluginsTab.ENGINES -> {
                        item {
                            CapabilityEnginesPanel(
                                selectedTier = intelligenceTier,
                                selectedProfile = capabilityProfile,
                                onSelectTier = onSelectIntelligenceTier,
                                onSelectProfile = onSelectCapabilityProfile
                            )
                        }
                    }

                    PluginsTab.SHIELD -> {
                        item {
                            GlobalShieldPanel(
                                globalShieldEnabled = globalShieldEnabled,
                                disabledShieldServiceIds = disabledShieldServiceIds,
                                totalBlockedAdsCount = totalBlockedAdsCount,
                                externalSearchQuery = query,
                                onSetGlobalShield = onSetGlobalShield,
                                onToggleServiceShield = onToggleServiceShield,
                                onSetAllShieldServices = onSetAllShieldServices,
                                onSetCategoryShieldServices = onSetCategoryShieldServices,
                                onOpenServiceInShield = onOpenAdBlockerBrowser
                            )
                        }
                    }

                    PluginsTab.REMOTE -> {
                        item {
                            RemoteDesktopPanel(
                                userEmail = userEmail,
                                localDeskAddress = localDeskAddress,
                                setupCompleted = remoteSetupCompleted,
                                remoteDevices = remoteDevices,
                                connectedDevice = connectedRemoteDevice,
                                onCompleteSetup = onCompleteRemoteSetup,
                                onReopenSetupGuide = onReopenRemoteSetupGuide,
                                onConnectByAddress = onConnectRemoteByAddress,
                                onPairDevice = onPairRemoteDevice,
                                onConnectDevice = onConnectRemoteDevice,
                                onDisconnectDevice = onDisconnectRemoteDevice,
                                onRemoveDevice = onRemoveRemoteDevice,
                                onDispatchAiRemoteTask = onLaunchRemoteAiPrompt,
                                onShowStatus = onShowStatus
                            )
                        }
                    }

                    PluginsTab.CONNECTORS -> {
                        val allFiltered = connectorPlugins.filter { plugin ->
                            query.isEmpty() ||
                                plugin.title.contains(query, ignoreCase = true) ||
                                plugin.subtitle.contains(query, ignoreCase = true) ||
                                plugin.category.contains(query, ignoreCase = true)
                        }
                        items(allFiltered, key = { "conn_${it.id}" }) { plugin ->
                            val enabled = enabledPluginIds.contains(plugin.id)
                            val installed = remember(plugin.id) { MobilePluginController.isAppInstalled(context, plugin) }
                            ConnectorDetailCard(
                                plugin = plugin,
                                enabled = enabled,
                                installed = installed,
                                onToggle = { onTogglePlugin(plugin) },
                                onLaunch = { onLaunchPlugin(plugin) },
                                onPickVideoForCapCut = if (plugin == MobilePluginId.CAPCUT) onPickVideoForCapCut else null,
                                onLaunchVideoEditAssistant = if (plugin == MobilePluginId.CAPCUT) onLaunchVideoEditAssistant else null
                            )
                        }
                    }

                    PluginsTab.CHANNELS -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Five-AI Custom Engine Channels",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "Vision · Ultron · Jarvis · Friday · Edith — runs on HELIX Neural Core by default or your own custom channel per assistant.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        items(WorkspaceCatalog.councilOrder, key = { "channel_${it.name}" }) { specialist ->
                            val config = agentApiConfigs[specialist.name] ?: AgentApiConfig(agentName = specialist.name)
                            AgentChannelCard(
                                specialist = specialist,
                                config = config,
                                onTestVoice = { onTestAgentVoice(specialist.name) },
                                onConfigureChannel = { editingSpecialist = specialist }
                            )
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // Bottom floating "Search plugins" pill bar (matches Reference Screenshot 1)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    shape = CircleShape,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.plugins_search_hint),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LogoViolet.copy(alpha = 0.7f),
                        unfocusedBorderColor = preset.borderColor.copy(alpha = 0.75f),
                        focusedContainerColor = preset.pillContainerColor.copy(alpha = 0.94f),
                        unfocusedContainerColor = preset.pillContainerColor.copy(alpha = 0.9f),
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plugins_bottom_search_input")
                )
            }
        }
    }

    // Plugin quick options dialog when tapping `...` on a connector row
    val activeConnectorModal = inspectingPlugin
    if (activeConnectorModal != null) {
        val isEnabled = enabledPluginIds.contains(activeConnectorModal.id)
        AlertDialog(
            onDismissRequest = { inspectingPlugin = null },
            containerColor = preset.elevatedSurfaceColor,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(activeConnectorModal.accentColor.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = iconForPlugin(activeConnectorModal),
                            contentDescription = null,
                            tint = activeConnectorModal.accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(activeConnectorModal.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = activeConnectorModal.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = activeConnectorModal.accentColor
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = activeConnectorModal.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Voice command: ${activeConnectorModal.voiceHint}",
                        style = MaterialTheme.typography.labelMedium,
                        color = activeConnectorModal.accentColor
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Plugin enabled", style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = isEnabled,
                            onCheckedChange = { onTogglePlugin(activeConnectorModal) }
                        )
                    }
                    if (activeConnectorModal == MobilePluginId.CAPCUT && isEnabled) {
                        OutlinedButton(
                            onClick = {
                                inspectingPlugin = null
                                onPickVideoForCapCut()
                            },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pick Video for CapCut")
                        }
                        OutlinedButton(
                            onClick = {
                                inspectingPlugin = null
                                onLaunchVideoEditAssistant()
                            },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("AI Video Edit Plan")
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectingPlugin = null }) {
                    Text("Close")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!isEnabled) onTogglePlugin(activeConnectorModal)
                        inspectingPlugin = null
                        onLaunchPlugin(activeConnectorModal)
                    }
                ) {
                    Text("Open")
                }
            }
        )
    }

    val targetSpecialist = editingSpecialist
    if (targetSpecialist != null) {
        val currentConfig = agentApiConfigs[targetSpecialist.name]
            ?: AgentApiConfig(agentName = targetSpecialist.name)
        AgentChannelConfigDialog(
            specialist = targetSpecialist,
            initialConfig = currentConfig,
            onSave = { updated ->
                onSaveAgentApiConfig(updated)
                editingSpecialist = null
            },
            onDismiss = { editingSpecialist = null }
        )
    }
}

@Composable
private fun PluginSectionHeader(
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp
            ),
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f)
        )
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun InstalledSquircleTile(
    icon: ImageVector,
    accent: Color,
    contentDescription: String,
    onClick: () -> Unit,
    tag: String
) {
    val preset = LocalWorkspacePreset.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = preset.surfaceColor.copy(alpha = 0.92f),
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.55f), preset.borderColor)
                ),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = accent,
                modifier = Modifier.size(25.dp)
            )
        }
    }
}

@Composable
private fun PluginCatalogRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    isActive: Boolean,
    onRowClick: () -> Unit,
    onTrailingClick: () -> Unit,
    tag: String
) {
    val preset = LocalWorkspacePreset.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onRowClick)
            .padding(vertical = 6.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(preset.surfaceColor.copy(alpha = 0.92f))
                .border(
                    width = 1.dp,
                    color = if (isActive) accent.copy(alpha = 0.52f) else preset.borderColor.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(23.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.5.sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onTrailingClick,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = if (isActive) Icons.Outlined.MoreHoriz else Icons.Outlined.Add,
                contentDescription = if (isActive) "Plugin options" else "Enable plugin",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun ConnectorDetailCard(
    plugin: MobilePluginId,
    enabled: Boolean,
    installed: Boolean,
    onToggle: () -> Unit,
    onLaunch: () -> Unit,
    onPickVideoForCapCut: (() -> Unit)?,
    onLaunchVideoEditAssistant: (() -> Unit)?
) {
    val preset = LocalWorkspacePreset.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = preset.surfaceColor.copy(alpha = 0.9f),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (enabled) plugin.accentColor.copy(alpha = 0.45f)
                else preset.borderColor.copy(alpha = 0.65f),
                shape = RoundedCornerShape(18.dp)
            )
            .testTag("plugin_card_${plugin.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(plugin.accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForPlugin(plugin),
                        contentDescription = null,
                        tint = plugin.accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = plugin.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = CircleShape,
                            color = preset.elevatedSurfaceColor
                        ) {
                            Text(
                                text = if (installed) "App" else "Web",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (installed) StatusGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = plugin.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = enabled,
                    onCheckedChange = { onToggle() },
                    modifier = Modifier.testTag("plugin_switch_${plugin.id}")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onLaunch,
                    enabled = enabled,
                    shape = CircleShape,
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("plugin_launch_${plugin.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Launch,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open ${plugin.title.substringBefore(" ")}")
                }

                if (onPickVideoForCapCut != null) {
                    Button(
                        onClick = onPickVideoForCapCut,
                        enabled = enabled,
                        shape = CircleShape,
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("capcut_pick_video_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VideoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Video")
                    }
                }
            }

            if (onLaunchVideoEditAssistant != null) {
                OutlinedButton(
                    onClick = onLaunchVideoEditAssistant,
                    enabled = enabled,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("capcut_ai_editor_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("AI Video Editor Plan (Cuts, Captions & Beats)")
                }
            }
        }
    }
}

@Composable
private fun AgentChannelCard(
    specialist: AiSpecialist,
    config: AgentApiConfig,
    onTestVoice: () -> Unit,
    onConfigureChannel: () -> Unit
) {
    val preset = LocalWorkspacePreset.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = preset.surfaceColor.copy(alpha = 0.9f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, specialist.accentColor.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(specialist.accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = specialist.letter,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = specialist.accentColor
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = specialist.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = CircleShape,
                            color = specialist.accentColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = specialist.voiceDescription,
                                style = MaterialTheme.typography.labelSmall,
                                color = specialist.accentColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "${specialist.role} · ${config.provider.displayName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (config.isUsingCustomKey) {
                            "Custom channel active (${config.modelName})"
                        } else {
                            "HELIX Neural Core (Built-in)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (config.isUsingCustomKey) StatusGreen else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onTestVoice,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("test_voice_${specialist.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test Voice")
                }

                Button(
                    onClick = onConfigureChannel,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("configure_channel_${specialist.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Channel")
                }
            }
        }
    }
}

@Composable
private fun AgentChannelConfigDialog(
    specialist: AiSpecialist,
    initialConfig: AgentApiConfig,
    onSave: (AgentApiConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedProvider by remember { mutableStateOf(initialConfig.provider) }
    var accessToken by remember { mutableStateOf(initialConfig.apiKey) }
    var modelName by remember { mutableStateOf(initialConfig.modelName) }
    var customBaseUrl by remember { mutableStateOf(initialConfig.customBaseUrl) }
    var showToken by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "${specialist.name} · Engine Channel",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Keep built-in HELIX Neural Core or connect a custom channel token.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Select Engine Channel",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                AgentApiProvider.entries.forEach { provider ->
                    val isSelected = provider == selectedProvider
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                selectedProvider = provider
                                modelName = provider.defaultModel
                                customBaseUrl = ""
                            }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = provider.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = provider.channelSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (selectedProvider.requiresApiKey) {
                    OutlinedTextField(
                        value = accessToken,
                        onValueChange = { accessToken = it },
                        label = { Text("${specialist.name} Access Token") },
                        placeholder = { Text("Paste custom access token…") },
                        singleLine = true,
                        visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showToken = !showToken },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (showToken) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = "Toggle token visibility"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("agent_access_token_input")
                    )

                    OutlinedTextField(
                        value = modelName,
                        onValueChange = { modelName = it },
                        label = { Text("Model Profile") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = customBaseUrl,
                        onValueChange = { customBaseUrl = it },
                        label = { Text("Custom Endpoint URL (optional)") },
                        placeholder = { Text("https://...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        AgentApiConfig(
                            agentName = specialist.name,
                            provider = selectedProvider,
                            apiKey = if (selectedProvider.requiresApiKey) accessToken.trim() else "",
                            modelName = modelName.trim().ifBlank { selectedProvider.defaultModel },
                            customBaseUrl = customBaseUrl.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("save_agent_channel_config_button")
            ) {
                Text("Save")
            }
        }
    )
}

private fun iconForPlugin(plugin: MobilePluginId): ImageVector = when (plugin) {
    MobilePluginId.AD_BLOCKER -> Icons.Outlined.Shield
    MobilePluginId.GITHUB -> Icons.Outlined.Code
    MobilePluginId.VERCEL -> Icons.Outlined.RocketLaunch
    MobilePluginId.GMAIL -> Icons.Outlined.Email
    MobilePluginId.DOCS -> Icons.Outlined.Description
    MobilePluginId.CANVA -> Icons.Outlined.Brush
    MobilePluginId.FIGMA -> Icons.Outlined.DesignServices
    MobilePluginId.SPOTIFY -> Icons.Outlined.MusicNote
    MobilePluginId.YOUTUBE_MUSIC -> Icons.Outlined.LibraryMusic
    MobilePluginId.YOUTUBE -> Icons.Outlined.PlayCircleOutline
    MobilePluginId.CAPCUT -> Icons.Outlined.MovieCreation
    MobilePluginId.CAMERA -> Icons.Outlined.CameraAlt
    MobilePluginId.CHROME -> Icons.Outlined.Language
    MobilePluginId.GOOGLE_SEARCH -> Icons.Outlined.Search
}
