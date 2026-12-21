package com.example.features.stats

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.components.HeritageChevronDivider
import com.example.core.components.OutcomeProportionalBar
import com.example.core.components.StickerKind
import com.example.core.components.TsoroStickerBadge
import com.example.core.components.WinRateDonutGauge
import com.example.core.models.CollectionPreferencesSnapshot
import com.example.core.models.GameId
import com.example.core.models.GameStatsRecord
import com.example.core.models.MatchHistoryEntry
import com.example.core.models.MatchOutcome
import com.example.data.UserPrefsSnapshot
import com.example.ui.components.HeritageActionSheet
import com.example.ui.components.HeritageEmptyState
import com.example.ui.components.HeritagePill
import com.example.ui.components.HeritageSearchBar
import com.example.ui.components.HeritageSectionHeader
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.components.SheetActionItem
import com.example.ui.theme.LocalNeumorphicColors
import com.example.ui.theme.TsoroRadius
import com.example.ui.theme.TsoroSpacing

private enum class StatsOutcomeFilter(val label: String) {
    ALL("All"),
    WIN("Wins"),
    LOSS("Losses"),
    DRAW("Draws")
}

private enum class StatsModeFilter(val label: String) {
    ALL("All Modes"),
    VS_AI("vs AI"),
    PASS_AND_PLAY("Pass & Play"),
    ONLINE("Online")
}

private enum class StatsOpponentFilter(val label: String) {
    ALL("All Opponents"),
    RELAXED("Relaxed"),
    BALANCED("Balanced"),
    CHALLENGER("Challenger"),
    HUMAN("Human")
}

@Composable
fun StatsScreen(
    prefs: UserPrefsSnapshot,
    collection: CollectionPreferencesSnapshot,
    onResetGameStats: (GameId) -> Unit,
    onResetAllStats: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    scrollToTopTick: Int = 0
) {
    LaunchedEffect(scrollToTopTick) {
        if (scrollToTopTick > 0) {
            listState.animateScrollToItem(0)
        }
    }
    val neu = LocalNeumorphicColors.current
    var gameFilter by remember { mutableStateOf<String>("all") }
    var outcomeFilter by remember { mutableStateOf(StatsOutcomeFilter.ALL) }
    var modeFilter by remember { mutableStateOf(StatsModeFilter.ALL) }
    var opponentFilter by remember { mutableStateOf(StatsOpponentFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var pendingResetGame by remember { mutableStateOf<GameId?>(null) }
    var showResetAllDialog by remember { mutableStateOf(false) }

    // Single-source-of-truth reconciliation: avoid double-counting Tsoro 4-Row once recorded in CollectionStore
    val resolvedPerGame = remember(collection.statsByGame, prefs.gamesPlayed, prefs.gamesWon) {
        GameId.entries.associateWith { game ->
            val stored = collection.statsByGame[game.id]
            if (stored != null) {
                stored
            } else if (game == GameId.TSORO_FOUR_ROW && prefs.gamesPlayed > 0) {
                GameStatsRecord(
                    gameId = game.id,
                    gamesPlayed = prefs.gamesPlayed,
                    gamesWon = prefs.gamesWon,
                    gamesLost = (prefs.gamesPlayed - prefs.gamesWon).coerceAtLeast(0)
                )
            } else {
                GameStatsRecord(gameId = game.id)
            }
        }
    }

    val totalPlayed = resolvedPerGame.values.sumOf { it.gamesPlayed }
    val totalWon = resolvedPerGame.values.sumOf { it.gamesWon }
    val totalLost = resolvedPerGame.values.sumOf { it.gamesLost }
    val totalDrawn = resolvedPerGame.values.sumOf { it.gamesDrawn }
    val unfinishedCount = collection.unfinishedMatchCount
    val lifetimeWinRateLabel = if (totalPlayed == 0) "N/A" else "${((totalWon * 100f) / totalPlayed).toInt()}%"
    val bestStreak = resolvedPerGame.values.maxOfOrNull { it.longestStreak } ?: 0

    val filteredHistory = remember(
        collection.recentHistory,
        gameFilter,
        outcomeFilter,
        modeFilter,
        opponentFilter,
        searchQuery
    ) {
        val needle = searchQuery.trim()
        collection.recentHistory.filter { entry ->
            val matchGame = gameFilter == "all" || entry.gameId == gameFilter
            val matchOutcome = when (outcomeFilter) {
                StatsOutcomeFilter.ALL -> true
                StatsOutcomeFilter.WIN -> entry.outcome == MatchOutcome.WIN
                StatsOutcomeFilter.LOSS -> entry.outcome == MatchOutcome.LOSS
                StatsOutcomeFilter.DRAW -> entry.outcome == MatchOutcome.DRAW
            }
            val matchMode = when (modeFilter) {
                StatsModeFilter.ALL -> true
                StatsModeFilter.VS_AI -> entry.modeLabel.contains("AI", ignoreCase = true)
                StatsModeFilter.PASS_AND_PLAY -> entry.modeLabel.contains("Pass", ignoreCase = true)
                StatsModeFilter.ONLINE -> entry.modeLabel.contains("Online", ignoreCase = true)
            }
            val opp = entry.resolvedOpponent
            val matchOpponent = when (opponentFilter) {
                StatsOpponentFilter.ALL -> true
                StatsOpponentFilter.RELAXED -> opp.contains("Relaxed", ignoreCase = true) || opp.contains("Casual", ignoreCase = true) || opp.contains("Beginner", ignoreCase = true)
                StatsOpponentFilter.BALANCED -> opp.contains("Balanced", ignoreCase = true) || opp.contains("Tactical", ignoreCase = true) || opp.contains("Intermediate", ignoreCase = true)
                StatsOpponentFilter.CHALLENGER -> opp.contains("Challenger", ignoreCase = true) || opp.contains("Grandmaster", ignoreCase = true) || opp.contains("Expert", ignoreCase = true)
                StatsOpponentFilter.HUMAN -> opp.contains("Human", ignoreCase = true) || opp.contains("Online", ignoreCase = true)
            }
            val matchSearch = needle.isEmpty() ||
                entry.summary.contains(needle, ignoreCase = true) ||
                entry.modeLabel.contains(needle, ignoreCase = true) ||
                opp.contains(needle, ignoreCase = true) ||
                (GameId.entries.firstOrNull { it.id == entry.gameId }?.title?.contains(needle, ignoreCase = true) == true)
            matchGame && matchOutcome && matchMode && matchOpponent && matchSearch
        }
    }

    val hasAnyFilters = gameFilter != "all" ||
        outcomeFilter != StatsOutcomeFilter.ALL ||
        modeFilter != StatsModeFilter.ALL ||
        opponentFilter != StatsOpponentFilter.ALL ||
        searchQuery.isNotBlank()

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("stats_screen"),
        contentPadding = PaddingValues(start = TsoroSpacing.lg, end = TsoroSpacing.lg, top = TsoroSpacing.sm, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(TsoroSpacing.md)
    ) {
        // 1. Lifetime Overview Card with animated Win-Rate Donut Gauge & Crafted Stickers
        item {
            NeumorphicBox(
                cornerRadius = TsoroRadius.card + 2.dp,
                elevation = 6.dp,
                accentBorderColor = neu.amberGlow.copy(alpha = 0.28f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stats_lifetime_card")
            ) {
                Column(
                    modifier = Modifier.padding(TsoroSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(TsoroSpacing.md)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            TsoroStickerBadge(
                                kind = if (bestStreak >= 3) StickerKind.STREAK_FLAME else StickerKind.VICTORY_TROPHY,
                                size = 46.dp,
                                tiltDegrees = -4f
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = collection.selectedPlayerName.ifBlank { "Player" },
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = neu.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Lifetime across all 4 traditional games",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = neu.mutedInk
                                )
                            }
                        }
                        if (totalPlayed > 0 || collection.recentHistory.isNotEmpty()) {
                            NeumorphicButton(
                                onClick = { showResetAllDialog = true },
                                cornerRadius = TsoroRadius.button,
                                surfaceColor = neu.recessedSurface,
                                accentBorderColor = neu.danger.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("stats_reset_all_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Reset all statistics",
                                        tint = neu.danger,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Reset All",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = neu.danger
                                    )
                                }
                            }
                        }
                    }

                    HeritageChevronDivider(color = neu.amberGlow.copy(alpha = 0.25f))

                    // Hero Donut Gauge + 2x2 sculpted metric wells
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WinRateDonutGauge(
                            won = totalWon,
                            lost = totalLost,
                            drawn = totalDrawn,
                            winRateLabel = lifetimeWinRateLabel,
                            size = 98.dp,
                            modifier = Modifier.testTag("stats_lifetime_win_rate")
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatMetricWell("Completed", totalPlayed.toString(), neu.ink, Modifier.weight(1f))
                                StatMetricWell("Best Streak", bestStreak.toString(), neu.amberGlow, Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatMetricWell("Win Rate", lifetimeWinRateLabel, neu.emerald, Modifier.weight(1f))
                                StatMetricWell("Unfinished", unfinishedCount.toString(), neu.mutedInk, Modifier.weight(1f))
                            }
                        }
                    }

                    // Segmented proportional bar + counters
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutcomeProportionalBar(
                            won = totalWon,
                            drawn = totalDrawn,
                            lost = totalLost,
                            height = 9.dp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(TsoroRadius.button))
                                .background(neu.recessedSurface.copy(alpha = 0.72f))
                                .padding(vertical = 7.dp, horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            OutcomeCounter("Wins", totalWon, neu.emerald)
                            OutcomeCounter("Draws", totalDrawn, neu.amberGlow)
                            OutcomeCounter("Losses", totalLost, neu.terracotta)
                        }
                    }
                }
            }
        }

        // 2. Per-Game Breakdown
        item {
            HeritageSectionHeader(
                title = "By Game",
                subtitle = "Independent records for each ruleset"
            )
        }

        item {
            val games = GameId.entries
            Column(verticalArrangement = Arrangement.spacedBy(TsoroSpacing.sm)) {
                for (rowIdx in 0 until 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(TsoroSpacing.sm)
                    ) {
                        for (colIdx in 0 until 2) {
                            val game = games[rowIdx * 2 + colIdx]
                            val record = resolvedPerGame[game] ?: GameStatsRecord(gameId = game.id)
                            val hasSaved = collection.savedStates.containsKey(game.id)
                            PerGameStatsCard(
                                game = game,
                                record = record,
                                hasUnfinishedMatch = hasSaved,
                                onRequestReset = { pendingResetGame = game },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 3. Match History + Filters
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeritageSectionHeader(
                    title = "Match History",
                    subtitle = "${filteredHistory.size} of ${collection.recentHistory.size} shown",
                    modifier = Modifier.weight(1f)
                )
                if (hasAnyFilters) {
                    NeumorphicButton(
                        onClick = {
                            gameFilter = "all"
                            outcomeFilter = StatsOutcomeFilter.ALL
                            modeFilter = StatsModeFilter.ALL
                            opponentFilter = StatsOpponentFilter.ALL
                            searchQuery = ""
                        },
                        cornerRadius = TsoroRadius.button,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("stats_clear_filters_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = neu.terracotta, modifier = Modifier.size(14.dp))
                            Text("Clear", style = MaterialTheme.typography.labelSmall, color = neu.terracotta)
                        }
                    }
                }
            }
        }

        item {
            HeritageSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search opponent, mode, or result…",
                testTag = "stats_history_search"
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(TsoroSpacing.xs)) {
                // Game Filter Row
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChipButton(
                            label = "All Games",
                            selected = gameFilter == "all",
                            onClick = { gameFilter = "all" },
                            tag = "stats_filter_game_all"
                        )
                    }
                    items(GameId.entries, key = { it.id }) { g ->
                        FilterChipButton(
                            label = g.shortTitle,
                            selected = gameFilter == g.id,
                            onClick = { gameFilter = g.id },
                            tag = "stats_filter_game_${g.id}"
                        )
                    }
                }
                // Outcome & Mode Filter Row
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(StatsOutcomeFilter.entries, key = { it.name }) { f ->
                        FilterChipButton(
                            label = f.label,
                            selected = outcomeFilter == f,
                            onClick = { outcomeFilter = f },
                            tag = "stats_filter_outcome_${f.name.lowercase()}"
                        )
                    }
                    items(StatsModeFilter.entries.filter { it != StatsModeFilter.ALL }, key = { it.name }) { f ->
                        FilterChipButton(
                            label = f.label,
                            selected = modeFilter == f,
                            onClick = { modeFilter = if (modeFilter == f) StatsModeFilter.ALL else f },
                            tag = "stats_filter_mode_${f.name.lowercase()}"
                        )
                    }
                }
                // Opponent Filter Row
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(StatsOpponentFilter.entries, key = { it.name }) { f ->
                        FilterChipButton(
                            label = f.label,
                            selected = opponentFilter == f,
                            onClick = { opponentFilter = f },
                            tag = "stats_filter_opp_${f.name.lowercase()}"
                        )
                    }
                }
            }
        }

        if (filteredHistory.isEmpty()) {
            item {
                HeritageEmptyState(
                    icon = if (collection.recentHistory.isEmpty()) Icons.Rounded.BarChart else Icons.Rounded.History,
                    title = if (collection.recentHistory.isEmpty()) "No completed matches yet" else "No matches match your filters",
                    description = if (collection.recentHistory.isEmpty()) {
                        "Play any of the four games to build your personal record, win rates, and match history."
                    } else {
                        "Try clearing one or more filters to view older matches."
                    }
                )
            }
        } else {
            items(filteredHistory.take(40), key = { "hist_${it.id}" }) { entry ->
                MatchHistoryRow(
                    entry = entry,
                    onFilterByGame = { gameFilter = entry.gameId }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(TsoroSpacing.sm)) }
    }

    pendingResetGame?.let { game ->
        HeritageActionSheet(
            title = "Reset ${game.shortTitle} stats?",
            subtitle = "Permanently clears wins, losses, draws, streaks, and match history for ${game.title}.",
            actions = listOf(
                SheetActionItem(
                    label = "Reset ${game.shortTitle}",
                    subtitle = "This cannot be undone",
                    icon = Icons.Rounded.DeleteOutline,
                    isDestructive = true,
                    testTag = "confirm_reset_game_stats",
                    onClick = { onResetGameStats(game) }
                )
            ),
            onDismiss = { pendingResetGame = null }
        )
    }

    if (showResetAllDialog) {
        HeritageActionSheet(
            title = "Reset all statistics?",
            subtitle = "Deletes match stats and history across all four games. Your XP, level, and unlocked stages stay safe.",
            actions = listOf(
                SheetActionItem(
                    label = "Reset All Statistics",
                    subtitle = "This cannot be undone",
                    icon = Icons.Rounded.DeleteOutline,
                    isDestructive = true,
                    testTag = "confirm_reset_all_stats",
                    onClick = onResetAllStats
                )
            ),
            onDismiss = { showResetAllDialog = false }
        )
    }
}

@Composable
private fun PerGameStatsCard(
    game: GameId,
    record: GameStatsRecord,
    hasUnfinishedMatch: Boolean,
    onRequestReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    val stickerTilt = when (game) {
        GameId.TSORO_FOUR_ROW -> -5f
        GameId.DRAFT -> 4f
        GameId.YEMATATU -> -3f
        GameId.YEMUTWELVE -> 5f
    }
    NeumorphicBox(
        cornerRadius = TsoroRadius.cardSmall + 2.dp,
        elevation = 4.dp,
        accentBorderColor = if (hasUnfinishedMatch) neu.amberGlow.copy(alpha = 0.58f) else null,
        modifier = modifier.testTag("stats_game_card_${game.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = TsoroSpacing.md, vertical = TsoroSpacing.sm + 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TsoroStickerBadge(
                    kind = StickerKind.forGame(game),
                    size = 38.dp,
                    tiltDegrees = stickerTilt
                )
                Text(
                    text = record.winRateLabel,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (record.gamesPlayed == 0) neu.mutedInk else neu.emerald
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = game.shortTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = neu.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${record.gamesWon}W · ${record.gamesDrawn}D · ${record.gamesLost}L",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = neu.mutedInk
                )
            }
            OutcomeProportionalBar(
                won = record.gamesWon,
                drawn = record.gamesDrawn,
                lost = record.gamesLost,
                height = 5.dp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasUnfinishedMatch) {
                    HeritagePill(text = "SAVED", accentColor = neu.amberGlow)
                } else {
                    Text(
                        text = "${record.gamesPlayed} played",
                        style = MaterialTheme.typography.labelSmall,
                        color = neu.mutedInk
                    )
                }
                if (record.gamesPlayed > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(TsoroRadius.chip))
                            .clickable(onClick = onRequestReset)
                            .padding(horizontal = 8.dp, vertical = 14.dp)
                            .testTag("stats_reset_${game.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = neu.danger
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MatchHistoryRow(
    entry: MatchHistoryEntry,
    onFilterByGame: () -> Unit = {}
) {
    val neu = LocalNeumorphicColors.current
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }

    val outcomeTint = when (entry.outcome) {
        MatchOutcome.WIN -> neu.emerald
        MatchOutcome.LOSS -> neu.terracotta
        MatchOutcome.DRAW -> neu.amberGlow
    }
    val gameName = GameId.entries.firstOrNull { it.id == entry.gameId }?.shortTitle ?: entry.gameId
    val durationLabel = if (entry.durationSeconds >= 60) {
        "${entry.durationSeconds / 60}m ${entry.durationSeconds % 60}s"
    } else {
        "${entry.durationSeconds}s"
    }
    val shareSummary = "$gameName · ${entry.outcome.name} (${entry.modeLabel} vs ${entry.resolvedOpponent}) — ${entry.summary}"

    Box(modifier = Modifier.fillMaxWidth()) {
        NeumorphicBox(
            isInset = true,
            cornerRadius = TsoroRadius.cardSmall,
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {},
                    onLongClick = { showMenu = true }
                )
                .testTag("stats_history_row_${entry.id}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = TsoroSpacing.sm + 2.dp, end = 4.dp, top = TsoroSpacing.xs + 4.dp, bottom = TsoroSpacing.xs + 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val matchedGame = GameId.entries.firstOrNull { it.id == entry.gameId }
                TsoroStickerBadge(
                    kind = matchedGame?.let(StickerKind::forGame) ?: StickerKind.TSORO_PIT,
                    size = 34.dp
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "$gameName · ${entry.modeLabel} · ${entry.resolvedOpponent}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = neu.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${entry.summary} · $durationLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = neu.mutedInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(outcomeTint.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = entry.outcome.name,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = outcomeTint
                    )
                }
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.testTag("stats_row_menu_${entry.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Match options",
                        tint = neu.mutedInk,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            containerColor = neu.surface
        ) {
            DropdownMenuItem(
                text = { Text("Share Result", color = neu.ink) },
                leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, tint = neu.terracotta, modifier = Modifier.size(18.dp)) },
                onClick = {
                    showMenu = false
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareSummary)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Match Result"))
                }
            )
            DropdownMenuItem(
                text = { Text("Filter $gameName", color = neu.ink) },
                leadingIcon = { Icon(Icons.Rounded.FilterList, contentDescription = null, tint = neu.emerald, modifier = Modifier.size(18.dp)) },
                onClick = {
                    showMenu = false
                    onFilterByGame()
                }
            )
        }
    }
}

@Composable
private fun FilterChipButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicButton(
        onClick = onClick,
        cornerRadius = TsoroRadius.chip,
        surfaceColor = if (selected) neu.terracotta else neu.recessedSurface,
        accentBorderColor = if (selected) neu.terracotta else neu.border,
        elevation = 0.dp,
        modifier = Modifier
            .height(48.dp)
            .testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) Color.White else neu.ink,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
    }
}

@Composable
private fun StatMetricWell(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(
        isInset = true,
        cornerRadius = 14.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = color,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = neu.mutedInk,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun OutcomeCounter(label: String, count: Int, color: Color) {
    val neu = LocalNeumorphicColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = "$count $label",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = neu.ink
        )
    }
}
