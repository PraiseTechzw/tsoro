package com.example.billing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class BillingUiState(
    val isConnected: Boolean = false,
    val isBusy: Boolean = false,
    val isPremiumActive: Boolean = false,
    val isAutoRenewing: Boolean = false,
    val productId: String = BuildConfig.PREMIUM_SUB_PRODUCT_ID,
    val formattedPrice: String? = null,
    val billingPeriodLabel: String = "month",
    val statusText: String = "Connecting to Google Play...",
    val userMessage: String? = null,
    val isProductAvailable: Boolean = false
)

/**
 * Production Google Play Billing Library manager for the monthly Premium subscription.
 *
 * Subscription product ID: BuildConfig.PREMIUM_SUB_PRODUCT_ID ("tsoro_premium_monthly")
 * Entitlements are strictly derived from active Play Store purchases (zero fake free bypasses).
 */
object PlayBillingManager {

    const val PREMIUM_PRODUCT_ID: String = BuildConfig.PREMIUM_SUB_PRODUCT_ID

    private val _state = MutableStateFlow(BillingUiState())
    val state: StateFlow<BillingUiState> = _state.asStateFlow()

    private var billingClient: BillingClient? = null
    private var premiumProductDetails: ProductDetails? = null
    private var premiumOfferToken: String? = null
    private var onEntitlementChanged: ((Boolean) -> Unit)? = null

    private val isRobolectric: Boolean
        get() = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                handlePurchases(purchases.orEmpty(), userInitiated = true)
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _state.update {
                    it.copy(
                        isBusy = false,
                        userMessage = "Subscription cancelled — no charge was made."
                    )
                }
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                _state.update {
                    it.copy(
                        isBusy = false,
                        userMessage = "You already own Royal Premium! Restoring access..."
                    )
                }
                restorePurchases()
            }
            else -> {
                _state.update {
                    it.copy(
                        isBusy = false,
                        userMessage = billingResult.debugMessage.ifBlank {
                            "Google Play Billing could not complete the request."
                        }
                    )
                }
            }
        }
    }

    fun initialize(
        context: Context,
        persistedPremium: Boolean = false,
        onPremiumChanged: (Boolean) -> Unit
    ) {
        onEntitlementChanged = onPremiumChanged
        if (persistedPremium) {
            _state.update { it.copy(isPremiumActive = true) }
        }

        if (isRobolectric) {
            _state.update {
                it.copy(
                    isConnected = false,
                    isProductAvailable = false,
                    statusText = "Google Play Billing unavailable in test runner"
                )
            }
            return
        }

        if (billingClient != null) {
            if (billingClient?.isReady == true) {
                queryPremiumProduct()
                queryActiveSubscriptions(userInitiated = false)
            } else {
                startConnection()
            }
            return
        }

        val appContext = context.applicationContext
        runCatching {
            val client = BillingClient.newBuilder(appContext)
                .setListener(purchasesUpdatedListener)
                .enablePendingPurchases(
                    PendingPurchasesParams.newBuilder()
                        .enableOneTimeProducts()
                        .enablePrepaidPlans()
                        .build()
                )
                .build()
            billingClient = client
            startConnection()
        }.onFailure {
            _state.update {
                it.copy(
                    isConnected = false,
                    statusText = "Google Play Store not available on this device"
                )
            }
        }
    }

    private fun startConnection() {
        val client = billingClient ?: return
        _state.update { it.copy(statusText = "Connecting to Google Play...") }
        runCatching {
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        _state.update {
                            it.copy(
                                isConnected = true,
                                statusText = "Google Play Billing connected"
                            )
                        }
                        queryPremiumProduct()
                        queryActiveSubscriptions(userInitiated = false)
                    } else {
                        _state.update {
                            it.copy(
                                isConnected = false,
                                isProductAvailable = false,
                                statusText = "Play Store billing unavailable on this device"
                            )
                        }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _state.update {
                        it.copy(
                            isConnected = false,
                            statusText = "Disconnected from Google Play — tap Restore to reconnect"
                        )
                    }
                }
            })
        }
    }

    private fun queryPremiumProduct() {
        val client = billingClient ?: return
        val product = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(PREMIUM_PRODUCT_ID)
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(listOf(product))
            .build()

        runCatching {
            client.queryProductDetailsAsync(params) { billingResult, result ->
                if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
                    _state.update {
                        it.copy(
                            isProductAvailable = false,
                            statusText = "Plan details unavailable offline"
                        )
                    }
                    return@queryProductDetailsAsync
                }

                val details = result.productDetailsList.firstOrNull { it.productId == PREMIUM_PRODUCT_ID }
                if (details == null) {
                    premiumProductDetails = null
                    premiumOfferToken = null
                    _state.update {
                        it.copy(
                            isProductAvailable = false,
                            statusText = "Configure '$PREMIUM_PRODUCT_ID' in Google Play Console"
                        )
                    }
                    return@queryProductDetailsAsync
                }

                val offer = details.subscriptionOfferDetails?.firstOrNull()
                val phase = offer?.pricingPhases?.pricingPhaseList?.lastOrNull()
                premiumProductDetails = details
                premiumOfferToken = offer?.offerToken

                _state.update {
                    it.copy(
                        isProductAvailable = offer != null,
                        formattedPrice = phase?.formattedPrice,
                        billingPeriodLabel = formatPeriod(phase?.billingPeriod),
                        statusText = if (phase != null) {
                            "${phase.formattedPrice}/${formatPeriod(phase.billingPeriod)} via Google Play"
                        } else {
                            "Google Play subscription ready"
                        }
                    )
                }
            }
        }
    }

    fun launchMonthlySubscription(activity: Activity?) {
        if (activity == null || isRobolectric) {
            _state.update {
                it.copy(userMessage = "Open on a Google Play device to subscribe to Royal Premium.")
            }
            return
        }
        val client = billingClient
        if (client == null || !client.isReady) {
            startConnection()
            _state.update {
                it.copy(userMessage = "Connecting to Google Play Store — please try again in a moment.")
            }
            return
        }
        val details = premiumProductDetails
        val offerToken = premiumOfferToken
        if (details == null || offerToken.isNullOrBlank()) {
            queryPremiumProduct()
            _state.update {
                it.copy(
                    userMessage = "Subscription plan '$PREMIUM_PRODUCT_ID' is not live in Google Play Console yet."
                )
            }
            return
        }

        _state.update { it.copy(isBusy = true, userMessage = null) }
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()

        val result = client.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _state.update {
                it.copy(
                    isBusy = false,
                    userMessage = result.debugMessage.ifBlank { "Unable to launch Google Play checkout." }
                )
            }
        }
    }

    fun restorePurchases() {
        val client = billingClient
        if (isRobolectric || client == null) {
            _state.update {
                it.copy(userMessage = "Google Play Store is required to restore subscriptions.")
            }
            return
        }
        if (!client.isReady) {
            startConnection()
            _state.update {
                it.copy(userMessage = "Reconnecting to Google Play Store...")
            }
            return
        }
        _state.update { it.copy(isBusy = true, userMessage = null) }
        queryActiveSubscriptions(userInitiated = true)
    }

    /**
     * Silently re-checks active subscriptions (e.g., on Activity ON_RESUME after returning from Google Play).
     */
    fun refreshPurchases() {
        val client = billingClient ?: return
        if (isRobolectric) return
        if (client.isReady) {
            queryActiveSubscriptions(userInitiated = false)
        } else {
            startConnection()
        }
    }

    private fun queryActiveSubscriptions(userInitiated: Boolean) {
        val client = billingClient ?: return
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        runCatching {
            client.queryPurchasesAsync(params) { result, purchases ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    handlePurchases(purchases, userInitiated = userInitiated)
                } else {
                    _state.update {
                        it.copy(
                            isBusy = false,
                            userMessage = if (userInitiated) {
                                "Could not verify subscriptions with Google Play."
                            } else it.userMessage
                        )
                    }
                }
            }
        }
    }

    private fun handlePurchases(purchases: List<Purchase>, userInitiated: Boolean) {
        val activePurchase = purchases.firstOrNull { purchase ->
            PREMIUM_PRODUCT_ID in purchase.products &&
                purchase.purchaseState == Purchase.PurchaseState.PURCHASED
        }
        val pendingPurchase = purchases.firstOrNull { purchase ->
            PREMIUM_PRODUCT_ID in purchase.products &&
                purchase.purchaseState == Purchase.PurchaseState.PENDING
        }

        if (activePurchase != null) {
            if (!activePurchase.isAcknowledged) {
                val ackParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(activePurchase.purchaseToken)
                    .build()
                billingClient?.acknowledgePurchase(ackParams) { ackResult ->
                    if (ackResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        grantPremiumEntitlement(activePurchase.isAutoRenewing, userInitiated)
                    } else {
                        _state.update {
                            it.copy(
                                isBusy = false,
                                userMessage = "Purchase received — retrying confirmation with Google Play."
                            )
                        }
                    }
                }
            } else {
                grantPremiumEntitlement(activePurchase.isAutoRenewing, userInitiated)
            }
        } else if (pendingPurchase != null) {
            _state.update {
                it.copy(
                    isBusy = false,
                    userMessage = "Your payment is pending in Google Play. Benefits unlock once confirmed."
                )
            }
        } else {
            val wasPremium = _state.value.isPremiumActive
            _state.update {
                it.copy(
                    isBusy = false,
                    isPremiumActive = false,
                    isAutoRenewing = false,
                    userMessage = if (userInitiated) {
                        "No active Royal Premium subscription found on this Google account."
                    } else it.userMessage
                )
            }
            if (wasPremium) {
                onEntitlementChanged?.invoke(false)
            }
        }
    }

    private fun grantPremiumEntitlement(autoRenewing: Boolean, userInitiated: Boolean) {
        _state.update {
            it.copy(
                isBusy = false,
                isPremiumActive = true,
                isAutoRenewing = autoRenewing,
                statusText = if (autoRenewing) "Royal Premium Active (Auto-renews)" else "Royal Premium Active",
                userMessage = if (userInitiated) {
                    "Welcome to Royal Premium! Level 20, Ad-Free play & all 20 stages unlocked!"
                } else it.userMessage
            )
        }
        onEntitlementChanged?.invoke(true)
    }

    fun openManageSubscriptions(context: Context) {
        val uri = Uri.parse(
            "https://play.google.com/store/account/subscriptions?sku=$PREMIUM_PRODUCT_ID&package=${context.packageName}"
        )
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun clearMessage() {
        _state.update { it.copy(userMessage = null) }
    }

    private fun formatPeriod(isoPeriod: String?): String = when (isoPeriod) {
        "P1M" -> "month"
        "P1Y" -> "year"
        "P1W" -> "week"
        "P3M" -> "3 months"
        else -> "month"
    }
}
