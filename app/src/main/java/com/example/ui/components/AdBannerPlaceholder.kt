package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ads.AdMobManager
import com.example.ui.theme.LocalNeumorphicColors
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

/**
 * Connected Google Mobile Ads (AdMob) Banner slot wrapped in Tactile Neumorphism.
 * Hosts a lifecycle-aware AdView with pause/resume/destroy cleanup and an accurate
 * status attribution strip while loading, offline, or inside Robolectric unit tests.
 */
@Composable
fun AdBannerPlaceholder(
    adsRemoved: Boolean = false,
    onRemoveAds: () -> Unit = {},
    modifier: Modifier = Modifier,
    labelText: String = stringResource(R.string.admob_brand)
) {
    val neu = LocalNeumorphicColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val adState by AdMobManager.state.collectAsStateWithLifecycle()
    var adLoaded by remember { mutableStateOf(false) }

    val badgeText = when {
        AdMobManager.isUsingSampleIds -> stringResource(R.string.ad_badge_test)
        adState.canRequestAds && adState.isInitialized -> stringResource(R.string.ad_badge_ready)
        else -> stringResource(R.string.ad_badge_offline)
    }
    val badgeColor = when {
        AdMobManager.isUsingSampleIds -> neu.amberGlow
        adState.canRequestAds && adState.isInitialized -> neu.emerald
        else -> neu.mutedInk
    }

    AnimatedVisibility(
        visible = !adsRemoved,
        enter = fadeIn(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        NeumorphicBox(
            isInset = true,
            cornerRadius = 14.dp,
            accentBorderColor = neu.darkShadow.copy(alpha = if (neu.isDark) 0.55f else 0.35f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ad_banner_placeholder")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Lifecycle-aware Google Mobile Ads Banner View (skipped in JVM Robolectric tests and until SDK initializes)
                if (!AdMobManager.isRobolectric && adState.canRequestAds && adState.isInitialized) {
                    val adView = remember(context, AdMobManager.BANNER_AD_UNIT_ID) {
                        AdView(context).apply {
                            setAdSize(AdSize.BANNER)
                            adUnitId = AdMobManager.BANNER_AD_UNIT_ID
                            adListener = object : AdListener() {
                                override fun onAdLoaded() {
                                    adLoaded = true
                                }

                                override fun onAdFailedToLoad(error: LoadAdError) {
                                    adLoaded = false
                                }
                            }
                            runCatching {
                                loadAd(AdRequest.Builder().build())
                            }.onFailure {
                                adLoaded = false
                            }
                        }
                    }

                    DisposableEffect(lifecycleOwner, adView) {
                        val observer = LifecycleEventObserver { _, event ->
                            when (event) {
                                Lifecycle.Event.ON_RESUME -> runCatching { adView.resume() }
                                Lifecycle.Event.ON_PAUSE -> runCatching { adView.pause() }
                                else -> Unit
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose {
                            lifecycleOwner.lifecycle.removeObserver(observer)
                            runCatching { adView.destroy() }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = if (adLoaded) 50.dp else 0.dp)
                            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxWidth(),
                            factory = { adView }
                        )
                    }
                }

                // Compact attribution strip (visible while loading, waiting for consent, offline, or test mode)
                if (!adLoaded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(neu.amberGlow.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = stringResource(R.string.admob_banner_cd),
                                tint = neu.amberGlow,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(neu.amberGlow.copy(alpha = 0.22f))
                                        .border(
                                            width = 0.6.dp,
                                            color = neu.amberGlow.copy(alpha = 0.65f),
                                            shape = RoundedCornerShape(4.dp)
                                        )
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.ad_tag),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.6.sp
                                        ),
                                        color = if (neu.isDark) neu.amberGlow else Color(0xFF8C5308)
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.admob_brand),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = neu.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = labelText,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = neu.mutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(badgeColor.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp
                                ),
                                color = badgeColor
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Rewarded Ad XP boost / support button for hub & menus.
 */
@Composable
fun WatchRewardXpCard(
    rewardXp: Int,
    isAdReady: Boolean,
    onWatchAd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(
        cornerRadius = 18.dp,
        elevation = 5.dp,
        accentBorderColor = neu.amberGlow.copy(alpha = 0.55f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("watch_reward_xp_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(neu.amberGlow.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayCircle,
                    contentDescription = stringResource(R.string.watch_reward_cd),
                    tint = neu.amberGlow,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.bonus_reward_xp_title, rewardXp),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = neu.ink
                )
                Text(
                    text = if (isAdReady) {
                        stringResource(R.string.bonus_reward_xp_ready)
                    } else {
                        stringResource(R.string.bonus_reward_xp_loading)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = neu.mutedInk
                )
            }
            NeumorphicButton(
                onClick = onWatchAd,
                cornerRadius = 13.dp,
                surfaceColor = neu.amberGlow,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("watch_reward_xp_button")
            ) {
                Text(
                    text = "+$rewardXp XP",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color(0xFF2B1B05),
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    }
}

/**
 * Transparent reactive AdMob monetization status card for Settings screens.
 * Free users see live AdMob status + an optional link to the Google Play Billing Royal Monthly pass.
 */
@Composable
fun AdMobStatusCard(
    adStatusText: String? = null,
    isPremium: Boolean = false,
    onOpenPremiumPaywall: () -> Unit = {},
    onWatchBonusXpAd: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    val liveAdState by AdMobManager.state.collectAsStateWithLifecycle()
    val resolvedStatus = adStatusText ?: liveAdState.statusText

    NeumorphicBox(
        cornerRadius = 20.dp,
        elevation = 6.dp,
        accentBorderColor = if (isPremium) neu.emerald.copy(alpha = 0.65f) else neu.amberGlow.copy(alpha = 0.55f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_admob_status_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background((if (isPremium) neu.emerald else neu.amberGlow).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Campaign,
                    contentDescription = stringResource(R.string.admob_brand),
                    tint = if (isPremium) neu.emerald else neu.amberGlow,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isPremium) {
                        stringResource(R.string.ad_free_royal_title)
                    } else {
                        stringResource(R.string.admob_brand)
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = neu.ink
                )
                Text(
                    text = if (isPremium) {
                        stringResource(R.string.ad_free_royal_desc)
                    } else {
                        stringResource(R.string.admob_status_desc, resolvedStatus)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = neu.mutedInk
                )
            }
            NeumorphicButton(
                onClick = if (isPremium) onOpenPremiumPaywall else onWatchBonusXpAd,
                cornerRadius = 14.dp,
                surfaceColor = if (isPremium) neu.emerald else neu.amberGlow,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("settings_watch_bonus_ad_button")
            ) {
                Text(
                    text = if (isPremium) stringResource(R.string.manage_label) else "+50 XP",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (isPremium) Color.White else Color(0xFF2B1B05),
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    }
}
