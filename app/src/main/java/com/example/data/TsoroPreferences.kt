package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.engine.GameRules
import com.example.engine.StoneSkin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tsoroDataStore: DataStore<Preferences> by preferencesDataStore(name = "tsoro_offline_prefs")

data class UserPrefsSnapshot(
    val onboardingCompleted: Boolean = false,
    val tourCompleted: Boolean = false,
    val darkStoneMode: Boolean = true,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val adsRemoved: Boolean = false,
    val selectedSkin: StoneSkin = StoneSkin.SOAPSTONE,
    val unlockedSkins: Set<String> = setOf(StoneSkin.SOAPSTONE.id),
    val rules: GameRules = GameRules(),
    val gamesPlayed: Int = 0,
    val gamesWon: Int = 0,
    val totalCapturedAllTime: Int = 0
)

class TsoroPreferences(private val context: Context) {

    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val TOUR_DONE = booleanPreferencesKey("tour_done")
        val DARK_STONE = booleanPreferencesKey("dark_stone_mode")
        val SOUND_ON = booleanPreferencesKey("sound_enabled")
        val HAPTICS_ON = booleanPreferencesKey("haptics_enabled")
        val ADS_REMOVED = booleanPreferencesKey("ads_removed")
        val SELECTED_SKIN = stringPreferencesKey("selected_skin")
        val UNLOCKED_SKINS = stringSetPreferencesKey("unlocked_skins")
        val PITS_PER_ROW = intPreferencesKey("pits_per_row")
        val STARTING_STONES = intPreferencesKey("starting_stones")
        val GAMES_PLAYED = intPreferencesKey("games_played")
        val GAMES_WON = intPreferencesKey("games_won")
        val TOTAL_CAPTURED = intPreferencesKey("total_captured")
    }

    val prefsFlow: Flow<UserPrefsSnapshot> = context.tsoroDataStore.data.map { prefs ->
        val skinId = prefs[Keys.SELECTED_SKIN] ?: StoneSkin.SOAPSTONE.id
        val skin = StoneSkin.entries.firstOrNull { it.id == skinId } ?: StoneSkin.SOAPSTONE
        val unlocked = (prefs[Keys.UNLOCKED_SKINS] ?: emptySet()) + StoneSkin.SOAPSTONE.id
        val pits = (prefs[Keys.PITS_PER_ROW] ?: 8).let { if (it == 6 || it == 8) it else 8 }
        val stones = (prefs[Keys.STARTING_STONES] ?: 2).let { if (it == 2 || it == 3) it else 2 }

        UserPrefsSnapshot(
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            tourCompleted = prefs[Keys.TOUR_DONE] ?: false,
            darkStoneMode = prefs[Keys.DARK_STONE] ?: true,
            soundEnabled = prefs[Keys.SOUND_ON] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ON] ?: true,
            adsRemoved = prefs[Keys.ADS_REMOVED] ?: false,
            selectedSkin = skin,
            unlockedSkins = unlocked,
            rules = GameRules(pitsPerRow = pits, startingStones = stones),
            gamesPlayed = prefs[Keys.GAMES_PLAYED] ?: 0,
            gamesWon = prefs[Keys.GAMES_WON] ?: 0,
            totalCapturedAllTime = prefs[Keys.TOTAL_CAPTURED] ?: 0
        )
    }

    suspend fun setOnboardingCompleted() {
        context.tsoroDataStore.edit { it[Keys.ONBOARDING_DONE] = true }
    }

    suspend fun setTourCompleted() {
        context.tsoroDataStore.edit { it[Keys.TOUR_DONE] = true }
    }

    suspend fun setDarkStoneMode(enabled: Boolean) {
        context.tsoroDataStore.edit { it[Keys.DARK_STONE] = enabled }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.tsoroDataStore.edit { it[Keys.SOUND_ON] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.tsoroDataStore.edit { it[Keys.HAPTICS_ON] = enabled }
    }

    suspend fun setAdsRemoved(removed: Boolean) {
        context.tsoroDataStore.edit {
            it[Keys.ADS_REMOVED] = removed
            if (removed) {
                it[Keys.UNLOCKED_SKINS] = StoneSkin.entries.map { s -> s.id }.toSet()
            }
        }
    }

    suspend fun selectOrUnlockSkin(skin: StoneSkin) {
        context.tsoroDataStore.edit {
            val current = it[Keys.UNLOCKED_SKINS] ?: setOf(StoneSkin.SOAPSTONE.id)
            it[Keys.UNLOCKED_SKINS] = current + skin.id + StoneSkin.SOAPSTONE.id
            it[Keys.SELECTED_SKIN] = skin.id
        }
    }

    suspend fun saveCustomRules(rules: GameRules) {
        context.tsoroDataStore.edit {
            it[Keys.PITS_PER_ROW] = rules.pitsPerRow
            it[Keys.STARTING_STONES] = rules.startingStones
        }
    }

    suspend fun recordMatchResult(won: Boolean, capturedByPlayer: Int) {
        context.tsoroDataStore.edit {
            it[Keys.GAMES_PLAYED] = (it[Keys.GAMES_PLAYED] ?: 0) + 1
            if (won) {
                it[Keys.GAMES_WON] = (it[Keys.GAMES_WON] ?: 0) + 1
            }
            it[Keys.TOTAL_CAPTURED] = (it[Keys.TOTAL_CAPTURED] ?: 0) + capturedByPlayer
        }
    }
}
