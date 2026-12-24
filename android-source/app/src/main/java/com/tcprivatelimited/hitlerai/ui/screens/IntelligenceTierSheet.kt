package com.tcprivatelimited.hitlerai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tcprivatelimited.hitlerai.data.model.AiCapabilityProfile
import com.tcprivatelimited.hitlerai.data.model.AiIntelligenceTier
import com.tcprivatelimited.hitlerai.ui.theme.LocalWorkspacePreset

/**
 * Inline HELIX Capability Engines + Reasoning Depth panel hosted inside Plugins.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CapabilityEnginesPanel(
    selectedTier: AiIntelligenceTier,
    selectedProfile: AiCapabilityProfile,
    onSelectTier: (AiIntelligenceTier) -> Unit,
    onSelectProfile: (AiCapabilityProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalWorkspacePreset.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "HELIX CAPABILITY ENGINES",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = selectedProfile.accentColor
            )
            Text(
                text = "Specialty Engines",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Match your workflow to dedicated strengths—hard problems & production code, versatile writing/research/visual creation, or tight Mail & Docs productivity.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AiCapabilityProfile.entries.forEach { profile ->
            val isSelected = profile == selectedProfile
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isSelected) {
                    preset.elevatedSurfaceColor
                } else {
                    preset.surfaceColor.copy(alpha = 0.85f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        brush = if (isSelected) {
                            Brush.linearGradient(
                                listOf(profile.accentColor, profile.accentColor.copy(alpha = 0.4f))
                            )
                        } else {
                            Brush.linearGradient(
                                listOf(preset.borderColor.copy(alpha = 0.7f), preset.borderColor.copy(alpha = 0.7f))
                            )
                        },
                        shape = RoundedCornerShape(20.dp)
                    )
                    .clickable { onSelectProfile(profile) }
                    .testTag("engine_sheet_card_${profile.id}")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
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
                                .clip(RoundedCornerShape(14.dp))
                                .background(profile.accentColor.copy(alpha = 0.18f))
                                .border(1.dp, profile.accentColor.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconForCapabilityProfile(profile),
                                contentDescription = null,
                                tint = profile.accentColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = profile.badgeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp
                                ),
                                color = profile.accentColor
                            )
                            Text(
                                text = profile.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (isSelected) {
                            ActiveTierBadge(accent = profile.accentColor)
                        }
                    }

                    Text(
                        text = profile.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        profile.strengths.forEach { strength ->
                            CapabilityPillChip(
                                text = strength,
                                accentColor = profile.accentColor
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(
            color = preset.borderColor.copy(alpha = 0.65f),
            modifier = Modifier.padding(vertical = 4.dp)
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "REASONING DEPTH",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = selectedTier.accentColor
            )
            Text(
                text = "Response Depth Mode",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Tune how deeply HELIX analyzes your prompt—from rapid single-task focus to cross-domain synthesis and first-principles depth.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AiIntelligenceTier.entries.forEach { tier ->
                val reached = tier.ordinal <= selectedTier.ordinal
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(
                            if (reached) tier.accentColor else preset.borderColor.copy(alpha = 0.45f)
                        )
                )
            }
        }

        AiIntelligenceTier.entries.forEach { tier ->
            val isSelected = tier == selectedTier
            val tierIcon: ImageVector = when (tier) {
                AiIntelligenceTier.ANI -> Icons.Outlined.Bolt
                AiIntelligenceTier.AGI -> Icons.Outlined.Hub
                AiIntelligenceTier.ASI -> Icons.Outlined.Psychology
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isSelected) {
                    preset.elevatedSurfaceColor
                } else {
                    preset.surfaceColor.copy(alpha = 0.85f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        brush = if (isSelected) {
                            Brush.linearGradient(
                                listOf(tier.accentColor, tier.accentColor.copy(alpha = 0.4f))
                            )
                        } else {
                            Brush.linearGradient(
                                listOf(preset.borderColor.copy(alpha = 0.7f), preset.borderColor.copy(alpha = 0.7f))
                            )
                        },
                        shape = RoundedCornerShape(20.dp)
                    )
                    .clickable { onSelectTier(tier) }
                    .testTag("tier_sheet_card_${tier.id}")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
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
                                .clip(RoundedCornerShape(14.dp))
                                .background(tier.accentColor.copy(alpha = 0.18f))
                                .border(1.dp, tier.accentColor.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tierIcon,
                                contentDescription = null,
                                tint = tier.accentColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = tier.shortCode,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = tier.accentColor
                                )
                                Text(
                                    text = tier.levelLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = tier.fullName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (isSelected) {
                            ActiveTierBadge(accent = tier.accentColor)
                        }
                    }

                    Text(
                        text = tier.definition,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        tier.capabilities.forEach { capability ->
                            CapabilityPillChip(
                                text = capability,
                                accentColor = tier.accentColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IntelligenceTierSelectorSheet(
    selectedTier: AiIntelligenceTier,
    selectedProfile: AiCapabilityProfile,
    onSelectTier: (AiIntelligenceTier) -> Unit,
    onSelectProfile: (AiCapabilityProfile) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        CapabilityEnginesPanel(
            selectedTier = selectedTier,
            selectedProfile = selectedProfile,
            onSelectTier = onSelectTier,
            onSelectProfile = onSelectProfile
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun ActiveTierBadge(accent: Color) {
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = 0.2f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = "Active mode",
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "ACTIVE",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }
    }
}

@Composable
private fun CapabilityPillChip(
    text: String,
    accentColor: Color
) {
    val preset = LocalWorkspacePreset.current
    Surface(
        shape = CircleShape,
        color = preset.pillContainerColor.copy(alpha = 0.85f),
        modifier = Modifier.border(
            width = 0.8.dp,
            color = accentColor.copy(alpha = 0.35f),
            shape = CircleShape
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun iconForCapabilityProfile(profile: AiCapabilityProfile): ImageVector = when (profile) {
    AiCapabilityProfile.AUTO -> Icons.Outlined.AutoAwesome
    AiCapabilityProfile.DEEP_REASONING_CODE -> Icons.Outlined.Code
    AiCapabilityProfile.ALL_ROUNDER -> Icons.Outlined.Explore
    AiCapabilityProfile.WORKSPACE_SUITE -> Icons.Outlined.Description
}
