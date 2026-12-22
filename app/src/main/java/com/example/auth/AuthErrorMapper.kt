package com.example.auth

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException

/**
 * Translates Firebase Auth & network exceptions into clear, accessible user guidance.
 * Never logs or echoes raw credentials, passwords, or ID tokens.
 */
object AuthErrorMapper {

    fun mapCode(errorCode: String?, fallbackMessage: String? = null): MappedAuthError {
        return when (errorCode?.uppercase()) {
            "ERROR_INVALID_EMAIL" -> MappedAuthError(
                AuthErrorKind.INVALID_EMAIL,
                "That email address doesn't look right. Please check and try again."
            )
            "ERROR_WRONG_PASSWORD",
            "ERROR_INVALID_CREDENTIAL",
            "ERROR_INVALID_LOGIN_CREDENTIALS",
            "ERROR_USER_NOT_FOUND" -> MappedAuthError(
                AuthErrorKind.INVALID_CREDENTIALS,
                "Email or password is incorrect. Double-check your details or reset your password."
            )
            "ERROR_EMAIL_ALREADY_IN_USE",
            "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" -> MappedAuthError(
                AuthErrorKind.EMAIL_ALREADY_IN_USE,
                "An account already exists with this email. Try signing in or using Google Sign-In."
            )
            "ERROR_WEAK_PASSWORD" -> MappedAuthError(
                AuthErrorKind.WEAK_PASSWORD,
                "Choose a stronger password with at least 8 characters including letters and numbers."
            )
            "ERROR_USER_TOKEN_EXPIRED",
            "ERROR_INVALID_USER_TOKEN",
            "ERROR_REQUIRES_RECENT_LOGIN" -> MappedAuthError(
                AuthErrorKind.SESSION_EXPIRED,
                "Your session expired. Please sign in again to continue."
            )
            "ERROR_USER_DISABLED" -> MappedAuthError(
                AuthErrorKind.ACCOUNT_DISABLED,
                "This account has been disabled. Contact support for assistance."
            )
            "ERROR_TOO_MANY_REQUESTS" -> MappedAuthError(
                AuthErrorKind.TOO_MANY_REQUESTS,
                "Too many attempts right now. Please wait a moment and try again."
            )
            "ERROR_NETWORK_REQUEST_FAILED" -> MappedAuthError(
                AuthErrorKind.NETWORK_ERROR,
                "No internet connection detected. Check your network and try again — offline games still work."
            )
            "ERROR_OPERATION_NOT_ALLOWED" -> MappedAuthError(
                AuthErrorKind.CONFIGURATION_ERROR,
                "Email/password sign-in isn't enabled yet for this Firebase project. Please use Google Sign-In."
            )
            else -> MappedAuthError(
                AuthErrorKind.UNKNOWN,
                fallbackMessage?.takeIf { it.isNotBlank() }
                    ?: "Authentication failed. Please try again."
            )
        }
    }

    fun map(error: Throwable): MappedAuthError {
        return when (error) {
            is FirebaseAuthWeakPasswordException -> mapCode("ERROR_WEAK_PASSWORD")
            is FirebaseAuthInvalidCredentialsException -> mapCode(error.errorCode)
            is FirebaseAuthUserCollisionException -> mapCode("ERROR_EMAIL_ALREADY_IN_USE")
            is FirebaseAuthInvalidUserException -> mapCode(error.errorCode)
            is FirebaseAuthException -> mapCode(error.errorCode, error.localizedMessage)
            is FirebaseTooManyRequestsException -> mapCode("ERROR_TOO_MANY_REQUESTS")
            is FirebaseNetworkException -> mapCode("ERROR_NETWORK_REQUEST_FAILED")
            else -> {
                val msg = error.message?.lowercase().orEmpty()
                if ("network" in msg || "timeout" in msg || "unable to resolve host" in msg) {
                    mapCode("ERROR_NETWORK_REQUEST_FAILED")
                } else {
                    mapCode(null, "Something went wrong while signing in. Please try again.")
                }
            }
        }
    }
}
