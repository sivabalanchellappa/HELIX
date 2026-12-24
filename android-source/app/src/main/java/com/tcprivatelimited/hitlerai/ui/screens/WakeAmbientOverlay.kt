package com.tcprivatelimited.hitlerai.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tcprivatelimited.hitlerai.R
import com.tcprivatelimited.hitlerai.data.model.WorkspaceCatalog
import com.tcprivatelimited.hitlerai.ui.theme.LogoCoral
import com.tcprivatelimited.hitlerai.ui.theme.LogoViolet
import com.tcprivatelimited.hitlerai.ui.theme.StatusGreen
import com.tcprivatelimited.hitlerai.voice.WakeOverlayPhase
import com.tcprivatelimited.hitlerai.voice.WakeOverlayState

private val AuroraCyan = Color(0xFF38BDF8)
private val AuroraEmerald = Color(0xFF10B981)
private val AuroraAmber = Color(0xFFF59E0B)
private val OverlayBarDark = Color(0xFF0A0B0F)
private val OverlayChipDark = Color(0xFF171922)

/**
 * Ambient luminous edge-glow + floating glassmorphic assistant dock inspired by the user's
 * reference screenshot. Remains 100% INVISIBLE while background wake word is in silent standby,
 * and smoothly blooms across the screen edges only when triggered by a wake word.
 */
@Composable
fun WakeAmbientOverlay(
    overlayState: WakeOverlayState,
    amplitude: Float,
    isListening: Boolean,
    isSpeaking: Boolean,
    onOpenLiveVoice: () -> Unit,
    onFocusTextPrompt: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(enabled = overlayState.isVisible, onBack = onDismiss)

    AnimatedVisibility(
        visible = overlayState.isVisible,
        enter = fadeIn(animationSpec = tween(260)),
        exit = fadeOut(animationSpec = tween(240)),
        modifier = Modifier.fillMaxSize()
    ) {
        val specialist = remember(overlayState.agentName, overlayState.isCouncil) {
            if (overlayState.isCouncil) null else WorkspaceCatalog.specialistByName(overlayState.agentName)
        }
        val primaryGlowColor = specialist?.accentColor ?: LogoViolet
        val smoothAmp by animateFloatAsState(
            targetValue = if (isListening || isSpeaking) amplitude.coerceIn(0.15f, 1f) else 0.25f,
            animationSpec = tween(durationMillis = 120),
            label = "wake_amp"
        )

        val infinite = rememberInfiniteTransition(label = "wake_aurora_transition")
        val auroraPhase by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "aurora_phase"
        )
        val breathe by infinite.animateFloat(
            initialValue = 0.84f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "aurora_breathe"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("wake_ambient_overlay")
        ) {
            // 1. Translucent screen-edge luminous aurora glow (matches reference edge wash)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            ) {
                val w = size.width
                val h = size.height
                val intensity = (0.30f + smoothAmp * 0.26f) * breathe

                // Subtle overall dim tint so the glowing edges pop cleanly without hiding the app
                drawRect(color = Color.Black.copy(alpha = 0.16f))

                // Bottom-left emerald/teal wash (matches screenshot bottom-left green/teal aura)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            AuroraEmerald.copy(alpha = intensity * 0.85f),
                            AuroraCyan.copy(alpha = intensity * 0.35f),
                            Color.Transparent
                        ),
                        center = Offset(
                            w * (0.14f + 0.06f * kotlin.math.sin(auroraPhase)),
                            h * 0.94f
                        ),
                        radius = w * 0.78f
                    ),
                    radius = w * 0.78f,
                    center = Offset(
                        w * (0.14f + 0.06f * kotlin.math.sin(auroraPhase)),
                        h * 0.94f
                    )
                )

                // Bottom-right amber/emerald-gold wash (matches screenshot bottom-right warm edge glow)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            AuroraAmber.copy(alpha = intensity * 0.65f),
                            AuroraEmerald.copy(alpha = intensity * 0.35f),
                            Color.Transparent
                        ),
                        center = Offset(
                            w * (0.88f + 0.05f * kotlin.math.cos(auroraPhase)),
                            h * 0.86f
                        ),
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = Offset(
                        w * (0.88f + 0.05f * kotlin.math.cos(auroraPhase)),
                        h * 0.86f
                    )
                )

                // Top-left & top-right coral/violet subtle aurora wash (matches top red/violet edge in screenshot)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            LogoCoral.copy(alpha = intensity * 0.58f),
                            primaryGlowColor.copy(alpha = intensity * 0.28f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.82f, h * 0.06f),
                        radius = w * 0.68f
                    ),
                    radius = w * 0.68f,
                    center = Offset(w * 0.82f, h * 0.06f)
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlowColor.copy(alpha = intensity * 0.50f),
                            AuroraCyan.copy(alpha = intensity * 0.22f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.10f, h * 0.20f),
                        radius = w * 0.60f
                    ),
                    radius = w * 0.60f,
                    center = Offset(w * 0.10f, h * 0.20f)
                )

                // Crisp luminous bottom edge bar glow right behind the assistant capsule
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            AuroraEmerald.copy(alpha = intensity * 0.42f),
                            AuroraCyan.copy(alpha = intensity * 0.55f)
                        ),
                        startY = h * 0.78f,
                        endY = h
                    )
                )
            }

            // 2. Floating Glassmorphic Bottom Assistant Pill Dock (modeled directly on reference screenshot)
            AnimatedVisibility(
                visible = overlayState.isVisible,
                enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(tween(220)),
                exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(tween(200)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(34.dp),
                        color = OverlayBarDark.copy(alpha = 0.94f),
                        shadowElevation = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .border(
                                width = 1.2.dp,
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        AuroraCyan.copy(alpha = 0.55f),
                                        primaryGlowColor.copy(alpha = 0.65f),
                                        AuroraEmerald.copy(alpha = 0.55f),
                                        AuroraAmber.copy(alpha = 0.45f)
                                    )
                                ),
                                shape = RoundedCornerShape(34.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Inner pill: Emblem + Live Transcript / Status + Mic Waveform (matches [G Ask anything 🎤])
                            Surface(
                                shape = CircleShape,
                                color = OverlayChipDark,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onFocusTextPrompt)
                                    .testTag("wake_overlay_prompt_pill")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Glowing HELIX / Agent emblem
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(primaryGlowColor, LogoCoral)
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (overlayState.isCouncil) {
                                            Image(
                                                painter = painterResource(id = R.drawable.app_logo),
                                                contentDescription = "HELIX",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                            )
                                        } else {
                                            Text(
                                                text = overlayState.agentName.take(1).uppercase(),
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp
                                                ),
                                                color = Color.White
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        val headline = when {
                                            overlayState.liveTranscript.isNotBlank() -> overlayState.liveTranscript
                                            overlayState.statusLine.isNotBlank() -> overlayState.statusLine
                                            overlayState.phase == WakeOverlayPhase.LISTENING_COMMAND -> "Ask anything…"
                                            else -> "How can I help you Boss?"
                                        }
                                        val agentLabel = if (overlayState.isCouncil) {
                                            "HELIX AI Council"
                                        } else {
                                            overlayState.agentName
                                        }
                                        Text(
                                            text = agentLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                letterSpacing = 0.4.sp
                                            ),
                                            color = if (isListening) StatusGreen else primaryGlowColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = headline,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = 15.sp,
                                                fontWeight = if (overlayState.liveTranscript.isNotBlank()) {
                                                    FontWeight.Medium
                                                } else {
                                                    FontWeight.Normal
                                                }
                                            ),
                                            color = if (overlayState.liveTranscript.isNotBlank()) {
                                                Color.White
                                            } else {
                                                Color.White.copy(alpha = 0.82f)
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Live mic / mini waveform indicator inside pill
                                    if (isListening || isSpeaking) {
                                        Canvas(
                                            modifier = Modifier
                                                .size(width = 24.dp, height = 20.dp)
                                                .padding(end = 4.dp)
                                        ) {
                                            val bars = 4
                                            val barW = 2.6.dp.toPx()
                                            val gap = (size.width - bars * barW) / (bars - 1)
                                            val barColor = if (isSpeaking) LogoViolet else StatusGreen
                                            for (i in 0 until bars) {
                                                val x = i * (barW + gap) + barW / 2f
                                                val wave = kotlin.math.sin(auroraPhase * 3f + i * 1.1f) * 0.5f + 0.5f
                                                val barH = (size.height * (0.28f + 0.72f * wave * smoothAmp))
                                                    .coerceIn(4.dp.toPx(), size.height)
                                                val top = (size.height - barH) / 2f
                                                drawLine(
                                                    color = barColor,
                                                    start = Offset(x, top),
                                                    end = Offset(x, top + barH),
                                                    strokeWidth = barW,
                                                    cap = StrokeCap.Round
                                                )
                                            }
                                        }
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Mic,
                                            contentDescription = "Listening",
                                            tint = Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier
                                                .padding(end = 4.dp)
                                                .size(20.dp)
                                        )
                                    }
                                }
                            }

                            // Circle Action 1: Full Live Voice Assistant orb (matches first circle button on right)
                            IconButton(
                                onClick = onOpenLiveVoice,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(OverlayChipDark)
                                    .testTag("wake_overlay_live_voice_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.GraphicEq,
                                    contentDescription = "Open full Live Voice mode",
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            // Circle Action 2: Dismiss back to invisible background standby (matches second circle button)
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(OverlayChipDark)
                                    .testTag("wake_overlay_dismiss_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Dismiss overlay",
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
