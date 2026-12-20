package com.example

import android.content.Context
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Tsoro", appName)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `welcome flows through onboarding to collection hub and launches games cleanly`() {
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("welcome_start_tour_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("welcome_start_tour_button").performClick()

        // Step through 4-slide animated collection tour
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("carousel_next_button").fetchSemanticsNodes().isNotEmpty()
        }
        repeat(4) {
            composeRule.onNodeWithTag("carousel_next_button").performClick()
            composeRule.waitForIdle()
        }

        // Complete 4-pit interactive tutorial
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("tutorial_winning_pit").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("tutorial_winning_pit").performClick()

        // Lands on Zimbabwean Board Games Collection Hub with unified 4-game grid & no false Continue Playing
        composeRule.waitUntil(timeoutMillis = 4_000L) {
            composeRule.onAllNodesWithTag("quick_grid_tsoro_four_row").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(0, composeRule.onAllNodesWithTag("continue_playing_card").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("quick_grid_tsoro_four_row").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_grid_draft").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_grid_yematatu").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_grid_yemutwelve").assertIsDisplayed()
        composeRule.onNodeWithTag("hub_tab_games").assertIsDisplayed()
        composeRule.onNodeWithTag("hub_tab_quests").assertIsDisplayed()
        composeRule.onNodeWithTag("hub_tab_stats").assertIsDisplayed()
        composeRule.onNodeWithTag("hub_tab_settings").assertIsDisplayed()

        // Open Yematatu Preview Modal -> Full Guide -> back to Hub
        composeRule.onNodeWithTag("quick_grid_yematatu").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("game_preview_modal").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("preview_modal_guide_yematatu").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("guide_launch_yematatu").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("guide_back_button").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("quick_grid_draft").fetchSemanticsNodes().isNotEmpty()
        }

        // Open Draft via preview modal and return to hub
        composeRule.onNodeWithTag("quick_grid_draft").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("game_preview_modal").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("preview_modal_play_draft").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("draft_back_button").fetchSemanticsNodes().isNotEmpty()
        }
        // Dismiss first-time tutorial if displayed
        if (composeRule.onAllNodesWithTag("draft_tutorial_dismiss").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("draft_tutorial_dismiss").performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("draft_sq_5_0").assertIsDisplayed()
        composeRule.onNodeWithTag("draft_back_button").performClick()

        // Verify redesigned Stats tab shows Lifetime card, N/A win rate, and filters
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("hub_tab_stats").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("hub_tab_stats").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("stats_lifetime_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("stats_lifetime_win_rate").assertIsDisplayed()
        composeRule.onNodeWithTag("stats_screen").performScrollToNode(hasTestTag("stats_filter_game_all"))
        composeRule.onNodeWithTag("stats_filter_game_all").assertIsDisplayed()
        composeRule.onNodeWithTag("hub_tab_games").performClick()
        composeRule.waitForIdle()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `tsoro four row board keeps live ad banner without fake bypass and quests hub loads`() {
        composeRule.waitUntil(timeoutMillis = 4_000L) {
            composeRule.onAllNodesWithTag("welcome_play_now_button").fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithTag("ad_banner_placeholder").fetchSemanticsNodes().isNotEmpty()
        }
        if (composeRule.onAllNodesWithTag("welcome_play_now_button").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("welcome_play_now_button").performClick()
        }

        // Wait for hub & verify live AdMob banner is displayed without fake Ad-Free bypass
        composeRule.waitUntil(timeoutMillis = 4_000L) {
            composeRule.onAllNodesWithTag("ad_banner_placeholder").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("ad_banner_placeholder").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("ad_banner_remove_button").fetchSemanticsNodes().size)

        // Open Quests tab & confirm Royal Monthly Pass + XP transparency + Weekly/Permanent/Stages tabs
        composeRule.onNodeWithTag("hub_tab_quests").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("open_premium_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("open_premium_button").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("premium_paywall_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("premium_subscribe_button").assertIsDisplayed()
        composeRule.onNodeWithTag("premium_restore_button").assertIsDisplayed()
        composeRule.onNodeWithTag("premium_close_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("quests_subtab_today").assertIsDisplayed()
        composeRule.onNodeWithTag("quests_subtab_list").performScrollToNode(hasTestTag("toggle_xp_formula_button"))
        composeRule.onNodeWithTag("toggle_xp_formula_button").performClick()
        composeRule.waitUntil(timeoutMillis = 2_000L) {
            composeRule.onAllNodesWithTag("xp_formula_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("quests_subtab_list").performScrollToNode(hasTestTag("daily_puzzle_card"))
        composeRule.onNodeWithTag("daily_puzzle_card").assertIsDisplayed()
        composeRule.onNodeWithTag("open_daily_puzzle_button").assertIsDisplayed()

        // Verify Weekly tab (personal tier, no fake rivals)
        composeRule.onNodeWithTag("quests_subtab_weekly").performClick()
        composeRule.waitUntil(timeoutMillis = 2_000L) {
            composeRule.onAllNodesWithTag("weekly_tier_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("weekly_tier_card").assertIsDisplayed()

        // Verify Permanent tab (claimable achievements)
        composeRule.onNodeWithTag("quests_subtab_permanent").performClick()
        composeRule.waitUntil(timeoutMillis = 2_000L) {
            composeRule.onAllNodesWithTag("achievement_ach_first_match").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("achievement_ach_first_match").assertIsDisplayed()

        composeRule.onNodeWithTag("quests_subtab_stages").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("stage_filter_draft").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("stage_filter_draft").assertIsDisplayed()

        // Switch back to Games tab & open Tsoro Four-Row via Quick Grid -> Preview -> Play
        composeRule.onNodeWithTag("hub_tab_games").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("quick_grid_tsoro_four_row").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("quick_grid_tsoro_four_row").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("preview_modal_play_tsoro_four_row").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("preview_modal_play_tsoro_four_row").performClick()

        // Start AI match from Tsoro menu
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithTag("play_vs_ai_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("play_vs_ai_button").performClick()

        // Verify enhanced 4-row board pits & live ad banner are visible
        composeRule.waitUntil(timeoutMillis = 4_000L) {
            composeRule.onAllNodesWithTag("pit_bottom_0").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("pit_bottom_0").assertIsDisplayed()
        composeRule.onNodeWithTag("pit_top_0").assertIsDisplayed()
        composeRule.onNodeWithTag("ad_banner_placeholder").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("ad_banner_remove_button").fetchSemanticsNodes().size)
    }
}

