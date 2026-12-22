package com.example.auth

import android.app.Application
import androidx.credentials.CredentialManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.online.authStateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RemaAccountUiState(
    val authMode: AuthMode = AuthMode.SIGN_IN,
    val isSignedIn: Boolean = false,
    val firebaseUid: String? = null,
    val email: String? = null,
    val emailVerified: Boolean = false,
    val isPasswordProvider: Boolean = false,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val profile: PlayerProfileData = PlayerProfileData(),
    val usernameCheck: UsernameCheckResult? = null,
    val completion: ProfileCompletionSummary = ProfileValidation.computeCompletion(PlayerProfileData()),
    val onboardingStep: Int = 0
)

/**
 * Unified Phase 3 ViewModel managing Firebase Authentication state, email/password
 * flows, offline-first profile persistence, username validation, optional onboarding,
 * and idempotent backend identity synchronization when a backend URL is configured.
 */
class RemaAuthViewModel(
    application: Application,
    private val authRepo: RemaAuthRepository,
    private val profileStore: RemaProfileStore,
    private val syncClient: IdentitySyncClient
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        authRepo = RemaAuthRepository(),
        profileStore = RemaProfileStore(application),
        syncClient = IdentitySyncClient()
    )

    private val _uiState = MutableStateFlow(RemaAccountUiState())
    val uiState: StateFlow<RemaAccountUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            profileStore.profileFlow.collect { saved ->
                _uiState.update { current ->
                    current.copy(
                        profile = saved,
                        completion = ProfileValidation.computeCompletion(saved)
                    )
                }
            }
        }
        val firebaseAuth = authRepo.authInstance
        if (firebaseAuth != null) {
            viewModelScope.launch {
                firebaseAuth.authStateFlow().collect { user ->
                    val isPassword = user?.providerData?.any { it.providerId == "password" } == true
                    _uiState.update { current ->
                        current.copy(
                            isSignedIn = user != null,
                            firebaseUid = user?.uid,
                            email = user?.email,
                            emailVerified = user?.isEmailVerified == true,
                            isPasswordProvider = isPassword,
                            authMode = when {
                                user != null && isPassword && !user.isEmailVerified -> AuthMode.VERIFY_EMAIL
                                else -> current.authMode
                            }
                        )
                    }
                    if (user != null) {
                        syncIdentityWithBackend()
                    }
                }
            }
        }
    }

    fun setAuthMode(mode: AuthMode) {
        _uiState.update { it.copy(authMode = mode, errorMessage = null, statusMessage = null) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    fun registerWithEmail(
        email: String,
        password: String,
        displayName: String,
        onRegistered: (needsVerification: Boolean) -> Unit = {}
    ) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
        viewModelScope.launch {
            when (val res = authRepo.registerWithEmail(email, password, displayName)) {
                is AuthOperationResult.Success -> {
                    val user = res.value
                    val current = _uiState.value.profile
                    if (displayName.isNotBlank() && current.displayName.isBlank()) {
                        profileStore.saveProfile(current.copy(displayName = displayName.trim()))
                    }
                    val needsVerify = !user.isEmailVerified
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            authMode = if (needsVerify) AuthMode.VERIFY_EMAIL else AuthMode.SIGN_IN,
                            statusMessage = if (needsVerify) {
                                "Account created. We sent a verification link to ${user.email}."
                            } else {
                                "Account created successfully."
                            }
                        )
                    }
                    onRegistered(needsVerify)
                }
                is AuthOperationResult.Failure -> {
                    _uiState.update {
                        it.copy(isBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun signInWithEmail(
        email: String,
        password: String,
        onSignedIn: (needsVerification: Boolean) -> Unit = {}
    ) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
        viewModelScope.launch {
            when (val res = authRepo.signInWithEmail(email, password)) {
                is AuthOperationResult.Success -> {
                    val user = res.value
                    val needsVerify = !user.isEmailVerified
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            authMode = if (needsVerify) AuthMode.VERIFY_EMAIL else AuthMode.SIGN_IN,
                            statusMessage = if (needsVerify) {
                                "Please verify your email address to unlock synced online features."
                            } else {
                                "Welcome back!"
                            }
                        )
                    }
                    onSignedIn(needsVerify)
                }
                is AuthOperationResult.Failure -> {
                    _uiState.update {
                        it.copy(isBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun resendVerificationEmail() {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
        viewModelScope.launch {
            when (val res = authRepo.sendEmailVerification()) {
                is AuthOperationResult.Success -> _uiState.update {
                    it.copy(isBusy = false, statusMessage = "Verification email sent. Check your inbox or spam folder.")
                }
                is AuthOperationResult.Failure -> _uiState.update {
                    it.copy(isBusy = false, errorMessage = res.error.userMessage)
                }
            }
        }
    }

    fun refreshEmailVerification(onVerified: () -> Unit = {}) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
        viewModelScope.launch {
            when (val res = authRepo.refreshCurrentUser()) {
                is AuthOperationResult.Success -> {
                    val verified = res.value.isEmailVerified
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            emailVerified = verified,
                            statusMessage = if (verified) {
                                "Email verified! Your account is ready."
                            } else {
                                "Not verified yet. Open the link in your inbox, then tap Refresh."
                            }
                        )
                    }
                    if (verified) {
                        syncIdentityWithBackend(forceTokenRefresh = true)
                        onVerified()
                    }
                }
                is AuthOperationResult.Failure -> _uiState.update {
                    it.copy(isBusy = false, errorMessage = res.error.userMessage)
                }
            }
        }
    }

    fun sendPasswordReset(email: String) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
        viewModelScope.launch {
            when (val res = authRepo.sendPasswordReset(email)) {
                is AuthOperationResult.Success -> _uiState.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = "If an account exists for that email, a password reset link is on its way."
                    )
                }
                is AuthOperationResult.Failure -> _uiState.update {
                    it.copy(isBusy = false, errorMessage = res.error.userMessage)
                }
            }
        }
    }

    fun checkUsername(rawUsername: String) {
        val normalized = ProfileValidation.normalizeUsername(rawUsername)
        val (valid, reason) = ProfileValidation.validateUsername(normalized)
        if (!valid) {
            _uiState.update {
                it.copy(
                    usernameCheck = UsernameCheckResult(
                        username = normalized,
                        valid = false,
                        available = false,
                        message = reason
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            val token = authRepo.getVerifiedIdToken(forceRefresh = false)
            when (val res = syncClient.checkUsernameAvailability(normalized, token)) {
                is BackendSyncResult.Success -> _uiState.update {
                    it.copy(
                        usernameCheck = UsernameCheckResult(
                            username = normalized,
                            valid = true,
                            available = res.data,
                            message = if (res.data) "@$normalized is available" else "@$normalized is already taken"
                        )
                    )
                }
                BackendSyncResult.NotConfigured -> _uiState.update {
                    it.copy(
                        usernameCheck = UsernameCheckResult(
                            username = normalized,
                            valid = true,
                            available = null,
                            message = "Valid format · cloud uniqueness verified when backend sync connects"
                        )
                    )
                }
                is BackendSyncResult.Error -> _uiState.update {
                    it.copy(
                        usernameCheck = UsernameCheckResult(
                            username = normalized,
                            valid = true,
                            available = null,
                            message = "Valid format · unable to check server right now"
                        )
                    )
                }
            }
        }
    }

    fun saveProfile(
        draft: PlayerProfileData,
        markOnboardingComplete: Boolean = false,
        onSaved: () -> Unit = {}
    ) {
        val normalizedUsername = ProfileValidation.normalizeUsername(draft.username)
        if (normalizedUsername.isNotEmpty()) {
            val (uOk, uErr) = ProfileValidation.validateUsername(normalizedUsername)
            if (!uOk) {
                _uiState.update { it.copy(errorMessage = uErr) }
                return
            }
        }
        if (draft.displayName.isNotBlank()) {
            val (dOk, dErr) = ProfileValidation.validateDisplayName(draft.displayName)
            if (!dOk) {
                _uiState.update { it.copy(errorMessage = dErr) }
                return
            }
        }
        val (bOk, bErr) = ProfileValidation.validateBio(draft.bio)
        if (!bOk) {
            _uiState.update { it.copy(errorMessage = bErr) }
            return
        }

        val updated = draft.copy(
            username = normalizedUsername,
            displayName = draft.displayName.trim(),
            avatarKey = ProfileValidation.sanitizeAvatarKey(draft.avatarKey),
            preferredLanguage = ProfileValidation.sanitizeLanguageCode(draft.preferredLanguage),
            favouriteCategories = ProfileValidation.sanitizeCategories(draft.favouriteCategories),
            onboardingCompleted = draft.onboardingCompleted || markOnboardingComplete,
            syncStatus = if (_uiState.value.isSignedIn) SyncStatus.PENDING_SYNC else SyncStatus.LOCAL_ONLY
        )

        _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
        viewModelScope.launch {
            profileStore.saveProfile(updated)
            if (_uiState.value.isSignedIn) {
                val token = authRepo.getVerifiedIdToken(forceRefresh = false)
                if (token != null) {
                    when (val sync = syncClient.updateProfile(token, updated)) {
                        is BackendSyncResult.Success -> {
                            profileStore.markSyncStatus(SyncStatus.SYNCED, _uiState.value.firebaseUid)
                            _uiState.update {
                                it.copy(isBusy = false, statusMessage = "Profile saved and synced.")
                            }
                        }
                        BackendSyncResult.NotConfigured -> {
                            profileStore.markSyncStatus(SyncStatus.PENDING_SYNC)
                            _uiState.update {
                                it.copy(isBusy = false, statusMessage = "Profile saved locally. Ready to sync when backend is live.")
                            }
                        }
                        is BackendSyncResult.Error -> {
                            val status = if (sync.statusCode == 0) SyncStatus.OFFLINE_QUEUED else SyncStatus.PENDING_SYNC
                            profileStore.markSyncStatus(status)
                            _uiState.update {
                                it.copy(
                                    isBusy = false,
                                    errorMessage = if (sync.statusCode == 409) sync.message else null,
                                    statusMessage = if (sync.statusCode == 409) null else "Saved locally. Sync will retry when online."
                                )
                            }
                        }
                    }
                } else {
                    _uiState.update {
                        it.copy(isBusy = false, statusMessage = "Profile saved locally.")
                    }
                }
            } else {
                _uiState.update {
                    it.copy(isBusy = false, statusMessage = "Profile saved on this device.")
                }
            }
            onSaved()
        }
    }

    fun syncIdentityWithBackend(forceTokenRefresh: Boolean = false) {
        if (!_uiState.value.isSignedIn) return
        viewModelScope.launch {
            val token = authRepo.getVerifiedIdToken(forceRefresh = forceTokenRefresh) ?: return@launch
            profileStore.markSyncStatus(SyncStatus.SYNCING)
            val result = syncClient.syncAuthenticatedIdentity(token)
            val effective = if (result is BackendSyncResult.Error && result.statusCode == 401 && !forceTokenRefresh) {
                val refreshedToken = authRepo.getVerifiedIdToken(forceRefresh = true) ?: return@launch
                syncClient.syncAuthenticatedIdentity(refreshedToken)
            } else {
                result
            }
            when (effective) {
                is BackendSyncResult.Success -> {
                    val data = effective.data
                    val local = _uiState.value.profile
                    profileStore.saveProfile(
                        local.copy(
                            username = local.username.ifBlank { data.username.orEmpty() },
                            displayName = local.displayName.ifBlank { data.displayName.orEmpty() },
                            avatarKey = if (local.avatarKey == "mukwa_default" && !data.avatarKey.isNullOrBlank()) {
                                data.avatarKey
                            } else local.avatarKey,
                            countryCode = local.countryCode.ifBlank { data.countryCode.orEmpty() },
                            preferredLanguage = if (local.preferredLanguage == "en" && !data.preferredLanguage.isNullOrBlank()) {
                                data.preferredLanguage
                            } else local.preferredLanguage,
                            bio = local.bio.ifBlank { data.bio.orEmpty() },
                            favouriteCategories = local.favouriteCategories.ifEmpty { data.favouriteCategories },
                            onboardingCompleted = local.onboardingCompleted || data.onboardingCompleted,
                            lastSyncedUid = _uiState.value.firebaseUid,
                            syncStatus = SyncStatus.SYNCED,
                            roles = data.roles
                        )
                    )
                }
                BackendSyncResult.NotConfigured -> {
                    profileStore.markSyncStatus(SyncStatus.PENDING_SYNC)
                }
                is BackendSyncResult.Error -> {
                    profileStore.markSyncStatus(
                        if (effective.statusCode == 0) SyncStatus.OFFLINE_QUEUED else SyncStatus.PENDING_SYNC
                    )
                }
            }
        }
    }

    fun signOut(credentialManager: CredentialManager?, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            authRepo.signOutSecurely(credentialManager)
            profileStore.clearSessionMetadataOnSignOut()
            _uiState.update {
                it.copy(
                    authMode = AuthMode.SIGN_IN,
                    statusMessage = "Signed out safely. Your offline game progress is preserved.",
                    errorMessage = null
                )
            }
            onDone()
        }
    }

    fun setOnboardingStep(step: Int) {
        _uiState.update { it.copy(onboardingStep = step.coerceIn(0, 6)) }
    }
}
