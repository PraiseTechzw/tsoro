package com.example.core.persistence

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.models.CollectionPreferencesSnapshot
import com.example.core.models.GameId
import com.example.core.models.GameStatsRecord
import com.example.core.models.MatchHistoryEntry
import com.example.core.models.MatchOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.collectionDataStore: DataStore<Preferences> by preferencesDataStore(name = "tsoro_collection_store")

/**
 * 100% offline-first DataStore repository persisting:
 * - Independent per-game statistics (never mixing games)
 * - Match history entries
 * - Unfinished match save blobs (one slot per game)
 * - Recently played ordering
 * - Tutorial completion flags
 * - Local player display name
 */
class CollectionStore(private val context: Context) {

    private object Keys {
        val STATS_JSON = stringPreferencesKey("stats_by_game_json")
        val HISTORY_JSON = stringPreferencesKey("match_history_json")
        val RECENT_GAMES = stringPreferencesKey("recent_games_csv")
        val COMPLETED_TUTORIALS = stringSetPreferencesKey("completed_tutorials")
        val PLAYER_NAME = stringPreferencesKey("local_player_name")
        val SAVE_TSORO_FOUR_ROW = stringPreferencesKey("save_state_tsoro_four_row")
        val SAVE_YEMATATU = stringPreferencesKey("save_state_yematatu")
        val SAVE_YEMUTWELVE = stringPreferencesKey("save_state_yemutwelve")
        val SAVE_DRAFT = stringPreferencesKey("save_state_draft")
    }

    val snapshotFlow: Flow<CollectionPreferencesSnapshot> = context.collectionDataStore.data.map { prefs ->
        val statsMap = decodeStatsMap(prefs[Keys.STATS_JSON].orEmpty())
        val history = decodeHistory(prefs[Keys.HISTORY_JSON].orEmpty())
        val recent = prefs[Keys.RECENT_GAMES]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        val saves = buildMap {
            prefs[Keys.SAVE_TSORO_FOUR_ROW]?.takeIf { it.isNotBlank() }?.let { put(GameId.TSORO_FOUR_ROW.id, it) }
            prefs[Keys.SAVE_YEMATATU]?.takeIf { it.isNotBlank() }?.let { put(GameId.YEMATATU.id, it) }
            prefs[Keys.SAVE_YEMUTWELVE]?.takeIf { it.isNotBlank() }?.let { put(GameId.YEMUTWELVE.id, it) }
            prefs[Keys.SAVE_DRAFT]?.takeIf { it.isNotBlank() }?.let { put(GameId.DRAFT.id, it) }
        }
        CollectionPreferencesSnapshot(
            statsByGame = statsMap,
            recentHistory = history,
            recentlyPlayedIds = recent,
            savedStates = saves,
            completedTutorials = prefs[Keys.COMPLETED_TUTORIALS] ?: emptySet(),
            selectedPlayerName = prefs[Keys.PLAYER_NAME]?.takeIf { it.isNotBlank() } ?: "Player"
        )
    }

    suspend fun markGameOpened(gameId: GameId) {
        context.collectionDataStore.edit { prefs ->
            val existing = prefs[Keys.RECENT_GAMES]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() && it != gameId.id }
                .orEmpty()
            prefs[Keys.RECENT_GAMES] = (listOf(gameId.id) + existing).take(4).joinToString(",")
        }
    }

    suspend fun setPlayerName(name: String) {
        val clean = name.trim().ifBlank { "Player" }.take(28)
        context.collectionDataStore.edit { prefs ->
            prefs[Keys.PLAYER_NAME] = clean
        }
    }

    suspend fun markTutorialCompleted(gameId: GameId) {
        context.collectionDataStore.edit { prefs ->
            val current = prefs[Keys.COMPLETED_TUTORIALS] ?: emptySet()
            prefs[Keys.COMPLETED_TUTORIALS] = current + gameId.id
        }
    }

    suspend fun saveGameStateJson(gameId: GameId, json: String?) {
        val key = keyForSave(gameId) ?: return
        context.collectionDataStore.edit { prefs ->
            if (json.isNullOrBlank()) {
                prefs.remove(key)
            } else {
                prefs[key] = json
            }
        }
    }

    suspend fun recordMatch(
        gameId: GameId,
        modeLabel: String,
        difficultyLabel: String,
        rulesetLabel: String,
        outcome: MatchOutcome,
        summary: String,
        durationSeconds: Long,
        opponentLabel: String = ""
    ) {
        val now = System.currentTimeMillis()
        context.collectionDataStore.edit { prefs ->
            val stats = decodeStatsMap(prefs[Keys.STATS_JSON].orEmpty()).toMutableMap()
            val prev = stats[gameId.id] ?: GameStatsRecord(gameId = gameId.id)
            val newStreak = if (outcome == MatchOutcome.WIN) prev.currentStreak + 1 else 0
            val updated = prev.copy(
                gameId = gameId.id,
                gamesPlayed = prev.gamesPlayed + 1,
                gamesWon = prev.gamesWon + if (outcome == MatchOutcome.WIN) 1 else 0,
                gamesLost = prev.gamesLost + if (outcome == MatchOutcome.LOSS) 1 else 0,
                gamesDrawn = prev.gamesDrawn + if (outcome == MatchOutcome.DRAW) 1 else 0,
                currentStreak = newStreak,
                longestStreak = maxOf(prev.longestStreak, newStreak),
                totalDurationSeconds = prev.totalDurationSeconds + durationSeconds.coerceAtLeast(1L),
                lastDifficulty = difficultyLabel,
                preferredRuleset = rulesetLabel,
                lastPlayedEpochMs = now
            )
            stats[gameId.id] = updated
            prefs[Keys.STATS_JSON] = encodeStatsMap(stats)

            val history = decodeHistory(prefs[Keys.HISTORY_JSON].orEmpty()).toMutableList()
            val nextId = (history.maxOfOrNull { it.id } ?: 0L) + 1L
            history.add(
                0,
                MatchHistoryEntry(
                    id = nextId,
                    gameId = gameId.id,
                    modeLabel = modeLabel,
                    difficultyLabel = difficultyLabel,
                    rulesetLabel = rulesetLabel,
                    outcome = outcome,
                    summary = summary,
                    durationSeconds = durationSeconds.coerceAtLeast(1L),
                    timestampMs = now,
                    opponentLabel = opponentLabel
                )
            )
            prefs[Keys.HISTORY_JSON] = encodeHistory(history.take(40))

            val existingRecent = prefs[Keys.RECENT_GAMES]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() && it != gameId.id }
                .orEmpty()
            prefs[Keys.RECENT_GAMES] = (listOf(gameId.id) + existingRecent).take(4).joinToString(",")
        }
    }

    suspend fun clearStatsForGame(gameId: GameId) {
        context.collectionDataStore.edit { prefs ->
            val stats = decodeStatsMap(prefs[Keys.STATS_JSON].orEmpty()).toMutableMap()
            stats.remove(gameId.id)
            prefs[Keys.STATS_JSON] = encodeStatsMap(stats)
            val history = decodeHistory(prefs[Keys.HISTORY_JSON].orEmpty())
                .filter { it.gameId != gameId.id }
            prefs[Keys.HISTORY_JSON] = encodeHistory(history)
        }
    }

    suspend fun clearAllStats() {
        context.collectionDataStore.edit { prefs ->
            prefs.remove(Keys.STATS_JSON)
            prefs.remove(Keys.HISTORY_JSON)
        }
    }

    private fun keyForSave(gameId: GameId): Preferences.Key<String>? = when (gameId) {
        GameId.YEMATATU -> Keys.SAVE_YEMATATU
        GameId.YEMUTWELVE -> Keys.SAVE_YEMUTWELVE
        GameId.DRAFT -> Keys.SAVE_DRAFT
        GameId.TSORO_FOUR_ROW -> Keys.SAVE_TSORO_FOUR_ROW
    }

    companion object {
        fun encodeStatsMap(map: Map<String, GameStatsRecord>): String {
            val root = JSONObject()
            map.forEach { (k, v) ->
                root.put(
                    k,
                    JSONObject()
                        .put("gameId", v.gameId)
                        .put("gamesPlayed", v.gamesPlayed)
                        .put("gamesWon", v.gamesWon)
                        .put("gamesLost", v.gamesLost)
                        .put("gamesDrawn", v.gamesDrawn)
                        .put("currentStreak", v.currentStreak)
                        .put("longestStreak", v.longestStreak)
                        .put("totalDurationSeconds", v.totalDurationSeconds)
                        .put("lastDifficulty", v.lastDifficulty)
                        .put("preferredRuleset", v.preferredRuleset)
                        .put("lastPlayedEpochMs", v.lastPlayedEpochMs)
                )
            }
            return root.toString()
        }

        fun decodeStatsMap(raw: String): Map<String, GameStatsRecord> {
            if (raw.isBlank()) return emptyMap()
            return runCatching {
                val root = JSONObject(raw)
                val out = mutableMapOf<String, GameStatsRecord>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val o = root.optJSONObject(key) ?: continue
                    out[key] = GameStatsRecord(
                        gameId = o.optString("gameId", key),
                        gamesPlayed = o.optInt("gamesPlayed", 0),
                        gamesWon = o.optInt("gamesWon", 0),
                        gamesLost = o.optInt("gamesLost", 0),
                        gamesDrawn = o.optInt("gamesDrawn", 0),
                        currentStreak = o.optInt("currentStreak", 0),
                        longestStreak = o.optInt("longestStreak", 0),
                        totalDurationSeconds = o.optLong("totalDurationSeconds", 0L),
                        lastDifficulty = o.optString("lastDifficulty", "Intermediate"),
                        preferredRuleset = o.optString("preferredRuleset", "Standard"),
                        lastPlayedEpochMs = o.optLong("lastPlayedEpochMs", 0L)
                    )
                }
                out
            }.getOrDefault(emptyMap())
        }

        fun encodeHistory(list: List<MatchHistoryEntry>): String {
            val arr = JSONArray()
            list.forEach { e ->
                arr.put(
                    JSONObject()
                        .put("id", e.id)
                        .put("gameId", e.gameId)
                        .put("modeLabel", e.modeLabel)
                        .put("difficultyLabel", e.difficultyLabel)
                        .put("rulesetLabel", e.rulesetLabel)
                        .put("outcome", e.outcome.name)
                        .put("summary", e.summary)
                        .put("durationSeconds", e.durationSeconds)
                        .put("timestampMs", e.timestampMs)
                        .put("opponentLabel", e.opponentLabel)
                )
            }
            return arr.toString()
        }

        fun decodeHistory(raw: String): List<MatchHistoryEntry> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val outcome = runCatching {
                            MatchOutcome.valueOf(o.optString("outcome", "DRAW"))
                        }.getOrDefault(MatchOutcome.DRAW)
                        add(
                            MatchHistoryEntry(
                                id = o.optLong("id", i.toLong()),
                                gameId = o.optString("gameId", GameId.TSORO_FOUR_ROW.id),
                                modeLabel = o.optString("modeLabel", "vs AI"),
                                difficultyLabel = o.optString("difficultyLabel", "Intermediate"),
                                rulesetLabel = o.optString("rulesetLabel", "Standard"),
                                outcome = outcome,
                                summary = o.optString("summary", ""),
                                durationSeconds = o.optLong("durationSeconds", 0L),
                                timestampMs = o.optLong("timestampMs", 0L),
                                opponentLabel = o.optString("opponentLabel", "")
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
