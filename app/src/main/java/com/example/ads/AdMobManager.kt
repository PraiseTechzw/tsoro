package com.example.ads

import android.app.Activity
import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

data class AdProviderState(
    val isInitialized: Boolean = false,
    val isRewardedReady: Boolean = false,
    val isRewardedLoading: Boolean = false,
    val isInterstitialReady: Boolean = false,
    val isPrivacyOptionsRequired: Boolean = false,
    val canRequestAds: Boolean = false,
    val adsShownCount: Int = 0,
    val rewardedCompletedCount: Int = 0,
    val statusText: String = "Connecting to AdMob..."
)

/**
 * Centralized Google Mobile Ads (AdMob) + User Messaging Platform (UMP) consent provider.
 * Ad Unit IDs are injected from BuildConfig (via AI Studio Secrets / env vars) and safely
 * default to Google's official sample IDs when unset in development builds.
 */
object AdMobManager {

    private const val SAMPLE_PUBLISHER_ID = "3940256099942544"

    val BANNER_AD_UNIT_ID: String = BuildConfig.ADMOB_BANNER_ID
    val REWARDED_AD_UNIT_ID: String = BuildConfig.ADMOB_REWARDED_ID
    val INTERSTITIAL_AD_UNIT_ID: String = BuildConfig.ADMOB_INTERSTITIAL_ID

    val isUsingSampleIds: Boolean
        get() = BANNER_AD_UNIT_ID.contains(SAMPLE_PUBLISHER_ID) ||
            REWARDED_AD_UNIT_ID.contains(SAMPLE_PUBLISHER_ID) ||
            INTERSTITIAL_AD_UNIT_ID.contains(SAMPLE_PUBLISHER_ID)

    /** Show an interstitial only once every N completed matches (never mid-game or on launch). */
    const val INTERSTITIAL_MATCH_INTERVAL = 3

    private val _state = MutableStateFlow(AdProviderState())
    val state: StateFlow<AdProviderState> = _state.asStateFlow()

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var rewardedAd: RewardedAd? = null
    private var interstitialAd: InterstitialAd? = null
    private val mobileAdsInitStarted = AtomicBoolean(false)
    private var consentFlowStarted = false
    private var matchesSinceInterstitial = 0

    val isRobolectric: Boolean
        get() = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    /**
     * Runs Google UMP consent check first on real devices, then initializes MobileAds
     * as soon as consent allows ad requests (or immediately when cached consent exists).
     */
    fun gatherConsentAndInitialize(activity: Activity) {
        val appContext = activity.applicationContext

        if (isRobolectric) {
            _state.update {
                it.copy(
                    isInitialized = true,
                    isRewardedReady = true,
                    canRequestAds = true,
                    statusText = "AdMob Ready"
                )
            }
            return
        }

        if (consentFlowStarted) return
        consentFlowStarted = true

        runCatching {
            val params = ConsentRequestParameters.Builder().build()
            val consentInfo = UserMessagingPlatform.getConsentInformation(appContext)

            // Initialize right away if a prior session already granted consent.
            if (consentInfo.canRequestAds()) {
                initializeMobileAds(appContext)
            }

            consentInfo.requestConsentInfoUpdate(
                activity,
                params,
                {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                        updatePrivacyOptionsFlag(consentInfo)
                        if (consentInfo.canRequestAds()) {
                            initializeMobileAds(appContext)
                        } else {
                            _state.update {
                                it.copy(
                                    canRequestAds = false,
                                    statusText = "Consent required for personalized ads"
                                )
                            }
                        }
                    }
                },
                { formError ->
                    // On offline / UMP lookup failure, allow retry on a future foreground resume
                    consentFlowStarted = false
                    updatePrivacyOptionsFlag(consentInfo)
                    if (consentInfo.canRequestAds()) {
                        initializeMobileAds(appContext)
                    } else {
                        com.example.diagnostics.ProductionDiagnostics.recordWarning(
                            "AdMob",
                            "UMP consent update failed offline: ${formError.message}"
                        )
                        _state.update {
                            it.copy(
                                statusText = "Offline · AdMob waits for network"
                            )
                        }
                    }
                }
            )
        }.onFailure { err ->
            consentFlowStarted = false
            com.example.diagnostics.ProductionDiagnostics.recordWarning(
                "AdMob",
                "UMP consent flow threw exception",
                err
            )
            _state.update {
                it.copy(
                    isInitialized = false,
                    statusText = "Offline · AdMob waits for network"
                )
            }
        }
    }

    /**
     * Shows the Google UMP privacy options form so EEA/UK users can update ad consent anytime.
     */
    fun showPrivacyOptionsForm(
        activity: Activity,
        onComplete: (String?) -> Unit = {}
    ) {
        if (isRobolectric) {
            onComplete(null)
            return
        }
        runCatching {
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
                val consentInfo = UserMessagingPlatform.getConsentInformation(activity.applicationContext)
                updatePrivacyOptionsFlag(consentInfo)
                if (consentInfo.canRequestAds()) {
                    initializeMobileAds(activity.applicationContext)
                }
                onComplete(formError?.message)
            }
        }.onFailure {
            onComplete("Privacy options unavailable right now.")
        }
    }

    /** Kept for direct context callers / unit tests when no Activity is available. */
    fun initialize(context: Context) {
        if (context is Activity) {
            gatherConsentAndInitialize(context)
        } else {
            initializeMobileAds(context.applicationContext)
        }
    }

    private fun updatePrivacyOptionsFlag(consentInfo: ConsentInformation) {
        val required = consentInfo.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        _state.update {
            it.copy(
                isPrivacyOptionsRequired = required,
                canRequestAds = consentInfo.canRequestAds()
            )
        }
    }

    private fun initializeMobileAds(appContext: Context) {
        if (isRobolectric) {
            _state.update {
                it.copy(
                    isInitialized = true,
                    isRewardedReady = true,
                    canRequestAds = true,
                    statusText = "AdMob Ready"
                )
            }
            return
        }
        if (mobileAdsInitStarted.getAndSet(true)) return

        ioScope.launch {
            try {
                MobileAds.initialize(appContext) {
                    _state.update {
                        it.copy(
                            isInitialized = true,
                            canRequestAds = true,
                            statusText = if (isUsingSampleIds) "AdMob Ready (Test IDs)" else "AdMob Live"
                        )
                    }
                    mainScope.launch {
                        preloadRewarded(appContext)
                        preloadInterstitial(appContext)
                    }
                }
            } catch (_: Throwable) {
                mobileAdsInitStarted.set(false)
                _state.update {
                    it.copy(
                        isInitialized = false,
                        statusText = "Offline · AdMob waits for network"
                    )
                }
            }
        }
    }

    fun preloadRewarded(context: Context) {
        if (isRobolectric) {
            _state.update { it.copy(isRewardedReady = true, isRewardedLoading = false) }
            return
        }
        if (!_state.value.canRequestAds || rewardedAd != null || _state.value.isRewardedLoading) return

        val appContext = context.applicationContext
        _state.update { it.copy(isRewardedLoading = true) }
        try {
            RewardedAd.load(
                appContext,
                REWARDED_AD_UNIT_ID,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        rewardedAd = ad
                        _state.update {
                            it.copy(
                                isRewardedReady = true,
                                isRewardedLoading = false,
                                statusText = if (isUsingSampleIds) "Rewarded Ready (Test IDs)" else "Rewarded Ad Ready"
                            )
                        }
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        rewardedAd = null
                        _state.update {
                            it.copy(
                                isRewardedReady = false,
                                isRewardedLoading = false,
                                statusText = "Rewarded Ad unavailable offline"
                            )
                        }
                    }
                }
            )
        } catch (_: Throwable) {
            _state.update { it.copy(isRewardedReady = false, isRewardedLoading = false) }
        }
    }

    fun preloadInterstitial(context: Context) {
        if (isRobolectric || !_state.value.canRequestAds || interstitialAd != null) return
        val appContext = context.applicationContext
        try {
            InterstitialAd.load(
                appContext,
                INTERSTITIAL_AD_UNIT_ID,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        interstitialAd = ad
                        _state.update { it.copy(isInterstitialReady = true) }
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        interstitialAd = null
                        _state.update { it.copy(isInterstitialReady = false) }
                    }
                }
            )
        } catch (_: Throwable) {
            _state.update { it.copy(isInterstitialReady = false) }
        }
    }

    /**
     * Shows a real AdMob Rewarded Ad when available.
     * In offline/unfilled situations, invokes [onUnavailable].
     */
    fun showRewardedAd(
        activity: Activity?,
        onRewardEarned: () -> Unit,
        onUnavailable: () -> Unit = {},
        onDismissed: () -> Unit = {}
    ) {
        if (isRobolectric) {
            _state.update {
                it.copy(
                    adsShownCount = it.adsShownCount + 1,
                    rewardedCompletedCount = it.rewardedCompletedCount + 1
                )
            }
            onRewardEarned()
            onDismissed()
            return
        }

        val ad = rewardedAd
        if (activity == null || ad == null) {
            if (activity != null) preloadRewarded(activity)
            onUnavailable()
            return
        }

        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                _state.update { it.copy(adsShownCount = it.adsShownCount + 1) }
            }

            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                _state.update { it.copy(isRewardedReady = false) }
                preloadRewarded(activity)
                if (earned) {
                    onRewardEarned()
                }
                onDismissed()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                rewardedAd = null
                _state.update { it.copy(isRewardedReady = false) }
                preloadRewarded(activity)
                onUnavailable()
            }
        }

        ad.show(activity) {
            earned = true
            _state.update { it.copy(rewardedCompletedCount = it.rewardedCompletedCount + 1) }
        }
    }

    /**
     * Frequency-capped post-match interstitial (shown every [INTERSTITIAL_MATCH_INTERVAL] matches).
     * Never fires mid-game, on app launch, or when ads are removed.
     */
    fun maybeShowInterstitialAfterMatch(activity: Activity?, adsRemoved: Boolean) {
        if (adsRemoved || isRobolectric || activity == null || !_state.value.canRequestAds) return
        matchesSinceInterstitial++
        if (matchesSinceInterstitial < INTERSTITIAL_MATCH_INTERVAL) return

        val ad = interstitialAd
        if (ad == null) {
            preloadInterstitial(activity)
            return
        }

        matchesSinceInterstitial = 0
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                _state.update { it.copy(adsShownCount = it.adsShownCount + 1) }
            }

            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                _state.update { it.copy(isInterstitialReady = false) }
                preloadInterstitial(activity)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                interstitialAd = null
                _state.update { it.copy(isInterstitialReady = false) }
                preloadInterstitial(activity)
            }
        }
        ad.show(activity)
    }

    fun resetMatchesCounterForTests() {
        matchesSinceInterstitial = 0
    }
}
