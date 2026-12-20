package com.example.progression

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.engine.AiDifficulty
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.progressionDataStore: DataStore<Preferences> by preferencesDataStore(name = "tsoro_progression_prefs")

class ProgressionStore(private val context: Context) {

    private object Keys {
        val TOTAL_XP = intPreferencesKey("total_xp")
        val TOTAL_MATCHES = intPreferencesKey("total_matches")
        val TOTAL_WINS = intPreferencesKey("total_wins")
        val TOTAL_CAPTURES = intPreferencesKey("total_captures")
        val CURRENT_STREAK = intPreferencesKey("current_daily_streak")
        val LONGEST_STREAK = intPreferencesKey("longest_daily_streak")
        val LAST_ACTIVE_DAY = longPreferencesKey("last_active_epoch_day")
        val LAST_CLAIM_DAY = longPreferencesKey("last_daily_claim_epoch_day")
        val QUEST_DAY = longPreferencesKey("quest_epoch_day")
        val TODAY_MATCHES = intPreferencesKey("today_matches")
        val TODAY_WINS = intPreferencesKey("today_wins")
        val TODAY_CAPTURES = intPreferencesKey("today_captures")
        val CLAIMED_QUESTS = stringSetPreferencesKey("claimed_quests")
        val RECENT_RESULTS = stringPreferencesKey("recent_ai_results")
        val ADAPTIVE_AI = booleanPreferencesKey("adaptive_ai_enabled")
        val BEAT_TACTICAL = booleanPreferencesKey("beat_tactical_once")
        val BEAT_GM = booleanPreferencesKey("beat_gm_once")
        val AD_UNLOCKED_DIFFS = stringSetPreferencesKey("ad_unlocked_diffs")
        val FEAST_RULE_AD = booleanPreferencesKey("feast_rule_ad_unlocked")
        val GAMES_EXPLORED = stringSetPreferencesKey("games_explored")
        val REWARDED_WATCHED = intPreferencesKey("rewarded_ads_watched")
        val LAST_PUZZLE_DAY = longPreferencesKey("last_puzzle_solved_epoch_day")
        val TOTAL_PUZZLES = intPreferencesKey("total_puzzles_solved")
        val WEEKLY_XP = intPreferencesKey("weekly_xp")
        val WEEKLY_EPOCH = longPreferencesKey("weekly_epoch_week")
        val WEEKLY_MATCHES = intPreferencesKey("weekly_matches")
        val WEEKLY_WINS = intPreferencesKey("weekly_wins")
        val WEEKLY_CAPTURES = intPreferencesKey("weekly_captures")
        val WEEKLY_PUZZLES = intPreferencesKey("weekly_puzzles_solved")
        val CLAIMED_WEEKLY = stringSetPreferencesKey("claimed_weekly_challenges")
        val CLAIMED_ACHIEVEMENTS = stringSetPreferencesKey("claimed_achievements")
        val STAGE_STARS = stringPreferencesKey("stage_stars_encoded")
        val AD_UNLOCKED_STAGES = stringSetPreferencesKey("ad_unlocked_stages")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val IS_PREMIUM = booleanPreferencesKey("royal_premium_active")
    }

    val snapshotFlow: Flow<ProgressionSnapshot> = context.progressionDataStore.data.map { prefs ->
        val rawRecent = prefs[Keys.RECENT_RESULTS].orEmpty()
        val recentList = rawRecent.split(",")
            .filter { it == "1" || it == "0" }
            .map { it == "1" }
            .takeLast(6)

        ProgressionSnapshot(
            totalXp = prefs[Keys.TOTAL_XP] ?: 0,
            totalMatchesCompleted = prefs[Keys.TOTAL_MATCHES] ?: 0,
            totalWins = prefs[Keys.TOTAL_WINS] ?: 0,
            totalCaptures = prefs[Keys.TOTAL_CAPTURES] ?: 0,
            currentDailyStreak = prefs[Keys.CURRENT_STREAK] ?: 0,
            longestDailyStreak = prefs[Keys.LONGEST_STREAK] ?: 0,
            lastActiveEpochDay = prefs[Keys.LAST_ACTIVE_DAY] ?: -1L,
            lastDailyClaimEpochDay = prefs[Keys.LAST_CLAIM_DAY] ?: -1L,
            questEpochDay = prefs[Keys.QUEST_DAY] ?: -1L,
            todayMatches = prefs[Keys.TODAY_MATCHES] ?: 0,
            todayWins = prefs[Keys.TODAY_WINS] ?: 0,
            todayCaptures = prefs[Keys.TODAY_CAPTURES] ?: 0,
            claimedQuestIds = prefs[Keys.CLAIMED_QUESTS] ?: emptySet(),
            recentAiResults = recentList,
            adaptiveAiEnabled = prefs[Keys.ADAPTIVE_AI] ?: true,
            beatTacticalOnce = prefs[Keys.BEAT_TACTICAL] ?: false,
            beatGrandmasterOnce = prefs[Keys.BEAT_GM] ?: false,
            adUnlockedDifficulties = prefs[Keys.AD_UNLOCKED_DIFFS] ?: emptySet(),
            feastRuleUnlockedByAd = prefs[Keys.FEAST_RULE_AD] ?: false,
            gamesExplored = (prefs[Keys.GAMES_EXPLORED] ?: emptySet()) + "tsoro_four_row",
            rewardedAdsWatched = prefs[Keys.REWARDED_WATCHED] ?: 0,
            lastPuzzleSolvedEpochDay = prefs[Keys.LAST_PUZZLE_DAY] ?: -1L,
            totalPuzzlesSolved = prefs[Keys.TOTAL_PUZZLES] ?: 0,
            weeklyXp = prefs[Keys.WEEKLY_XP] ?: 0,
            weeklyEpochWeek = prefs[Keys.WEEKLY_EPOCH] ?: -1L,
            weeklyMatches = prefs[Keys.WEEKLY_MATCHES] ?: 0,
            weeklyWins = prefs[Keys.WEEKLY_WINS] ?: 0,
            weeklyCaptures = prefs[Keys.WEEKLY_CAPTURES] ?: 0,
            weeklyPuzzlesSolved = prefs[Keys.WEEKLY_PUZZLES] ?: 0,
            claimedWeeklyIds = prefs[Keys.CLAIMED_WEEKLY] ?: emptySet(),
            claimedAchievementIds = prefs[Keys.CLAIMED_ACHIEVEMENTS] ?: emptySet(),
            stageStars = decodeStageStars(prefs[Keys.STAGE_STARS].orEmpty()),
            adUnlockedStages = prefs[Keys.AD_UNLOCKED_STAGES] ?: emptySet(),
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
            isPremium = prefs[Keys.IS_PREMIUM] ?: false
        )
    }

    private fun decodeSnapshot(prefs: Preferences): ProgressionSnapshot {
        val rawRecent = prefs[Keys.RECENT_RESULTS].orEmpty()
        val recentList = rawRecent.split(",")
            .filter { it == "1" || it == "0" }
            .map { it == "1" }
            .takeLast(6)
        return ProgressionSnapshot(
            totalXp = prefs[Keys.TOTAL_XP] ?: 0,
            totalMatchesCompleted = prefs[Keys.TOTAL_MATCHES] ?: 0,
            totalWins = prefs[Keys.TOTAL_WINS] ?: 0,
            totalCaptures = prefs[Keys.TOTAL_CAPTURES] ?: 0,
            currentDailyStreak = prefs[Keys.CURRENT_STREAK] ?: 0,
            longestDailyStreak = prefs[Keys.LONGEST_STREAK] ?: 0,
            lastActiveEpochDay = prefs[Keys.LAST_ACTIVE_DAY] ?: -1L,
            lastDailyClaimEpochDay = prefs[Keys.LAST_CLAIM_DAY] ?: -1L,
            questEpochDay = prefs[Keys.QUEST_DAY] ?: -1L,
            todayMatches = prefs[Keys.TODAY_MATCHES] ?: 0,
            todayWins = prefs[Keys.TODAY_WINS] ?: 0,
            todayCaptures = prefs[Keys.TODAY_CAPTURES] ?: 0,
            claimedQuestIds = prefs[Keys.CLAIMED_QUESTS] ?: emptySet(),
            recentAiResults = recentList,
            adaptiveAiEnabled = prefs[Keys.ADAPTIVE_AI] ?: true,
            beatTacticalOnce = prefs[Keys.BEAT_TACTICAL] ?: false,
            beatGrandmasterOnce = prefs[Keys.BEAT_GM] ?: false,
            adUnlockedDifficulties = prefs[Keys.AD_UNLOCKED_DIFFS] ?: emptySet(),
            feastRuleUnlockedByAd = prefs[Keys.FEAST_RULE_AD] ?: false,
            gamesExplored = (prefs[Keys.GAMES_EXPLORED] ?: emptySet()) + "tsoro_four_row",
            rewardedAdsWatched = prefs[Keys.REWARDED_WATCHED] ?: 0,
            lastPuzzleSolvedEpochDay = prefs[Keys.LAST_PUZZLE_DAY] ?: -1L,
            totalPuzzlesSolved = prefs[Keys.TOTAL_PUZZLES] ?: 0,
            weeklyXp = prefs[Keys.WEEKLY_XP] ?: 0,
            weeklyEpochWeek = prefs[Keys.WEEKLY_EPOCH] ?: -1L,
            weeklyMatches = prefs[Keys.WEEKLY_MATCHES] ?: 0,
            weeklyWins = prefs[Keys.WEEKLY_WINS] ?: 0,
            weeklyCaptures = prefs[Keys.WEEKLY_CAPTURES] ?: 0,
            weeklyPuzzlesSolved = prefs[Keys.WEEKLY_PUZZLES] ?: 0,
            claimedWeeklyIds = prefs[Keys.CLAIMED_WEEKLY] ?: emptySet(),
            claimedAchievementIds = prefs[Keys.CLAIMED_ACHIEVEMENTS] ?: emptySet(),
            stageStars = decodeStageStars(prefs[Keys.STAGE_STARS].orEmpty()),
            adUnlockedStages = prefs[Keys.AD_UNLOCKED_STAGES] ?: emptySet(),
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
            isPremium = prefs[Keys.IS_PREMIUM] ?: false
        )
    }

    private fun decodeStageStars(raw: String): Map<String, Int> {
        if (raw.isBlank()) return emptyMap()
        return raw.split(";")
            .mapNotNull { entry ->
                val parts = entry.split(":")
                if (parts.size == 2) {
                    val stars = parts[1].toIntOrNull() ?: return@mapNotNull null
                    parts[0] to stars.coerceIn(0, 3)
                } else null
            }
            .toMap()
    }

    private fun encodeStageStars(map: Map<String, Int>): String {
        return map.entries.joinToString(";") { "${it.key}:${it.value}" }
    }

    suspend fun recordMatchCompleted(
        won: Boolean,
        difficulty: AiDifficulty,
        captured: Int,
        isVsAi: Boolean,
        earnedXp: Int,
        today: Long = ProgressionEngine.todayEpochDay()
    ) {
        context.progressionDataStore.edit { prefs ->
            val oldQuestDay = prefs[Keys.QUEST_DAY] ?: -1L
            val freshDay = oldQuestDay != today
            prefs[Keys.QUEST_DAY] = today
            prefs[Keys.LAST_ACTIVE_DAY] = today

            prefs[Keys.TOTAL_XP] = (prefs[Keys.TOTAL_XP] ?: 0) + earnedXp
            prefs[Keys.TOTAL_MATCHES] = (prefs[Keys.TOTAL_MATCHES] ?: 0) + 1
            if (won) prefs[Keys.TOTAL_WINS] = (prefs[Keys.TOTAL_WINS] ?: 0) + 1
            prefs[Keys.TOTAL_CAPTURES] = (prefs[Keys.TOTAL_CAPTURES] ?: 0) + captured

            prefs[Keys.TODAY_MATCHES] = (if (freshDay) 0 else (prefs[Keys.TODAY_MATCHES] ?: 0)) + 1
            prefs[Keys.TODAY_CAPTURES] = (if (freshDay) 0 else (prefs[Keys.TODAY_CAPTURES] ?: 0)) + captured
            if (won) {
                prefs[Keys.TODAY_WINS] = (if (freshDay) 0 else (prefs[Keys.TODAY_WINS] ?: 0)) + 1
            }
            if (freshDay) {
                prefs[Keys.CLAIMED_QUESTS] = emptySet()
            }

            val thisWeek = ProgressionEngine.currentEpochWeek()
            val savedWeek = prefs[Keys.WEEKLY_EPOCH] ?: -1L
            val freshWeek = savedWeek != thisWeek
            prefs[Keys.WEEKLY_EPOCH] = thisWeek
            prefs[Keys.WEEKLY_XP] = (if (freshWeek) 0 else (prefs[Keys.WEEKLY_XP] ?: 0)) + earnedXp
            prefs[Keys.WEEKLY_MATCHES] = (if (freshWeek) 0 else (prefs[Keys.WEEKLY_MATCHES] ?: 0)) + 1
            prefs[Keys.WEEKLY_CAPTURES] = (if (freshWeek) 0 else (prefs[Keys.WEEKLY_CAPTURES] ?: 0)) + captured
            if (won) {
                prefs[Keys.WEEKLY_WINS] = (if (freshWeek) 0 else (prefs[Keys.WEEKLY_WINS] ?: 0)) + 1
            }
            if (freshWeek) {
                prefs[Keys.CLAIMED_WEEKLY] = emptySet()
                prefs[Keys.WEEKLY_PUZZLES] = 0
            }

            if (isVsAi) {
                if (won && difficulty == AiDifficulty.TACTICAL) prefs[Keys.BEAT_TACTICAL] = true
                if (won && difficulty == AiDifficulty.GRANDMASTER) prefs[Keys.BEAT_GM] = true
                val prev = prefs[Keys.RECENT_RESULTS].orEmpty()
                    .split(",")
                    .filter { it == "1" || it == "0" }
                val updated = (prev + (if (won) "1" else "0")).takeLast(6)
                prefs[Keys.RECENT_RESULTS] = updated.joinToString(",")
            }
        }
    }

    suspend fun recordGameExplored(gameId: String) {
        context.progressionDataStore.edit { prefs ->
            prefs[Keys.GAMES_EXPLORED] = (prefs[Keys.GAMES_EXPLORED] ?: emptySet()) + gameId
        }
    }

    suspend fun claimDailyBonus(doubled: Boolean = false, today: Long = ProgressionEngine.todayEpochDay()): Int {
        var granted = 0
        context.progressionDataStore.edit { prefs ->
            val lastClaim = prefs[Keys.LAST_CLAIM_DAY] ?: -1L
            if (lastClaim == today) return@edit
            val currentStreak = prefs[Keys.CURRENT_STREAK] ?: 0
            val nextStreak = if (lastClaim == today - 1L) currentStreak + 1 else 1
            val longest = maxOf(prefs[Keys.LONGEST_STREAK] ?: 0, nextStreak)
            val baseBonus = ProgressionEngine.dailyBonusXpForStreak(nextStreak)
            granted = if (doubled) baseBonus * 2 else baseBonus

            prefs[Keys.LAST_CLAIM_DAY] = today
            prefs[Keys.LAST_ACTIVE_DAY] = today
            prefs[Keys.CURRENT_STREAK] = nextStreak
            prefs[Keys.LONGEST_STREAK] = longest
            prefs[Keys.TOTAL_XP] = (prefs[Keys.TOTAL_XP] ?: 0) + granted
            if (doubled) {
                prefs[Keys.REWARDED_WATCHED] = (prefs[Keys.REWARDED_WATCHED] ?: 0) + 1
            }
        }
        return granted
    }

    /**
     * Strictly verifies quest completion eligibility and unclaimed status before awarding XP.
     * Returns granted XP (0 if ineligible or already claimed).
     */
    suspend fun claimDailyQuest(
        questId: String,
        rewardXp: Int,
        doubled: Boolean = false,
        today: Long = ProgressionEngine.todayEpochDay()
    ): Int {
        var granted = 0
        context.progressionDataStore.edit { prefs ->
            val snapshot = decodeSnapshot(prefs)
            val quest = ProgressionEngine.buildDailyQuests(snapshot, today).firstOrNull { it.id == questId }
                ?: return@edit
            if (!quest.isCompleted || quest.isClaimed) return@edit

            val questDay = prefs[Keys.QUEST_DAY] ?: -1L
            val currentClaimed = if (questDay == today) (prefs[Keys.CLAIMED_QUESTS] ?: emptySet()) else emptySet()
            if (questId in currentClaimed) return@edit
            prefs[Keys.QUEST_DAY] = today
            prefs[Keys.CLAIMED_QUESTS] = currentClaimed + questId
            val amount = if (doubled) quest.rewardXp * 2 else quest.rewardXp
            granted = amount
            prefs[Keys.TOTAL_XP] = (prefs[Keys.TOTAL_XP] ?: 0) + amount
            val thisWeek = ProgressionEngine.currentEpochWeek()
            val savedWeek = prefs[Keys.WEEKLY_EPOCH] ?: -1L
            prefs[Keys.WEEKLY_EPOCH] = thisWeek
            prefs[Keys.WEEKLY_XP] = (if (savedWeek == thisWeek) (prefs[Keys.WEEKLY_XP] ?: 0) else 0) + amount
            if (doubled) {
                prefs[Keys.REWARDED_WATCHED] = (prefs[Keys.REWARDED_WATCHED] ?: 0) + 1
            }
        }
        return granted
    }

    /**
     * Strictly verifies weekly challenge completion eligibility before awarding XP.
     */
    suspend fun claimWeeklyChallenge(
        challengeId: String,
        epochWeek: Long = ProgressionEngine.currentEpochWeek()
    ): Int {
        var granted = 0
        context.progressionDataStore.edit { prefs ->
            val snapshot = decodeSnapshot(prefs)
            val challenge = ProgressionEngine.buildWeeklyChallenges(snapshot, epochWeek)
                .firstOrNull { it.id == challengeId } ?: return@edit
            if (!challenge.canClaim) return@edit

            val savedWeek = prefs[Keys.WEEKLY_EPOCH] ?: -1L
            val claimed = if (savedWeek == epochWeek) (prefs[Keys.CLAIMED_WEEKLY] ?: emptySet()) else emptySet()
            if (challengeId in claimed) return@edit
            prefs[Keys.WEEKLY_EPOCH] = epochWeek
            prefs[Keys.CLAIMED_WEEKLY] = claimed + challengeId
            granted = challenge.rewardXp
            prefs[Keys.TOTAL_XP] = (prefs[Keys.TOTAL_XP] ?: 0) + granted
            prefs[Keys.WEEKLY_XP] = (if (savedWeek == epochWeek) (prefs[Keys.WEEKLY_XP] ?: 0) else 0) + granted
        }
        return granted
    }

    /**
     * Strictly verifies achievement unlock eligibility before awarding XP.
     */
    suspend fun claimAchievement(achievementId: String): Int {
        var granted = 0
        context.progressionDataStore.edit { prefs ->
            val snapshot = decodeSnapshot(prefs)
            val ach = ProgressionEngine.buildAchievements(snapshot)
                .firstOrNull { it.id == achievementId } ?: return@edit
            if (!ach.canClaim) return@edit

            val claimed = prefs[Keys.CLAIMED_ACHIEVEMENTS] ?: emptySet()
            if (achievementId in claimed) return@edit
            prefs[Keys.CLAIMED_ACHIEVEMENTS] = claimed + achievementId
            granted = ach.rewardXp
            prefs[Keys.TOTAL_XP] = (prefs[Keys.TOTAL_XP] ?: 0) + granted
            val thisWeek = ProgressionEngine.currentEpochWeek()
            val savedWeek = prefs[Keys.WEEKLY_EPOCH] ?: -1L
            prefs[Keys.WEEKLY_EPOCH] = thisWeek
            prefs[Keys.WEEKLY_XP] = (if (savedWeek == thisWeek) (prefs[Keys.WEEKLY_XP] ?: 0) else 0) + granted
        }
        return granted
    }

    suspend fun grantBonusXpFromAd(amount: Int) {
        context.progressionDataStore.edit { prefs ->
            prefs[Keys.TOTAL_XP] = (prefs[Keys.TOTAL_XP] ?: 0) + amount
            prefs[Keys.REWARDED_WATCHED] = (prefs[Keys.REWARDED_WATCHED] ?: 0) + 1
            val thisWeek = ProgressionEngine.currentEpochWeek()
            val savedWeek = prefs[Keys.WEEKLY_EPOCH] ?: -1L
            prefs[Keys.WEEKLY_EPOCH] = thisWeek
            prefs[Keys.WEEKLY_XP] = (if (savedWeek == thisWeek) (prefs[Keys.WEEKLY_XP] ?: 0) else 0) + amount
        }
    }

    suspend fun markDailyPuzzleSolved(rewardXp: Int, doubled: Boolean = false, today: Long = ProgressionEngine.todayEpochDay()): Int {
        var granted = 0
        context.progressionDataStore.edit { prefs ->
            val last = prefs[Keys.LAST_PUZZLE_DAY] ?: -1L
            if (last == today) return@edit
            granted = if (doubled) rewardXp * 2 else rewardXp
            prefs[Keys.LAST_PUZZLE_DAY] = today
            prefs[Keys.LAST_ACTIVE_DAY] = today
            prefs[Keys.TOTAL_PUZZLES] = (prefs[Keys.TOTAL_PUZZLES] ?: 0) + 1
            prefs[Keys.TOTAL_XP] = (prefs[Keys.TOTAL_XP] ?: 0) + granted
            val thisWeek = ProgressionEngine.currentEpochWeek()
            val savedWeek = prefs[Keys.WEEKLY_EPOCH] ?: -1L
            val freshWeek = savedWeek != thisWeek
            prefs[Keys.WEEKLY_EPOCH] = thisWeek
            prefs[Keys.WEEKLY_XP] = (if (freshWeek) 0 else (prefs[Keys.WEEKLY_XP] ?: 0)) + granted
            prefs[Keys.WEEKLY_PUZZLES] = (if (freshWeek) 0 else (prefs[Keys.WEEKLY_PUZZLES] ?: 0)) + 1
            if (freshWeek) {
                prefs[Keys.CLAIMED_WEEKLY] = emptySet()
                prefs[Keys.WEEKLY_MATCHES] = 0
                prefs[Keys.WEEKLY_WINS] = 0
                prefs[Keys.WEEKLY_CAPTURES] = 0
            }
            if (doubled) {
                prefs[Keys.REWARDED_WATCHED] = (prefs[Keys.REWARDED_WATCHED] ?: 0) + 1
            }
        }
        return granted
    }

    suspend fun recordStageStars(stageId: String, stars: Int) {
        if (stars <= 0) return
        context.progressionDataStore.edit { prefs ->
            val current = decodeStageStars(prefs[Keys.STAGE_STARS].orEmpty()).toMutableMap()
            val prev = current[stageId] ?: 0
            if (stars > prev) {
                current[stageId] = stars.coerceIn(1, 3)
                prefs[Keys.STAGE_STARS] = encodeStageStars(current)
            }
        }
    }

    suspend fun unlockStageWithAd(stageId: String) {
        context.progressionDataStore.edit { prefs ->
            prefs[Keys.AD_UNLOCKED_STAGES] = (prefs[Keys.AD_UNLOCKED_STAGES] ?: emptySet()) + stageId
            prefs[Keys.REWARDED_WATCHED] = (prefs[Keys.REWARDED_WATCHED] ?: 0) + 1
        }
    }

    suspend fun setReminderEnabled(enabled: Boolean) {
        context.progressionDataStore.edit { prefs ->
            prefs[Keys.REMINDER_ENABLED] = enabled
        }
    }

    suspend fun unlockDifficultyWithAd(difficulty: AiDifficulty) {
        context.progressionDataStore.edit { prefs ->
            prefs[Keys.AD_UNLOCKED_DIFFS] = (prefs[Keys.AD_UNLOCKED_DIFFS] ?: emptySet()) + difficulty.name
            prefs[Keys.REWARDED_WATCHED] = (prefs[Keys.REWARDED_WATCHED] ?: 0) + 1
        }
    }

    suspend fun unlockFeastRuleWithAd() {
        context.progressionDataStore.edit { prefs ->
            prefs[Keys.FEAST_RULE_AD] = true
            prefs[Keys.REWARDED_WATCHED] = (prefs[Keys.REWARDED_WATCHED] ?: 0) + 1
        }
    }

    suspend fun setAdaptiveAiEnabled(enabled: Boolean) {
        context.progressionDataStore.edit { prefs ->
            prefs[Keys.ADAPTIVE_AI] = enabled
        }
    }

    /**
     * Updated strictly from verified Google Play Billing subscription status.
     */
    suspend fun setPremiumActive(active: Boolean) {
        context.progressionDataStore.edit { prefs ->
            prefs[Keys.IS_PREMIUM] = active
        }
    }
}
