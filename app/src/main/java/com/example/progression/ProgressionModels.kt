package com.example.progression

import com.example.engine.AiDifficulty

data class PlayerRank(
    val level: Int,
    val title: String,
    val minXp: Int
)

data class DailyQuest(
    val id: String,
    val title: String,
    val subtitle: String,
    val current: Int,
    val target: Int,
    val rewardXp: Int,
    val isClaimed: Boolean
) {
    val isCompleted: Boolean get() = current >= target
    val canClaim: Boolean get() = isCompleted && !isClaimed
    val progressFraction: Float get() = if (target <= 0) 1f else (current.toFloat() / target).coerceIn(0f, 1f)
}

data class AchievementItem(
    val id: String,
    val title: String,
    val description: String,
    val rewardXp: Int,
    val isUnlocked: Boolean,
    val isClaimed: Boolean = false,
    val progressText: String = ""
) {
    val canClaim: Boolean get() = isUnlocked && !isClaimed
}

data class WeeklyChallenge(
    val id: String,
    val title: String,
    val subtitle: String,
    val current: Int,
    val target: Int,
    val rewardXp: Int,
    val isClaimed: Boolean
) {
    val isCompleted: Boolean get() = current >= target
    val canClaim: Boolean get() = isCompleted && !isClaimed
    val progressFraction: Float get() = if (target <= 0) 1f else (current.toFloat() / target).coerceIn(0f, 1f)
}

data class WeeklyTierInfo(
    val title: String,
    val minXp: Int,
    val nextTierTitle: String?,
    val nextTierMinXp: Int?,
    val currentWeeklyXp: Int
) {
    val progressFraction: Float
        get() {
            val next = nextTierMinXp ?: return 1f
            val span = (next - minXp).coerceAtLeast(1)
            return ((currentWeeklyXp - minXp).toFloat() / span).coerceIn(0f, 1f)
        }
}

data class UnlockStatus(
    val unlocked: Boolean,
    val label: String,
    val requirementText: String,
    val progressFraction: Float
)

data class AdaptiveInsight(
    val headline: String,
    val message: String,
    val suggestedDifficulty: AiDifficulty?,
    val softenFactor: Float,
    val isHotStreak: Boolean = false
)

data class MatchRewardSummary(
    val earnedXp: Int,
    val baseXp: Int,
    val captureXp: Int,
    val streakBonusXp: Int,
    val previousLevel: Int,
    val newLevel: Int,
    val newRankTitle: String,
    val newlyUnlocked: List<String>,
    val doubleXpClaimed: Boolean = false
) {
    val leveledUp: Boolean get() = newLevel > previousLevel
}

data class CampaignStage(
    val id: String,
    val order: Int,
    val gameId: String,
    val gameLabel: String,
    val title: String,
    val opponentLabel: String,
    val difficultyName: String,
    val tierLabel: String,
    val targetNote: String,
    val rewardXp: Int,
    val starsEarned: Int,
    val isUnlocked: Boolean,
    val unlockHint: String
)

data class WeeklyLeagueEntry(
    val rank: Int,
    val name: String,
    val badgeTitle: String,
    val weeklyXp: Int,
    val isPlayer: Boolean,
    val isPremium: Boolean = false
)

data class ProgressionSnapshot(
    val totalXp: Int = 0,
    val totalMatchesCompleted: Int = 0,
    val totalWins: Int = 0,
    val totalCaptures: Int = 0,
    val currentDailyStreak: Int = 0,
    val longestDailyStreak: Int = 0,
    val lastActiveEpochDay: Long = -1L,
    val lastDailyClaimEpochDay: Long = -1L,
    val questEpochDay: Long = -1L,
    val todayMatches: Int = 0,
    val todayWins: Int = 0,
    val todayCaptures: Int = 0,
    val claimedQuestIds: Set<String> = emptySet(),
    val recentAiResults: List<Boolean> = emptyList(),
    val adaptiveAiEnabled: Boolean = true,
    val beatTacticalOnce: Boolean = false,
    val beatGrandmasterOnce: Boolean = false,
    val adUnlockedDifficulties: Set<String> = emptySet(),
    val feastRuleUnlockedByAd: Boolean = false,
    val gamesExplored: Set<String> = setOf("tsoro_four_row"),
    val rewardedAdsWatched: Int = 0,
    val lastPuzzleSolvedEpochDay: Long = -1L,
    val totalPuzzlesSolved: Int = 0,
    val weeklyXp: Int = 0,
    val weeklyEpochWeek: Long = -1L,
    val weeklyMatches: Int = 0,
    val weeklyWins: Int = 0,
    val weeklyCaptures: Int = 0,
    val weeklyPuzzlesSolved: Int = 0,
    val claimedWeeklyIds: Set<String> = emptySet(),
    val claimedAchievementIds: Set<String> = emptySet(),
    val stageStars: Map<String, Int> = emptyMap(),
    val adUnlockedStages: Set<String> = emptySet(),
    val reminderEnabled: Boolean = false,
    val isPremium: Boolean = false
) {
    val rank: PlayerRank get() = ProgressionEngine.rankForXp(totalXp)
    val nextRank: PlayerRank? get() = ProgressionEngine.nextRankAfter(rank)

    /**
     * Effective rank reflects Royal Monthly subscribers starting immediately at Level 20.
     */
    val effectiveRank: PlayerRank
        get() = ProgressionEngine.effectiveRank(totalXp, isPremium)

    val effectiveLevel: Int get() = effectiveRank.level

    val effectiveNextRank: PlayerRank?
        get() = ProgressionEngine.nextRankAfter(effectiveRank)

    val effectiveXp: Int
        get() = if (isPremium) {
            maxOf(totalXp, ProgressionEngine.rankForLevel(ProgressionEngine.PREMIUM_START_LEVEL).minXp)
        } else {
            totalXp
        }

    val xpIntoLevel: Int get() = (effectiveXp - effectiveRank.minXp).coerceAtLeast(0)
    val xpNeededForNextLevel: Int get() = effectiveNextRank?.let { it.minXp - effectiveRank.minXp } ?: 1
    val levelProgressFraction: Float
        get() = if (effectiveNextRank == null) 1f else (xpIntoLevel.toFloat() / xpNeededForNextLevel).coerceIn(0f, 1f)

    val xpMultiplier: Float
        get() = if (isPremium) ProgressionEngine.PREMIUM_XP_MULTIPLIER else 1.0f

    val canClaimDailyBonus: Boolean
        get() = lastDailyClaimEpochDay != ProgressionEngine.todayEpochDay()
    val canSolveDailyPuzzle: Boolean
        get() = lastPuzzleSolvedEpochDay != ProgressionEngine.todayEpochDay()
    val currentWeeklyXp: Int
        get() = if (weeklyEpochWeek == ProgressionEngine.currentEpochWeek()) weeklyXp else 0
    val totalStageStars: Int
        get() = stageStars.values.sum()
    val dailyBonusXp: Int
        get() = ProgressionEngine.dailyBonusXpForStreak(
            if (canClaimDailyBonus) ProgressionEngine.previewNextStreak(this) else currentDailyStreak
        )
}
