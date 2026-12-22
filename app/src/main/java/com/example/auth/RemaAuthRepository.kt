package com.example.auth

import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Extends existing Firebase Authentication (Google Sign-In preserved in GoogleAuthHelper.kt)
 * with Email/Password registration, login, email verification, password recovery,
 * ID token refresh, and secure sign-out.
 *
 * Resolves FirebaseAuth lazily so offline play and unit tests never fail when
 * FirebaseApp is unavailable. Never logs passwords, credentials, or ID tokens.
 */
class RemaAuthRepository(
    private val authProvider: () -> FirebaseAuth? = {
        runCatching { Firebase.auth }.getOrNull()
    }
) {
    internal val authInstance: FirebaseAuth?
        get() = authProvider()

    val currentUser: FirebaseUser?
        get() = authInstance?.currentUser

    private fun unavailableError(): AuthOperationResult.Failure =
        AuthOperationResult.Failure(
            MappedAuthError(
                AuthErrorKind.CONFIGURATION_ERROR,
                "Account services are unavailable right now. Offline games remain ready to play."
            )
        )

    suspend fun registerWithEmail(
        email: String,
        password: String,
        displayName: String? = null
    ): AuthOperationResult<FirebaseUser> {
        val cleanEmail = email.trim()
        val (emailOk, emailErr) = ProfileValidation.validateEmail(cleanEmail)
        if (!emailOk) {
            return AuthOperationResult.Failure(
                MappedAuthError(AuthErrorKind.INVALID_EMAIL, emailErr.orEmpty())
            )
        }
        val (pwOk, pwErr) = ProfileValidation.validatePasswordForRegistration(password)
        if (!pwOk) {
            return AuthOperationResult.Failure(
                MappedAuthError(AuthErrorKind.WEAK_PASSWORD, pwErr.orEmpty())
            )
        }
        val auth = authInstance ?: return unavailableError()
        return try {
            val result = auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user
                ?: return AuthOperationResult.Failure(AuthErrorMapper.mapCode(null))

            val cleanName = displayName?.trim()?.take(48)
            if (!cleanName.isNullOrBlank()) {
                try {
                    user.updateProfile(
                        UserProfileChangeRequest.Builder()
                            .setDisplayName(cleanName)
                            .build()
                    ).await()
                } catch (_: Exception) {
                    // Non-fatal; profile store still persists display name locally.
                }
            }
            try {
                user.sendEmailVerification().await()
            } catch (_: Exception) {
                // User can resend from the verification prompt if offline/throttled.
            }
            AuthOperationResult.Success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthOperationResult.Failure(AuthErrorMapper.map(e))
        }
    }

    suspend fun signInWithEmail(
        email: String,
        password: String
    ): AuthOperationResult<FirebaseUser> {
        val cleanEmail = email.trim()
        val (emailOk, emailErr) = ProfileValidation.validateEmail(cleanEmail)
        if (!emailOk) {
            return AuthOperationResult.Failure(
                MappedAuthError(AuthErrorKind.INVALID_EMAIL, emailErr.orEmpty())
            )
        }
        val (pwOk, pwErr) = ProfileValidation.validatePasswordForSignIn(password)
        if (!pwOk) {
            return AuthOperationResult.Failure(
                MappedAuthError(AuthErrorKind.INVALID_CREDENTIALS, pwErr.orEmpty())
            )
        }
        val auth = authInstance ?: return unavailableError()
        return try {
            val result = auth.signInWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user
                ?: return AuthOperationResult.Failure(AuthErrorMapper.mapCode(null))
            AuthOperationResult.Success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthOperationResult.Failure(AuthErrorMapper.map(e))
        }
    }

    suspend fun sendEmailVerification(): AuthOperationResult<Unit> {
        val auth = authInstance ?: return unavailableError()
        val user = auth.currentUser
            ?: return AuthOperationResult.Failure(
                MappedAuthError(AuthErrorKind.SESSION_EXPIRED, "Please sign in first.")
            )
        return try {
            user.sendEmailVerification().await()
            AuthOperationResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthOperationResult.Failure(AuthErrorMapper.map(e))
        }
    }

    suspend fun refreshCurrentUser(): AuthOperationResult<FirebaseUser> {
        val auth = authInstance ?: return unavailableError()
        val user = auth.currentUser
            ?: return AuthOperationResult.Failure(
                MappedAuthError(AuthErrorKind.SESSION_EXPIRED, "No active session found.")
            )
        return try {
            user.reload().await()
            AuthOperationResult.Success(auth.currentUser ?: user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthOperationResult.Failure(AuthErrorMapper.map(e))
        }
    }

    suspend fun sendPasswordReset(email: String): AuthOperationResult<Unit> {
        val cleanEmail = email.trim()
        val (emailOk, emailErr) = ProfileValidation.validateEmail(cleanEmail)
        if (!emailOk) {
            return AuthOperationResult.Failure(
                MappedAuthError(AuthErrorKind.INVALID_EMAIL, emailErr.orEmpty())
            )
        }
        val auth = authInstance ?: return unavailableError()
        return try {
            auth.sendPasswordResetEmail(cleanEmail).await()
            AuthOperationResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthOperationResult.Failure(AuthErrorMapper.map(e))
        }
    }

    suspend fun getVerifiedIdToken(forceRefresh: Boolean = false): String? {
        val user = authInstance?.currentUser ?: return null
        return try {
            user.getIdToken(forceRefresh).await()?.token
        } catch (_: Exception) {
            null
        }
    }

    suspend fun signOutSecurely(credentialManager: CredentialManager?) {
        withContext(NonCancellable) {
            try {
                credentialManager?.clearCredentialState(ClearCredentialStateRequest())
            } catch (_: Exception) {
                // Best-effort credential cache clearing.
            } finally {
                authInstance?.signOut()
            }
        }
    }
}
