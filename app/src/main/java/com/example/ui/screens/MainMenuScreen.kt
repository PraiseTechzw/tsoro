package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.UserPrefsSnapshot
import com.example.engine.AiDifficulty
import com.example.engine.GameMode
import com.example.progression.AdaptiveCoachBanner
import com.example.progression.CompactStreakXpStrip
import com.example.progression.ProgressionEngine
import com.example.progression.ProgressionSnapshot
import com.example.ui.components.AdBannerPlaceholder
import com.example.ui.components.BreadcrumbCrumb
import com.example.ui.components.HeritageBanner
import com.example.ui.components.HeritageBreadcrumbs
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.components.StonePebble
import com.example.ui.components.WatchRewardXpCard
import com.example.ui.theme.LocalNeumorphicColors

/**
 * Thumb-Zone Portrait Main Menu:
 * Keeps carved emblem & stats in the upper region while placing all primary
 * game-launch actions comfortably in the bottom 40-50% thumb reach.
 */
@Composable
fun MainMenuScreen(
    prefs: UserPrefsSnapshot,
    initialDifficulty: AiDifficulty,
    onPlayVsAi: (AiDifficulty) -> Unit,
    onPlayPassAndPlay: () -> Unit,
    onPlayOnline: () -> Unit,
    onOpenCustomRules: () -> Unit,
    onOpenStoneSkins: () -> Unit,
    onOpenGuide: () -> Unit,
    onToggleTheme: () -> Unit,
    onRemoveAds: () -> Unit,
    onBackToHub: (() -> Unit)? = null,
    progression: ProgressionSnapshot = ProgressionSnapshot(),
    isAdReady: Boolean = false,
    onRequestUnlockDifficulty: (AiDifficulty) -> Unit = {},
    onWatchBonusXpAd: () -> Unit = {},
    onClaimDailyBonus: () -> Unit = {},
    hasSavedMatch: Boolean = false,
    onResumeMatch: () -> Unit = {}
) {
    val neu = LocalNeumorphicColors.current
    val safeInitial = if (ProgressionEngine.difficultyUnlockStatus(initialDifficulty, progression).unlocked) {
        initialDifficulty
    } else {
        AiDifficulty.CASUAL
    }
    var selectedDifficulty by remember(safeInitial) { mutableStateOf(safeInitial) }
    val coachInsight = remember(progression) { ProgressionEngine.computeAdaptiveInsight(progression) }

    BackHandler(enabled = onBackToHub != null) {
        onBackToHub?.invoke()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(neu.surface)
            .displayCutoutPadding()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
        ) {
            // Breadcrumbs clarify Tsoro 4-Row sits inside the Hub collection
            if (onBackToHub != null) {
                HeritageBreadcrumbs(
                    crumbs = listOf(
                        BreadcrumbCrumb("Hub", onClick = onBackToHub),
                        BreadcrumbCrumb("Tsoro 4-Row")
                    )
                )
            }
            if (hasSavedMatch) {
                HeritageBanner(
                    message = "You have an unfinished Tsoro 4-Row match saved.",
                    actionLabel = "Resume",
                    onAction = onResumeMatch,
                    testTag = "tsoro_saved_match_banner"
                )
            }

            // Top Utility Row (Theme + Skins)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onBackToHub != null) {
                        NeumorphicButton(
                            onClick = onBackToHub,
                            cornerRadius = 16.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("tsoro_menu_back_hub_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to Games Hub",
                                tint = neu.ink,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    NeumorphicButton(
                        onClick = onOpenStoneSkins,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("stone_skins_button")
                    ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = "Stone skins",
                            tint = neu.terracotta,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = prefs.selectedSkin.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = neu.ink
                        )
                    }
                }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NeumorphicButton(
                        onClick = onOpenGuide,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("menu_help_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = "Guide and tour",
                            tint = neu.ink,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    NeumorphicButton(
                        onClick = onToggleTheme,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (prefs.darkStoneMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle Dark Stone mode",
                            tint = neu.ink,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Center-Upper Carved Crest & Offline Stats Card
            NeumorphicBox(
                cornerRadius = 28.dp,
                elevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Decorative tactile pebbles trio
                    NeumorphicBox(
                        isInset = true,
                        cornerRadius = 22.dp,
                        modifier = Modifier.padding(bottom = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StonePebble(skin = prefs.selectedSkin, variantIndex = 0, size = 18.dp)
                            StonePebble(skin = prefs.selectedSkin, variantIndex = 1, size = 20.dp)
                            StonePebble(skin = prefs.selectedSkin, variantIndex = 2, size = 18.dp)
                        }
                    }

                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displayLarge,
                        color = neu.ink
                    )
                    Text(
                        text = stringResource(R.string.tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = neu.mutedInk
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Offline stats summary row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatChip(
                            label = "Matches",
                            value = prefs.gamesPlayed.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        StatChip(
                            label = "Wins",
                            value = prefs.gamesWon.toString(),
                            accentColor = neu.emerald,
                            modifier = Modifier.weight(1f)
                        )
                        StatChip(
                            label = "Captured",
                            value = prefs.totalCapturedAllTime.toString(),
                            accentColor = neu.terracotta,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Streak, Rank XP & Daily Bonus strip
            CompactStreakXpStrip(
                progression = progression,
                onClaimDaily = onClaimDailyBonus
            )

            // Adaptive Smart Coach banner (learns from player form)
            AdaptiveCoachBanner(
                insight = coachInsight,
                onActionClick = { suggested ->
                    if (ProgressionEngine.difficultyUnlockStatus(suggested, progression).unlocked) {
                        selectedDifficulty = suggested
                    } else {
                        onRequestUnlockDifficulty(suggested)
                    }
                }
            )

            // Bottom 45% Thumb-Zone Action Deck
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Smart AI Difficulty Picker with progressive locks
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AiDifficulty.entries.forEach { diff ->
                        val status = ProgressionEngine.difficultyUnlockStatus(diff, progression)
                        val selected = selectedDifficulty == diff
                        NeumorphicButton(
                            onClick = {
                                if (status.unlocked) {
                                    selectedDifficulty = diff
                                } else {
                                    onRequestUnlockDifficulty(diff)
                                }
                            },
                            cornerRadius = 16.dp,
                            accentBorderColor = when {
                                selected -> neu.terracotta
                                !status.unlocked -> neu.amberGlow.copy(alpha = 0.65f)
                                else -> null
                            },
                            surfaceColor = if (selected) neu.elevatedSurface else neu.surface,
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("difficulty_${diff.name.lowercase()}")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    if (!status.unlocked) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Locked",
                                            tint = neu.terracotta,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                    Text(
                                        text = diff.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) neu.terracotta else neu.ink,
                                        maxLines = 1
                                    )
                                }
                                if (!status.unlocked) {
                                    Text(
                                        text = if (diff == AiDifficulty.TACTICAL) "1 match / Ad" else "3 wins / Ad",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                        color = neu.mutedInk,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                if (hasSavedMatch) {
                    NeumorphicButton(
                        onClick = onResumeMatch,
                        cornerRadius = 20.dp,
                        surfaceColor = neu.amberGlow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("tsoro_resume_saved_match_button")
                    ) {
                        Text(
                            text = "Resume Saved Match",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF1A120A)
                        )
                    }
                }

                // Primary CTA: Play vs Smart AI
                NeumorphicButton(
                    onClick = { onPlayVsAi(selectedDifficulty) },
                    cornerRadius = 20.dp,
                    surfaceColor = neu.terracotta,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .testTag("play_vs_ai_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Psychology,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "${stringResource(R.string.play_vs_ai)} · ${selectedDifficulty.label}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }

                // Secondary CTA: Pass & Play
                NeumorphicButton(
                    onClick = onPlayPassAndPlay,
                    cornerRadius = 20.dp,
                    surfaceColor = neu.emerald,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("pass_and_play_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Group,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.pass_and_play),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }

                // Online Multiplayer CTA (Optional Sign-In; never blocks offline play)
                NeumorphicButton(
                    onClick = onPlayOnline,
                    cornerRadius = 20.dp,
                    accentBorderColor = neu.amberGlow,
                    surfaceColor = neu.elevatedSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("online_multiplayer_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = neu.terracotta,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Online Multiplayer",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = neu.ink
                        )
                    }
                }

                // Bottom utility row: Custom Rules + Remove Ads
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NeumorphicButton(
                        onClick = onOpenCustomRules,
                        cornerRadius = 18.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("custom_rules_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = neu.ink,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${prefs.rules.pitsPerRow}×4 · ${prefs.rules.startingStones}s",
                                style = MaterialTheme.typography.labelLarge,
                                color = neu.ink
                            )
                        }
                    }

                    NeumorphicButton(
                        onClick = onRemoveAds,
                        cornerRadius = 18.dp,
                        accentBorderColor = neu.amberGlow.copy(alpha = 0.7f),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("menu_quests_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = neu.amberGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Quests & Ranks",
                                style = MaterialTheme.typography.labelLarge,
                                color = neu.ink
                            )
                        }
                    }
                }

                if (!progression.isPremium) {
                    WatchRewardXpCard(
                        rewardXp = 50,
                        isAdReady = isAdReady,
                        onWatchAd = onWatchBonusXpAd
                    )
                }

                AdBannerPlaceholder(
                    adsRemoved = progression.isPremium || prefs.adsRemoved,
                    onRemoveAds = onRemoveAds,
                    labelText = "Google AdMob"
                )
            }
        }
    }
}

@Composable
private fun StatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accentColor: Color? = null
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(
        isInset = true,
        cornerRadius = 16.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = accentColor ?: neu.ink
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = neu.mutedInk
            )
        }
    }
}
