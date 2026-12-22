package com.example.auth

/**
 * Canonical Phase 3 Rema Digital Games identity, RBAC & player profile models.
 * Mirrors the PostgreSQL schema and OpenAPI 3.1 contract in packages/contracts/openapi.yaml.
 */
enum class RemaRole(val label: String) {
    SUPER_ADMIN("Super Admin"),
    ADMIN("Admin"),
    GAME_CURATOR("Game Curator"),
    CULTURAL_REVIEWER("Cultural Reviewer"),
    MODERATOR("Moderator"),
    PLAYER("Player");

    companion object {
        fun fromWire(value: String?): RemaRole? =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) }
    }
}

enum class AuthMode {
    SIGN_IN,
    REGISTER,
    FORGOT_PASSWORD,
    VERIFY_EMAIL
}

enum class AuthErrorKind {
    INVALID_CREDENTIALS,
    EMAIL_ALREADY_IN_USE,
    WEAK_PASSWORD,
    INVALID_EMAIL,
    EMAIL_NOT_VERIFIED,
    SESSION_EXPIRED,
    TOO_MANY_REQUESTS,
    NETWORK_ERROR,
    CANCELLED,
    ACCOUNT_DISABLED,
    CONFIGURATION_ERROR,
    UNKNOWN
}

data class MappedAuthError(
    val kind: AuthErrorKind,
    val userMessage: String
)

sealed interface AuthOperationResult<out T> {
    data class Success<T>(val value: T) : AuthOperationResult<T>
    data class Failure(val error: MappedAuthError) : AuthOperationResult<Nothing>
}

enum class SyncStatus {
    LOCAL_ONLY,
    SYNCING,
    SYNCED,
    PENDING_SYNC,
    OFFLINE_QUEUED
}

data class RemaAvatarOption(
    val key: String,
    val label: String,
    val subtitle: String,
    val accentHex: Long
)

data class RemaCountryOption(
    val code: String,
    val name: String
)

data class RemaLanguageOption(
    val code: String,
    val name: String,
    val nativeName: String
)

data class RemaCategoryOption(
    val slug: String,
    val label: String
)

object RemaCatalogOptions {
    val avatars: List<RemaAvatarOption> = listOf(
        RemaAvatarOption("mukwa_default", "Mukwa Crest", "Classic carved wood", 0xFFB87333),
        RemaAvatarOption("soapstone_owl", "Soapstone Owl", "Wisdom & foresight", 0xFF5D9C8B),
        RemaAvatarOption("mbira_thumb", "Mbira Key", "Rhythm & heritage", 0xFFD99A3B),
        RemaAvatarOption("baobab_crown", "Baobab Crown", "Endurance & community", 0xFF4F7C54),
        RemaAvatarOption("savanna_lion", "Savanna Lion", "Bold tactician", 0xFFC25B3A),
        RemaAvatarOption("granite_eagle", "Granite Eagle", "Sharp vision", 0xFF6B7B8C),
        RemaAvatarOption("terracotta_pot", "Terracotta", "Earth & craft", 0xFFA44A3F),
        RemaAvatarOption("river_pebble", "River Pebble", "Smooth & calm", 0xFF3E8E7E)
    )

    val countries: List<RemaCountryOption> = listOf(
        RemaCountryOption("ZW", "Zimbabwe"),
        RemaCountryOption("ZA", "South Africa"),
        RemaCountryOption("BW", "Botswana"),
        RemaCountryOption("ZM", "Zambia"),
        RemaCountryOption("MZ", "Mozambique"),
        RemaCountryOption("KE", "Kenya"),
        RemaCountryOption("NG", "Nigeria"),
        RemaCountryOption("GH", "Ghana"),
        RemaCountryOption("GB", "United Kingdom"),
        RemaCountryOption("US", "United States"),
        RemaCountryOption("CA", "Canada"),
        RemaCountryOption("AU", "Australia")
    )

    val languages: List<RemaLanguageOption> = listOf(
        RemaLanguageOption("en", "English", "English"),
        RemaLanguageOption("sn", "Shona", "ChiShona"),
        RemaLanguageOption("nd", "Northern Ndebele", "IsiNdebele")
    )

    val categories: List<RemaCategoryOption> = listOf(
        RemaCategoryOption("strategy_board", "Strategy & Board"),
        RemaCategoryOption("mancala_counting", "Mancala & Counting"),
        RemaCategoryOption("alignment_mill", "Alignment & Mill"),
        RemaCategoryOption("draughts_capture", "Draughts & Capture"),
        RemaCategoryOption("stone_pebble", "Stone & Pebble"),
        RemaCategoryOption("chasing_running", "Chasing & Running"),
        RemaCategoryOption("rhythm_clapping", "Rhythm & Clapping"),
        RemaCategoryOption("singing_circle", "Singing & Circle"),
        RemaCategoryOption("word_riddle", "Word & Riddle"),
        RemaCategoryOption("memory_guessing", "Memory & Guessing"),
        RemaCategoryOption("dexterity_skill", "Dexterity & Skill"),
        RemaCategoryOption("roleplay_social", "Roleplay & Social"),
        RemaCategoryOption("educational_numeric", "Educational & Numeric"),
        RemaCategoryOption("international_adapted", "International & Adapted")
    )
}

data class PlayerProfileData(
    val username: String = "",
    val displayName: String = "",
    val avatarKey: String = "mukwa_default",
    val countryCode: String = "",
    val preferredLanguage: String = "en",
    val bio: String = "",
    val favouriteCategories: Set<String> = emptySet(),
    val onboardingCompleted: Boolean = false,
    val createdAtEpochMs: Long = 0L,
    val lastSyncedUid: String? = null,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
    val roles: List<RemaRole> = listOf(RemaRole.PLAYER)
)

data class ProfileCompletionSummary(
    val percent: Int,
    val isComplete: Boolean,
    val missingFields: List<String>
)

data class UsernameCheckResult(
    val username: String,
    val valid: Boolean,
    val available: Boolean?,
    val message: String?
)

object ProfileValidation {
    private val usernameRegex = Regex("^[a-z0-9_]{3,24}$")
    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val reservedUsernames = setOf(
        "admin", "administrator", "superadmin", "super_admin",
        "moderator", "curator", "reviewer", "rema", "rema_admin",
        "tsoro", "tsoro_admin", "support", "system", "official", "security", "help"
    )
    private val validAvatarKeys = RemaCatalogOptions.avatars.map { it.key }.toSet()
    private val validLanguages = RemaCatalogOptions.languages.map { it.code }.toSet()
    private val validCategories = RemaCatalogOptions.categories.map { it.slug }.toSet()

    fun normalizeUsername(raw: String): String = raw.trim().lowercase()

    fun validateUsername(raw: String): Pair<Boolean, String?> {
        val normalized = normalizeUsername(raw)
        return when {
            normalized.isEmpty() -> false to "Username is required."
            !usernameRegex.matches(normalized) ->
                false to "Use 3–24 lowercase letters, numbers, or underscores."
            normalized in reservedUsernames ->
                false to "This username is reserved. Please pick another."
            else -> true to null
        }
    }

    fun validateEmail(raw: String): Pair<Boolean, String?> {
        val email = raw.trim()
        return if (emailRegex.matches(email)) true to null
        else false to "Please enter a valid email address."
    }

    fun validatePasswordForSignIn(raw: String): Pair<Boolean, String?> {
        return if (raw.isNotEmpty()) true to null
        else false to "Please enter your password."
    }

    fun validatePasswordForRegistration(raw: String): Pair<Boolean, String?> {
        return when {
            raw.length < 8 -> false to "Password must be at least 8 characters."
            raw.none { it.isLetter() } || raw.none { it.isDigit() } ->
                false to "Include at least one letter and one number."
            else -> true to null
        }
    }

    fun validateDisplayName(raw: String): Pair<Boolean, String?> {
        val trimmed = raw.trim()
        return when {
            trimmed.isEmpty() -> false to "Display name is required."
            trimmed.length > 48 -> false to "Display name must be 48 characters or fewer."
            else -> true to null
        }
    }

    fun validateBio(raw: String): Pair<Boolean, String?> {
        return if (raw.trim().length <= 280) true to null
        else false to "Bio must be 280 characters or fewer."
    }

    fun sanitizeAvatarKey(raw: String): String =
        if (raw in validAvatarKeys) raw else "mukwa_default"

    fun sanitizeLanguageCode(raw: String): String {
        val code = raw.trim().lowercase()
        return if (code in validLanguages) code else "en"
    }

    fun sanitizeCategories(raw: Collection<String>): Set<String> =
        raw.map { it.trim() }.filter { it in validCategories }.take(6).toSet()

    fun computeCompletion(profile: PlayerProfileData): ProfileCompletionSummary {
        val checks = listOf(
            "username" to (profile.username.isNotBlank() && !profile.username.startsWith("rema_")),
            "displayName" to profile.displayName.isNotBlank(),
            "countryCode" to profile.countryCode.isNotBlank(),
            "preferredLanguage" to profile.preferredLanguage.isNotBlank(),
            "avatarKey" to (profile.avatarKey.isNotBlank() && profile.avatarKey != "mukwa_default"),
            "favouriteCategories" to profile.favouriteCategories.isNotEmpty()
        )
        val completed = checks.count { it.second }
        val missing = checks.filterNot { it.second }.map { it.first }
        val percent = ((completed * 100f) / checks.size).toInt()
        return ProfileCompletionSummary(
            percent = percent,
            isComplete = missing.isEmpty(),
            missingFields = missing
        )
    }
}
