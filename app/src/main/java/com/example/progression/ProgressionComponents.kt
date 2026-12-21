package com.example.progression

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.WorkspacePremium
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.billing.RoyalPremiumBannerCard
import com.example.engine.AiDifficulty
import com.example.engine.StoneSkin
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.components.WatchRewardXpCard
import com.example.ui.theme.LocalNeumorphicColors

@Composable
fun CompactStreakXpStrip(
    progression: ProgressionSnapshot,
    onClaimDaily: () -> Unit,
    onOpenQuests: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    val animProgress by animateFloatAsState(
        targetValue = progression.levelProgressFraction,
        animationSpec = tween(480),
        label = "compact_xp_bar"
    )

    NeumorphicBox(
        cornerRadius = 18.dp,
        elevation = 5.dp,
        accentBorderColor = if (progression.canClaimDailyBonus) neu.amberGlow.copy(alpha = 0.72f) else null,
        modifier = modifier
            .fillMaxWidth()
            .testTag("streak_xp_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Level Emblem
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            if (progression.isPremium) {
                                listOf(Color(0xFFE9B44C), Color(0xFF9C6610))
                            } else {
                                listOf(neu.terracotta, Color(0xFF8C3515))
                            }
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "L${progression.effectiveLevel}",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (progression.isPremium) Color(0xFF281904) else Color.White
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (progression.isPremium) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = "Royal Monthly",
                                tint = Color(0xFFD99A2B),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = progression.effectiveRank.title,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = neu.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = "Daily streak",
                            tint = if (progression.currentDailyStreak > 0) neu.terracotta else neu.mutedInk,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${progression.currentDailyStreak}d",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (progression.currentDailyStreak > 0) neu.terracotta else neu.mutedInk
                        )
                    }
                }

                // XP Progress Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(neu.recessedSurface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animProgress.coerceIn(0.03f, 1f))
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(listOf(neu.terracotta, neu.amberGlow))
                            )
                    )
                }

                Text(
                    text = progression.effectiveNextRank?.let {
                        val boost = if (progression.isPremium) " · 1.5× XP" else ""
                        "${progression.effectiveXp} XP$boost · ${it.minXp - progression.effectiveXp} to Lv ${it.level}"
                    } ?: "${progression.effectiveXp} XP · Max Heritage Rank!",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = neu.mutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (progression.canClaimDailyBonus) {
                NeumorphicButton(
                    onClick = onClaimDaily,
                    cornerRadius = 12.dp,
                    surfaceColor = neu.amberGlow,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("claim_daily_quick_button")
                ) {
                    Text(
                        text = "+${progression.dailyBonusXp}\nDaily",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 11.sp
                        ),
                        color = Color(0xFF2B1B05),
                        modifier = Modifier.padding(horizontal = 9.dp)
                    )
                }
            } else if (onOpenQuests != null) {
                NeumorphicButton(
                    onClick = onOpenQuests,
                    cornerRadius = 12.dp,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("open_quests_quick_button")
                ) {
                    Text(
                        text = "Quests",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = neu.emerald,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AdaptiveCoachBanner(
    insight: AdaptiveInsight,
    modifier: Modifier = Modifier,
    onActionClick: ((AiDifficulty) -> Unit)? = null
) {
    val neu = LocalNeumorphicColors.current
    val accent = if (insight.isHotStreak) neu.emerald else neu.amberGlow

    NeumorphicBox(
        isInset = true,
        cornerRadius = 16.dp,
        accentBorderColor = accent.copy(alpha = 0.55f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("adaptive_coach_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Psychology,
                    contentDescription = "Adaptive coach",
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = insight.headline,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = neu.ink
                )
                Text(
                    text = insight.message,
                    style = MaterialTheme.typography.labelSmall,
                    color = neu.mutedInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val suggested = insight.suggestedDifficulty
            if (suggested != null && onActionClick != null) {
                NeumorphicButton(
                    onClick = { onActionClick(suggested) },
                    cornerRadius = 11.dp,
                    accentBorderColor = accent,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(
                        text = suggested.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                }
            }
        }
    }
}

private enum class QuestsSubTab(val label: String, val tagSuffix: String) {
    DAILY("Daily", "today"),
    WEEKLY("Weekly", "weekly"),
    PERMANENT("Permanent", "permanent"),
    STAGES("Stages", "stages")
}

@Composable
fun ProgressionHubBody(
    progression: ProgressionSnapshot,
    unlockedSkins: Set<String>,
    isAdReady: Boolean,
    onClaimDaily: () -> Unit,
    onDoubleDailyAd: () -> Unit,
    onClaimQuest: (DailyQuest) -> Unit,
    onDoubleQuestAd: (DailyQuest) -> Unit,
    onClaimWeeklyChallenge: (WeeklyChallenge) -> Unit = {},
    onClaimAchievement: (AchievementItem) -> Unit = {},
    onUnlockDifficultyAd: (AiDifficulty) -> Unit,
    onUnlockFeastRuleAd: () -> Unit,
    onUnlockSkinAd: (StoneSkin) -> Unit,
    onWatchBonusXpAd: () -> Unit,
    onOpenDailyPuzzle: () -> Unit = {},
    onPlayStage: (CampaignStage) -> Unit = {},
    onUnlockStageAd: (CampaignStage) -> Unit = {},
    formattedPremiumPrice: String? = null,
    onOpenPremiumPaywall: () -> Unit = {},
    scrollToTopTick: Int = 0
) {
    val neu = LocalNeumorphicColors.current
    val quests = remember(progression) { ProgressionEngine.buildDailyQuests(progression) }
    val weeklyChallenges = remember(progression) { ProgressionEngine.buildWeeklyChallenges(progression) }
    val weeklyTier = remember(progression) { ProgressionEngine.buildWeeklyTierInfo(progression) }
    val achievements = remember(progression) { ProgressionEngine.buildAchievements(progression) }
    val insight = remember(progression) { ProgressionEngine.computeAdaptiveInsight(progression) }
    val stages = remember(progression) { ProgressionEngine.buildCampaignStages(progression) }
    val todaysPuzzle = remember { DailyPuzzleEngine.puzzleForDay() }
    var activeSubTab by remember { mutableStateOf(QuestsSubTab.DAILY) }
    var selectedStageFilter by remember { mutableStateOf("all") }
    var showXpFormula by remember { mutableStateOf(false) }
    val filteredStages = remember(stages, selectedStageFilter) {
        if (selectedStageFilter == "all") stages else stages.filter { it.gameId == selectedStageFilter }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("quests_hub_body")
    ) {
        // Pinned segmented sub-tab deck so every view stays compact with zero long scroll
        NeumorphicBox(
            isInset = true,
            cornerRadius = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                QuestsSubTab.entries.forEach { tab ->
                    val selected = activeSubTab == tab
                    NeumorphicButton(
                        onClick = { activeSubTab = tab },
                        cornerRadius = 12.dp,
                        surfaceColor = if (selected) neu.terracotta else neu.surface,
                        elevation = if (selected) 4.dp else 1.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quests_subtab_${tab.tagSuffix}")
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                            ),
                            color = if (selected) Color.White else neu.mutedInk,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        AnimatedContent(
            targetState = activeSubTab,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
            label = "quests_subtab_transition",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { subTab ->
            val subListState = rememberLazyListState()
            LaunchedEffect(scrollToTopTick) {
                if (scrollToTopTick > 0) {
                    subListState.animateScrollToItem(0)
                }
            }
            LazyColumn(
                state = subListState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("quests_subtab_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (subTab) {
                    QuestsSubTab.DAILY -> {
                        item {
                            RoyalPremiumBannerCard(
                                isPremium = progression.isPremium,
                                formattedPrice = formattedPremiumPrice,
                                onOpenPaywall = onOpenPremiumPaywall
                            )
                        }

        // Rank & Streak Hero Card
        item {
            NeumorphicBox(cornerRadius = 22.dp, elevation = 7.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (progression.isPremium) {
                                    Icon(
                                        imageVector = Icons.Rounded.WorkspacePremium,
                                        contentDescription = "Royal Monthly",
                                        tint = Color(0xFFD99A2B),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = "Level ${progression.effectiveLevel} · ${progression.effectiveRank.title}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = neu.ink
                                )
                            }
                            Text(
                                text = "${progression.effectiveXp} XP · ${progression.totalWins} Wins · ${progression.totalMatchesCompleted} Played",
                                style = MaterialTheme.typography.labelSmall,
                                color = neu.mutedInk
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(neu.terracotta.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = neu.terracotta,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${progression.currentDailyStreak}d Streak",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = neu.terracotta
                                )
                            }
                        }
                    }

                    val animBar by animateFloatAsState(
                        targetValue = progression.levelProgressFraction,
                        animationSpec = tween(550),
                        label = "hub_rank_bar"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(neu.recessedSurface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animBar.coerceIn(0.04f, 1f))
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(listOf(neu.terracotta, neu.amberGlow, neu.emerald))
                                )
                        )
                    }
                    Text(
                        text = progression.effectiveNextRank?.let {
                            "${it.minXp - progression.effectiveXp} XP until ${it.title} (Level ${it.level})"
                        } ?: "You have reached Level 25 — Zimbabwe Legend!",
                        style = MaterialTheme.typography.labelSmall,
                        color = neu.emerald
                    )
                    NeumorphicButton(
                        onClick = { showXpFormula = !showXpFormula },
                        cornerRadius = 12.dp,
                        surfaceColor = neu.recessedSurface,
                        elevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("toggle_xp_formula_button")
                    ) {
                        Text(
                            text = if (showXpFormula) "Hide XP & Level Breakdown" else "How XP & Levels Work",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = neu.amberGlow
                        )
                    }
                    if (showXpFormula) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(neu.recessedSurface)
                                .padding(12.dp)
                                .testTag("xp_formula_card"),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            ProgressionEngine.xpFormulaLines(progression.isPremium).forEach { (label, value) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = neu.mutedInk, modifier = Modifier.weight(1f))
                                    Text(value, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = neu.ink)
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Level Milestones: " + ProgressionEngine.milestoneRanks().joinToString(" · ") { "Lv${it.level} (${it.minXp})" },
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = neu.emerald
                            )
                        }
                    }
                }
            }
        }

        // Daily Streak Check-In Reward
        item {
            NeumorphicBox(
                cornerRadius = 20.dp,
                elevation = 6.dp,
                accentBorderColor = if (progression.canClaimDailyBonus) neu.amberGlow else neu.emerald.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_bonus_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (progression.canClaimDailyBonus) "Daily Return Bonus Ready!" else "Daily Bonus Claimed",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = neu.ink
                            )
                            Text(
                                text = "Come back daily for bigger XP streaks (Best: ${progression.longestDailyStreak}d)",
                                style = MaterialTheme.typography.labelSmall,
                                color = neu.mutedInk
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background((if (progression.canClaimDailyBonus) neu.amberGlow else neu.emerald).copy(alpha = 0.18f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "+${progression.dailyBonusXp} XP",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (progression.canClaimDailyBonus) {
                                    if (neu.isDark) neu.amberGlow else Color(0xFF8C5308)
                                } else neu.emerald
                            )
                        }
                    }

                    if (progression.canClaimDailyBonus) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NeumorphicButton(
                                onClick = onClaimDaily,
                                cornerRadius = 14.dp,
                                surfaceColor = neu.emerald,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("claim_daily_bonus_button")
                            ) {
                                Text(
                                    text = "Claim +${progression.dailyBonusXp} XP",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                            NeumorphicButton(
                                onClick = onDoubleDailyAd,
                                cornerRadius = 14.dp,
                                surfaceColor = neu.amberGlow,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("double_daily_ad_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        if (progression.isPremium) Icons.Rounded.WorkspacePremium else Icons.Rounded.PlayCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF2B1B05),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (progression.isPremium) {
                                            "Royal 2× (+${progression.dailyBonusXp * 2})"
                                        } else {
                                            "2× (+${progression.dailyBonusXp * 2})"
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = Color(0xFF2B1B05)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Smart Coach Adaptive Card
        item {
            AdaptiveCoachBanner(insight = insight)
        }

        // Optional Rewarded Ad XP Boost Card (hidden for Ad-Free Royal Monthly subscribers)
        if (!progression.isPremium) {
            item {
                WatchRewardXpCard(
                    rewardXp = 50,
                    isAdReady = isAdReady,
                    onWatchAd = onWatchBonusXpAd
                )
            }
        }

        // Daily Tactical Puzzle Card
        item {
            val puzzleReady = progression.canSolveDailyPuzzle
            NeumorphicBox(
                cornerRadius = 20.dp,
                elevation = 6.dp,
                accentBorderColor = if (puzzleReady) neu.terracotta else neu.emerald.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_puzzle_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background((if (puzzleReady) neu.terracotta else neu.emerald).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Extension,
                            contentDescription = "Daily tactical puzzle",
                            tint = if (puzzleReady) neu.terracotta else neu.emerald,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Daily Puzzle · ${todaysPuzzle.title}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = neu.ink
                        )
                        Text(
                            text = if (puzzleReady) {
                                "Find the max capture move · +${todaysPuzzle.rewardXp} XP"
                            } else {
                                "Solved today! (${progression.totalPuzzlesSolved} solved lifetime)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = neu.mutedInk
                        )
                    }
                    NeumorphicButton(
                        onClick = onOpenDailyPuzzle,
                        cornerRadius = 13.dp,
                        surfaceColor = if (puzzleReady) neu.terracotta else neu.surface,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_daily_puzzle_button")
                    ) {
                        Text(
                            text = if (puzzleReady) "Solve" else "View",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (puzzleReady) Color.White else neu.emerald,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }
            }
        }

        // Daily Quests
        item {
            Text(
                text = "Daily Quests",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = neu.ink
            )
        }

        items(quests, key = { it.id }) { quest ->
            NeumorphicBox(
                isInset = quest.isClaimed,
                cornerRadius = 18.dp,
                accentBorderColor = if (quest.isCompleted && !quest.isClaimed) neu.emerald else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quest_card_${quest.id}")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = quest.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = neu.ink
                            )
                            Text(
                                text = "${quest.subtitle} (${quest.current}/${quest.target})",
                                style = MaterialTheme.typography.labelSmall,
                                color = neu.mutedInk
                            )
                        }
                        if (quest.isClaimed) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Claimed",
                                tint = neu.emerald,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Text(
                                text = "+${quest.rewardXp} XP",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = neu.terracotta
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(neu.recessedSurface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(quest.progressFraction.coerceIn(0f, 1f))
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(if (quest.isCompleted) neu.emerald else neu.terracotta)
                        )
                    }

                    if (quest.isCompleted && !quest.isClaimed) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NeumorphicButton(
                                onClick = { onClaimQuest(quest) },
                                cornerRadius = 13.dp,
                                surfaceColor = neu.emerald,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Claim +${quest.rewardXp} XP", color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                            }
                            NeumorphicButton(
                                onClick = { onDoubleQuestAd(quest) },
                                cornerRadius = 13.dp,
                                surfaceColor = neu.amberGlow,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text(
                                    text = if (progression.isPremium) {
                                        "Royal 2× (+${quest.rewardXp * 2})"
                                    } else {
                                        "Ad 2× (+${quest.rewardXp * 2})"
                                    },
                                    color = Color(0xFF2B1B05),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                                )
                            }
                        }
                    }
                }
            }
        }
                    }

                    QuestsSubTab.STAGES -> {
        // 20-Stage Adaptive Ladder Across All 4 Games (5 Per Game)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "20 Adaptive Stages",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = neu.ink
                        )
                        Text(
                            text = "5 stages per game · AI adapts automatically to your form",
                            style = MaterialTheme.typography.labelSmall,
                            color = neu.mutedInk
                        )
                    }
                    Text(
                        text = "★ ${progression.totalStageStars}/${stages.size * 3}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = neu.amberGlow
                    )
                }

                val filterChips = listOf(
                    "all" to "All (${stages.size})",
                    "tsoro_four_row" to "Tsoro (5)",
                    "draft" to "Draft (5)",
                    "yematatu" to "Yematatu (5)",
                    "yemutwelve" to "Yemutwelve (5)"
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(filterChips, key = { it.first }) { (key, label) ->
                        val active = selectedStageFilter == key
                        NeumorphicButton(
                            onClick = { selectedStageFilter = key },
                            cornerRadius = 12.dp,
                            surfaceColor = if (active) neu.terracotta else neu.surface,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("stage_filter_$key")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (active) Color.White else neu.ink,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }
                }
            }
        }

        items(filteredStages, key = { it.id }) { stage ->
            StageLadderRow(
                stage = stage,
                onPlay = { onPlayStage(stage) },
                onUnlockAd = { onUnlockStageAd(stage) }
            )
        }

                    }

                    QuestsSubTab.WEEKLY -> {
        // Honest Personal Weekly Tier Progress (zero fake/simulated rivals)
        item {
            NeumorphicBox(
                cornerRadius = 18.dp,
                elevation = 3.dp,
                accentBorderColor = neu.amberGlow.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weekly_tier_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Weekly Tier · ${weeklyTier.title}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = neu.ink
                            )
                            Text(
                                text = weeklyTier.nextTierTitle?.let { next ->
                                    "${weeklyTier.nextTierMinXp!! - weeklyTier.currentWeeklyXp} XP to $next"
                                } ?: "Highest weekly tier reached this week!",
                                style = MaterialTheme.typography.labelSmall,
                                color = neu.mutedInk
                            )
                        }
                        Text(
                            text = "${weeklyTier.currentWeeklyXp} XP",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = neu.amberGlow
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(neu.recessedSurface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(weeklyTier.progressFraction.coerceIn(0.03f, 1f))
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(Brush.horizontalGradient(listOf(neu.terracotta, neu.amberGlow)))
                        )
                    }
                    Text(
                        text = "Personal weekly progress tracked offline — resets every 7 days.",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = neu.mutedInk
                    )
                }
            }
        }

        item {
            Text(
                text = "Weekly Challenges",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = neu.ink
            )
        }

        items(weeklyChallenges, key = { it.id }) { challenge ->
            NeumorphicBox(
                isInset = challenge.isClaimed,
                cornerRadius = 18.dp,
                accentBorderColor = if (challenge.canClaim) neu.emerald else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weekly_challenge_${challenge.id}")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = challenge.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = neu.ink
                            )
                            Text(
                                text = "${challenge.subtitle} (${challenge.current}/${challenge.target})",
                                style = MaterialTheme.typography.labelSmall,
                                color = neu.mutedInk
                            )
                        }
                        if (challenge.isClaimed) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Claimed", tint = neu.emerald, modifier = Modifier.size(22.dp))
                        } else {
                            Text(
                                text = "+${challenge.rewardXp} XP",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = neu.terracotta
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(neu.recessedSurface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(challenge.progressFraction.coerceIn(0f, 1f))
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(if (challenge.isCompleted) neu.emerald else neu.terracotta)
                        )
                    }
                    if (challenge.canClaim) {
                        NeumorphicButton(
                            onClick = { onClaimWeeklyChallenge(challenge) },
                            cornerRadius = 13.dp,
                            surfaceColor = neu.emerald,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("claim_weekly_${challenge.id}")
                        ) {
                            Text(
                                text = "Claim +${challenge.rewardXp} XP",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(6.dp)) }
                    }

                    QuestsSubTab.PERMANENT -> {
        item {
            AdaptiveCoachBanner(insight = insight)
        }
        item {
            Text(
                text = "Achievements",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = neu.ink
            )
        }
        items(achievements, key = { it.id }) { ach ->
            NeumorphicBox(
                isInset = ach.isClaimed,
                cornerRadius = 16.dp,
                accentBorderColor = when {
                    ach.canClaim -> neu.amberGlow
                    ach.isClaimed -> neu.emerald.copy(alpha = 0.5f)
                    else -> null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("achievement_${ach.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background((if (ach.isUnlocked) neu.emerald else neu.mutedInk).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (ach.isUnlocked) Icons.Rounded.EmojiEvents else Icons.Rounded.Stars,
                            contentDescription = null,
                            tint = if (ach.isUnlocked) neu.emerald else neu.mutedInk,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ach.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (ach.isUnlocked) neu.ink else neu.mutedInk
                        )
                        Text(
                            text = "${ach.description} · ${ach.progressText}",
                            style = MaterialTheme.typography.labelSmall,
                            color = neu.mutedInk
                        )
                    }
                    when {
                        ach.canClaim -> {
                            NeumorphicButton(
                                onClick = { onClaimAchievement(ach) },
                                cornerRadius = 12.dp,
                                surfaceColor = neu.amberGlow,
                                elevation = 0.dp,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("claim_achievement_${ach.id}")
                            ) {
                                Text(
                                    text = "Claim +${ach.rewardXp}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color(0xFF2B1B05),
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                )
                            }
                        }
                        ach.isClaimed -> {
                            Text(
                                text = "Claimed",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = neu.emerald
                            )
                        }
                        else -> {
                            Text(
                                text = "+${ach.rewardXp} XP",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = neu.mutedInk
                            )
                        }
                    }
                }
            }
        }
        if (!progression.isPremium) {
            item {
                WatchRewardXpCard(
                    rewardXp = 50,
                    isAdReady = isAdReady,
                    onWatchAd = onWatchBonusXpAd
                )
            }
        }
        item {
            Text(
                text = "Unlock Roadmap",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = neu.ink
            )
        }
        item {
            val tacStatus = ProgressionEngine.difficultyUnlockStatus(AiDifficulty.TACTICAL, progression)
            UnlockRoadmapRow(
                status = tacStatus,
                onWatchAdUnlock = { onUnlockDifficultyAd(AiDifficulty.TACTICAL) }
            )
        }
        item {
            val gmStatus = ProgressionEngine.difficultyUnlockStatus(AiDifficulty.GRANDMASTER, progression)
            UnlockRoadmapRow(
                status = gmStatus,
                onWatchAdUnlock = { onUnlockDifficultyAd(AiDifficulty.GRANDMASTER) }
            )
        }
        item {
            val feastStatus = ProgressionEngine.feastRuleUnlockStatus(progression)
            UnlockRoadmapRow(
                status = feastStatus,
                onWatchAdUnlock = onUnlockFeastRuleAd
            )
        }
        items(StoneSkin.entries.filter { it.isPremium }, key = { "unlock_skin_${it.id}" }) { skin ->
            val status = ProgressionEngine.skinUnlockStatus(skin, unlockedSkins, progression)
            UnlockRoadmapRow(
                status = status,
                onWatchAdUnlock = { onUnlockSkinAd(skin) }
            )
        }
        item { Spacer(modifier = Modifier.height(6.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnlockRoadmapRow(
    status: UnlockStatus,
    onWatchAdUnlock: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(
        isInset = status.unlocked,
        cornerRadius = 16.dp,
        accentBorderColor = if (status.unlocked) neu.emerald.copy(alpha = 0.45f) else neu.amberGlow.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background((if (status.unlocked) neu.emerald else neu.terracotta).copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (status.unlocked) Icons.Rounded.AutoAwesome else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (status.unlocked) neu.emerald else neu.terracotta,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = status.label,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = neu.ink
                )
                Text(
                    text = status.requirementText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (status.unlocked) neu.emerald else neu.mutedInk
                )
                if (!status.unlocked) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(neu.recessedSurface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(status.progressFraction.coerceIn(0.05f, 1f))
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(neu.terracotta)
                        )
                    }
                }
            }
            if (!status.unlocked) {
                NeumorphicButton(
                    onClick = onWatchAdUnlock,
                    cornerRadius = 12.dp,
                    surfaceColor = neu.amberGlow,
                    modifier = Modifier.height(48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = Color(0xFF2B1B05), modifier = Modifier.size(14.dp))
                        Text(
                            text = "Unlock",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color(0xFF2B1B05)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StageLadderRow(
    stage: CampaignStage,
    onPlay: () -> Unit,
    onUnlockAd: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(
        isInset = stage.starsEarned > 0,
        cornerRadius = 16.dp,
        accentBorderColor = when {
            stage.starsEarned == 3 -> neu.amberGlow
            stage.isUnlocked -> neu.emerald.copy(alpha = 0.45f)
            else -> neu.darkShadow.copy(alpha = 0.3f)
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stage_row_${stage.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        (if (stage.isUnlocked) neu.terracotta else neu.mutedInk).copy(alpha = 0.16f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (stage.isUnlocked) {
                    Text(
                        text = "${stage.order}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = neu.terracotta
                    )
                } else {
                    Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = neu.mutedInk, modifier = Modifier.size(16.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${stage.gameLabel} · ${stage.title}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (stage.isUnlocked) neu.ink else neu.mutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${stage.opponentLabel} · ${stage.targetNote}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = neu.mutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (s in 1..3) {
                        val filled = s <= stage.starsEarned
                        Icon(
                            imageVector = if (filled) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = null,
                            tint = if (filled) neu.amberGlow else neu.mutedInk.copy(alpha = 0.45f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            if (stage.isUnlocked) {
                NeumorphicButton(
                    onClick = onPlay,
                    cornerRadius = 12.dp,
                    surfaceColor = neu.emerald,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("play_stage_${stage.id}")
                ) {
                    Text(
                        text = if (stage.starsEarned > 0) "Replay" else "Play",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            } else {
                NeumorphicButton(
                    onClick = onUnlockAd,
                    cornerRadius = 12.dp,
                    surfaceColor = neu.amberGlow,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("unlock_stage_${stage.id}")
                ) {
                    Text(
                        text = "Unlock",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color(0xFF2B1B05),
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
    }
}
