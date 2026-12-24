package com.tcprivatelimited.hitlerai.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.widget.ImageView
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.GifBox
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.tcprivatelimited.hitlerai.R
import com.tcprivatelimited.hitlerai.data.model.AiSpecialist
import com.tcprivatelimited.hitlerai.data.model.ChatMessage
import com.tcprivatelimited.hitlerai.data.model.WorkspaceCatalog
import com.tcprivatelimited.hitlerai.ui.theme.LocalWorkspacePreset
import com.tcprivatelimited.hitlerai.ui.theme.LogoCoral
import com.tcprivatelimited.hitlerai.ui.theme.LogoIndigo
import com.tcprivatelimited.hitlerai.ui.theme.LogoViolet
import com.tcprivatelimited.hitlerai.ui.theme.StatusGreen
import java.io.File

private val VoiceUserBubbleBlue = Color(0xFF0E1B66)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceAssistantScreen(
    messages: List<ChatMessage>,
    streamingReply: String,
    isSending: Boolean,
    promptInput: String,
    activeSpecialist: AiSpecialist?,
    isListening: Boolean,
    isSpeaking: Boolean,
    voiceAmplitude: Float,
    wakeWordEnabled: Boolean,
    autoSpeakReplies: Boolean,
    voiceInfoCardDismissed: Boolean,
    customOrbGifPaths: Map<String, String>,
    showMenuButton: Boolean,
    onMenuClick: () -> Unit,
    onSelectSpecialist: (AiSpecialist) -> Unit,
    onActivateCouncil: () -> Unit,
    onPromptChange: (String) -> Unit,
    onSendPrompt: () -> Unit,
    onToggleMic: () -> Unit,
    onExitVoiceMode: () -> Unit,
    onDismissInfoCard: () -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onToggleWakeWord: () -> Unit,
    onPickCustomGifForAgent: (agentKey: String) -> Unit,
    onClearCustomGifForAgent: (agentKey: String) -> Unit,
    onOpenVoicePicker: (agentKey: String) -> Unit,
    onSpeakMessage: (agentName: String, text: String) -> Unit,
    onStopSpeaking: () -> Unit,
    onShowStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val preset = LocalWorkspacePreset.current

    var showVoiceSettingsSheet by remember { mutableStateOf(false) }
    val likedMessages = remember { mutableStateMapOf<String, Int>() } // 1 = up, -1 = down
    val listState = rememberLazyListState()

    val activeAgent = activeSpecialist ?: WorkspaceCatalog.specialists.first()
    val activeGifPath = customOrbGifPaths[activeAgent.name] ?: customOrbGifPaths["Council"]
    val hasConversation = messages.isNotEmpty() || streamingReply.isNotBlank() || isSending

    val orbSize by animateDpAsState(
        targetValue = if (hasConversation) 96.dp else 228.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "voice_orb_size"
    )

    LaunchedEffect(messages.size, streamingReply.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF030406))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Minimal Voice Mode Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (showMenuButton) {
                    IconButton(
                        onClick = onMenuClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("voice_menu_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1A1C22))
                                .border(1.dp, Color(0xFF2B2E38), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.size(18.dp)) {
                                val stroke = 2.dp.toPx()
                                drawLine(
                                    color = Color.White,
                                    start = androidx.compose.ui.geometry.Offset(1f, size.height * 0.34f),
                                    end = androidx.compose.ui.geometry.Offset(size.width - 1f, size.height * 0.34f),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = Color.White,
                                    start = androidx.compose.ui.geometry.Offset(1f, size.height * 0.68f),
                                    end = androidx.compose.ui.geometry.Offset(size.width * 0.66f, size.height * 0.68f),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.width(48.dp))
                }

                // Active AI Pill Indicator
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF161820),
                    modifier = Modifier
                        .border(1.dp, activeAgent.accentColor.copy(alpha = 0.55f), CircleShape)
                        .clickable { showVoiceSettingsSheet = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isListening -> StatusGreen
                                        isSpeaking -> activeAgent.accentColor
                                        else -> activeAgent.accentColor.copy(alpha = 0.75f)
                                    }
                                )
                        )
                        Text(
                            text = "${activeAgent.name} · ${activeAgent.voiceGender.label}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }

                // Voice & Custom GIF Orb Sliders Button (top-right, matching reference)
                IconButton(
                    onClick = { showVoiceSettingsSheet = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("voice_settings_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1A1C22))
                            .border(1.dp, Color(0xFF2B2E38), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = stringResource(R.string.cd_voice_settings),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Five Personal AI Quick Switcher Strip (Vision, Ultron, Jarvis, Friday, Edith + Hitler Council)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WorkspaceCatalog.specialists.forEach { specialist ->
                    val isSelected = activeAgent.name.equals(specialist.name, ignoreCase = true)
                    Surface(
                        shape = CircleShape,
                        color = if (isSelected) {
                            specialist.accentColor.copy(alpha = 0.22f)
                        } else {
                            Color(0xFF14161D)
                        },
                        modifier = Modifier
                            .height(36.dp)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) specialist.accentColor else Color(0xFF252834),
                                shape = CircleShape
                            )
                            .clickable { onSelectSpecialist(specialist) }
                            .testTag("voice_agent_chip_${specialist.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(specialist.accentColor)
                            )
                            Text(
                                text = specialist.name,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) Color.White else Color(0xFFB3B8C8)
                            )
                        }
                    }
                }

                // Hitler Council Quick Pill
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF211829),
                    modifier = Modifier
                        .height(36.dp)
                        .border(1.dp, LogoCoral.copy(alpha = 0.65f), CircleShape)
                        .clickable(onClick = onActivateCouncil)
                        .testTag("voice_activate_hitler_council")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = LogoCoral,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Hitler Council",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                    }
                }
            }

            // Main Stage: Either Centered Giant Orb (idle) OR Live Transcript + Floating Docked Orb (active)
            if (!hasConversation) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    AnimatedAiVoiceOrb(
                        orbSize = orbSize,
                        accentColor = activeAgent.accentColor,
                        customGifPath = activeGifPath,
                        isListening = isListening,
                        isSpeaking = isSpeaking,
                        isThinking = isSending,
                        amplitude = voiceAmplitude,
                        onClick = {
                            if (isSpeaking) onStopSpeaking() else onToggleMic()
                        }
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    Text(
                        text = when {
                            isListening -> "Listening to Boss…"
                            isSpeaking -> "${activeAgent.name} is speaking…"
                            else -> "Tap the orb or speak to ${activeAgent.name}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "${activeAgent.voiceDescription} · Say \"Hitler\" for Five-AI Council",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF9399AD),
                        textAlign = TextAlign.Center
                    )
                }

                // Dismissible "Background conversations" style info card (matching reference Screenshot 1)
                AnimatedVisibility(visible = !voiceInfoCardDismissed) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF14161B),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .border(1.dp, Color(0xFF282B34), RoundedCornerShape(20.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(20.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.voice_bg_card_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = stringResource(R.string.voice_bg_card_body),
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                    color = Color(0xFFB5BAC9)
                                )
                                Text(
                                    text = "Customize voice & upload GIF →",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LogoViolet,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .clickable { showVoiceSettingsSheet = true }
                                )
                            }
                            IconButton(
                                onClick = onDismissInfoCard,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.cd_dismiss_card),
                                    tint = Color(0xFFCFD4E2),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                // Active Live Transcript View (matching reference Screenshot 2)
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    items(messages, key = { it.id.ifBlank { "${it.role}_${it.content.hashCode()}" } }) { msg ->
                        val isUser = msg.role == "user"
                        if (isUser) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = VoiceUserBubbleBlue,
                                    modifier = Modifier.widthIn(max = 280.dp)
                                ) {
                                    Text(
                                        text = msg.content,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                                    )
                                }
                            }
                        } else {
                            val msgKey = msg.id.ifBlank { msg.content.hashCode().toString() }
                            val reaction = likedMessages[msgKey] ?: 0
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = msg.content,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 16.sp,
                                        lineHeight = 25.sp
                                    ),
                                    color = Color(0xFFF3F4F8)
                                )
                                // Crisp minimal icon action row matching reference Screenshot 2
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    VoiceMessageActionIcon(
                                        icon = Icons.Outlined.ContentCopy,
                                        contentDescription = "Copy response",
                                        tint = Color(0xFF9EA4B8),
                                        onClick = {
                                            clipboard.setText(AnnotatedString(msg.content))
                                            onShowStatus("Copied to clipboard.")
                                        }
                                    )
                                    VoiceMessageActionIcon(
                                        icon = Icons.Outlined.ThumbUp,
                                        contentDescription = "Like response",
                                        tint = if (reaction == 1) StatusGreen else Color(0xFF9EA4B8),
                                        onClick = {
                                            likedMessages[msgKey] = if (reaction == 1) 0 else 1
                                        }
                                    )
                                    VoiceMessageActionIcon(
                                        icon = Icons.Outlined.ThumbDown,
                                        contentDescription = "Dislike response",
                                        tint = if (reaction == -1) LogoCoral else Color(0xFF9EA4B8),
                                        onClick = {
                                            likedMessages[msgKey] = if (reaction == -1) 0 else -1
                                        }
                                    )
                                    VoiceMessageActionIcon(
                                        icon = Icons.Outlined.Share,
                                        contentDescription = "Share response",
                                        tint = Color(0xFF9EA4B8),
                                        onClick = {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, msg.content)
                                            }
                                            context.startActivity(
                                                Intent.createChooser(shareIntent, "Share AI reply")
                                            )
                                        }
                                    )
                                    VoiceMessageActionIcon(
                                        icon = Icons.Outlined.VolumeUp,
                                        contentDescription = "Speak reply aloud",
                                        tint = activeAgent.accentColor,
                                        onClick = {
                                            onSpeakMessage(msg.senderLabel.ifBlank { activeAgent.name }, msg.content)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (streamingReply.isNotBlank() || isSending) {
                        item(key = "voice_streaming_reply") {
                            Text(
                                text = streamingReply.ifBlank { "${activeAgent.name} is thinking…" },
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 16.sp,
                                    lineHeight = 25.sp
                                ),
                                color = Color(0xFFD5DAE8)
                            )
                        }
                    }
                }

                // Floating Docked Orb Centered Above Bottom Bar (matching Screenshot 2!)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedAiVoiceOrb(
                        orbSize = orbSize,
                        accentColor = activeAgent.accentColor,
                        customGifPath = activeGifPath,
                        isListening = isListening,
                        isSpeaking = isSpeaking,
                        isThinking = isSending,
                        amplitude = voiceAmplitude,
                        onClick = {
                            if (isSpeaking) onStopSpeaking() else onToggleMic()
                        }
                    )
                }
            }

            // Bottom Voice Control Bar (exact layout from Screenshots 1 & 2)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val hasText = promptInput.isNotBlank()
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF1A1B20),
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, Color(0xFF2B2E38), CircleShape)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { showVoiceSettingsSheet = true },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("voice_plus_gif_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Upload GIF or voice options",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        OutlinedTextField(
                            value = promptInput,
                            onValueChange = onPromptChange,
                            placeholder = {
                                Text(
                                    text = "Ask ${activeAgent.name}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color(0xFF8C91A4),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = { if (!isSending && hasText) onSendPrompt() }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voice_prompt_input")
                        )

                        if (hasText) {
                            IconButton(
                                onClick = onSendPrompt,
                                enabled = !isSending,
                                modifier = Modifier
                                    .size(42.dp)
                                    .testTag("voice_send_text_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ArrowUpward,
                                        contentDescription = stringResource(R.string.cd_send_message),
                                        tint = Color.Black,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Circular Mic Toggle Button (matches Screenshot 1 & 2)
                IconButton(
                    onClick = onToggleMic,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("voice_mic_toggle_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(
                                if (isListening) activeAgent.accentColor else Color(0xFF23252C)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isListening) Color.White.copy(alpha = 0.6f) else Color(0xFF343742),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Outlined.Mic else Icons.Outlined.MicOff,
                            contentDescription = if (isListening) "Stop listening" else "Start listening",
                            tint = if (isListening) Color(0xFF0A0C12) else Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Solid White Circular Close 'X' Button (matches Screenshot 1 & 2)
                IconButton(
                    onClick = onExitVoiceMode,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("voice_exit_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Exit voice mode",
                            tint = Color.Black,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }

    if (showVoiceSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showVoiceSettingsSheet = false },
            sheetState = sheetState,
            containerColor = preset.surfaceColor,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            VoiceOrbCustomizationSheet(
                activeAgent = activeAgent,
                customOrbGifPaths = customOrbGifPaths,
                autoSpeakReplies = autoSpeakReplies,
                wakeWordEnabled = wakeWordEnabled,
                onSelectSpecialist = { specialist ->
                    onSelectSpecialist(specialist)
                },
                onPickGifForAgent = { key ->
                    showVoiceSettingsSheet = false
                    onPickCustomGifForAgent(key)
                },
                onClearGifForAgent = { key ->
                    onClearCustomGifForAgent(key)
                },
                onOpenVoicePicker = {
                    showVoiceSettingsSheet = false
                    onOpenVoicePicker(activeAgent.name)
                },
                onToggleAutoSpeak = onToggleAutoSpeak,
                onToggleWakeWord = onToggleWakeWord
            )
        }
    }
}

@Composable
fun AnimatedAiVoiceOrb(
    orbSize: Dp,
    accentColor: Color,
    customGifPath: String?,
    isListening: Boolean,
    isSpeaking: Boolean,
    isThinking: Boolean,
    amplitude: Float,
    onClick: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "orb_pulse")
    val ambientPulse by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isSpeaking || isListening) 750 else 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambient_scale"
    )
    val reactiveScale by animateFloatAsState(
        targetValue = when {
            isListening -> 1f + (amplitude * 0.14f)
            isSpeaking -> 1.06f
            isThinking -> 1.03f
            else -> 1f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "reactive_scale"
    )

    val validGifFile = remember(customGifPath) {
        customGifPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
    }

    Box(
        modifier = Modifier
            .size(orbSize + 28.dp)
            .clickable(onClick = onClick)
            .testTag("animated_ai_voice_orb"),
        contentAlignment = Alignment.Center
    ) {
        // Reactive outer holographic glow ring
        Canvas(
            modifier = Modifier
                .size(orbSize + 24.dp)
                .scale(ambientPulse * reactiveScale)
        ) {
            val radius = size.minDimension / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (isListening || isSpeaking) 0.42f else 0.22f),
                        LogoIndigo.copy(alpha = 0.10f),
                        Color.Transparent
                    )
                ),
                radius = radius
            )
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.85f),
                        LogoViolet.copy(alpha = 0.45f),
                        LogoCoral.copy(alpha = 0.7f),
                        accentColor.copy(alpha = 0.85f)
                    )
                ),
                radius = radius - 6.dp.toPx(),
                style = Stroke(width = if (isListening || isSpeaking) 2.5.dp.toPx() else 1.2.dp.toPx())
            )
        }

        // Clipped circular visual orb: Custom Uploaded GIF OR Bundled Holographic Energy Orb Animated WebP
        Box(
            modifier = Modifier
                .size(orbSize)
                .scale(reactiveScale)
                .clip(CircleShape)
                .background(Color.Black)
                .border(
                    width = 1.5.dp,
                    color = accentColor.copy(alpha = 0.65f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (validGifFile != null) {
                CustomGifOrbView(
                    gifFile = validGifFile,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LoopingHologramOrbDrawableView(
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Subtle signature color tint ring so each of the 5 AIs feels uniquely alive
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Transparent,
                                accentColor.copy(alpha = if (isListening || isSpeaking) 0.26f else 0.14f)
                            )
                        )
                    )
            )
        }
    }
}

@Composable
private fun LoopingHologramOrbDrawableView(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val decodedDrawable by produceState<Drawable?>(initialValue = null, key1 = context) {
        value = withContext(Dispatchers.IO) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.resources, R.drawable.ai_orb_loop)
                    ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
                        val w = info.size.width
                        val h = info.size.height
                        if (w > 360 || h > 360) {
                            decoder.setTargetSize(360, 360)
                        }
                    }
                } else {
                    androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ai_orb_loop)
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
        },
        update = { imageView ->
            val drawable = decodedDrawable ?: return@AndroidView
            if (imageView.drawable !== drawable) {
                imageView.setImageDrawable(drawable)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && drawable is AnimatedImageDrawable) {
                    drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                    drawable.start()
                }
            }
        },
        onRelease = { imageView ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                (imageView.drawable as? AnimatedImageDrawable)?.stop()
            }
            imageView.setImageDrawable(null)
        }
    )
}

@Composable
private fun CustomGifOrbView(
    gifFile: File,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val decodedDrawable by produceState<Drawable?>(initialValue = null, key1 = gifFile.absolutePath) {
        value = withContext(Dispatchers.IO) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(gifFile)
                    ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
                        val w = info.size.width
                        val h = info.size.height
                        if (w > 360 || h > 360) {
                            decoder.setTargetSize(360, 360)
                        }
                    }
                } else {
                    val bitmap = BitmapFactory.decodeFile(gifFile.absolutePath)
                    bitmap?.let { BitmapDrawable(context.resources, it) }
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
        },
        update = { imageView ->
            val drawable = decodedDrawable ?: return@AndroidView
            if (imageView.drawable !== drawable) {
                imageView.setImageDrawable(drawable)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && drawable is AnimatedImageDrawable) {
                    drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                    drawable.start()
                }
            }
        },
        onRelease = { imageView ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                (imageView.drawable as? AnimatedImageDrawable)?.stop()
            }
            imageView.setImageDrawable(null)
        }
    )
}

@Composable
private fun VoiceMessageActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(40.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun VoiceOrbCustomizationSheet(
    activeAgent: AiSpecialist,
    customOrbGifPaths: Map<String, String>,
    autoSpeakReplies: Boolean,
    wakeWordEnabled: Boolean,
    onSelectSpecialist: (AiSpecialist) -> Unit,
    onPickGifForAgent: (String) -> Unit,
    onClearGifForAgent: (String) -> Unit,
    onOpenVoicePicker: () -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onToggleWakeWord: () -> Unit
) {
    val preset = LocalWorkspacePreset.current
    val hasCustomGifForAgent = !customOrbGifPaths[activeAgent.name].isNullOrBlank()
    val hasGlobalGif = !customOrbGifPaths["Council"].isNullOrBlank()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Five-AI Voice & Custom GIF Orbs",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Pick which personal AI speaks to you, or upload your own animated .gif file for each AI orb.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // 5-AI voice list
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WorkspaceCatalog.specialists.forEach { specialist ->
                val selected = specialist.name == activeAgent.name
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) specialist.accentColor.copy(alpha = 0.2f) else preset.elevatedSurfaceColor,
                    modifier = Modifier
                        .border(
                            width = 1.dp,
                            color = if (selected) specialist.accentColor else preset.borderColor,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectSpecialist(specialist) }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = specialist.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = specialist.voiceDescription,
                            style = MaterialTheme.typography.labelSmall,
                            color = specialist.accentColor
                        )
                    }
                }
            }
        }

        // Open full "Voice and dictation" customizable picker
        OutlinedButton(
            onClick = onOpenVoicePicker,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("voice_sheet_choose_voice_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.VolumeUp,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Voice and dictation (Pitch & Speed)")
        }

        // Upload GIF buttons
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = preset.elevatedSurfaceColor,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GifBox,
                        contentDescription = null,
                        tint = LogoViolet,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Custom Animated GIF Orb",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (hasCustomGifForAgent) {
                                "Custom GIF active for ${activeAgent.name}"
                            } else if (hasGlobalGif) {
                                "Shared custom GIF active for all 5 AIs"
                            } else {
                                "Using holographic energy orb video"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onPickGifForAgent(activeAgent.name) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("upload_gif_for_agent_button")
                    ) {
                        Text("Upload GIF (${activeAgent.name})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { onPickGifForAgent("Council") },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("upload_gif_all_agents_button")
                    ) {
                        Text("GIF for All 5 AIs", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (hasCustomGifForAgent || hasGlobalGif) {
                    OutlinedButton(
                        onClick = {
                            onClearGifForAgent(activeAgent.name)
                            onClearGifForAgent("Council")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset to Holographic Orb Video")
                    }
                }
            }
        }

        // Toggles
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Speak replies aloud automatically",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Each AI responds in its own custom voice tone",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = autoSpeakReplies, onCheckedChange = onToggleAutoSpeak)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Hands-free wake words",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Say AgentX, Mobius, Helix, Ultron, Vision, Jarvis, Friday, or Edith",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = wakeWordEnabled, onCheckedChange = { onToggleWakeWord() })
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}
