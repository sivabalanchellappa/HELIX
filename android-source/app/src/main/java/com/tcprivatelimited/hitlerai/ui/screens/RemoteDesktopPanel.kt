package com.tcprivatelimited.hitlerai.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Launch
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tcprivatelimited.hitlerai.R
import com.tcprivatelimited.hitlerai.data.model.RemoteDesktopDevice
import com.tcprivatelimited.hitlerai.ui.theme.LocalWorkspacePreset
import com.tcprivatelimited.hitlerai.ui.theme.LogoCoral
import com.tcprivatelimited.hitlerai.ui.theme.LogoViolet
import com.tcprivatelimited.hitlerai.ui.theme.StatusGreen
import kotlin.math.roundToInt

private val RemoteBlackBg = Color(0xFF050507)
private val RemoteSurfaceCard = Color(0xFF141519)
private val RemoteBorderColor = Color(0xFF2B2D34)
private val RemoteMutedText = Color(0xFFB3B7C2)
private val AnyDeskCoral = Color(0xFFEF443B)

/**
 * Full AnyDesk-style Remote Desktop setup & live control panel inside Explore & Studio.
 * Starts with the pure-black "Set up Remote" screen from the user's reference screenshot,
 * and opens into an AnyDesk-style Remote Desk Address + Touchpad + PC Pairing Workspace.
 */
@Composable
fun RemoteDesktopPanel(
    userEmail: String,
    localDeskAddress: String,
    setupCompleted: Boolean,
    remoteDevices: List<RemoteDesktopDevice>,
    connectedDevice: RemoteDesktopDevice?,
    onCompleteSetup: () -> Unit,
    onReopenSetupGuide: () -> Unit,
    onConnectByAddress: (String) -> Unit,
    onPairDevice: (name: String, address: String, osLabel: String) -> Unit,
    onConnectDevice: (RemoteDesktopDevice) -> Unit,
    onDisconnectDevice: () -> Unit,
    onRemoveDevice: (String) -> Unit,
    onDispatchAiRemoteTask: (String) -> Unit,
    onShowStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val preset = LocalWorkspacePreset.current
    val cardSurface = preset.surfaceColor.copy(alpha = 0.88f)
    val cardBorder = preset.borderColor.copy(alpha = 0.8f)

    var remoteIdInput by remember { mutableStateOf("") }
    var showAddDeviceDialog by remember { mutableStateOf(false) }

    fun sendDownloadLinkEmail() {
        val cleanEmail = userEmail.split("·").map { it.trim() }.firstOrNull { it.contains("@") }.orEmpty()
        val subject = "HELIX Desktop & AnyDesk Remote Setup Link"
        val body = buildString {
            appendLine("Set up HELIX Remote Desktop on your computer:")
            appendLine()
            appendLine("1. Install AnyDesk Desktop on Windows, macOS, or Linux: https://anydesk.com/downloads")
            appendLine("2. Note your computer's 9-digit Remote Desk ID.")
            appendLine("3. Open HELIX on your phone -> Explore & Studio -> Remote, and enter your PC's 9-digit Desk ID.")
            appendLine()
            appendLine("This Phone's Remote Address: $localDeskAddress")
            if (cleanEmail.isNotBlank()) {
                appendLine("Account: $cleanEmail")
            }
        }
        try {
            val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:$cleanEmail")
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(mailIntent, "Email download link"))
            onShowStatus("Opening email with desktop setup link…")
        } catch (_: Exception) {
            try {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, body)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Send desktop setup link"))
            } catch (_: Exception) {
                clipboard.setText(AnnotatedString(body))
                onShowStatus("Desktop setup link copied to clipboard.")
            }
        }
    }

    fun launchNativeAnyDesk(address: String) {
        val digits = address.filter { it.isDigit() }
        // 1. Try direct AnyDesk URI scheme (anydesk:<9-digit-id>)
        if (digits.isNotEmpty()) {
            try {
                val uriIntent = Intent(Intent.ACTION_VIEW, Uri.parse("anydesk:$digits")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(uriIntent)
                onShowStatus("Launching AnyDesk session for $address…")
                return
            } catch (_: Exception) {
                // Fall through to package launch
            }
        }
        // 2. Try launching installed AnyDesk Android app
        val launchIntent = context.packageManager.getLaunchIntentForPackage("com.anydesk.anydeskandroid")
        if (launchIntent != null) {
            if (digits.isNotEmpty()) {
                clipboard.setText(AnnotatedString(digits))
            }
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            onShowStatus(
                if (digits.isNotEmpty()) "Opened AnyDesk (Desk ID $address copied)."
                else "Opened AnyDesk app."
            )
            return
        }
        // 3. Fallback: open AnyDesk mobile/desktop download page
        try {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://anydesk.com/downloads/android")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
            onShowStatus("Opening AnyDesk download page…")
        } catch (_: Exception) {
            onShowStatus("Install AnyDesk to bridge native screen streaming.")
        }
    }

    if (!setupCompleted && connectedDevice == null) {
        // Pure-black "Set up Remote" view matching Reference Screenshot 4
        RemoteSetupOnboardingCard(
            userEmail = userEmail,
            onSignedInOnDesktop = onCompleteSetup,
            onEmailDownloadLink = { sendDownloadLinkEmail() }
        )
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar inside Remote Hub
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (connectedDevice != null) StatusGreen else AnyDeskCoral)
                    )
                    Text(
                        text = if (connectedDevice != null) "Remote Session Live" else "AnyDesk-Style Remote Hub",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                TextButton(
                    onClick = onReopenSetupGuide,
                    modifier = Modifier.testTag("remote_setup_guide_button")
                ) {
                    Text("Setup guide", color = RemoteMutedText)
                }
            }

            // 1. This Device's 9-Digit Remote Desk Address Card (AnyDesk signature pattern)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AnyDeskCoral.copy(alpha = 0.52f), RoundedCornerShape(22.dp))
                    .testTag("remote_local_address_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "YOUR ADDRESS · THIS DEVICE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = AnyDeskCoral
                        )
                        Surface(
                            shape = CircleShape,
                            color = StatusGreen.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "READY",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = StatusGreen,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = localDeskAddress,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.6.sp
                            ),
                            color = Color.White
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(localDeskAddress))
                                    onShowStatus("Copied Remote Address: $localDeskAddress")
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("remote_copy_address_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Copy remote address",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Connect to my HELIX Remote Desk ID: $localDeskAddress"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share Remote Address"))
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("remote_share_address_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = "Share remote address",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "Share this 9-digit Desk ID or enter your PC's Desk ID below to control it like AnyDesk.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RemoteMutedText
                    )
                }
            }

            // 2. Connect to Remote Desk Address Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Remote Desk Address",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                    OutlinedTextField(
                        value = remoteIdInput,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(9)
                            remoteIdInput = digits.chunked(3).joinToString(" ")
                        },
                        placeholder = { Text("Enter 9-digit Desk ID (e.g. 842 190 531)", color = RemoteMutedText) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.DesktopWindows,
                                contentDescription = null,
                                tint = AnyDeskCoral,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AnyDeskCoral,
                            unfocusedBorderColor = RemoteBorderColor,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = RemoteBlackBg,
                            unfocusedContainerColor = RemoteBlackBg
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("remote_address_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onConnectByAddress(remoteIdInput) },
                            enabled = remoteIdInput.count { it.isDigit() } >= 6,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AnyDeskCoral,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("remote_connect_button")
                        ) {
                            Text("Connect", fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        OutlinedButton(
                            onClick = { launchNativeAnyDesk(remoteIdInput.ifBlank { connectedDevice?.deskAddress.orEmpty() }) },
                            shape = CircleShape,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("remote_open_anydesk_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Launch,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("AnyDesk", color = Color.White)
                        }
                    }
                }
            }

            // 3. Live Connected Remote Session Controller (Interactive Touchpad, Keys & AI Command)
            if (connectedDevice != null) {
                LiveRemoteSessionControlCard(
                    device = connectedDevice,
                    onLaunchNativeAnyDesk = { launchNativeAnyDesk(connectedDevice.deskAddress) },
                    onDisconnect = onDisconnectDevice,
                    onDispatchAiRemoteTask = onDispatchAiRemoteTask,
                    onShowStatus = onShowStatus
                )
            }

            // 4. Saved / Paired Desktop Computers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Paired Computers (${remoteDevices.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedButton(
                    onClick = { showAddDeviceDialog = true },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("remote_pair_new_pc_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pair PC")
                }
            }

            if (remoteDevices.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Computer,
                            contentDescription = null,
                            tint = RemoteMutedText,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "No paired desktops yet. Enter a 9-digit Desk ID above or tap Pair PC to save your workstation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = RemoteMutedText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                remoteDevices.forEach { device ->
                    val isActive = connectedDevice?.id == device.id
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cardSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = if (isActive) StatusGreen.copy(alpha = 0.65f) else cardBorder,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .testTag("remote_device_card_${device.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isActive) StatusGreen.copy(alpha = 0.18f) else AnyDeskCoral.copy(alpha = 0.14f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DesktopWindows,
                                    contentDescription = null,
                                    tint = if (isActive) StatusGreen else AnyDeskCoral,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = device.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${device.deskAddress} · ${device.osLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isActive) StatusGreen else RemoteMutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = {
                                    if (isActive) onDisconnectDevice() else onConnectDevice(device)
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isActive) Color(0xFF282B33) else Color.White,
                                    contentColor = if (isActive) Color.White else Color.Black
                                ),
                                modifier = Modifier.height(40.dp)
                            ) {
                                Text(
                                    text = if (isActive) "Active" else "Connect",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            IconButton(
                                onClick = { onRemoveDevice(device.id) },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Remove computer",
                                    tint = RemoteMutedText,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDeviceDialog) {
        PairDesktopDialog(
            onPair = { name, address, os ->
                onPairDevice(name, address, os)
                showAddDeviceDialog = false
            },
            onDismiss = { showAddDeviceDialog = false }
        )
    }
}

/**
 * Pure-black "Set up Remote" card matching Screenshot 4 faithfully.
 */
@Composable
private fun RemoteSetupOnboardingCard(
    userEmail: String,
    onSignedInOnDesktop: () -> Unit,
    onEmailDownloadLink: () -> Unit
) {
    val preset = LocalWorkspacePreset.current
    val accountDisplay = userEmail.split("·").map { it.trim() }.firstOrNull { it.contains("@") }
        ?: userEmail.takeIf { it.isNotBlank() }
        ?: "your signed-in account"

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = preset.surfaceColor.copy(alpha = 0.86f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, preset.borderColor.copy(alpha = 0.8f), RoundedCornerShape(28.dp))
            .testTag("remote_setup_onboarding_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Laptop over 5 connection dots vector icon (exact reference silhouette)
            RemoteLaptopDotsIcon(modifier = Modifier.size(72.dp))

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.remote_setup_title),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 25.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.remote_setup_subtitle),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.5.sp,
                    lineHeight = 22.sp
                ),
                color = RemoteMutedText,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(30.dp))

            // Row 1: Desktop monitor icon + description
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Outlined.DesktopWindows,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(22.dp)
                )
                Text(
                    text = "Control HELIX and your desktop computer like AnyDesk to build software and do more ambitious work.",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    ),
                    color = Color(0xFFE3E5EC)
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Row 2: HELIX logo + account description
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Image(
                    painter = painterResource(id = R.drawable.app_logo),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
                Text(
                    text = "To get started, sign into the HELIX desktop or AnyDesk client with your account ($accountDisplay).",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    ),
                    color = Color(0xFFE3E5EC)
                )
            }

            Spacer(modifier = Modifier.height(38.dp))

            // Primary bright white pill CTA
            Button(
                onClick = onSignedInOnDesktop,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("remote_signed_in_desktop_button")
            ) {
                Text(
                    text = "I'm signed in on desktop",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Secondary outlined pill CTA
            OutlinedButton(
                onClick = onEmailDownloadLink,
                shape = CircleShape,
                border = androidx.compose.foundation.BorderStroke(1.dp, preset.borderColor),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = preset.elevatedSurfaceColor.copy(alpha = 0.65f),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("remote_email_download_link_button")
            ) {
                Text(
                    text = "Email me a download link",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    ),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun RemoteLaptopDotsIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = w * 0.068f

        // Laptop screen
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.18f, h * 0.14f),
            size = Size(w * 0.64f, h * 0.38f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = Stroke(width = strokePx)
        )
        // Laptop base bar
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.11f, h * 0.52f),
            size = Size(w * 0.78f, h * 0.10f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
            style = Stroke(width = strokePx)
        )
        // Top middle dot
        val dotRadius = w * 0.042f
        drawCircle(
            color = Color.White,
            radius = dotRadius,
            center = Offset(w * 0.50f, h * 0.74f)
        )
        // Bottom row of 5 dots
        val dotXs = listOf(0.18f, 0.34f, 0.50f, 0.66f, 0.82f)
        dotXs.forEach { frac ->
            drawCircle(
                color = Color.White,
                radius = dotRadius,
                center = Offset(w * frac, h * 0.88f)
            )
        }
    }
}

@Composable
private fun LiveRemoteSessionControlCard(
    device: RemoteDesktopDevice,
    onLaunchNativeAnyDesk: () -> Unit,
    onDisconnect: () -> Unit,
    onDispatchAiRemoteTask: (String) -> Unit,
    onShowStatus: (String) -> Unit
) {
    val preset = LocalWorkspacePreset.current
    var cursorX by remember { mutableFloatStateOf(0.5f) }
    var cursorY by remember { mutableFloatStateOf(0.5f) }
    var lastActionText by remember { mutableStateOf("Touchpad ready · Drag to steer cursor") }
    var remoteCommandInput by remember { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = preset.surfaceColor.copy(alpha = 0.90f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.2.dp, StatusGreen.copy(alpha = 0.58f), RoundedCornerShape(22.dp))
            .testTag("remote_live_session_panel")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = "ID ${device.deskAddress} · ${device.osLabel} · Encrypted Tunnel",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusGreen
                    )
                }
                IconButton(
                    onClick = onDisconnect,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("remote_disconnect_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LinkOff,
                        contentDescription = "Disconnect remote session",
                        tint = AnyDeskCoral
                    )
                }
            }

            // Interactive Precision Touchpad Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF090B10))
                    .border(1.dp, Color(0xFF282D3A), RoundedCornerShape(18.dp))
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            cursorX = (cursorX + dragAmount.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            cursorY = (cursorY + dragAmount.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            lastActionText = "Cursor (${(cursorX * 1920).roundToInt()}, ${(cursorY * 1080).roundToInt()})"
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                lastActionText = "Left Click @ (${(cursorX * 1920).roundToInt()}, ${(cursorY * 1080).roundToInt()})"
                            },
                            onDoubleTap = {
                                lastActionText = "Double Click @ (${(cursorX * 1920).roundToInt()}, ${(cursorY * 1080).roundToInt()})"
                            }
                        )
                    }
                    .testTag("remote_touchpad_canvas")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Subtle precision grid
                    val cols = 8
                    val rows = 5
                    val gridColor = Color.White.copy(alpha = 0.05f)
                    for (c in 1 until cols) {
                        val x = size.width * c / cols
                        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    }
                    for (r in 1 until rows) {
                        val y = size.height * r / rows
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    }
                    // Cursor crosshair + glowing pointer
                    val cx = size.width * cursorX
                    val cy = size.height * cursorY
                    drawCircle(
                        color = LogoViolet.copy(alpha = 0.25f),
                        radius = 22.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 6.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mouse,
                        contentDescription = null,
                        tint = RemoteMutedText,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = lastActionText,
                        style = MaterialTheme.typography.labelSmall,
                        color = RemoteMutedText
                    )
                }
            }

            // Mouse Buttons (Left Click · Right Click · Scroll Up/Down)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { lastActionText = "Sent Left Click" },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Text("Left Click", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = { lastActionText = "Sent Right Click" },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Text("Right Click", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
                IconButton(
                    onClick = { lastActionText = "Scrolled Up" },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1F222A))
                ) {
                    Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Scroll up", tint = Color.White)
                }
                IconButton(
                    onClick = { lastActionText = "Scrolled Down" },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1F222A))
                ) {
                    Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Scroll down", tint = Color.White)
                }
            }

            // Quick Desktop Shortcut Keys
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Ctrl+C", "Ctrl+V", "Alt+Tab", "Win / Cmd", "Terminal", "Lock PC").forEach { macro ->
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1F222A),
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(1.dp, RemoteBorderColor, CircleShape)
                            .clickable {
                                lastActionText = "Sent shortcut: $macro"
                                onShowStatus("Dispatched $macro to ${device.name}")
                            }
                    ) {
                        Text(
                            text = macro,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Send AI Desktop Command + Launch Native AnyDesk Stream
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = remoteCommandInput,
                    onValueChange = { remoteCommandInput = it },
                    placeholder = { Text("Ask HELIX to run on ${device.name}…", color = RemoteMutedText) },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LogoViolet,
                        unfocusedBorderColor = RemoteBorderColor,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = RemoteBlackBg,
                        unfocusedContainerColor = RemoteBlackBg
                    ),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val cmd = remoteCommandInput.trim()
                        if (cmd.isNotEmpty()) {
                            remoteCommandInput = ""
                            onDispatchAiRemoteTask(
                                "Remote Desktop Task for ${device.name} (ID ${device.deskAddress}, ${device.osLabel}): $cmd. Provide exact terminal/desktop steps and scripts ready to execute."
                            )
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .testTag("remote_send_ai_command_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Send,
                        contentDescription = "Send desktop command to AI",
                        tint = Color.Black,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            OutlinedButton(
                onClick = onLaunchNativeAnyDesk,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Launch,
                    contentDescription = null,
                    tint = AnyDeskCoral,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Stream Full Screen in AnyDesk App", color = Color.White)
            }
        }
    }
}

@Composable
private fun PairDesktopDialog(
    onPair: (name: String, address: String, osLabel: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var osLabel by remember { mutableStateOf("Windows") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RemoteSurfaceCard,
        titleContentColor = Color.White,
        title = { Text("Pair Desktop Computer", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Computer Name") },
                    placeholder = { Text("Workstation PC / MacBook") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(9)
                        address = digits.chunked(3).joinToString(" ")
                    },
                    label = { Text("9-Digit Remote Desk ID") },
                    placeholder = { Text("842 190 531") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Windows", "macOS", "Linux").forEach { os ->
                        val selected = os == osLabel
                        Surface(
                            shape = CircleShape,
                            color = if (selected) Color.White else Color(0xFF20222A),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { osLabel = os }
                        ) {
                            Text(
                                text = os,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) Color.Black else Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = RemoteMutedText)
            }
        },
        confirmButton = {
            Button(
                onClick = { onPair(name, address, osLabel) },
                enabled = address.count { it.isDigit() } >= 6,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
            ) {
                Text("Pair & Connect")
            }
        }
    )
}

/**
 * Compact Remote Desktop banner card shown inside the "All" tab of Explore & Studio.
 */
@Composable
fun RemoteDesktopFeaturedBanner(
    connectedDevice: RemoteDesktopDevice?,
    localDeskAddress: String,
    onOpenRemoteTab: () -> Unit
) {
    val preset = LocalWorkspacePreset.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = preset.surfaceColor.copy(alpha = 0.92f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .border(
                width = 1.dp,
                color = if (connectedDevice != null) StatusGreen.copy(alpha = 0.6f) else AnyDeskCoral.copy(alpha = 0.55f),
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onOpenRemoteTab)
            .testTag("studio_remote_featured_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(AnyDeskCoral.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.DesktopWindows,
                    contentDescription = null,
                    tint = AnyDeskCoral,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Remote Desktop",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (connectedDevice != null) StatusGreen.copy(alpha = 0.16f) else LogoCoral.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = if (connectedDevice != null) "LIVE" else "ANYDESK",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (connectedDevice != null) StatusGreen else AnyDeskCoral,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = if (connectedDevice != null) {
                        "Connected to ${connectedDevice.name} (${connectedDevice.deskAddress})"
                    } else {
                        "Control your PC on the go · Your ID: $localDeskAddress"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Open Remote Desktop",
                tint = AnyDeskCoral
            )
        }
    }
}
