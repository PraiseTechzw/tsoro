package com.example.auth

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.remaProfileDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "rema_player_profile"
)

/**
 * Offline-first DataStore for Rema Digital Games player profile & sync metadata.
 * Kept separate from tsoro_offline_prefs / CollectionStore / ProgressionStore so
 * existing saved games, achievements, and offline stats are never disturbed.
 */
class RemaProfileStore(private val context: Context) {

    private object Keys {
        val USERNAME = stringPreferencesKey("username")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val AVATAR_KEY = stringPreferencesKey("avatar_key")
        val COUNTRY_CODE = stringPreferencesKey("country_code")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val BIO = stringPreferencesKey("bio")
        val FAVOURITE_CATEGORIES = stringSetPreferencesKey("favourite_categories")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("profile_onboarding_completed")
        val CREATED_AT_MS = longPreferencesKey("created_at_ms")
        val LAST_SYNCED_UID = stringPreferencesKey("last_synced_uid")
        val SYNC_STATUS = stringPreferencesKey("sync_status")
        val ROLES = stringSetPreferencesKey("assigned_roles")
    }

    val profileFlow: Flow<PlayerProfileData> = context.remaProfileDataStore.data.map { prefs ->
        val rawStatus = prefs[Keys.SYNC_STATUS]
        val syncStatus = SyncStatus.entries.firstOrNull { it.name == rawStatus }
            ?: SyncStatus.LOCAL_ONLY
        val rawRoles = prefs[Keys.ROLES].orEmpty()
            .mapNotNull { RemaRole.fromWire(it) }
            .ifEmpty { listOf(RemaRole.PLAYER) }

        PlayerProfileData(
            username = prefs[Keys.USERNAME].orEmpty(),
            displayName = prefs[Keys.DISPLAY_NAME].orEmpty(),
            avatarKey = ProfileValidation.sanitizeAvatarKey(
                prefs[Keys.AVATAR_KEY] ?: "mukwa_default"
            ),
            countryCode = prefs[Keys.COUNTRY_CODE].orEmpty(),
            preferredLanguage = ProfileValidation.sanitizeLanguageCode(
                prefs[Keys.PREFERRED_LANGUAGE] ?: "en"
            ),
            bio = prefs[Keys.BIO].orEmpty(),
            favouriteCategories = ProfileValidation.sanitizeCategories(
                prefs[Keys.FAVOURITE_CATEGORIES].orEmpty()
            ),
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            createdAtEpochMs = prefs[Keys.CREATED_AT_MS] ?: 0L,
            lastSyncedUid = prefs[Keys.LAST_SYNCED_UID]?.takeIf { it.isNotBlank() },
            syncStatus = syncStatus,
            roles = rawRoles
        )
    }

    suspend fun saveProfile(profile: PlayerProfileData) {
        context.remaProfileDataStore.edit { prefs ->
            prefs[Keys.USERNAME] = ProfileValidation.normalizeUsername(profile.username)
            prefs[Keys.DISPLAY_NAME] = profile.displayName.trim().take(48)
            prefs[Keys.AVATAR_KEY] = ProfileValidation.sanitizeAvatarKey(profile.avatarKey)
            prefs[Keys.COUNTRY_CODE] = profile.countryCode.trim().uppercase().take(2)
            prefs[Keys.PREFERRED_LANGUAGE] =
                ProfileValidation.sanitizeLanguageCode(profile.preferredLanguage)
            prefs[Keys.BIO] = profile.bio.trim().take(280)
            prefs[Keys.FAVOURITE_CATEGORIES] =
                ProfileValidation.sanitizeCategories(profile.favouriteCategories)
            prefs[Keys.ONBOARDING_COMPLETED] = profile.onboardingCompleted
            if (profile.createdAtEpochMs > 0L) {
                prefs[Keys.CREATED_AT_MS] = profile.createdAtEpochMs
            } else if ((prefs[Keys.CREATED_AT_MS] ?: 0L) == 0L) {
                prefs[Keys.CREATED_AT_MS] = System.currentTimeMillis()
            }
            if (profile.lastSyncedUid != null) {
                prefs[Keys.LAST_SYNCED_UID] = profile.lastSyncedUid
            }
            prefs[Keys.SYNC_STATUS] = profile.syncStatus.name
            prefs[Keys.ROLES] = profile.roles.map { it.name }.toSet()
        }
    }

    suspend fun markSyncStatus(status: SyncStatus, syncedUid: String? = null, roles: List<RemaRole>? = null) {
        context.remaProfileDataStore.edit { prefs ->
            prefs[Keys.SYNC_STATUS] = status.name
            if (syncedUid != null) {
                prefs[Keys.LAST_SYNCED_UID] = syncedUid
            }
            if (!roles.isNullOrEmpty()) {
                prefs[Keys.ROLES] = roles.map { it.name }.toSet()
            }
        }
    }

    suspend fun clearSessionMetadataOnSignOut() {
        // Preserves offline game progress and local preferences; clears cloud sync/role cache only.
        context.remaProfileDataStore.edit { prefs ->
            prefs[Keys.SYNC_STATUS] = SyncStatus.LOCAL_ONLY.name
            prefs.remove(Keys.LAST_SYNCED_UID)
            prefs[Keys.ROLES] = setOf(RemaRole.PLAYER.name)
        }
    }
}
