package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.engine.GameRules
import com.example.engine.StoneSkin
import com.example.progression.ProgressionEngine
import com.example.progression.ProgressionSnapshot
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.components.StonePebble
import com.example.ui.theme.LocalNeumorphicColors
import com.example.viewmodel.RewardedPrompt

@Composable
fun HowToPlayModal(
    onDismiss: () -> Unit
) {
    val neu = LocalNeumorphicColors.current

    Dialog(onDismissRequest = onDismiss) {
        NeumorphicBox(
            cornerRadius = 26.dp,
            elevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("how_to_play_modal")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "How to Play Tsoro",
                        style = MaterialTheme.typography.titleLarge,
                        color = neu.ink
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = neu.mutedInk
                        )
                    }
                }

                RuleStepCard(
                    icon = Icons.Rounded.Sync,
                    accent = neu.terracotta,
                    title = "1. Sow Counter-Clockwise",
                    body = "Hold any pit to preview its landing well. Release to drop stones counter-clockwise around your two rows."
                )

                RuleStepCard(
                    icon = Icons.Rounded.AllInclusive,
                    accent = neu.amberGlow,
                    title = "2. Cascade Automatically",
                    body = "If your last stone lands in an occupied pit, pick up all its stones and keep sowing in a chain reaction."
                )

                RuleStepCard(
                    icon = Icons.Rounded.GpsFixed,
                    accent = neu.emerald,
                    title = "3. Capture Opposite Columns",
                    body = "Land in an empty pit on your front row to capture your rival's opposite front pit—and the back pit behind it."
                )

                NeumorphicButton(
                    onClick = onDismiss,
                    cornerRadius = 18.dp,
                    surfaceColor = neu.emerald,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = "Got It",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun RuleStepCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    body: String
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(
        isInset = true,
        cornerRadius = 18.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = neu.ink
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = neu.mutedInk
                )
            }
        }
    }
}

@Composable
fun CustomRulesModal(
    currentRules: GameRules,
    progression: ProgressionSnapshot = ProgressionSnapshot(),
    onRequestUnlockFeast: () -> Unit = {},
    onDismiss: () -> Unit,
    onApply: (GameRules) -> Unit
) {
    val neu = LocalNeumorphicColors.current
    val feastStatus = ProgressionEngine.feastRuleUnlockStatus(progression)
    var pitsPerRow by remember(currentRules) { mutableIntStateOf(currentRules.pitsPerRow) }
    var startingStones by remember(currentRules) { mutableIntStateOf(currentRules.startingStones) }

    Dialog(onDismissRequest = onDismiss) {
        NeumorphicBox(
            cornerRadius = 26.dp,
            elevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("custom_rules_modal")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.custom_rules),
                        style = MaterialTheme.typography.titleLarge,
                        color = neu.ink
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_rules_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = neu.mutedInk
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Pits per row",
                        style = MaterialTheme.typography.bodyMedium,
                        color = neu.mutedInk
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        listOf(6, 8).forEach { count ->
                            val selected = pitsPerRow == count
                            NeumorphicButton(
                                onClick = { pitsPerRow = count },
                                cornerRadius = 16.dp,
                                accentBorderColor = if (selected) neu.terracotta else null,
                                surfaceColor = if (selected) neu.elevatedSurface else neu.surface,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("pits_option_$count")
                            ) {
                                Text(
                                    text = "$count Pits (${count * 4} total)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) neu.terracotta else neu.ink
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Starting stones per pit",
                        style = MaterialTheme.typography.bodyMedium,
                        color = neu.mutedInk
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        listOf(2, 3).forEach { stones ->
                            val isFeastLocked = stones == 3 && !feastStatus.unlocked
                            val selected = startingStones == stones
                            NeumorphicButton(
                                onClick = {
                                    if (isFeastLocked) {
                                        onRequestUnlockFeast()
                                    } else {
                                        startingStones = stones
                                    }
                                },
                                cornerRadius = 16.dp,
                                accentBorderColor = when {
                                    selected -> neu.emerald
                                    isFeastLocked -> neu.amberGlow
                                    else -> null
                                },
                                surfaceColor = if (selected) neu.elevatedSurface else neu.surface,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                                    .testTag("stones_option_$stones")
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (isFeastLocked) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = "Locked",
                                                tint = neu.terracotta,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Text(
                                            text = if (stones == 3) "3 Stones (Feast)" else "2 Stones",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) neu.emerald else neu.ink
                                        )
                                    }
                                    if (isFeastLocked) {
                                        Text(
                                            text = "Unlock · Lvl 2 or Ad",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = neu.terracotta
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                NeumorphicButton(
                    onClick = { onApply(GameRules(pitsPerRow = pitsPerRow, startingStones = startingStones)) },
                    cornerRadius = 18.dp,
                    surfaceColor = neu.terracotta,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_rules_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Apply Rules",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StoneSkinsModal(
    selectedSkin: StoneSkin,
    unlockedSkins: Set<String>,
    adsRemoved: Boolean,
    progression: ProgressionSnapshot = ProgressionSnapshot(),
    onSelectSkin: (StoneSkin) -> Unit,
    onDismiss: () -> Unit
) {
    val neu = LocalNeumorphicColors.current

    Dialog(onDismissRequest = onDismiss) {
        NeumorphicBox(
            cornerRadius = 26.dp,
            elevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("stone_skins_modal")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.stone_skins),
                        style = MaterialTheme.typography.titleLarge,
                        color = neu.ink
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = neu.mutedInk
                        )
                    }
                }

                StoneSkin.entries.forEach { skin ->
                    val status = ProgressionEngine.skinUnlockStatus(skin, unlockedSkins, progression)
                    val isUnlocked = status.unlocked || adsRemoved
                    val isSelected = selectedSkin == skin
                    NeumorphicButton(
                        onClick = { onSelectSkin(skin) },
                        cornerRadius = 18.dp,
                        accentBorderColor = if (isSelected) neu.emerald else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(62.dp)
                            .testTag("skin_option_${skin.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    StonePebble(skin = skin, variantIndex = 0, size = 16.dp)
                                    StonePebble(skin = skin, variantIndex = 1, size = 16.dp)
                                    StonePebble(skin = skin, variantIndex = 2, size = 16.dp)
                                }
                                Text(
                                    text = skin.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = neu.ink
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = neu.emerald
                                )
                            } else if (!isUnlocked) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(neu.terracotta.copy(alpha = 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayCircle,
                                        contentDescription = "Unlock with optional ad",
                                        tint = neu.terracotta,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Ad Unlock",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        ),
                                        color = neu.terracotta
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RewardedHookDialog(
    prompt: RewardedPrompt,
    isAdReady: Boolean = true,
    onWatchReward: () -> Unit,
    onRemoveAds: () -> Unit,
    onDismiss: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    val title = when (prompt) {
        is RewardedPrompt.UndoMove -> stringResource(R.string.watch_ad_undo_title)
        is RewardedPrompt.UnlockSkin -> stringResource(R.string.unlock_skin_title, prompt.skin.displayName)
        is RewardedPrompt.UnlockDifficulty -> "Unlock ${prompt.difficulty.label} AI"
        is RewardedPrompt.UnlockStage -> "Unlock Stage Early"
        is RewardedPrompt.UnlockFeastRule -> "Unlock 3-Stone Feast"
        is RewardedPrompt.BonusXp -> "Claim +50 Bonus XP"
        is RewardedPrompt.DoubleDailyBonus -> "Double Daily Bonus!"
        is RewardedPrompt.DoubleQuestXp -> "Double Quest Reward!"
        is RewardedPrompt.DoubleMatchXp -> "Double Match XP!"
    }
    val desc = when (prompt) {
        is RewardedPrompt.UndoMove -> stringResource(R.string.watch_ad_undo_desc)
        is RewardedPrompt.UnlockSkin -> stringResource(R.string.unlock_skin_desc, prompt.skin.displayName)
        is RewardedPrompt.UnlockDifficulty -> "Watch a short AdMob rewarded video to unlock ${prompt.difficulty.label} AI right now and challenge yourself — or earn it through matches!"
        is RewardedPrompt.UnlockStage -> "Watch a short AdMob rewarded video to unlock \"${prompt.stageTitle}\" immediately — or clear the previous stage first!"
        is RewardedPrompt.UnlockFeastRule -> "Watch a short AdMob rewarded video to unlock the high-scoring 3-Stone Feast variant early!"
        is RewardedPrompt.BonusXp -> "Watch a short AdMob rewarded video to gain +50 XP toward your next Rank and unlockable skins."
        is RewardedPrompt.DoubleDailyBonus -> "Watch a short AdMob rewarded video to double today's Daily Streak XP bonus!"
        is RewardedPrompt.DoubleQuestXp -> "Watch a short AdMob rewarded video to claim ${prompt.rewardXp * 2} XP for \"${prompt.title}\"!"
        is RewardedPrompt.DoubleMatchXp -> "Watch a short AdMob rewarded video to double the XP earned from this match!"
    }

    Dialog(onDismissRequest = onDismiss) {
        NeumorphicBox(
            cornerRadius = 26.dp,
            elevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("rewarded_hook_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Transparent optional placement badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(neu.amberGlow.copy(alpha = 0.18f))
                        .border(
                            width = 0.8.dp,
                            color = neu.amberGlow.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "OPTIONAL REWARDED AD · NO FORCED POP-UPS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp
                        ),
                        color = if (neu.isDark) neu.amberGlow else Color(0xFF8C5308)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(neu.amberGlow.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircle,
                        contentDescription = null,
                        tint = neu.amberGlow,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = neu.ink,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = neu.mutedInk,
                    textAlign = TextAlign.Center
                )

                NeumorphicBox(
                    isInset = true,
                    cornerRadius = 14.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isAdReady) {
                            "Short Google AdMob video. Your reward is granted right after playback completes."
                        } else {
                            "Rewarded video is currently unavailable or loading. Connect online to play, or upgrade to Royal Monthly for ad-free instant access."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = neu.mutedInk,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                NeumorphicButton(
                    onClick = onWatchReward,
                    cornerRadius = 18.dp,
                    surfaceColor = neu.emerald,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("confirm_reward_button")
                ) {
                    Text(
                        text = stringResource(R.string.watch_reward),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }

                NeumorphicButton(
                    onClick = onDismiss,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        style = MaterialTheme.typography.bodyMedium,
                        color = neu.mutedInk
                    )
                }
            }
        }
    }
}
