package com.example.progression

import com.example.engine.AiDifficulty
import com.example.engine.StoneSkin
import kotlin.math.min

/**
 * Pure Kotlin progression, unlocking, daily return loop, and adaptive difficulty rules.
 * Designed so players unlock meaningful rewards quickly without frustrating walls:
 * even losses grant XP, all 20 adaptive stages (5 per game) are visible from day one,
 * and Royal Monthly subscribers start at Level 20 with full unlocks and 1.5x XP.
 */
object ProgressionEngine {

    const val PREMIUM_START_LEVEL = 20
    const val PREMIUM_XP_MULTIPLIER = 1.5f

    val ranks: List<PlayerRank> = listOf(
        PlayerRank(level = 1, title = "Novice Sower", minXp = 0),
        PlayerRank(level = 2, title = "Village Challenger", minXp = 120),
        PlayerRank(level = 3, title = "Stone Tactician", minXp = 290),
        PlayerRank(level = 4, title = "Kraal Strategist", minXp = 540),
        PlayerRank(level = 5, title = "River Keeper", minXp = 880),
        PlayerRank(level = 6, title = "Kopje Warden", minXp = 1260),
        PlayerRank(level = 7, title = "Mukwa Artisan", minXp = 1690),
        PlayerRank(level = 8, title = "Savannah Planner", minXp = 2170),
        PlayerRank(level = 9, title = "Matobo Scout", minXp = 2700),
        PlayerRank(level = 10, title = "Council Player", minXp = 3290),
        PlayerRank(level = 11, title = "Ironwood Thinker", minXp = 3940),
        PlayerRank(level = 12, title = "Nyanga Seeker", minXp = 4650),
        PlayerRank(level = 13, title = "Save Tactician", minXp = 5420),
        PlayerRank(level = 14, title = "Granite Mind", minXp = 6260),
        PlayerRank(level = 15, title = "Master of Tsoro", minXp = 7170),
        PlayerRank(level = 16, title = "Baobab Elder", minXp = 8150),
        PlayerRank(level = 17, title = "Chevron Sentinel", minXp = 9210),
        PlayerRank(level = 18, title = "Mosi-oa-Tunya Ace", minXp = 10350),
        PlayerRank(level = 19, title = "Heritage Luminary", minXp = 11570),
        PlayerRank(level = 20, title = "Great Zimbabwe Monarch", minXp = 12880),
        PlayerRank(level = 21, title = "Dzimbabwe Regent", minXp = 14300),
        PlayerRank(level = 22, title = "Royal Stone Sage", minXp = 15840),
        PlayerRank(level = 23, title = "Crown Strategist", minXp = 17500),
        PlayerRank(level = 24, title = "Immortal Grandmaster", minXp = 19300),
        PlayerRank(level = 25, title = "Zimbabwe Legend", minXp = 21250)
    )

    fun todayEpochDay(nowMs: Long = System.currentTimeMillis()): Long {
        return nowMs / 86_400_000L
    }

    fun currentEpochWeek(nowMs: Long = System.currentTimeMillis()): Long {
        return todayEpochDay(nowMs) / 7L
    }

    fun rankForXp(totalXp: Int): PlayerRank {
        return ranks.lastOrNull { totalXp >= it.minXp } ?: ranks.first()
    }

    fun rankForLevel(level: Int): PlayerRank {
        return ranks.firstOrNull { it.level == level }
            ?: if (level < 1) ranks.first() else ranks.last()
    }

    fun effectiveRank(totalXp: Int, isPremium: Boolean): PlayerRank {
        val xpRank = rankForXp(totalXp)
        return if (isPremium && xpRank.level < PREMIUM_START_LEVEL) {
            rankForLevel(PREMIUM_START_LEVEL)
        } else {
            xpRank
        }
    }

    fun nextRankAfter(rank: PlayerRank): PlayerRank? {
        return ranks.firstOrNull { it.level == rank.level + 1 }
    }

    fun previewNextStreak(snapshot: ProgressionSnapshot, today: Long = todayEpochDay()): Int {
        return when {
            snapshot.lastDailyClaimEpochDay == today -> snapshot.currentDailyStreak.coerceAtLeast(1)
            snapshot.lastDailyClaimEpochDay == today - 1L -> snapshot.currentDailyStreak + 1
            else -> 1
        }
    }

    fun dailyBonusXpForStreak(streakDay: Int): Int {
        val clamped = streakDay.coerceIn(1, 7)
        return 45 + (clamped - 1) * 15 // Day 1: 45 XP ... Day 7: 135 XP
    }

    // --- Fair & Motivating Progressive Unlocks ---

    fun difficultyUnlockStatus(
        difficulty: AiDifficulty,
        snapshot: ProgressionSnapshot
    ): UnlockStatus {
        if (snapshot.isPremium) {
            return UnlockStatus(
                unlocked = true,
                label = "${difficulty.label} AI",
                requirementText = "Royal Monthly",
                progressFraction = 1f
            )
        }
        return when (difficulty) {
            AiDifficulty.CASUAL -> UnlockStatus(
                unlocked = true,
                label = "Relaxed AI",
                requirementText = "Unlocked",
                progressFraction = 1f
            )
            AiDifficulty.TACTICAL -> {
                val unlocked = snapshot.totalMatchesCompleted >= 1 ||
                    snapshot.totalWins >= 1 ||
                    snapshot.effectiveLevel >= 2 ||
                    difficulty.name in snapshot.adUnlockedDifficulties
                UnlockStatus(
                    unlocked = unlocked,
                    label = "Balanced AI",
                    requirementText = if (unlocked) "Unlocked" else "Play 1 match (or watch Ad)",
                    progressFraction = if (unlocked) 1f else min(snapshot.totalMatchesCompleted / 1f, 0.5f)
                )
            }
            AiDifficulty.GRANDMASTER -> {
                val unlocked = snapshot.totalWins >= 3 ||
                    snapshot.effectiveLevel >= 3 ||
                    snapshot.beatTacticalOnce ||
                    difficulty.name in snapshot.adUnlockedDifficulties
                val prog = maxOf(
                    snapshot.totalWins / 3f,
                    snapshot.effectiveLevel / 3f
                ).coerceIn(0f, 1f)
                UnlockStatus(
                    unlocked = unlocked,
                    label = "Challenger AI",
                    requirementText = if (unlocked) "Unlocked" else "Win 3 matches or Level 3 (${snapshot.totalWins}/3)",
                    progressFraction = if (unlocked) 1f else prog
                )
            }
        }
    }

    fun feastRuleUnlockStatus(snapshot: ProgressionSnapshot): UnlockStatus {
        val unlocked = snapshot.isPremium ||
            snapshot.totalWins >= 2 ||
            snapshot.effectiveLevel >= 2 ||
            snapshot.feastRuleUnlockedByAd
        val prog = if (unlocked) 1f else maxOf(snapshot.totalWins / 2f, snapshot.totalXp / 120f).coerceIn(0f, 1f)
        return UnlockStatus(
            unlocked = unlocked,
            label = "3-Stone Feast Mode",
            requirementText = when {
                snapshot.isPremium -> "Royal Monthly"
                unlocked -> "Unlocked"
                else -> "Win 2 matches or reach Level 2 (${snapshot.totalWins}/2)"
            },
            progressFraction = prog
        )
    }

    fun skinUnlockStatus(
        skin: StoneSkin,
        unlockedSkins: Set<String>,
        snapshot: ProgressionSnapshot
    ): UnlockStatus {
        if (snapshot.isPremium) {
            return UnlockStatus(true, skin.displayName, "Royal Monthly", 1f)
        }
        if (!skin.isPremium || skin.id in unlockedSkins) {
            return UnlockStatus(true, skin.displayName, "Unlocked", 1f)
        }
        return when (skin) {
            StoneSkin.SOAPSTONE -> UnlockStatus(true, skin.displayName, "Starter skin", 1f)
            StoneSkin.RIVER_JADE -> {
                val unlocked = snapshot.effectiveLevel >= 2 || snapshot.totalCaptures >= 12
                UnlockStatus(
                    unlocked = unlocked,
                    label = skin.displayName,
                    requirementText = if (unlocked) "Unlocked" else "Reach Level 2 or capture 12 (${snapshot.totalCaptures}/12)",
                    progressFraction = if (unlocked) 1f else maxOf(snapshot.totalXp / 120f, snapshot.totalCaptures / 12f).coerceIn(0f, 1f)
                )
            }
            StoneSkin.TIGERS_EYE -> {
                val unlocked = snapshot.totalWins >= 3 || snapshot.totalCaptures >= 25
                UnlockStatus(
                    unlocked = unlocked,
                    label = skin.displayName,
                    requirementText = if (unlocked) "Unlocked" else "Win 3 matches or capture 25 (${snapshot.totalWins}/3)",
                    progressFraction = if (unlocked) 1f else maxOf(snapshot.totalWins / 3f, snapshot.totalCaptures / 25f).coerceIn(0f, 1f)
                )
            }
            StoneSkin.OBSIDIAN -> {
                val unlocked = snapshot.effectiveLevel >= 4 || snapshot.longestDailyStreak >= 3
                UnlockStatus(
                    unlocked = unlocked,
                    label = skin.displayName,
                    requirementText = if (unlocked) "Unlocked" else "Reach Level 4 or 3-day streak (${snapshot.longestDailyStreak}/3)",
                    progressFraction = if (unlocked) 1f else maxOf(snapshot.totalXp / 540f, snapshot.longestDailyStreak / 3f).coerceIn(0f, 1f)
                )
            }
        }
    }

    // --- Daily Quests (Return Loops) ---

    fun buildDailyQuests(snapshot: ProgressionSnapshot, today: Long = todayEpochDay()): List<DailyQuest> {
        val isFreshDay = snapshot.questEpochDay != today
        val matches = if (isFreshDay) 0 else snapshot.todayMatches
        val captures = if (isFreshDay) 0 else snapshot.todayCaptures
        val wins = if (isFreshDay) 0 else snapshot.todayWins
        val claimed = if (isFreshDay) emptySet() else snapshot.claimedQuestIds

        return listOf(
            DailyQuest(
                id = "daily_play_2",
                title = "Warm Up the Board",
                subtitle = "Play 2 matches today",
                current = matches.coerceAtMost(2),
                target = 2,
                rewardXp = 55,
                isClaimed = "daily_play_2" in claimed
            ),
            DailyQuest(
                id = "daily_capture_10",
                title = "Pebble Collector",
                subtitle = "Capture 10 pieces across any game",
                current = captures.coerceAtMost(10),
                target = 10,
                rewardXp = 75,
                isClaimed = "daily_capture_10" in claimed
            ),
            DailyQuest(
                id = "daily_win_1",
                title = "Village Victory",
                subtitle = "Win 1 match in any game",
                current = wins.coerceAtMost(1),
                target = 1,
                rewardXp = 90,
                isClaimed = "daily_win_1" in claimed
            )
        )
    }

    // --- 20 Visible Adaptive Stages (5 Per Game) ---

    private data class StageDef(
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
        val requiredPrevStageId: String?,
        val unlockHint: String
    )

    private val stageDefs = listOf(
        // Tsoro 4-Row (5 Stages)
        StageDef(
            id = "tsoro_stage_1",
            order = 1,
            gameId = "tsoro_four_row",
            gameLabel = "Tsoro 4-Row",
            title = "Great Zimbabwe Courtyard",
            opponentLabel = "Adaptive · Warm-Up",
            difficultyName = "CASUAL",
            tierLabel = "Warm-Up",
            targetNote = "3★: Win & capture 8+ pebbles",
            rewardXp = 65,
            requiredPrevStageId = null,
            unlockHint = "Unlocked"
        ),
        StageDef(
            id = "tsoro_stage_2",
            order = 2,
            gameId = "tsoro_four_row",
            gameLabel = "Tsoro 4-Row",
            title = "Save River Crossing",
            opponentLabel = "Adaptive · Steady",
            difficultyName = "CASUAL",
            tierLabel = "Steady",
            targetNote = "3★: Win & capture 10+ pebbles",
            rewardXp = 80,
            requiredPrevStageId = "tsoro_stage_1",
            unlockHint = "Clear Courtyard (or Royal)"
        ),
        StageDef(
            id = "tsoro_stage_3",
            order = 3,
            gameId = "tsoro_four_row",
            gameLabel = "Tsoro 4-Row",
            title = "Masvingo Stone Terraces",
            opponentLabel = "Adaptive · Tactical",
            difficultyName = "TACTICAL",
            tierLabel = "Tactical",
            targetNote = "3★: Win & capture 12+ pebbles",
            rewardXp = 100,
            requiredPrevStageId = "tsoro_stage_2",
            unlockHint = "Clear Save River (or Royal)"
        ),
        StageDef(
            id = "tsoro_stage_4",
            order = 4,
            gameId = "tsoro_four_row",
            gameLabel = "Tsoro 4-Row",
            title = "Nyanga Highland Council",
            opponentLabel = "Adaptive · Sharp",
            difficultyName = "TACTICAL",
            tierLabel = "Sharp",
            targetNote = "3★: Win & capture 14+ pebbles",
            rewardXp = 125,
            requiredPrevStageId = "tsoro_stage_3",
            unlockHint = "Clear Stone Terraces (or Royal)"
        ),
        StageDef(
            id = "tsoro_stage_5",
            order = 5,
            gameId = "tsoro_four_row",
            gameLabel = "Tsoro 4-Row",
            title = "Dzimbabwe Royal Enclosure",
            opponentLabel = "Adaptive · Royal",
            difficultyName = "GRANDMASTER",
            tierLabel = "Royal",
            targetNote = "3★: Win & capture 16+ pebbles",
            rewardXp = 165,
            requiredPrevStageId = "tsoro_stage_4",
            unlockHint = "Clear Highland Council (or Royal)"
        ),

        // Draft 8×8 (5 Stages)
        StageDef(
            id = "draft_stage_1",
            order = 1,
            gameId = "draft",
            gameLabel = "Draft 8×8",
            title = "Harare Veranda Warm-Up",
            opponentLabel = "Adaptive · Warm-Up",
            difficultyName = "BEGINNER",
            tierLabel = "Warm-Up",
            targetNote = "3★: Win with 6+ captures",
            rewardXp = 70,
            requiredPrevStageId = null,
            unlockHint = "Unlocked"
        ),
        StageDef(
            id = "draft_stage_2",
            order = 2,
            gameId = "draft",
            gameLabel = "Draft 8×8",
            title = "Bulawayo Jacaranda Court",
            opponentLabel = "Adaptive · Steady",
            difficultyName = "BEGINNER",
            tierLabel = "Steady",
            targetNote = "3★: Win with 7+ captures",
            rewardXp = 85,
            requiredPrevStageId = "draft_stage_1",
            unlockHint = "Clear Harare Veranda (or Royal)"
        ),
        StageDef(
            id = "draft_stage_3",
            order = 3,
            gameId = "draft",
            gameLabel = "Draft 8×8",
            title = "Gweru Market Showdown",
            opponentLabel = "Adaptive · Tactical",
            difficultyName = "INTERMEDIATE",
            tierLabel = "Tactical",
            targetNote = "3★: Win with 8+ captures",
            rewardXp = 105,
            requiredPrevStageId = "draft_stage_2",
            unlockHint = "Clear Jacaranda Court (or Royal)"
        ),
        StageDef(
            id = "draft_stage_4",
            order = 4,
            gameId = "draft",
            gameLabel = "Draft 8×8",
            title = "Mutare Mountain Pass",
            opponentLabel = "Adaptive · Sharp",
            difficultyName = "INTERMEDIATE",
            tierLabel = "Sharp",
            targetNote = "3★: Win with 9+ captures",
            rewardXp = 130,
            requiredPrevStageId = "draft_stage_3",
            unlockHint = "Clear Market Showdown (or Royal)"
        ),
        StageDef(
            id = "draft_stage_5",
            order = 5,
            gameId = "draft",
            gameLabel = "Draft 8×8",
            title = "Victoria Falls Championship",
            opponentLabel = "Adaptive · Royal",
            difficultyName = "EXPERT",
            tierLabel = "Royal",
            targetNote = "3★: Win with 10+ captures",
            rewardXp = 170,
            requiredPrevStageId = "draft_stage_4",
            unlockHint = "Clear Mountain Pass (or Royal)"
        ),

        // Tsoro Yematatu (5 Stages)
        StageDef(
            id = "yematatu_stage_1",
            order = 1,
            gameId = "yematatu",
            gameLabel = "Yematatu",
            title = "Matobo Triangle Clearing",
            opponentLabel = "Adaptive · Warm-Up",
            difficultyName = "BEGINNER",
            tierLabel = "Warm-Up",
            targetNote = "3★: Win in 10 moves or fewer",
            rewardXp = 60,
            requiredPrevStageId = null,
            unlockHint = "Unlocked"
        ),
        StageDef(
            id = "yematatu_stage_2",
            order = 2,
            gameId = "yematatu",
            gameLabel = "Yematatu",
            title = "Chinhoyi Mirror Caves",
            opponentLabel = "Adaptive · Steady",
            difficultyName = "BEGINNER",
            tierLabel = "Steady",
            targetNote = "3★: Win in 9 moves or fewer",
            rewardXp = 75,
            requiredPrevStageId = "yematatu_stage_1",
            unlockHint = "Clear Triangle Clearing (or Royal)"
        ),
        StageDef(
            id = "yematatu_stage_3",
            order = 3,
            gameId = "yematatu",
            gameLabel = "Yematatu",
            title = "Domboshava Granite Peak",
            opponentLabel = "Adaptive · Tactical",
            difficultyName = "INTERMEDIATE",
            tierLabel = "Tactical",
            targetNote = "3★: Win in 8 moves or fewer",
            rewardXp = 95,
            requiredPrevStageId = "yematatu_stage_2",
            unlockHint = "Clear Mirror Caves (or Royal)"
        ),
        StageDef(
            id = "yematatu_stage_4",
            order = 4,
            gameId = "yematatu",
            gameLabel = "Yematatu",
            title = "Gonarezhou Starlight",
            opponentLabel = "Adaptive · Sharp",
            difficultyName = "INTERMEDIATE",
            tierLabel = "Sharp",
            targetNote = "3★: Win in 8 moves or fewer",
            rewardXp = 115,
            requiredPrevStageId = "yematatu_stage_3",
            unlockHint = "Clear Granite Peak (or Royal)"
        ),
        StageDef(
            id = "yematatu_stage_5",
            order = 5,
            gameId = "yematatu",
            gameLabel = "Yematatu",
            title = "Khami Royal Triangle",
            opponentLabel = "Adaptive · Royal",
            difficultyName = "EXPERT",
            tierLabel = "Royal",
            targetNote = "3★: Defeat Royal AI",
            rewardXp = 145,
            requiredPrevStageId = "yematatu_stage_4",
            unlockHint = "Clear Starlight (or Royal)"
        ),

        // Tsoro Yemutwelve (5 Stages)
        StageDef(
            id = "yemutwelve_stage_1",
            order = 1,
            gameId = "yemutwelve",
            gameLabel = "Yemutwelve",
            title = "Bvumba Mist Rings",
            opponentLabel = "Adaptive · Warm-Up",
            difficultyName = "BEGINNER",
            tierLabel = "Warm-Up",
            targetNote = "3★: Win with 4+ mill captures",
            rewardXp = 70,
            requiredPrevStageId = null,
            unlockHint = "Unlocked"
        ),
        StageDef(
            id = "yemutwelve_stage_2",
            order = 2,
            gameId = "yemutwelve",
            gameLabel = "Yemutwelve",
            title = "Hwange Horizon Square",
            opponentLabel = "Adaptive · Steady",
            difficultyName = "BEGINNER",
            tierLabel = "Steady",
            targetNote = "3★: Win with 5+ mill captures",
            rewardXp = 85,
            requiredPrevStageId = "yemutwelve_stage_1",
            unlockHint = "Clear Mist Rings (or Royal)"
        ),
        StageDef(
            id = "yemutwelve_stage_3",
            order = 3,
            gameId = "yemutwelve",
            gameLabel = "Yemutwelve",
            title = "Kariba Shoreline Fortress",
            opponentLabel = "Adaptive · Tactical",
            difficultyName = "INTERMEDIATE",
            tierLabel = "Tactical",
            targetNote = "3★: Win with 6+ mill captures",
            rewardXp = 110,
            requiredPrevStageId = "yemutwelve_stage_2",
            unlockHint = "Clear Horizon Square (or Royal)"
        ),
        StageDef(
            id = "yemutwelve_stage_4",
            order = 4,
            gameId = "yemutwelve",
            gameLabel = "Yemutwelve",
            title = "Chimanimani Citadel",
            opponentLabel = "Adaptive · Sharp",
            difficultyName = "INTERMEDIATE",
            tierLabel = "Sharp",
            targetNote = "3★: Win with 7+ mill captures",
            rewardXp = 135,
            requiredPrevStageId = "yemutwelve_stage_3",
            unlockHint = "Clear Shoreline Fortress (or Royal)"
        ),
        StageDef(
            id = "yemutwelve_stage_5",
            order = 5,
            gameId = "yemutwelve",
            gameLabel = "Yemutwelve",
            title = "Great Enclosure Grand Ring",
            opponentLabel = "Adaptive · Royal",
            difficultyName = "EXPERT",
            tierLabel = "Royal",
            targetNote = "3★: Win with 8+ mill captures",
            rewardXp = 175,
            requiredPrevStageId = "yemutwelve_stage_4",
            unlockHint = "Clear Citadel (or Royal)"
        )
    )

    fun stageById(stageId: String?): CampaignStage? {
        if (stageId == null) return null
        val def = stageDefs.firstOrNull { it.id == stageId } ?: return null
        return CampaignStage(
            id = def.id,
            order = def.order,
            gameId = def.gameId,
            gameLabel = def.gameLabel,
            title = def.title,
            opponentLabel = def.opponentLabel,
            difficultyName = def.difficultyName,
            tierLabel = def.tierLabel,
            targetNote = def.targetNote,
            rewardXp = def.rewardXp,
            starsEarned = 0,
            isUnlocked = true,
            unlockHint = "Play"
        )
    }

    fun buildCampaignStages(snapshot: ProgressionSnapshot): List<CampaignStage> {
        return stageDefs.map { def ->
            val prevStars = def.requiredPrevStageId?.let { snapshot.stageStars[it] ?: 0 } ?: 1
            val isUnlocked = snapshot.isPremium ||
                def.requiredPrevStageId == null ||
                prevStars >= 1 ||
                def.id in snapshot.adUnlockedStages ||
                snapshot.effectiveLevel >= (def.order * 2)
            CampaignStage(
                id = def.id,
                order = def.order,
                gameId = def.gameId,
                gameLabel = def.gameLabel,
                title = def.title,
                opponentLabel = def.opponentLabel,
                difficultyName = def.difficultyName,
                tierLabel = def.tierLabel,
                targetNote = def.targetNote,
                rewardXp = def.rewardXp,
                starsEarned = (snapshot.stageStars[def.id] ?: 0).coerceIn(0, 3),
                isUnlocked = isUnlocked,
                unlockHint = if (isUnlocked) "Play" else def.unlockHint
            )
        }
    }

    fun starsForMatch(won: Boolean, captured: Int, moves: Int = 99): Int {
        if (!won) return 0
        return when {
            captured >= 8 || moves in 1..10 -> 3
            captured >= 4 || moves in 11..18 -> 2
            else -> 1
        }
    }

    // --- Weekly Challenges & Honest Personal Weekly Tier (No Fake Rivals) ---

    data class WeeklyTierThreshold(val title: String, val minXp: Int)

    val weeklyTiers: List<WeeklyTierThreshold> = listOf(
        WeeklyTierThreshold("Rising Sower", 0),
        WeeklyTierThreshold("Kraal Challenger", 100),
        WeeklyTierThreshold("River Tactician", 240),
        WeeklyTierThreshold("Mukwa Master", 420),
        WeeklyTierThreshold("Dzimbabwe Champion", 650)
    )

    fun badgeForWeeklyXp(weeklyXp: Int, isPremium: Boolean = false): String = when {
        isPremium -> "Royal Monarch"
        weeklyXp >= 650 -> "Dzimbabwe Champion"
        weeklyXp >= 420 -> "Mukwa Master"
        weeklyXp >= 240 -> "River Tactician"
        weeklyXp >= 100 -> "Kraal Challenger"
        else -> "Rising Sower"
    }

    fun buildWeeklyTierInfo(
        snapshot: ProgressionSnapshot,
        epochWeek: Long = currentEpochWeek()
    ): WeeklyTierInfo {
        val xp = if (snapshot.weeklyEpochWeek == epochWeek) snapshot.weeklyXp else 0
        val currentIdx = weeklyTiers.indexOfLast { xp >= it.minXp }.coerceAtLeast(0)
        val current = weeklyTiers[currentIdx]
        val next = weeklyTiers.getOrNull(currentIdx + 1)
        return WeeklyTierInfo(
            title = if (snapshot.isPremium) "Royal Monarch" else current.title,
            minXp = current.minXp,
            nextTierTitle = next?.title,
            nextTierMinXp = next?.minXp,
            currentWeeklyXp = xp
        )
    }

    fun buildWeeklyChallenges(
        snapshot: ProgressionSnapshot,
        epochWeek: Long = currentEpochWeek()
    ): List<WeeklyChallenge> {
        val isFreshWeek = snapshot.weeklyEpochWeek != epochWeek
        val matches = if (isFreshWeek) 0 else snapshot.weeklyMatches
        val wins = if (isFreshWeek) 0 else snapshot.weeklyWins
        val captures = if (isFreshWeek) 0 else snapshot.weeklyCaptures
        val puzzles = if (isFreshWeek) 0 else snapshot.weeklyPuzzlesSolved
        val claimed = if (isFreshWeek) emptySet() else snapshot.claimedWeeklyIds

        return listOf(
            WeeklyChallenge(
                id = "weekly_play_7",
                title = "Dedicated Player",
                subtitle = "Complete 7 matches this week",
                current = matches.coerceAtMost(7),
                target = 7,
                rewardXp = 140,
                isClaimed = "weekly_play_7" in claimed
            ),
            WeeklyChallenge(
                id = "weekly_win_4",
                title = "Kraal Champion",
                subtitle = "Win 4 matches across any game this week",
                current = wins.coerceAtMost(4),
                target = 4,
                rewardXp = 180,
                isClaimed = "weekly_win_4" in claimed
            ),
            WeeklyChallenge(
                id = "weekly_capture_30",
                title = "Master Harvester",
                subtitle = "Capture 30 pieces this week",
                current = captures.coerceAtMost(30),
                target = 30,
                rewardXp = 160,
                isClaimed = "weekly_capture_30" in claimed
            ),
            WeeklyChallenge(
                id = "weekly_puzzle_3",
                title = "Daily Scholar",
                subtitle = "Solve 3 daily puzzles this week",
                current = puzzles.coerceAtMost(3),
                target = 3,
                rewardXp = 150,
                isClaimed = "weekly_puzzle_3" in claimed
            )
        )
    }

    /**
     * Transparent XP breakdown matching calculateMatchReward() 1:1.
     */
    fun xpFormulaLines(isPremium: Boolean): List<Pair<String, String>> {
        val mult = if (isPremium) " (×1.5 Royal)" else ""
        return listOf(
            "Match Win (Base)" to "+55 XP$mult",
            "Match Played / Loss (Base)" to "+25 XP$mult",
            "AI Difficulty Bonus" to "Relaxed ×1.0 · Balanced ×1.25 · Challenger ×1.55",
            "Captures" to "+2 XP per piece (max +40 XP)",
            "Daily Streak Bonus" to "+5 XP × streak day (days 2–7, max +35 XP)",
            "Daily Login Bonus" to "45 XP on Day 1 → 135 XP on Day 7"
        )
    }

    fun milestoneRanks(): List<PlayerRank> {
        val targetLevels = setOf(1, 5, 10, 15, 20, 25)
        return ranks.filter { it.level in targetLevels }
    }

    // --- Achievements / Trophies (Permanent Claimable Rewards) ---

    fun buildAchievements(snapshot: ProgressionSnapshot): List<AchievementItem> {
        val claimed = snapshot.claimedAchievementIds
        return listOf(
            AchievementItem(
                id = "ach_first_match",
                title = "First Sow",
                description = "Finish your very first match",
                rewardXp = 40,
                isUnlocked = snapshot.totalMatchesCompleted >= 1,
                isClaimed = "ach_first_match" in claimed,
                progressText = "${snapshot.totalMatchesCompleted.coerceAtMost(1)}/1"
            ),
            AchievementItem(
                id = "ach_capture_20",
                title = "River Raider",
                description = "Capture 20 pebbles lifetime",
                rewardXp = 60,
                isUnlocked = snapshot.totalCaptures >= 20,
                isClaimed = "ach_capture_20" in claimed,
                progressText = "${snapshot.totalCaptures.coerceAtMost(20)}/20"
            ),
            AchievementItem(
                id = "ach_tactical_win",
                title = "Sharp Mind",
                description = "Defeat Balanced or Challenger AI",
                rewardXp = 80,
                isUnlocked = snapshot.beatTacticalOnce || snapshot.beatGrandmasterOnce,
                isClaimed = "ach_tactical_win" in claimed,
                progressText = if (snapshot.beatTacticalOnce || snapshot.beatGrandmasterOnce) "1/1" else "0/1"
            ),
            AchievementItem(
                id = "ach_streak_3",
                title = "Returning Hero",
                description = "Build a 3-day playing streak",
                rewardXp = 100,
                isUnlocked = snapshot.longestDailyStreak >= 3,
                isClaimed = "ach_streak_3" in claimed,
                progressText = "${snapshot.longestDailyStreak.coerceAtMost(3)}/3 days"
            ),
            AchievementItem(
                id = "ach_explorer",
                title = "Heritage Explorer",
                description = "Try 2 or more Zimbabwean games",
                rewardXp = 70,
                isUnlocked = snapshot.gamesExplored.size >= 2,
                isClaimed = "ach_explorer" in claimed,
                progressText = "${snapshot.gamesExplored.size.coerceAtMost(2)}/2 games"
            ),
            AchievementItem(
                id = "ach_level_15",
                title = "Master of Tsoro",
                description = "Reach Rank Level 15",
                rewardXp = 120,
                isUnlocked = snapshot.effectiveLevel >= 15,
                isClaimed = "ach_level_15" in claimed || "ach_level_5" in claimed,
                progressText = "Lv ${snapshot.effectiveLevel.coerceAtMost(15)}/15"
            ),
            AchievementItem(
                id = "ach_level_20",
                title = "Great Zimbabwe Monarch",
                description = "Reach Level 20 or activate Royal Monthly",
                rewardXp = 200,
                isUnlocked = snapshot.effectiveLevel >= PREMIUM_START_LEVEL,
                isClaimed = "ach_level_20" in claimed,
                progressText = "Lv ${snapshot.effectiveLevel.coerceAtMost(PREMIUM_START_LEVEL)}/$PREMIUM_START_LEVEL"
            )
        )
    }

    // --- Adaptive Difficulty ("Learns From Users") ---

    fun computeAdaptiveInsight(snapshot: ProgressionSnapshot): AdaptiveInsight {
        val recent = snapshot.recentAiResults.takeLast(4)
        val wins = recent.count { it }
        val losses = recent.count { !it }
        val tacticalUnlocked = difficultyUnlockStatus(AiDifficulty.TACTICAL, snapshot).unlocked
        val gmUnlocked = difficultyUnlockStatus(AiDifficulty.GRANDMASTER, snapshot).unlocked

        return when {
            recent.size >= 2 && recent.takeLast(2).all { it } -> {
                val nextDiff = when {
                    !tacticalUnlocked -> null
                    !snapshot.beatTacticalOnce -> AiDifficulty.TACTICAL
                    gmUnlocked && !snapshot.beatGrandmasterOnce -> AiDifficulty.GRANDMASTER
                    else -> null
                }
                AdaptiveInsight(
                    headline = "You're on a hot streak!",
                    message = if (nextDiff != null) {
                        "Adaptive AI is ready to rise — step up a stage for bonus XP!"
                    } else {
                        "Great flow — keep climbing the 20 stages & building your streak!"
                    },
                    suggestedDifficulty = nextDiff,
                    softenFactor = 0f,
                    isHotStreak = true
                )
            }
            recent.size >= 2 && recent.takeLast(2).all { !it } -> {
                AdaptiveInsight(
                    headline = "Adaptive Coach Active",
                    message = if (snapshot.adaptiveAiEnabled) {
                        "AI softened slightly across all 4 games to match your pace."
                    } else {
                        "Tip: watch for captures and multi-step chains before moving."
                    },
                    suggestedDifficulty = AiDifficulty.CASUAL,
                    softenFactor = if (snapshot.adaptiveAiEnabled) 0.36f else 0f,
                    isHotStreak = false
                )
            }
            wins > losses && recent.isNotEmpty() -> AdaptiveInsight(
                headline = "Momentum Rising",
                message = "Solid run ($wins/$losses recent). Next stage stars are within reach!",
                suggestedDifficulty = if (tacticalUnlocked) AiDifficulty.TACTICAL else null,
                softenFactor = 0f
            )
            snapshot.totalMatchesCompleted == 0 -> AdaptiveInsight(
                headline = "Welcome, Sower!",
                message = "Every game starts gently and adapts automatically as you play.",
                suggestedDifficulty = AiDifficulty.CASUAL,
                softenFactor = if (snapshot.adaptiveAiEnabled) 0.16f else 0f
            )
            else -> AdaptiveInsight(
                headline = "Balanced Pace",
                message = "AI adjusts subtly after each match — play any of the 20 stages.",
                suggestedDifficulty = null,
                softenFactor = if (snapshot.adaptiveAiEnabled && losses >= 1) 0.18f else 0f
            )
        }
    }

    // --- Match Reward Computation ---

    fun calculateMatchReward(
        before: ProgressionSnapshot,
        won: Boolean,
        difficulty: AiDifficulty,
        captured: Int,
        isVsAi: Boolean
    ): MatchRewardSummary {
        val diffMultiplier = if (!isVsAi) 1.0f else when (difficulty) {
            AiDifficulty.CASUAL -> 1.0f
            AiDifficulty.TACTICAL -> 1.25f
            AiDifficulty.GRANDMASTER -> 1.55f
        }
        val premiumMultiplier = if (before.isPremium) PREMIUM_XP_MULTIPLIER else 1.0f
        val baseXp = ((if (won) 55 else 25) * diffMultiplier).toInt()
        val captureXp = (captured * 2).coerceIn(0, 40)
        val streakBonusXp = if (before.currentDailyStreak >= 2) (before.currentDailyStreak.coerceAtMost(7) * 5) else 0
        val totalEarned = ((baseXp + captureXp + streakBonusXp) * premiumMultiplier).toInt()

        val after = before.copy(
            totalXp = before.totalXp + totalEarned,
            totalMatchesCompleted = before.totalMatchesCompleted + 1,
            totalWins = before.totalWins + if (won) 1 else 0,
            totalCaptures = before.totalCaptures + captured,
            beatTacticalOnce = before.beatTacticalOnce || (isVsAi && won && difficulty == AiDifficulty.TACTICAL),
            beatGrandmasterOnce = before.beatGrandmasterOnce || (isVsAi && won && difficulty == AiDifficulty.GRANDMASTER)
        )

        val newlyUnlocked = mutableListOf<String>()
        if (!difficultyUnlockStatus(AiDifficulty.TACTICAL, before).unlocked &&
            difficultyUnlockStatus(AiDifficulty.TACTICAL, after).unlocked
        ) {
            newlyUnlocked.add("Balanced AI")
        }
        if (!difficultyUnlockStatus(AiDifficulty.GRANDMASTER, before).unlocked &&
            difficultyUnlockStatus(AiDifficulty.GRANDMASTER, after).unlocked
        ) {
            newlyUnlocked.add("Challenger AI")
        }
        if (!feastRuleUnlockStatus(before).unlocked && feastRuleUnlockStatus(after).unlocked) {
            newlyUnlocked.add("3-Stone Feast Mode")
        }
        StoneSkin.entries.filter { it.isPremium }.forEach { skin ->
            val was = skinUnlockStatus(skin, emptySet(), before).unlocked
            val now = skinUnlockStatus(skin, emptySet(), after).unlocked
            if (!was && now) {
                newlyUnlocked.add("${skin.displayName} Pebbles")
            }
        }

        val prevRank = effectiveRank(before.totalXp, before.isPremium)
        val nextRank = effectiveRank(after.totalXp, after.isPremium)

        return MatchRewardSummary(
            earnedXp = totalEarned,
            baseXp = baseXp,
            captureXp = captureXp,
            streakBonusXp = streakBonusXp,
            previousLevel = prevRank.level,
            newLevel = nextRank.level,
            newRankTitle = nextRank.title,
            newlyUnlocked = newlyUnlocked
        )
    }
}
