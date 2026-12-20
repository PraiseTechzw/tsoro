package com.example.billing

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.theme.LocalNeumorphicColors

private val RoyalGold = Color(0xFFD99A2B)
private val RoyalGoldDeep = Color(0xFF9C6610)
private val RoyalInk = Color(0xFF281904)

/**
 * High-value Tactile Neumorphic monthly subscription card for Hub & Settings.
 */
@Composable
fun RoyalPremiumBannerCard(
    isPremium: Boolean,
    formattedPrice: String?,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    val accent = if (isPremium) neu.emerald else RoyalGold

    NeumorphicBox(
        cornerRadius = 22.dp,
        elevation = 8.dp,
        accentBorderColor = accent.copy(alpha = 0.72f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("royal_premium_banner_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        if (isPremium) {
                            listOf(
                                neu.emerald.copy(alpha = 0.16f),
                                RoyalGold.copy(alpha = 0.12f)
                            )
                        } else {
                            listOf(
                                RoyalGold.copy(alpha = 0.18f),
                                neu.terracotta.copy(alpha = 0.12f)
                            )
                        }
                    )
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(RoyalGold, RoyalGoldDeep)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = "Royal Monthly Pass",
                        tint = RoyalInk,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (isPremium) "Royal Monthly · ACTIVE" else "Royal Monthly Pass",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = neu.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isPremium) {
                            "Level 20+ Monarch · 100% Ad-Free · 1.5× XP"
                        } else {
                            "Start at Level 20 · No Ads · All 20 Stages & Skins"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = neu.mutedInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                NeumorphicButton(
                    onClick = onOpenPaywall,
                    cornerRadius = 14.dp,
                    surfaceColor = if (isPremium) neu.emerald else RoyalGold,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("open_premium_button")
                ) {
                    Text(
                        text = when {
                            isPremium -> "Manage"
                            !formattedPrice.isNullOrBlank() -> formattedPrice
                            else -> "Upgrade"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (isPremium) Color.White else RoyalInk,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
    }
}

/**
 * Full-detail Google Play Billing Monthly Subscription dialog.
 * No fake bypass — strictly delegates purchases and restores to PlayBillingManager.
 */
@Composable
fun PremiumPaywallDialog(
    isPremium: Boolean,
    billingState: BillingUiState,
    onSubscribe: () -> Unit,
    onRestore: () -> Unit,
    onManageSubscription: () -> Unit,
    onDismiss: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    val context = LocalContext.current
    val scroll = rememberScrollState()
    var legalDialogType by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        NeumorphicBox(
            cornerRadius = 26.dp,
            elevation = 14.dp,
            accentBorderColor = RoyalGold.copy(alpha = 0.8f),
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .testTag("premium_paywall_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(RoyalGold, RoyalGoldDeep))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = "Royal Monthly",
                            tint = RoyalInk,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Royal Monthly Pass",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = neu.ink
                        )
                        Text(
                            text = "Great Zimbabwe Monarch Edition",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (neu.isDark) RoyalGold else RoyalGoldDeep,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("premium_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = neu.mutedInk
                        )
                    }
                }

                // Highlight callout
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(RoyalGold.copy(alpha = 0.16f))
                        .border(1.dp, RoyalGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (neu.isDark) RoyalGold else RoyalGoldDeep,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Jump straight to Level 20 (“Great Zimbabwe Monarch”) the moment your subscription activates.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = neu.ink
                        )
                    }
                }

                // Perks list
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PremiumPerkRow(
                        icon = Icons.Rounded.WorkspacePremium,
                        title = "Start at Level 20 + Crown Badge",
                        subtitle = "Instant Monarch crest in Hub, Profile & Weekly League"
                    )
                    PremiumPerkRow(
                        icon = Icons.Rounded.Block,
                        title = "100% Ad-Free Experience",
                        subtitle = "Removes all banners & interstitials across all 4 games"
                    )
                    PremiumPerkRow(
                        icon = Icons.Rounded.LockOpen,
                        title = "All 20 Adaptive Stages Unlocked",
                        subtitle = "Play any stage in Tsoro, Draft, Yematatu & Yemutwelve"
                    )
                    PremiumPerkRow(
                        icon = Icons.Rounded.Palette,
                        title = "All Stone Skins & 3-Stone Feast",
                        subtitle = "River Jade, Tiger's Eye, Obsidian & Feast mode included"
                    )
                    PremiumPerkRow(
                        icon = Icons.Rounded.Bolt,
                        title = "1.5× Match XP · Free Undos · Instant 2×",
                        subtitle = "Claim double rewards and undo moves with zero ads"
                    )
                }

                // Live Play Billing status / pricing line
                val priceLine = when {
                    isPremium -> "Active Google Play monthly subscription."
                    !billingState.formattedPrice.isNullOrBlank() -> "${billingState.formattedPrice} · Cancel anytime in Google Play"
                    !billingState.isConnected && billingState.isBusy -> "Checking Google Play Store pricing..."
                    else -> "Monthly auto-renewing Google Play subscription · Cancel anytime"
                }
                Text(
                    text = priceLine,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isPremium) neu.emerald else neu.mutedInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                billingState.userMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = neu.terracotta,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (isPremium) {
                    NeumorphicButton(
                        onClick = onManageSubscription,
                        cornerRadius = 16.dp,
                        surfaceColor = neu.emerald,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("premium_manage_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Manage in Google Play",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White
                            )
                        }
                    }
                } else {
                    NeumorphicButton(
                        onClick = onSubscribe,
                        cornerRadius = 16.dp,
                        surfaceColor = RoyalGold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("premium_subscribe_button")
                    ) {
                        val cta = if (!billingState.formattedPrice.isNullOrBlank()) {
                            "Subscribe · ${billingState.formattedPrice}"
                        } else {
                            "Subscribe Monthly"
                        }
                        Text(
                            text = if (billingState.isBusy) "Opening Google Play..." else cta,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = RoyalInk
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onRestore,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("premium_restore_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Restore,
                            contentDescription = null,
                            tint = neu.ink,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(5.dp))
                        Text(
                            text = "Restore Purchases",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = neu.ink
                        )
                    }
                    Text(
                        text = "Billed via Google Play",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = neu.mutedInk
                    )
                }

                Text(
                    text = "Subscription renews monthly unless canceled at least 24 hours before the end of the billing period in Google Play Subscriptions.",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                    color = neu.mutedInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { legalDialogType = "privacy" },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("premium_privacy_button")
                    ) {
                        Text(
                            text = stringResource(R.string.privacy_policy_label),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = TextDecoration.Underline
                            ),
                            color = neu.mutedInk
                        )
                    }
                    Text("·", color = neu.mutedInk, style = MaterialTheme.typography.labelSmall)
                    TextButton(
                        onClick = { legalDialogType = "terms" },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("premium_terms_button")
                    ) {
                        Text(
                            text = stringResource(R.string.terms_of_service_label),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = TextDecoration.Underline
                            ),
                            color = neu.mutedInk
                        )
                    }
                }
            }
        }
    }

    legalDialogType?.let { type ->
        val isPrivacy = type == "privacy"
        val title = stringResource(if (isPrivacy) R.string.privacy_dialog_title else R.string.terms_dialog_title)
        val body = stringResource(if (isPrivacy) R.string.privacy_dialog_body else R.string.terms_dialog_body)
        val externalLabel = stringResource(if (isPrivacy) R.string.open_google_privacy else R.string.open_play_terms)
        val externalUrl = if (isPrivacy) {
            "https://policies.google.com/privacy"
        } else {
            "https://play.google.com/store/account/subscriptions"
        }

        Dialog(onDismissRequest = { legalDialogType = null }) {
            NeumorphicBox(cornerRadius = 22.dp, elevation = 12.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = neu.ink
                    )
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = neu.mutedInk
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(externalUrl)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                text = externalLabel,
                                color = neu.emerald,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Spacer(modifier = Modifier.size(6.dp))
                        NeumorphicButton(
                            onClick = { legalDialogType = null },
                            cornerRadius = 12.dp,
                            surfaceColor = RoyalGold,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.close_label),
                                color = RoyalInk,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PremiumPerkRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val neu = LocalNeumorphicColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(neu.surface.copy(alpha = if (neu.isDark) 0.5f else 0.72f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(RoyalGold.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (neu.isDark) RoyalGold else RoyalGoldDeep,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = neu.ink
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = neu.mutedInk
            )
        }
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = neu.emerald,
            modifier = Modifier.size(18.dp)
        )
    }
}
