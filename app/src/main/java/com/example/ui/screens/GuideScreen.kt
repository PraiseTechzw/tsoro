package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TouchApp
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.components.AnimatedGameBoardPreview
import com.example.core.models.GameId
import com.example.features.home.guideDetailForGame
import com.example.ui.components.BreadcrumbCrumb
import com.example.ui.components.HeritageAccordionItem
import com.example.ui.components.HeritageBreadcrumbs
import com.example.ui.components.HeritageSearchBar
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.theme.LocalNeumorphicColors

@Composable
fun GuideScreen(
    initialGame: GameId? = null,
    onBack: () -> Unit,
    onReplayCarousel: () -> Unit,
    onReplayInteractiveTutorial: () -> Unit,
    onLaunchGuidedMatch: () -> Unit,
    onLaunchGame: (GameId) -> Unit = {}
) {
    BackHandler { onBack() }
    val neu = LocalNeumorphicColors.current
    var selectedGame by remember(initialGame) { mutableStateOf(initialGame) }
    var searchQuery by remember { mutableStateOf("") }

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
                .widthIn(max = 620.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NeumorphicButton(
                    onClick = onBack,
                    cornerRadius = 15.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("guide_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = neu.ink
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Collection Guide & Rules",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = neu.ink
                    )
                    Text(
                        text = "Board layouts, animated moves & tours for all 4 games",
                        style = MaterialTheme.typography.labelSmall,
                        color = neu.mutedInk
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            HeritageBreadcrumbs(
                crumbs = buildList {
                    add(BreadcrumbCrumb("Hub", onClick = onBack))
                    add(BreadcrumbCrumb("Rules Guide", onClick = if (selectedGame != null) ({ selectedGame = null }) else null))
                    selectedGame?.let { add(BreadcrumbCrumb(it.shortTitle)) }
                }
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Horizontal Game Selector Tabs
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    val isAll = selectedGame == null
                    NeumorphicButton(
                        onClick = { selectedGame = null },
                        cornerRadius = 14.dp,
                        surfaceColor = if (isAll) neu.terracotta else neu.surface,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("guide_tab_all")
                    ) {
                        Text(
                            text = "All Games",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isAll) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isAll) Color.White else neu.ink,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }
                items(GameId.entries, key = { it.id }) { game ->
                    val isSelected = selectedGame == game
                    NeumorphicButton(
                        onClick = { selectedGame = game },
                        cornerRadius = 14.dp,
                        surfaceColor = if (isSelected) neu.terracotta else neu.surface,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("guide_tab_${game.id}")
                    ) {
                        Text(
                            text = game.shortTitle,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) Color.White else neu.ink,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            AnimatedContent(
                targetState = selectedGame,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                label = "guide_game_transition",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { gameFilter ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (gameFilter == null) {
                        val needle = searchQuery.trim()
                        if (needle.isEmpty()) {
                            InteractiveWalkthroughCard(
                                onReplayCarousel = onReplayCarousel,
                                onReplayInteractiveTutorial = onReplayInteractiveTutorial,
                                onLaunchGuidedMatch = onLaunchGuidedMatch
                            )
                        }

                        val matchingGames = GameId.entries.filter { game ->
                            if (needle.isEmpty()) return@filter true
                            val detail = guideDetailForGame(game)
                            game.title.contains(needle, true) ||
                                detail.layout.contains(needle, true) ||
                                detail.movement.contains(needle, true) ||
                                detail.objective.contains(needle, true) ||
                                detail.controls.contains(needle, true)
                        }

                        matchingGames.forEach { game ->
                            val detail = guideDetailForGame(game)
                            NeumorphicBox(
                                cornerRadius = 22.dp,
                                elevation = 6.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = game.title,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = neu.ink
                                            )
                                            Text(
                                                text = "${game.playerCountLabel} · ${game.estimatedMinutes}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = neu.mutedInk
                                            )
                                        }
                                        NeumorphicButton(
                                            onClick = { selectedGame = game },
                                            cornerRadius = 12.dp,
                                            surfaceColor = neu.emerald,
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text(
                                                text = "Details",
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                modifier = Modifier.padding(horizontal = 14.dp)
                                            )
                                        }
                                    }
                                    AnimatedGameBoardPreview(
                                        gameId = game,
                                        showCaption = true,
                                        compact = true
                                    )
                                    Text(
                                        text = detail.movement,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = neu.mutedInk
                                    )
                                }
                            }
                        }
                    } else {
                        val detail = guideDetailForGame(gameFilter)
                        NeumorphicBox(cornerRadius = 22.dp, elevation = 7.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = gameFilter.title,
                                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                            color = neu.ink
                                        )
                                        Text(
                                            text = "${gameFilter.playerCountLabel} · ${gameFilter.estimatedMinutes}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = neu.terracotta
                                        )
                                    }
                                    NeumorphicButton(
                                        onClick = { onLaunchGame(gameFilter) },
                                        cornerRadius = 14.dp,
                                        surfaceColor = neu.terracotta,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("guide_launch_${gameFilter.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                            Text("Play", color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                                        }
                                    }
                                }

                                AnimatedGameBoardPreview(
                                    gameId = gameFilter,
                                    showCaption = true
                                )
                            }
                        }

                        val sections = buildList {
                            add(Triple("1. Board Layout", detail.layout, neu.terracotta))
                            add(Triple("2. Piece Movement", detail.movement, neu.amberGlow))
                            add(Triple("3. How to Win", detail.objective, neu.emerald))
                            add(Triple("4. Controls & Selection", detail.controls, neu.terracotta))
                            add(
                                Triple(
                                    "5. AI Difficulty & Modes",
                                    "Available modes: ${gameFilter.modes.joinToString(", ")}.\nDifficulty tiers: ${gameFilter.difficultyLabel}.",
                                    neu.amberGlow
                                )
                            )
                            when (gameFilter) {
                                GameId.TSORO_FOUR_ROW -> {
                                    add(
                                        Triple(
                                            "6. Online Rooms & Room Codes",
                                            "Sign in with Google in Online Multiplayer to host public lobby rooms or private rooms with a 6-character invite code and live move sync.",
                                            neu.terracotta
                                        )
                                    )
                                    add(
                                        Triple(
                                            "7. Pass & Play & Undo",
                                            "Top-row counters flip 180° for across-the-table play. Casual and Pass & Play include instant Undo; ranked AI tiers show an optional rewarded undo hook.",
                                            neu.emerald
                                        )
                                    )
                                }
                                GameId.YEMATATU -> {
                                    add(
                                        Triple(
                                            "6. Authentic Jumping Rule",
                                            "In the movement phase, you may jump straight over an adjacent piece into an empty point along the same straight line. Unlike Draughts, Yematatu never captures pieces.",
                                            neu.emerald
                                        )
                                    )
                                }
                                GameId.YEMUTWELVE -> {
                                    add(
                                        Triple(
                                            "6. Configurable House Rules",
                                            "Toggle corner diagonals (20 vs 16 mill lines), protected mills, 9 vs 12 starting stones, and full-board standoff draw detection inside the in-game settings sheet.",
                                            neu.amberGlow
                                        )
                                    )
                                }
                                GameId.DRAFT -> {
                                    add(
                                        Triple(
                                            "6. Kufuridza (Blowing) & Kings",
                                            "Toggle between Short and Flying Kings, backward captures for men, Stop-and-Crown vs Crown-and-Continue, and interactive Kufuridza blowing penalties in House Rules.",
                                            neu.terracotta
                                        )
                                    )
                                }
                            }
                        }

                        val needle = searchQuery.trim()
                        val visibleSections = if (needle.isEmpty()) {
                            sections
                        } else {
                            sections.filter { (t, b, _) -> t.contains(needle, true) || b.contains(needle, true) }
                        }

                        visibleSections.forEachIndexed { idx, (heading, body, accent) ->
                            HeritageAccordionItem(
                                title = heading,
                                body = body,
                                initiallyExpanded = idx == 0 || needle.isNotEmpty(),
                                accentColor = accent,
                                testTag = "guide_accordion_${gameFilter.id}_$idx"
                            )
                        }

                        if (gameFilter == GameId.TSORO_FOUR_ROW && needle.isEmpty()) {
                            InteractiveWalkthroughCard(
                                onReplayCarousel = onReplayCarousel,
                                onReplayInteractiveTutorial = onReplayInteractiveTutorial,
                                onLaunchGuidedMatch = onLaunchGuidedMatch
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Bottom thumb-reach search bar
            HeritageSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search rules, captures, kings, mills…",
                testTag = "guide_search_bar"
            )
        }
    }
}

@Composable
private fun InteractiveWalkthroughCard(
    onReplayCarousel: () -> Unit,
    onReplayInteractiveTutorial: () -> Unit,
    onLaunchGuidedMatch: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(
        cornerRadius = 22.dp,
        elevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Interactive Walkthroughs",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = neu.ink
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NeumorphicButton(
                    onClick = onReplayCarousel,
                    cornerRadius = 15.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("guide_replay_tour_button")
                ) {
                    Text(
                        text = "4-Slide Tour",
                        style = MaterialTheme.typography.labelLarge,
                        color = neu.terracotta
                    )
                }

                NeumorphicButton(
                    onClick = onReplayInteractiveTutorial,
                    cornerRadius = 15.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("guide_replay_tutorial_button")
                ) {
                    Text(
                        text = "4-Pit Tutorial",
                        style = MaterialTheme.typography.labelLarge,
                        color = neu.emerald
                    )
                }
            }

            NeumorphicButton(
                onClick = onLaunchGuidedMatch,
                cornerRadius = 15.dp,
                surfaceColor = neu.terracotta,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("guide_start_guided_match_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Play Guided Tsoro Match",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideSectionCard(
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
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = neu.ink
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = neu.mutedInk
                )
            }
        }
    }
}
