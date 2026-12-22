package com.example

import com.example.auth.AuthErrorKind
import com.example.auth.AuthErrorMapper
import com.example.auth.PlayerProfileData
import com.example.auth.ProfileValidation
import com.example.auth.RemaRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3AuthAndProfileTest {

    @Test
    fun canonicalSixRemaRolesParseCorrectlyAndRejectLegacyContributor() {
        assertEquals(
            listOf(
                RemaRole.SUPER_ADMIN,
                RemaRole.ADMIN,
                RemaRole.GAME_CURATOR,
                RemaRole.CULTURAL_REVIEWER,
                RemaRole.MODERATOR,
                RemaRole.PLAYER
            ),
            RemaRole.entries
        )
        assertEquals(RemaRole.GAME_CURATOR, RemaRole.fromWire("game_curator"))
        assertEquals(RemaRole.CULTURAL_REVIEWER, RemaRole.fromWire(" CULTURAL_REVIEWER "))
        assertNull(RemaRole.fromWire("CONTRIBUTOR"))
        assertNull(RemaRole.fromWire("ROOT_GOD"))
        assertNull(RemaRole.fromWire(null))
    }

    @Test
    fun emailAndPasswordValidationMatchesSecurityPolicy() {
        assertTrue(ProfileValidation.validateEmail("player@example.com").first)
        assertFalse(ProfileValidation.validateEmail("not-an-email").first)
        assertFalse(ProfileValidation.validateEmail("   ").first)

        assertTrue(ProfileValidation.validatePasswordForSignIn("x").first)
        assertFalse(ProfileValidation.validatePasswordForSignIn("").first)

        assertTrue(ProfileValidation.validatePasswordForRegistration("Tsoro2026").first)
        assertFalse(ProfileValidation.validatePasswordForRegistration("short1").first)
        assertFalse(ProfileValidation.validatePasswordForRegistration("onlyletters").first)
        assertFalse(ProfileValidation.validatePasswordForRegistration("12345678").first)
    }

    @Test
    fun usernameValidationBlocksInvalidAndReservedHandles() {
        assertEquals("tsoro_champ", ProfileValidation.normalizeUsername("  Tsoro_Champ  "))
        assertTrue(ProfileValidation.validateUsername("tsoro_champ").first)
        assertFalse(ProfileValidation.validateUsername("").first)
        assertFalse(ProfileValidation.validateUsername("ab").first)
        assertFalse(ProfileValidation.validateUsername("bad-handle!").first)
        assertFalse(ProfileValidation.validateUsername("admin").first)
        assertFalse(ProfileValidation.validateUsername("rema_admin").first)
        assertFalse(ProfileValidation.validateUsername("tsoro").first)
    }

    @Test
    fun profileFieldSanitizersAndCompletionScoringWorkAccurately() {
        assertTrue(ProfileValidation.validateDisplayName("Kudzi").first)
        assertFalse(ProfileValidation.validateDisplayName("").first)
        assertFalse(ProfileValidation.validateDisplayName("a".repeat(49)).first)

        assertTrue(ProfileValidation.validateBio("Loves Shona board games.").first)
        assertFalse(ProfileValidation.validateBio("x".repeat(281)).first)

        assertEquals("mbira_thumb", ProfileValidation.sanitizeAvatarKey("mbira_thumb"))
        assertEquals("mukwa_default", ProfileValidation.sanitizeAvatarKey("unknown_avatar"))

        assertEquals("sn", ProfileValidation.sanitizeLanguageCode(" SN "))
        assertEquals("en", ProfileValidation.sanitizeLanguageCode("xx"))

        val categories = ProfileValidation.sanitizeCategories(
            listOf("mancala_counting", "invalid_slug", "alignment_mill", "stone_pebble", "strategy_board", "word_riddle", "memory_guessing", "rhythm_clapping")
        )
        assertEquals(6, categories.size)
        assertFalse("invalid_slug" in categories)

        val defaultSummary = ProfileValidation.computeCompletion(PlayerProfileData())
        assertEquals(16, defaultSummary.percent)
        assertFalse(defaultSummary.isComplete)

        val fullProfile = PlayerProfileData(
            username = "kudzi_zw",
            displayName = "Kudzi",
            avatarKey = "mbira_thumb",
            countryCode = "ZW",
            preferredLanguage = "sn",
            favouriteCategories = setOf("mancala_counting")
        )
        val fullSummary = ProfileValidation.computeCompletion(fullProfile)
        assertEquals(100, fullSummary.percent)
        assertTrue(fullSummary.isComplete)
        assertTrue(fullSummary.missingFields.isEmpty())
    }

    @Test
    fun authErrorMapperTranslatesFirebaseCodesWithoutExposingSecrets() {
        val cases = listOf(
            "ERROR_INVALID_CREDENTIAL" to AuthErrorKind.INVALID_CREDENTIALS,
            "ERROR_EMAIL_ALREADY_IN_USE" to AuthErrorKind.EMAIL_ALREADY_IN_USE,
            "ERROR_WEAK_PASSWORD" to AuthErrorKind.WEAK_PASSWORD,
            "ERROR_INVALID_EMAIL" to AuthErrorKind.INVALID_EMAIL,
            "ERROR_USER_TOKEN_EXPIRED" to AuthErrorKind.SESSION_EXPIRED,
            "ERROR_USER_DISABLED" to AuthErrorKind.ACCOUNT_DISABLED,
            "ERROR_TOO_MANY_REQUESTS" to AuthErrorKind.TOO_MANY_REQUESTS,
            "ERROR_NETWORK_REQUEST_FAILED" to AuthErrorKind.NETWORK_ERROR,
            "ERROR_OPERATION_NOT_ALLOWED" to AuthErrorKind.CONFIGURATION_ERROR
        )
        for ((code, expectedKind) in cases) {
            val mapped = AuthErrorMapper.mapCode(code)
            assertEquals("Expected $expectedKind for $code", expectedKind, mapped.kind)
            assertNotNull(mapped.userMessage)
            assertTrue(mapped.userMessage.isNotBlank())
        }
        val unknown = AuthErrorMapper.mapCode("SOME_NEW_ERROR")
        assertEquals(AuthErrorKind.UNKNOWN, unknown.kind)
    }
}
