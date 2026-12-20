package com.example.progression

import com.example.core.models.CollectionDifficulty
import com.example.core.models.CollectionPreferencesSnapshot
import com.example.core.models.GameStatsRecord
import com.example.core.models.MatchHistoryEntry
import com.example.core.models.MatchOutcome
import com.example.engine.AiDifficulty
import com.example.engine.StoneSkin
import com.example.games.draft.ai.DraftAi
import com.example.games.draft.engine.DraftEngine
import com.example.games.yematatu.ai.YematatuAi
import com.example.games.yematatu.engine.YematatuEngine
import com.example.games.yemutwelve.ai.YemutwelveAi
import com.example.games.yemutwelve.engine.YemutwelveEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ProgressionEngineTest {

    @Test
    fun `rank curve spans 25 strictly increasing levels with level 20 monarch`() {
        val ranks = ProgressionEngine.ranks
        assertEquals(25, ranks.size)
        assertEquals(1, ranks.first().level)
        assertEquals(25, ranks.last().level)
        for (i in 0 until ranks.size - 1) {
            assertEquals(ranks[i].level + 1, ranks[i + 1].level)
            assertTrue(
                "XP must strictly increase between Lv ${ranks[i].level} and Lv ${ranks[i + 1].level}",
                ranks[i + 1].minXp > ranks[i].minXp
            )
        }
        val lv20 = ProgressionEngine.rankForLevel(ProgressionEngine.PREMIUM_START_LEVEL)
        assertEquals(20, lv20.level)
        assertEquals("Great Zimbabwe Monarch", lv20.title)
    }

    @Test
    fun `royal monthly premium starts at level 20, unlocks everything, and boosts XP by 1_5x`() {
        val freshFree = ProgressionSnapshot(isPremium = false)
        assertEquals(1, freshFree.effectiveLevel)
        assertEquals(1.0f, freshFree.xpMultiplier, 0.001f)

        val freshPremium = ProgressionSnapshot(isPremium = true)
        assertEquals(20, freshPremium.effectiveLevel)
        assertEquals("Great Zimbabwe Monarch", freshPremium.effectiveRank.title)
        assertEquals(1.5f, freshPremium.xpMultiplier, 0.001f)

        // All AI tiers, 3-Stone Feast, all stone skins, and all 20 stages unlocked
        AiDifficulty.entries.forEach { diff ->
            assertTrue(ProgressionEngine.difficultyUnlockStatus(diff, freshPremium).unlocked)
        }
        assertTrue(ProgressionEngine.feastRuleUnlockStatus(freshPremium).unlocked)
        StoneSkin.entries.forEach { skin ->
            assertTrue(ProgressionEngine.skinUnlockStatus(skin, emptySet(), freshPremium).unlocked)
        }
        val premStages = ProgressionEngine.buildCampaignStages(freshPremium)
        assertEquals(20, premStages.size)
        assertTrue(premStages.all { it.isUnlocked })

        // 1.5x XP boost applied
        val freeReward = ProgressionEngine.calculateMatchReward(
            before = freshFree,
            won = true,
            difficulty = AiDifficulty.CASUAL,
            captured = 10,
            isVsAi = true
        )
        val premReward = ProgressionEngine.calculateMatchReward(
            before = freshPremium,
            won = true,
            difficulty = AiDifficulty.CASUAL,
            captured = 10,
            isVsAi = true
        )
        assertEquals(75, freeReward.earnedXp)
        assertEquals(112, premReward.earnedXp) // (75 * 1.5).toInt()
    }

    @Test
    fun `difficulty unlocks progressively with low friction`() {
        val fresh = ProgressionSnapshot()
        assertTrue(ProgressionEngine.difficultyUnlockStatus(AiDifficulty.CASUAL, fresh).unlocked)
        assertFalse(ProgressionEngine.difficultyUnlockStatus(AiDifficulty.TACTICAL, fresh).unlocked)
        assertFalse(ProgressionEngine.difficultyUnlockStatus(AiDifficulty.GRANDMASTER, fresh).unlocked)

        val afterOneMatch = fresh.copy(totalMatchesCompleted = 1)
        assertTrue(ProgressionEngine.difficultyUnlockStatus(AiDifficulty.TACTICAL, afterOneMatch).unlocked)
        assertFalse(ProgressionEngine.difficultyUnlockStatus(AiDifficulty.GRANDMASTER, afterOneMatch).unlocked)

        val afterThreeWins = fresh.copy(totalMatchesCompleted = 3, totalWins = 3)
        assertTrue(ProgressionEngine.difficultyUnlockStatus(AiDifficulty.GRANDMASTER, afterThreeWins).unlocked)
    }

    @Test
    fun `feast rule and skins unlock via XP or rewarded ads`() {
        val fresh = ProgressionSnapshot()
        assertFalse(ProgressionEngine.feastRuleUnlockStatus(fresh).unlocked)
        assertFalse(ProgressionEngine.skinUnlockStatus(StoneSkin.RIVER_JADE, emptySet(), fresh).unlocked)

        val levelTwo = fresh.copy(totalXp = 130)
        assertTrue(ProgressionEngine.feastRuleUnlockStatus(levelTwo).unlocked)
        assertTrue(ProgressionEngine.skinUnlockStatus(StoneSkin.RIVER_JADE, emptySet(), levelTwo).unlocked)

        val adUnlocked = fresh.copy(
            feastRuleUnlockedByAd = true,
            adUnlockedDifficulties = setOf(AiDifficulty.GRANDMASTER.name)
        )
        assertTrue(ProgressionEngine.feastRuleUnlockStatus(adUnlocked).unlocked)
        assertTrue(ProgressionEngine.difficultyUnlockStatus(AiDifficulty.GRANDMASTER, adUnlocked).unlocked)
    }

    @Test
    fun `adaptive coach eases difficulty on losing streak and nudges up on hot streak`() {
        val struggling = ProgressionSnapshot(
            totalMatchesCompleted = 3,
            recentAiResults = listOf(false, false),
            adaptiveAiEnabled = true
        )
        val softInsight = ProgressionEngine.computeAdaptiveInsight(struggling)
        assertTrue(softInsight.softenFactor > 0f)
        assertFalse(softInsight.isHotStreak)

        val hot = ProgressionSnapshot(
            totalMatchesCompleted = 2,
            totalWins = 2,
            recentAiResults = listOf(true, true),
            adaptiveAiEnabled = true
        )
        val hotInsight = ProgressionEngine.computeAdaptiveInsight(hot)
        assertTrue(hotInsight.isHotStreak)
        assertEquals(0f, hotInsight.softenFactor, 0.001f)
        assertEquals(AiDifficulty.TACTICAL, hotInsight.suggestedDifficulty)
    }

    @Test
    fun `match reward computes XP and detects new unlocks`() {
        val before = ProgressionSnapshot(totalXp = 0, totalMatchesCompleted = 0)
        val reward = ProgressionEngine.calculateMatchReward(
            before = before,
            won = true,
            difficulty = AiDifficulty.CASUAL,
            captured = 10,
            isVsAi = true
        )
        assertEquals(55, reward.baseXp)
        assertEquals(20, reward.captureXp)
        assertEquals(75, reward.earnedXp)
        assertTrue("Balanced AI" in reward.newlyUnlocked)
    }

    @Test
    fun `daily streak bonus scales up across consecutive days`() {
        assertEquals(45, ProgressionEngine.dailyBonusXpForStreak(1))
        assertEquals(75, ProgressionEngine.dailyBonusXpForStreak(3))
        assertEquals(135, ProgressionEngine.dailyBonusXpForStreak(7))
        assertEquals(135, ProgressionEngine.dailyBonusXpForStreak(12))

        val snap = ProgressionSnapshot(currentDailyStreak = 2, lastDailyClaimEpochDay = 99L)
        assertEquals(3, ProgressionEngine.previewNextStreak(snap, today = 100L))
        assertEquals(1, ProgressionEngine.previewNextStreak(snap, today = 105L))
    }

    @Test
    fun `all daily tactical puzzles are solvable with positive captures`() {
        val puzzles = DailyPuzzleEngine.allPuzzles()
        assertEquals(7, puzzles.size)
        puzzles.forEach { puzzle ->
            assertTrue("Puzzle ${puzzle.id} must have a capturing move", puzzle.bestCaptureCount > 0)
            val (solved, cap) = DailyPuzzleEngine.evaluateAttempt(puzzle, puzzle.bestPitLoopIdx)
            assertTrue("Best pit should solve ${puzzle.id}", solved)
            assertEquals(puzzle.bestCaptureCount, cap)
        }
    }

    @Test
    fun `20 adaptive stages give 5 per game with stage 1 unlocked everywhere`() {
        val fresh = ProgressionSnapshot()
        val initialStages = ProgressionEngine.buildCampaignStages(fresh)
        assertEquals(20, initialStages.size)

        val byGame = initialStages.groupBy { it.gameId }
        assertEquals(4, byGame.size)
        listOf("tsoro_four_row", "draft", "yematatu", "yemutwelve").forEach { gameId ->
            val gameStages = byGame[gameId] ?: emptyList()
            assertEquals("Expected 5 stages for $gameId", 5, gameStages.size)
            assertTrue("Stage 1 of $gameId must start unlocked", gameStages.first().isUnlocked)
            assertFalse("Stage 2 of $gameId should start locked for free player", gameStages[1].isUnlocked)
        }

        val progressed = fresh.copy(
            stageStars = mapOf("tsoro_stage_1" to 2),
            adUnlockedStages = setOf("draft_stage_3")
        )
        val updatedStages = ProgressionEngine.buildCampaignStages(progressed)
        assertTrue(updatedStages.first { it.id == "tsoro_stage_2" }.isUnlocked)
        assertTrue(updatedStages.first { it.id == "draft_stage_3" }.isUnlocked)
        assertEquals(2, updatedStages.first { it.id == "tsoro_stage_1" }.starsEarned)

        assertEquals(0, ProgressionEngine.starsForMatch(won = false, captured = 12, moves = 8))
        assertEquals(1, ProgressionEngine.starsForMatch(won = true, captured = 2, moves = 25))
        assertEquals(2, ProgressionEngine.starsForMatch(won = true, captured = 5, moves = 22))
        assertEquals(3, ProgressionEngine.starsForMatch(won = true, captured = 9, moves = 24))
    }

    @Test
    fun `adaptive softening works cleanly across Draft, Yematatu, and Yemutwelve AI`() {
        val rng = Random(42)
        val draftMove = DraftAi.chooseMove(
            state = DraftEngine.newGame(),
            difficulty = CollectionDifficulty.INTERMEDIATE,
            rng = rng,
            adaptiveSoftenFactor = 0.6f
        )
        assertNotNull(draftMove)

        val yematatuMove = YematatuAi.chooseMove(
            state = YematatuEngine.newGame(),
            difficulty = CollectionDifficulty.INTERMEDIATE,
            rng = rng,
            adaptiveSoftenFactor = 0.6f
        )
        assertNotNull(yematatuMove)

        val yemutwelveMove = YemutwelveAi.chooseMove(
            state = YemutwelveEngine.newGame(),
            difficulty = CollectionDifficulty.INTERMEDIATE,
            rng = rng,
            adaptiveSoftenFactor = 0.6f
        )
        assertNotNull(yemutwelveMove)
    }

    @Test
    fun `weekly tier tracks real personal progress without fake rivals`() {
        val epochWeek = 2900L
        val freshTier = ProgressionEngine.buildWeeklyTierInfo(ProgressionSnapshot(), epochWeek = epochWeek)
        assertEquals("Rising Sower", freshTier.title)
        assertEquals(0, freshTier.currentWeeklyXp)
        assertEquals("Kraal Challenger", freshTier.nextTierTitle)

        val highXpSnap = ProgressionSnapshot(weeklyXp = 700, weeklyEpochWeek = epochWeek)
        val champTier = ProgressionEngine.buildWeeklyTierInfo(highXpSnap, epochWeek = epochWeek)
        assertEquals("Dzimbabwe Champion", champTier.title)
        assertEquals(1f, champTier.progressFraction, 0.001f)

        val royalSnap = ProgressionSnapshot(weeklyXp = 150, weeklyEpochWeek = epochWeek, isPremium = true)
        val royalTier = ProgressionEngine.buildWeeklyTierInfo(royalSnap, epochWeek = epochWeek)
        assertEquals("Royal Monarch", royalTier.title)
    }

    @Test
    fun `weekly challenges and achievements enforce eligibility before claiming`() {
        val epochWeek = 2900L
        val fresh = ProgressionSnapshot(weeklyEpochWeek = epochWeek)
        assertTrue(ProgressionEngine.buildWeeklyChallenges(fresh, epochWeek).none { it.canClaim })
        assertTrue(ProgressionEngine.buildAchievements(fresh).none { it.canClaim })

        val completed = fresh.copy(
            totalMatchesCompleted = 1,
            weeklyMatches = 7,
            weeklyWins = 4,
            claimedWeeklyIds = setOf("weekly_play_7"),
            claimedAchievementIds = emptySet()
        )
        val weekly = ProgressionEngine.buildWeeklyChallenges(completed, epochWeek)
        val play7 = weekly.first { it.id == "weekly_play_7" }
        val win4 = weekly.first { it.id == "weekly_win_4" }
        val cap30 = weekly.first { it.id == "weekly_capture_30" }
        assertFalse(play7.canClaim) // already claimed
        assertTrue(play7.isClaimed)
        assertTrue(win4.canClaim) // eligible and unclaimed
        assertFalse(cap30.canClaim) // incomplete

        val achs = ProgressionEngine.buildAchievements(completed)
        val firstSow = achs.first { it.id == "ach_first_match" }
        val lv15 = achs.first { it.id == "ach_level_15" }
        assertTrue(firstSow.canClaim)
        assertFalse(lv15.isUnlocked)
        assertEquals("Lv 1/15", lv15.progressText)
    }

    @Test
    fun `xp formula lines and stats win rate label are honest and transparent`() {
        val freeLines = ProgressionEngine.xpFormulaLines(isPremium = false)
        val premLines = ProgressionEngine.xpFormulaLines(isPremium = true)
        assertTrue(freeLines.any { it.second.contains("+55 XP") })
        assertTrue(premLines.any { it.second.contains("×1.5 Royal") })
        assertEquals(listOf(1, 5, 10, 15, 20, 25), ProgressionEngine.milestoneRanks().map { it.level })

        val emptyRecord = GameStatsRecord(gameId = "draft")
        assertEquals("N/A", emptyRecord.winRateLabel)
        val emptySnapshot = CollectionPreferencesSnapshot()
        assertEquals("N/A", emptySnapshot.globalWinRateLabel)

        val playedRecord = GameStatsRecord(gameId = "draft", gamesPlayed = 4, gamesWon = 3, gamesLost = 1)
        assertEquals("75%", playedRecord.winRateLabel)

        val localEntry = MatchHistoryEntry(
            id = 1L,
            gameId = "tsoro_four_row",
            modeLabel = "Pass & Play",
            difficultyLabel = "Local",
            rulesetLabel = "8-Pit",
            outcome = MatchOutcome.WIN,
            summary = "Won",
            durationSeconds = 42L,
            timestampMs = 1L
        )
        assertEquals("Human (Local)", localEntry.resolvedOpponent)
    }
}
