package com.example.core.models

enum class GameId(
    val id: String,
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val playerCountLabel: String,
    val difficultyLabel: String,
    val estimatedMinutes: String,
    val modes: List<String>
) {
    TSORO_FOUR_ROW(
        id = "tsoro_four_row",
        title = "Tsoro",
        shortTitle = "Tsoro 4-Row",
        subtitle = "Four-row tactical pit-and-pebble mancala with cascading turns and column captures.",
        playerCountLabel = "2 Players · AI / Online",
        difficultyLabel = "Adaptive · 5 Stages",
        estimatedMinutes = "5–12 min",
        modes = listOf("Adaptive Stages", "Pass & Play", "Online Rooms")
    ),
    YEMATATU(
        id = "yematatu",
        title = "Tsoro Yematatu",
        shortTitle = "Yematatu",
        subtitle = "Seven-point triangular Shona alignment game with sliding and straight-line jumping.",
        playerCountLabel = "2 Players · vs AI",
        difficultyLabel = "Adaptive · 5 Stages",
        estimatedMinutes = "2–5 min",
        modes = listOf("Adaptive Stages", "Pass & Play", "Tutorial")
    ),
    YEMUTWELVE(
        id = "yemutwelve",
        title = "Tsoro Yemutwelve",
        shortTitle = "Yemutwelve",
        subtitle = "Three concentric squares mill game with 12 stones per side, captures, and flying endgame.",
        playerCountLabel = "2 Players · vs AI",
        difficultyLabel = "Adaptive · 5 Stages",
        estimatedMinutes = "8–18 min",
        modes = listOf("Adaptive Stages", "Pass & Play", "Configurable Rules")
    ),
    DRAFT(
        id = "draft",
        title = "Draft",
        shortTitle = "Draft 8×8",
        subtitle = "Zimbabwean street & household draughts with flying kings, multi-jumps, and Kufuridza.",
        playerCountLabel = "2 Players · vs AI",
        difficultyLabel = "Adaptive · 5 Stages",
        estimatedMinutes = "6–20 min",
        modes = listOf("Adaptive Stages", "Pass & Play", "Practice Mode")
    )
}

enum class CollectionDifficulty(val label: String, val shortDesc: String) {
    BEGINNER("Relaxed", "Gentle adaptive pace"),
    INTERMEDIATE("Balanced", "Adapts to your form"),
    EXPERT("Challenger", "Deep tactical play")
}

enum class CollectionPlayMode(val label: String) {
    VS_AI("vs AI"),
    PASS_AND_PLAY("Pass & Play"),
    PRACTICE("Practice")
}

enum class PlayerSide {
    ONE,
    TWO;

    fun opponent(): PlayerSide = if (this == ONE) TWO else ONE
}

enum class MatchOutcome {
    WIN,
    LOSS,
    DRAW
}

data class GameStatsRecord(
    val gameId: String = "",
    val gamesPlayed: Int = 0,
    val gamesWon: Int = 0,
    val gamesLost: Int = 0,
    val gamesDrawn: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val totalDurationSeconds: Long = 0L,
    val lastDifficulty: String = CollectionDifficulty.INTERMEDIATE.name,
    val preferredRuleset: String = "Standard",
    val lastPlayedEpochMs: Long = 0L
) {
    val winPercentageOrNull: Int?
        get() = if (gamesPlayed == 0) null else ((gamesWon * 100f) / gamesPlayed).toInt()

    val winPercentage: Int
        get() = winPercentageOrNull ?: 0

    val winRateLabel: String
        get() = winPercentageOrNull?.let { "$it%" } ?: "N/A"

    val averageDurationSeconds: Long
        get() = if (gamesPlayed == 0) 0L else totalDurationSeconds / gamesPlayed
}

data class MatchHistoryEntry(
    val id: Long = 0L,
    val gameId: String,
    val modeLabel: String,
    val difficultyLabel: String,
    val rulesetLabel: String,
    val outcome: MatchOutcome,
    val summary: String,
    val durationSeconds: Long,
    val timestampMs: Long,
    val opponentLabel: String = ""
) {
    val resolvedOpponent: String
        get() = opponentLabel.ifBlank {
            when {
                modeLabel.contains("Pass", ignoreCase = true) -> "Human (Local)"
                modeLabel.contains("Online", ignoreCase = true) -> "Online Player"
                difficultyLabel.isNotBlank() -> "$difficultyLabel AI"
                else -> "AI"
            }
        }
}

data class CollectionPreferencesSnapshot(
    val statsByGame: Map<String, GameStatsRecord> = emptyMap(),
    val recentHistory: List<MatchHistoryEntry> = emptyList(),
    val recentlyPlayedIds: List<String> = emptyList(),
    val savedStates: Map<String, String> = emptyMap(),
    val completedTutorials: Set<String> = emptySet(),
    val selectedPlayerName: String = "Player"
) {
    val totalGamesPlayed: Int get() = statsByGame.values.sumOf { it.gamesPlayed }
    val totalGamesWon: Int get() = statsByGame.values.sumOf { it.gamesWon }
    val totalGamesLost: Int get() = statsByGame.values.sumOf { it.gamesLost }
    val totalGamesDrawn: Int get() = statsByGame.values.sumOf { it.gamesDrawn }
    val unfinishedMatchCount: Int get() = savedStates.size
    val globalWinRateOrNull: Int?
        get() = if (totalGamesPlayed == 0) null else ((totalGamesWon * 100f) / totalGamesPlayed).toInt()
    val globalWinRate: Int
        get() = globalWinRateOrNull ?: 0
    val globalWinRateLabel: String
        get() = globalWinRateOrNull?.let { "$it%" } ?: "N/A"
    val bestStreakAcrossGames: Int
        get() = statsByGame.values.maxOfOrNull { it.longestStreak } ?: 0
    val favoriteGameId: String?
        get() = statsByGame.values.maxByOrNull { it.gamesPlayed }?.takeIf { it.gamesPlayed > 0 }?.gameId
}
