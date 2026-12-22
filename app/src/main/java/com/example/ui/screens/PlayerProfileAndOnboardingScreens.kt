package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.auth.PlayerProfileData
import com.example.auth.ProfileValidation
import com.example.auth.RemaAccountUiState
import com.example.auth.RemaAvatarOption
import com.example.auth.RemaCatalogOptions
import com.example.auth.SyncStatus
import com.example.core.components.ArenaBackdrop
import com.example.core.components.TsoroCrestLogo
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.theme.LocalNeumorphicColors
import com.example.ui.theme.TsoroRadius
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full Rema Digital Games Player Profile & Account Management screen.
 * Works offline-first and never blocks players from launching games.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemaProfileScreen(
    state: RemaAccountUiState,
    onCheckUsername: (String) -> Unit,
    onSaveProfile: (PlayerProfileData) -> Unit,
    onOpenSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onResendVerification: () -> Unit,
    onRefreshVerification: () -> Unit,
    onOpenProfileOnboarding: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val neu = LocalNeumorphicColors.current
    var draft by remember(
        state.profile.username,
        state.profile.displayName,
        state.profile.avatarKey,
        state.profile.countryCode,
        state.profile.preferredLanguage,
        state.profile.bio,
        state.profile.favouriteCategories
    ) { mutableStateOf(state.profile) }

    val selectedAvatar = RemaCatalogOptions.avatars.firstOrNull { it.key == draft.avatarKey }
        ?: RemaCatalogOptions.avatars.first()
    val createdDateLabel = remember(state.profile.createdAtEpochMs) {
        if (state.profile.createdAtEpochMs > 0L) {
            SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(state.profile.createdAtEpochMs))
        } else {
            "Local profile"
        }
    }

    ArenaBackdrop(
        drawableRes = R.drawable.img_arena_sand,
        darkScrimAlpha = 0.66f,
        lightScrimAlpha = 0.16f
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    NeumorphicButton(
                        onClick = onBack,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("profile_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = neu.ink
                        )
                    }
                    Text(
                        text = "Rema Profile",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = neu.ink
                    )
                    NeumorphicButton(
                        onClick = onOpenProfileOnboarding,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("profile_guided_setup_button")
                    ) {
                        Text(
                            text = "Wizard",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = neu.emerald,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Identity summary card
                    NeumorphicBox(cornerRadius = 24.dp, elevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(CircleShape)
                                        .background(Color(selectedAvatar.accentHex).copy(alpha = 0.22f))
                                        .border(2.dp, Color(selectedAvatar.accentHex), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = (draft.displayName.ifBlank { selectedAvatar.label })
                                            .take(2)
                                            .uppercase(),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = Color(selectedAvatar.accentHex)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = draft.displayName.ifBlank { "Rema Player" },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = neu.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (draft.username.isNotBlank()) "@${draft.username}" else "No username chosen yet",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = neu.mutedInk
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        RoleChip(state.profile.roles.firstOrNull()?.label ?: "Player")
                                        SyncStatusChip(state.profile.syncStatus)
                                    }
                                }
                            }

                            // Completion bar
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        text = "Profile completion",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = neu.mutedInk
                                    )
                                    Text(
                                        text = "${state.completion.percent}%",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = neu.emerald
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { state.completion.percent / 100f },
                                    color = neu.emerald,
                                    trackColor = neu.recessedSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape)
                                )
                            }

                            // Account status row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (state.isSignedIn) state.email ?: "Signed in" else "Playing offline",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = neu.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Member since: $createdDateLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = neu.mutedInk
                                    )
                                }
                                if (state.isSignedIn) {
                                    NeumorphicButton(
                                        onClick = onSignOut,
                                        cornerRadius = 12.dp,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("profile_sign_out_button")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = neu.danger, modifier = Modifier.size(16.dp))
                                            Text("Sign Out", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = neu.danger)
                                        }
                                    }
                                } else {
                                    NeumorphicButton(
                                        onClick = onOpenSignIn,
                                        cornerRadius = 12.dp,
                                        surfaceColor = neu.emerald,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("profile_sign_in_button")
                                    ) {
                                        Text(
                                            text = "Sign In",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        )
                                    }
                                }
                            }

                            if (state.isSignedIn && state.isPasswordProvider && !state.emailVerified) {
                                NeumorphicBox(
                                    isInset = true,
                                    cornerRadius = 14.dp,
                                    accentBorderColor = neu.amberGlow.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.MarkEmailUnread, contentDescription = null, tint = neu.amberGlow, modifier = Modifier.size(20.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Email not verified", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = neu.ink)
                                            Text("Verify your email to sync across devices.", style = MaterialTheme.typography.labelSmall, color = neu.mutedInk)
                                        }
                                        TextButton(onClick = onResendVerification, modifier = Modifier.height(48.dp)) {
                                            Text("Resend", color = neu.terracotta)
                                        }
                                        TextButton(onClick = onRefreshVerification, modifier = Modifier.height(48.dp)) {
                                            Text("Check", color = neu.emerald)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.statusMessage != null) {
                        Text(
                            text = state.statusMessage,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = neu.emerald,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                    if (state.errorMessage != null) {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = neu.danger,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }

                    // Edit details
                    NeumorphicBox(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionTitle(Icons.Rounded.Edit, "Identity Details")
                            OutlinedTextField(
                                value = draft.displayName,
                                onValueChange = { if (it.length <= 48) draft = draft.copy(displayName = it) },
                                label = { Text("Display Name") },
                                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = neu.emerald) },
                                singleLine = true,
                                shape = RoundedCornerShape(TsoroRadius.input),
                                colors = profileFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_display_name_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                OutlinedTextField(
                                    value = draft.username,
                                    onValueChange = {
                                        val clean = ProfileValidation.normalizeUsername(it).take(24)
                                        draft = draft.copy(username = clean)
                                    },
                                    label = { Text("Username") },
                                    leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null, tint = neu.terracotta) },
                                    supportingText = {
                                        val check = state.usernameCheck
                                        val msg = if (check != null && check.username == draft.username) check.message else "3–24 lowercase letters, digits, or _"
                                        Text(
                                            text = msg.orEmpty(),
                                            color = when {
                                                check == null || check.username != draft.username -> neu.mutedInk
                                                check.available == true -> neu.emerald
                                                check.available == false -> neu.danger
                                                else -> neu.amberGlow
                                            }
                                        )
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(TsoroRadius.input),
                                    colors = profileFieldColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("profile_username_input")
                                )
                                NeumorphicButton(
                                    onClick = { onCheckUsername(draft.username) },
                                    cornerRadius = 14.dp,
                                    modifier = Modifier
                                        .padding(top = 8.dp)
                                        .height(48.dp)
                                        .testTag("profile_check_username_button")
                                ) {
                                    Text(
                                        text = "Check",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = neu.ink,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = draft.bio,
                                onValueChange = { if (it.length <= 280) draft = draft.copy(bio = it) },
                                label = { Text("Bio (optional)") },
                                supportingText = { Text("${draft.bio.length}/280") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(TsoroRadius.input),
                                colors = profileFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_bio_input")
                            )
                        }
                    }

                    // Avatar picker
                    NeumorphicBox(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionTitle(Icons.Rounded.AccountCircle, "Choose Avatar")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RemaCatalogOptions.avatars.forEach { option ->
                                    AvatarChip(
                                        option = option,
                                        selected = draft.avatarKey == option.key,
                                        onClick = { draft = draft.copy(avatarKey = option.key) }
                                    )
                                }
                            }
                        }
                    }

                    // Country & Language
                    NeumorphicBox(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionTitle(Icons.Rounded.Public, "Country")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RemaCatalogOptions.countries.forEach { country ->
                                    val selected = draft.countryCode == country.code
                                    FilterChip(
                                        selected = selected,
                                        onClick = { draft = draft.copy(countryCode = country.code) },
                                        label = { Text(country.name) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = neu.emerald.copy(alpha = 0.2f),
                                            selectedLabelColor = neu.emerald
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            SectionTitle(Icons.Rounded.Language, "Preferred Language")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RemaCatalogOptions.languages.forEach { lang ->
                                    val selected = draft.preferredLanguage == lang.code
                                    FilterChip(
                                        selected = selected,
                                        onClick = { draft = draft.copy(preferredLanguage = lang.code) },
                                        label = { Text("${lang.name} (${lang.nativeName})") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = neu.terracotta.copy(alpha = 0.2f),
                                            selectedLabelColor = neu.terracotta
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Favourite categories
                    NeumorphicBox(cornerRadius = 22.dp, elevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Favourite Categories (${draft.favouriteCategories.size}/6)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = neu.ink
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RemaCatalogOptions.categories.forEach { cat ->
                                    val selected = cat.slug in draft.favouriteCategories
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            val next = if (selected) {
                                                draft.favouriteCategories - cat.slug
                                            } else if (draft.favouriteCategories.size < 6) {
                                                draft.favouriteCategories + cat.slug
                                            } else draft.favouriteCategories
                                            draft = draft.copy(favouriteCategories = next)
                                        },
                                        label = { Text(cat.label) }
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                NeumorphicButton(
                    onClick = { onSaveProfile(draft) },
                    cornerRadius = 18.dp,
                    surfaceColor = neu.emerald,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("profile_save_button")
                ) {
                    Text(
                        text = if (state.isBusy) "Saving…" else "Save Profile",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }
    }
}

/**
 * Welcoming 7-step optional Rema Digital Games onboarding flow:
 * 1. Welcome  2. Display Name & Username  3. Country  4. Language
 * 5. Avatar   6. Favourite Categories     7. Review & Enter Hub
 * Every optional step can be skipped without blocking game access.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemaProfileOnboardingScreen(
    state: RemaAccountUiState,
    onStepChange: (Int) -> Unit,
    onCheckUsername: (String) -> Unit,
    onFinish: (PlayerProfileData) -> Unit,
    onSkipAll: () -> Unit
) {
    BackHandler {
        if (state.onboardingStep > 0) onStepChange(state.onboardingStep - 1) else onSkipAll()
    }

    val neu = LocalNeumorphicColors.current
    var draft by remember(state.profile.displayName, state.profile.username) {
        mutableStateOf(state.profile)
    }
    val step = state.onboardingStep
    val totalSteps = 7

    ArenaBackdrop(
        drawableRes = R.drawable.img_arena_sand,
        darkScrimAlpha = 0.68f,
        lightScrimAlpha = 0.22f
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            NeumorphicBox(
                cornerRadius = 28.dp,
                elevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Step ${step + 1} of $totalSteps",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = neu.emerald
                        )
                        TextButton(
                            onClick = onSkipAll,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("rema_onboarding_skip_all")
                        ) {
                            Text("Skip to Games", color = neu.mutedInk)
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (step + 1f) / totalSteps },
                        color = neu.emerald,
                        trackColor = neu.recessedSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )

                    AnimatedContent(
                        targetState = step,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "rema_onboarding_step",
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) { currentStep ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            when (currentStep) {
                                0 -> {
                                    TsoroCrestLogo(size = 84.dp)
                                    Text(
                                        text = "Welcome to Rema",
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = neu.ink,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Preserving Zimbabwean heritage. Reimagining how the world plays. Let's set up your player identity — every step is optional.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = neu.mutedInk,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                1 -> {
                                    OnboardingTitle("Display Name & Username", "Pick how other players recognize you.")
                                    OutlinedTextField(
                                        value = draft.displayName,
                                        onValueChange = { if (it.length <= 48) draft = draft.copy(displayName = it) },
                                        label = { Text("Display Name") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(TsoroRadius.input),
                                        colors = profileFieldColors(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                        OutlinedTextField(
                                            value = draft.username,
                                            onValueChange = { draft = draft.copy(username = ProfileValidation.normalizeUsername(it).take(24)) },
                                            label = { Text("Username (optional)") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(TsoroRadius.input),
                                            colors = profileFieldColors(),
                                            modifier = Modifier.weight(1f)
                                        )
                                        NeumorphicButton(
                                            onClick = { onCheckUsername(draft.username) },
                                            cornerRadius = 14.dp,
                                            modifier = Modifier.padding(top = 8.dp).height(48.dp)
                                        ) {
                                            Text("Check", modifier = Modifier.padding(horizontal = 12.dp), color = neu.ink)
                                        }
                                    }
                                    state.usernameCheck?.message?.let {
                                        Text(it, style = MaterialTheme.typography.labelSmall, color = neu.mutedInk)
                                    }
                                }
                                2 -> {
                                    OnboardingTitle("Select Country", "Optional — helps celebrate regional communities.")
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        RemaCatalogOptions.countries.forEach { c ->
                                            FilterChip(
                                                selected = draft.countryCode == c.code,
                                                onClick = { draft = draft.copy(countryCode = c.code) },
                                                label = { Text(c.name) }
                                            )
                                        }
                                    }
                                }
                                3 -> {
                                    OnboardingTitle("Preferred Language", "Choose your language preference for Rema.")
                                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        RemaCatalogOptions.languages.forEach { lang ->
                                            val selected = draft.preferredLanguage == lang.code
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(if (selected) neu.emerald.copy(alpha = 0.16f) else neu.recessedSurface)
                                                    .border(1.dp, if (selected) neu.emerald else neu.border, RoundedCornerShape(14.dp))
                                                    .clickable { draft = draft.copy(preferredLanguage = lang.code) }
                                                    .padding(14.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column {
                                                    Text(lang.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = neu.ink)
                                                    Text(lang.nativeName, style = MaterialTheme.typography.labelSmall, color = neu.mutedInk)
                                                }
                                                if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = neu.emerald)
                                            }
                                        }
                                    }
                                }
                                4 -> {
                                    OnboardingTitle("Choose Avatar", "Pick a heritage emblem for your profile.")
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        RemaCatalogOptions.avatars.forEach { av ->
                                            AvatarChip(
                                                option = av,
                                                selected = draft.avatarKey == av.key,
                                                onClick = { draft = draft.copy(avatarKey = av.key) }
                                            )
                                        }
                                    }
                                }
                                5 -> {
                                    OnboardingTitle("Favourite Categories", "Select up to 6 traditional game families.")
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        RemaCatalogOptions.categories.forEach { cat ->
                                            val selected = cat.slug in draft.favouriteCategories
                                            FilterChip(
                                                selected = selected,
                                                onClick = {
                                                    val next = if (selected) draft.favouriteCategories - cat.slug
                                                    else if (draft.favouriteCategories.size < 6) draft.favouriteCategories + cat.slug
                                                    else draft.favouriteCategories
                                                    draft = draft.copy(favouriteCategories = next)
                                                },
                                                label = { Text(cat.label) }
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    Icon(Icons.Rounded.Verified, contentDescription = null, tint = neu.emerald, modifier = Modifier.size(48.dp))
                                    OnboardingTitle("Ready to Play", "You can update your profile anytime from Settings.")
                                    NeumorphicBox(isInset = true, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("Name: ${draft.displayName.ifBlank { "Rema Player" }}", color = neu.ink, style = MaterialTheme.typography.bodyMedium)
                                            Text("Username: ${draft.username.ifBlank { "Not set yet" }}", color = neu.mutedInk, style = MaterialTheme.typography.bodySmall)
                                            Text("Country: ${draft.countryCode.ifBlank { "Skipped" }}", color = neu.mutedInk, style = MaterialTheme.typography.bodySmall)
                                            Text("Language: ${draft.preferredLanguage.uppercase()}", color = neu.mutedInk, style = MaterialTheme.typography.bodySmall)
                                            Text("Categories: ${draft.favouriteCategories.size} selected", color = neu.mutedInk, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (step > 0) {
                            NeumorphicButton(
                                onClick = { onStepChange(step - 1) },
                                cornerRadius = 16.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = neu.ink, modifier = Modifier.size(18.dp))
                                    Text("Back", color = neu.ink, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        NeumorphicButton(
                            onClick = {
                                if (step < totalSteps - 1) onStepChange(step + 1)
                                else onFinish(draft)
                            },
                            cornerRadius = 16.dp,
                            surfaceColor = neu.emerald,
                            modifier = Modifier
                                .weight(1.3f)
                                .height(50.dp)
                                .testTag("rema_onboarding_next_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = if (step < totalSteps - 1) "Continue" else "Enter Games",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingTitle(title: String, subtitle: String) {
    val neu = LocalNeumorphicColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = neu.ink, textAlign = TextAlign.Center)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = neu.mutedInk, textAlign = TextAlign.Center)
    }
}

@Composable
private fun AvatarChip(
    option: RemaAvatarOption,
    selected: Boolean,
    onClick: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    val accent = Color(option.accentHex)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accent.copy(alpha = 0.18f) else neu.recessedSurface)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) accent else neu.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center
        ) {
            Text(option.label.take(1), fontWeight = FontWeight.ExtraBold, color = accent, fontSize = 12.sp)
        }
        Text(
            text = option.label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = neu.ink
        )
    }
}

@Composable
private fun RoleChip(label: String) {
    val neu = LocalNeumorphicColors.current
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(neu.emerald.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(Icons.Rounded.Shield, contentDescription = null, tint = neu.emerald, modifier = Modifier.size(12.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = neu.emerald)
    }
}

@Composable
private fun SyncStatusChip(status: SyncStatus) {
    val neu = LocalNeumorphicColors.current
    val (label, icon, tint) = when (status) {
        SyncStatus.SYNCED -> Triple("Synced", Icons.Rounded.CloudDone, neu.emerald)
        SyncStatus.SYNCING -> Triple("Syncing…", Icons.Rounded.CloudQueue, neu.amberGlow)
        SyncStatus.PENDING_SYNC -> Triple("Local / Ready", Icons.Rounded.CloudQueue, neu.amberGlow)
        SyncStatus.OFFLINE_QUEUED -> Triple("Offline Queued", Icons.Rounded.CloudQueue, neu.terracotta)
        SyncStatus.LOCAL_ONLY -> Triple("Device Only", Icons.Rounded.CloudQueue, neu.mutedInk)
    }
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = tint)
    }
}

@Composable
private fun SectionTitle(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    val neu = LocalNeumorphicColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = neu.emerald, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = neu.ink)
    }
}

@Composable
private fun profileFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalNeumorphicColors.current.emerald,
    unfocusedBorderColor = LocalNeumorphicColors.current.border,
    focusedTextColor = LocalNeumorphicColors.current.ink,
    unfocusedTextColor = LocalNeumorphicColors.current.ink
)
