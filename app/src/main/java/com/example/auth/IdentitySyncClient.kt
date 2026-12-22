package com.example.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Clean HTTP boundary connecting verified Firebase ID tokens to the Rema
 * PostgreSQL-backed identity service (`/v1/auth/sync`, `/v1/me`, `/v1/me/profile`,
 * `/v1/profiles/username-availability`).
 *
 * Security:
 *   - Sends ONLY the verified Firebase ID token via Authorization: Bearer <token>.
 *   - Never sends client-claimed roles or UIDs in request bodies.
 *   - Never logs authorization headers or tokens.
 *   - Gracefully reports unconfigured/offline states so local play is never blocked.
 */
data class SyncedBackendIdentity(
    val userId: String,
    val roles: List<RemaRole>,
    val username: String?,
    val displayName: String?,
    val avatarKey: String?,
    val countryCode: String?,
    val preferredLanguage: String?,
    val bio: String?,
    val favouriteCategories: Set<String>,
    val onboardingCompleted: Boolean
)

sealed interface BackendSyncResult<out T> {
    data class Success<T>(val data: T) : BackendSyncResult<T>
    data object NotConfigured : BackendSyncResult<Nothing>
    data class Error(val statusCode: Int, val code: String, val message: String) : BackendSyncResult<Nothing>
}

class IdentitySyncClient(
    private val baseUrlProvider: () -> String? = { null },
    private val connectTimeoutMs: Int = 6_000,
    private val readTimeoutMs: Int = 6_000
) {
    private fun normalizedBaseUrl(): String? =
        baseUrlProvider()?.trim()?.trimEnd('/')?.takeIf { it.startsWith("https://") || it.startsWith("http://") }

    suspend fun syncAuthenticatedIdentity(idToken: String): BackendSyncResult<SyncedBackendIdentity> {
        val base = normalizedBaseUrl() ?: return BackendSyncResult.NotConfigured
        return performJsonRequest(
            method = "POST",
            url = "$base/v1/auth/sync",
            idToken = idToken,
            body = JSONObject()
        ) { json -> parseIdentityPayload(json) }
    }

    suspend fun checkUsernameAvailability(
        username: String,
        idToken: String? = null
    ): BackendSyncResult<Boolean> {
        val base = normalizedBaseUrl() ?: return BackendSyncResult.NotConfigured
        val encoded = withContext(Dispatchers.IO) { URLEncoder.encode(username, "UTF-8") }
        return performJsonRequest(
            method = "GET",
            url = "$base/v1/profiles/username-availability?username=$encoded",
            idToken = idToken,
            body = null
        ) { json -> json.optBoolean("available", false) }
    }

    suspend fun updateProfile(
        idToken: String,
        profile: PlayerProfileData
    ): BackendSyncResult<SyncedBackendIdentity> {
        val base = normalizedBaseUrl() ?: return BackendSyncResult.NotConfigured
        val payload = JSONObject().apply {
            if (profile.username.isNotBlank()) put("username", profile.username)
            if (profile.displayName.isNotBlank()) put("displayName", profile.displayName)
            put("avatarKey", profile.avatarKey)
            put("countryCode", profile.countryCode.ifBlank { JSONObject.NULL })
            put("preferredLanguage", profile.preferredLanguage)
            put("bio", profile.bio.ifBlank { JSONObject.NULL })
            put("favouriteCategories", JSONArray(profile.favouriteCategories.toList()))
            put("onboardingCompleted", profile.onboardingCompleted)
        }
        return performJsonRequest(
            method = "PATCH",
            url = "$base/v1/me/profile",
            idToken = idToken,
            body = payload
        ) { json ->
            val p = json.optJSONObject("profile") ?: JSONObject()
            SyncedBackendIdentity(
                userId = p.optString("userId"),
                roles = emptyList(),
                username = p.optString("username").takeIf { it.isNotBlank() },
                displayName = p.optString("displayName").takeIf { it.isNotBlank() },
                avatarKey = p.optString("avatarKey").takeIf { it.isNotBlank() },
                countryCode = p.optString("countryCode").takeIf { it.isNotBlank() && it != "null" },
                preferredLanguage = p.optString("preferredLanguage").takeIf { it.isNotBlank() },
                bio = p.optString("bio").takeIf { it.isNotBlank() && it != "null" },
                favouriteCategories = parseStringSet(p.optJSONArray("favouriteCategories")),
                onboardingCompleted = p.optBoolean("onboardingCompleted", false)
            )
        }
    }

    private suspend fun <T> performJsonRequest(
        method: String,
        url: String,
        idToken: String?,
        body: JSONObject?,
        parser: (JSONObject) -> T
    ): BackendSyncResult<T> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("Accept", "application/json")
                if (!idToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $idToken")
                }
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    outputStream.use { out ->
                        out.write(body.toString().toByteArray(Charsets.UTF_8))
                    }
                }
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use(BufferedReader::readText) }.orEmpty()
            val json = if (raw.isNotBlank()) JSONObject(raw) else JSONObject()

            if (code in 200..299) {
                BackendSyncResult.Success(parser(json))
            } else {
                BackendSyncResult.Error(
                    statusCode = code,
                    code = json.optString("error", "HTTP_$code"),
                    message = json.optString("message", "Request failed with status $code.")
                )
            }
        } catch (_: Exception) {
            BackendSyncResult.Error(
                statusCode = 0,
                code = "NETWORK_ERROR",
                message = "Unable to reach Rema backend right now. Changes are saved locally."
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun parseIdentityPayload(json: JSONObject): SyncedBackendIdentity {
        val userObj = json.optJSONObject("user") ?: JSONObject()
        val profileObj = json.optJSONObject("profile") ?: JSONObject()
        val rolesArray = json.optJSONArray("roles") ?: JSONArray()
        val parsedRoles = buildList {
            for (i in 0 until rolesArray.length()) {
                RemaRole.fromWire(rolesArray.optString(i))?.let { add(it) }
            }
        }.ifEmpty { listOf(RemaRole.PLAYER) }

        return SyncedBackendIdentity(
            userId = userObj.optString("id"),
            roles = parsedRoles,
            username = profileObj.optString("username").takeIf { it.isNotBlank() },
            displayName = profileObj.optString("displayName").takeIf { it.isNotBlank() },
            avatarKey = profileObj.optString("avatarKey").takeIf { it.isNotBlank() },
            countryCode = profileObj.optString("countryCode").takeIf { it.isNotBlank() && it != "null" },
            preferredLanguage = profileObj.optString("preferredLanguage").takeIf { it.isNotBlank() },
            bio = profileObj.optString("bio").takeIf { it.isNotBlank() && it != "null" },
            favouriteCategories = parseStringSet(profileObj.optJSONArray("favouriteCategories")),
            onboardingCompleted = profileObj.optBoolean("onboardingCompleted", false)
        )
    }

    private fun parseStringSet(array: JSONArray?): Set<String> {
        if (array == null) return emptySet()
        return buildSet {
            for (i in 0 until array.length()) {
                val value = array.optString(i).trim()
                if (value.isNotEmpty()) add(value)
            }
        }
    }
}
