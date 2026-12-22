package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.credentials.CredentialManager
import com.example.engine.GameRules
import com.example.engine.Player
import com.example.engine.StoneSkin
import com.example.engine.TsoroEngine
import com.example.online.EloRatingSystem
import com.example.online.LeaderboardEntry
import com.example.online.LeaderboardScope
import com.example.online.MatchRecord
import com.example.online.OnlineEndReason
import com.example.online.OnlineGameViewModel
import com.example.online.OnlineUiState
import com.example.online.OpponentConnectionStatus
import com.example.online.TsoroRoom
import com.example.online.attemptAutoSignIn
import com.example.online.onGoogleSignInClicked
import com.example.online.signOutFromGoogle
import com.example.ui.components.BreadcrumbCrumb
import com.example.ui.components.GamePit
import com.example.ui.components.HeritageActionSheet
import com.example.ui.components.HeritageAvatarStack
import com.example.ui.components.HeritageBanner
import com.example.ui.components.HeritageBreadcrumbs
import com.example.ui.components.HeritageSearchBar
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.components.SheetActionItem
import com.example.R
import com.example.core.components.ArenaBackdrop
import com.example.core.components.GoogleGLogo
import com.example.core.components.HeritageChevronDivider
import com.example.core.components.TsoroCrestLogo
import com.example.ui.theme.LocalNeumorphicColors
import com.google.firebase.auth.FirebaseUser

import com.example.auth.AuthMode
import com.example.auth.RemaAccountUiState

@Composable
fun OnlineAuthGateScreen(
    onBack: () -> Unit,
    onSignedIn: () -> Unit,
    accountState: RemaAccountUiState? = null,
    onAuthModeChange: (AuthMode) -> Unit = {},
    onEmailSignIn: (String, String) -> Unit = { _, _ -> },
    onEmailRegister: (String, String, String) -> Unit = { _, _, _ -> },
    onSendPasswordReset: (String) -> Unit = {},
    onResendVerification: () -> Unit = {},
    onRefreshVerification: () -> Unit = {}
) {
    BackHandler { onBack() }

    val neu = LocalNeumorphicColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isChecking by remember { mutableStateOf(true) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    val modalScale = remember { Animatable(0.92f) }
    val modalAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        modalAlpha.animateTo(1f, animationSpec = tween(220))
    }
    LaunchedEffect(Unit) {
        modalScale.animateTo(1f, animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f))
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isChecking = false
                onSignedIn()
            },
            onUnauthenticated = {
                isChecking = false
            },
            scope = scope
        )
    }

    ArenaBackdrop(
        drawableRes = R.drawable.img_arena_sand,
        darkScrimAlpha = 0.72f,
        lightScrimAlpha = 0.34f
    ) {
        // Subtle modal overlay dim for elevated focus
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (neu.isDark) 0.42f else 0.28f))
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            NeumorphicBox(
                cornerRadius = 30.dp,
                elevation = 14.dp,
                accentBorderColor = neu.amberGlow.copy(alpha = 0.42f),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .graphicsLayer {
                        scaleX = modalScale.value
                        scaleY = modalScale.value
                        alpha = modalAlpha.value
                    }
                    .testTag("online_auth_modal")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Modal top row: badge + close button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(neu.emerald.copy(alpha = 0.14f))
                                .border(1.dp, neu.emerald.copy(alpha = 0.4f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "ONLINE ARENA",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = neu.emerald
                            )
                        }
                        NeumorphicButton(
                            onClick = onBack,
                            cornerRadius = 14.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("online_auth_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close online sign-in",
                                tint = neu.ink,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Handcrafted Tsoro crest medallion
                    TsoroCrestLogo(size = 84.dp)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Play Tsoro Online",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = neu.ink,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Challenge friends or ranked opponents worldwide with server-verified moves.",
                            style = MaterialTheme.typography.bodySmall,
                            color = neu.mutedInk,
                            textAlign = TextAlign.Center
                        )
                    }

                    HeritageChevronDivider(color = neu.amberGlow.copy(alpha = 0.36f))

                    // 3 concise multiplayer benefit pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AuthBenefitPill(Icons.Rounded.Lock, "Room Codes", neu.terracotta, Modifier.weight(1f))
                        AuthBenefitPill(Icons.Rounded.Groups, "Live Lobbies", neu.emerald, Modifier.weight(1f))
                        AuthBenefitPill(Icons.Rounded.VerifiedUser, "Verified Elo", neu.amberGlow, Modifier.weight(1f))
                    }

                    if (authError != null) {
                        NeumorphicBox(
                            isInset = true,
                            cornerRadius = 14.dp,
                            accentBorderColor = neu.danger.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = authError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = neu.danger,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            )
                        }
                    }

                    if (isChecking || isSigningIn) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            CircularProgressIndicator(
                                color = neu.emerald,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = if (isChecking) "Checking saved session…" else "Connecting with Google…",
                                style = MaterialTheme.typography.labelMedium,
                                color = neu.mutedInk
                            )
                        }
                    } else {
                        // Official Sign in with Google button (authentic white surface + 4-color Google G logo)
                        NeumorphicButton(
                            onClick = {
                                authError = null
                                isSigningIn = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isSigningIn = false
                                        onSignedIn()
                                    },
                                    onAuthError = { msg ->
                                        isSigningIn = false
                                        authError = msg
                                    },
                                    onAuthCancelled = {
                                        isSigningIn = false
                                    },
                                    scope = scope
                                )
                            },
                            cornerRadius = 28.dp,
                            elevation = 4.dp,
                            surfaceColor = Color.White,
                            accentBorderColor = Color(0xFFDADCE0),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                GoogleGLogo(size = 22.dp)
                                Text(
                                    text = "Sign in with Google",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.1.sp
                                    ),
                                    color = Color(0xFF1F1F1F)
                                )
                            }
                        }
                        if (accountState != null) {
                            HeritageChevronDivider(color = neu.border.copy(alpha = 0.6f))
                            Text(
                                text = "OR USE EMAIL & PASSWORD",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = neu.mutedInk,
                                textAlign = TextAlign.Center
                            )
                            RemaEmailAuthPanel(
                                state = accountState,
                                onModeChange = onAuthModeChange,
                                onSignIn = onEmailSignIn,
                                onRegister = onEmailRegister,
                                onSendReset = onSendPasswordReset,
                                onResendVerification = onResendVerification,
                                onRefreshVerification = onRefreshVerification,
                                onContinueOffline = onBack
                            )
                        }
                    }

                    NeumorphicButton(
                        onClick = onBack,
                        cornerRadius = 18.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("continue_offline_button")
                    ) {
                        Text(
                            text = "Play Offline Instead",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = neu.ink
                        )
                    }

                    Text(
                        text = "Offline AI & Pass-and-Play always work with no account required.",
                        style = MaterialTheme.typography.labelSmall,
                        color = neu.mutedInk,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthBenefitPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(
        isInset = true,
        cornerRadius = 14.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 9.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                color = neu.ink,
                maxLines = 1
            )
        }
    }
}

@Composable
fun OnlineHubScreen(
    user: FirebaseUser,
    state: OnlineUiState,
    defaultRules: GameRules,
    onCreateRoom: (GameRules, Boolean) -> Unit,
    onJoinRoom: (String) -> Unit,
    onQuickMatch: (GameRules) -> Unit = {},
    onCancelMatchmaking: () -> Unit = {},
    onResumeRoom: (String) -> Unit = onJoinRoom,
    onSelectLeaderboardScope: (LeaderboardScope) -> Unit = {},
    onClearError: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val neu = LocalNeumorphicColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var roomCodeInput by remember { mutableStateOf("") }
    var lobbySearch by remember { mutableStateOf("") }
    var isPublicRoom by remember { mutableStateOf(true) }
    var selectedPits by remember(defaultRules.pitsPerRow) { mutableStateOf(defaultRules.pitsPerRow) }
    var selectedStones by remember(defaultRules.startingStones) { mutableStateOf(defaultRules.startingStones) }

    val playerElo = (state.profile?.eloTsoro ?: EloRatingSystem.DEFAULT_RATING.toLong()).toInt()
    val rankTitle = remember(playerElo) { EloRatingSystem.rankTitle(playerElo) }
    val isQueued = state.matchmakingTicket?.status == "SEARCHING"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(neu.surface)
            .displayCutoutPadding()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NeumorphicButton(
                    onClick = onBack,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("online_hub_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = neu.ink
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Online Arena",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = neu.ink
                    )
                    Text(
                        text = "${state.profile?.displayName ?: user.displayName ?: "Player"} · $rankTitle ($playerElo)",
                        style = MaterialTheme.typography.labelSmall,
                        color = neu.emerald
                    )
                }

                NeumorphicButton(
                    onClick = {
                        signOutFromGoogle(
                            credentialManager = credentialManager,
                            scope = scope
                        )
                    },
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "Sign out",
                        tint = neu.mutedInk,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            HeritageBreadcrumbs(
                crumbs = listOf(
                    BreadcrumbCrumb("Hub", onClick = onBack),
                    BreadcrumbCrumb("Online Arena")
                )
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Sub-tabs: Play / Leaderboard / History
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Play", "Leaderboard", "History").forEachIndexed { idx, label ->
                    val active = selectedTab == idx
                    NeumorphicButton(
                        onClick = { selectedTab = idx },
                        cornerRadius = 14.dp,
                        surfaceColor = if (active) neu.terracotta else neu.surface,
                        accentBorderColor = if (active) neu.terracotta else null,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("online_tab_${label.lowercase()}")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (active) Color.White else neu.ink
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Error Banner
                if (state.errorMessage != null) {
                    HeritageBanner(
                        message = state.errorMessage,
                        isWarning = true,
                        onDismiss = onClearError,
                        testTag = "online_error_banner"
                    )
                }

                // Cloud Stats Bar
                NeumorphicBox(
                    isInset = true,
                    cornerRadius = 18.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        OnlineStatCell("Rating", playerElo.toString(), neu.amberGlow)
                        OnlineStatCell("Wins", (state.profile?.gamesWon ?: 0L).toString(), neu.emerald)
                        OnlineStatCell("Losses", (state.profile?.gamesLost ?: 0L).toString(), neu.terracotta)
                        OnlineStatCell("Season Pts", (state.profile?.seasonPoints ?: 0L).toString(), neu.ink)
                    }
                }

                // Reconnect banner for unfinished online matches
                val resumable = state.activeUserRooms.firstOrNull { it.status == "PLAYING" || it.status == "WAITING" }
                if (selectedTab == 0 && resumable != null) {
                    NeumorphicBox(
                        cornerRadius = 20.dp,
                        elevation = 7.dp,
                        accentBorderColor = neu.amberGlow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (resumable.status == "PLAYING") "Active Match In Progress" else "Your Open Room",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = neu.ink
                                )
                                Text(
                                    text = "Room ${resumable.roomCode} · Move ${resumable.moveCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = neu.mutedInk
                                )
                            }
                            NeumorphicButton(
                                onClick = { onResumeRoom(resumable.roomCode) },
                                cornerRadius = 14.dp,
                                surfaceColor = neu.amberGlow,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("resume_online_room_button")
                            ) {
                                Text(
                                    text = "Reconnect",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF1A1410),
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }

                if (selectedTab == 1) {
                    // Leaderboard tab
                    OnlineLeaderboardSection(
                        state = state,
                        currentUserId = user.uid,
                        onSelectScope = onSelectLeaderboardScope
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    return@Column
                }

                if (selectedTab == 2) {
                    // History tab
                    NeumorphicBox(
                        cornerRadius = 22.dp,
                        elevation = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Cloud Match History",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = neu.ink
                            )
                            if (state.matches.isEmpty()) {
                                Text(
                                    text = "No cloud matches recorded yet. Finish an online match to build your ranked record.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = neu.mutedInk,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                state.matches.forEach { match ->
                                    MatchHistoryRow(match)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    return@Column
                }

                // Matchmaking card (queued state with cancel vs ready to queue)
                NeumorphicBox(
                    cornerRadius = 22.dp,
                    elevation = 7.dp,
                    accentBorderColor = if (isQueued) neu.amberGlow else neu.emerald.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isQueued) "Searching Queue…" else "Quick Match",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = neu.ink
                            )
                            Text(
                                text = if (isQueued) {
                                    "Matched automatically as soon as another player enters the queue."
                                } else {
                                    "Pairs you with a live opponent by Elo rating or enters the public queue."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = neu.mutedInk
                            )
                        }
                        if (isQueued) {
                            NeumorphicButton(
                                onClick = onCancelMatchmaking,
                                cornerRadius = 18.dp,
                                accentBorderColor = neu.terracotta,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("cancel_matchmaking_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = neu.terracotta,
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = "Cancel Search",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = neu.terracotta
                                    )
                                }
                            }
                        } else {
                            NeumorphicButton(
                                onClick = {
                                    onQuickMatch(GameRules(pitsPerRow = selectedPits, startingStones = selectedStones))
                                },
                                enabled = !state.isBusy,
                                cornerRadius = 18.dp,
                                surfaceColor = neu.emerald,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("quick_match_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (state.isBusy) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Public,
                                            contentDescription = null,
                                            tint = Color.White
                                        )
                                    }
                                    Text(
                                        text = if (state.isBusy) "Searching..." else "Find Live Opponent",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Create Room Card
                NeumorphicBox(
                    cornerRadius = 22.dp,
                    elevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Host a Match",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = neu.ink
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(6, 8).forEach { pits ->
                                val active = selectedPits == pits
                                NeumorphicButton(
                                    onClick = { selectedPits = pits },
                                    cornerRadius = 14.dp,
                                    accentBorderColor = if (active) neu.terracotta else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text(
                                        text = "$pits pits/row",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (active) neu.terracotta else neu.ink
                                    )
                                }
                            }
                            listOf(2, 3).forEach { stones ->
                                val active = selectedStones == stones
                                NeumorphicButton(
                                    onClick = { selectedStones = stones },
                                    cornerRadius = 14.dp,
                                    accentBorderColor = if (active) neu.emerald else null,
                                    modifier = Modifier
                                        .weight(0.8f)
                                        .height(48.dp)
                                ) {
                                    Text(
                                        text = "${stones}s",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (active) neu.emerald else neu.ink
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPublicRoom) Icons.Rounded.Public else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = if (isPublicRoom) neu.emerald else neu.mutedInk,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isPublicRoom) "Public lobby listing" else "Private invite code only",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = neu.ink
                                )
                            }
                            Switch(
                                checked = isPublicRoom,
                                onCheckedChange = { isPublicRoom = it }
                            )
                        }

                        NeumorphicButton(
                            onClick = {
                                onCreateRoom(
                                    GameRules(pitsPerRow = selectedPits, startingStones = selectedStones),
                                    isPublicRoom
                                )
                            },
                            enabled = !state.isBusy,
                            cornerRadius = 18.dp,
                            surfaceColor = neu.terracotta,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("create_room_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (state.isBusy) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = Color.White
                                    )
                                }
                                Text(
                                    text = "Create Room",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // Join by Room Code Card
                NeumorphicBox(
                    cornerRadius = 22.dp,
                    elevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Join by Room Code",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = neu.ink
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = roomCodeInput,
                                onValueChange = { raw ->
                                    roomCodeInput = raw.uppercase().filter { it.isLetterOrDigit() }.take(6)
                                },
                                placeholder = { Text("ABC123") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("room_code_input")
                            )

                            NeumorphicButton(
                                onClick = { onJoinRoom(roomCodeInput) },
                                enabled = !state.isBusy && roomCodeInput.length == 6,
                                cornerRadius = 16.dp,
                                surfaceColor = neu.emerald,
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("join_code_button")
                            ) {
                                Text(
                                    text = "Join",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 20.dp)
                                )
                            }
                        }
                    }
                }

                // Live Open Lobby List
                NeumorphicBox(
                    cornerRadius = 22.dp,
                    elevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Open Rooms",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = neu.ink
                                )
                                if (state.publicRooms.isNotEmpty()) {
                                    HeritageAvatarStack(
                                        initials = state.publicRooms.map { it.hostName.ifBlank { "P" } },
                                        maxVisible = 3,
                                        avatarSize = 24.dp
                                    )
                                }
                            }
                            Text(
                                text = "${state.publicRooms.size} live",
                                style = MaterialTheme.typography.labelSmall,
                                color = neu.emerald
                            )
                        }

                        if (state.publicRooms.isNotEmpty()) {
                            HeritageSearchBar(
                                query = lobbySearch,
                                onQueryChange = { lobbySearch = it },
                                placeholder = "Filter host or room code…",
                                testTag = "online_lobby_search"
                            )
                        }

                        val filteredRooms = remember(state.publicRooms, lobbySearch) {
                            val q = lobbySearch.trim()
                            if (q.isEmpty()) state.publicRooms
                            else state.publicRooms.filter {
                                it.hostName.contains(q, true) || it.roomCode.contains(q, true)
                            }
                        }

                        if (state.isLoadingLobby) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = neu.terracotta, modifier = Modifier.size(24.dp))
                            }
                        } else if (filteredRooms.isEmpty()) {
                            Text(
                                text = if (state.publicRooms.isEmpty()) {
                                    "No public rooms waiting yet. Host one above to invite opponents!"
                                } else {
                                    "No open rooms match \"$lobbySearch\"."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = neu.mutedInk,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            filteredRooms.forEach { room ->
                                val isMine = room.hostId == user.uid
                                NeumorphicBox(
                                    isInset = true,
                                    cornerRadius = 16.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(
                                                text = if (isMine) "Your Room · ${room.roomCode}" else "${room.hostName} · ${room.roomCode}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = neu.ink
                                            )
                                            Text(
                                                text = "${room.pitsPerRow}×4 · ${room.startingStones} stones",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = neu.mutedInk
                                            )
                                        }

                                        NeumorphicButton(
                                            onClick = { onJoinRoom(room.roomCode) },
                                            enabled = !state.isBusy,
                                            cornerRadius = 14.dp,
                                            surfaceColor = if (isMine) neu.terracotta else neu.emerald,
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text(
                                                text = if (isMine) "Open" else "Join",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Recent Match History
                if (state.matches.isNotEmpty()) {
                    NeumorphicBox(
                        cornerRadius = 22.dp,
                        elevation = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Recent Cloud Matches",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = neu.ink
                            )
                            state.matches.take(6).forEach { match ->
                                MatchHistoryRow(match)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun OnlineStatCell(label: String, value: String, color: Color) {
    val neu = LocalNeumorphicColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = neu.mutedInk
        )
    }
}

@Composable
private fun OnlineLeaderboardSection(
    state: OnlineUiState,
    currentUserId: String,
    onSelectScope: (LeaderboardScope) -> Unit
) {
    val neu = LocalNeumorphicColors.current
    var query by remember { mutableStateOf("") }
    NeumorphicBox(
        cornerRadius = 22.dp,
        elevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tsoro 4-Row Rankings",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = neu.ink
                )
                Text(
                    text = EloRatingSystem.currentSeasonId().replace('_', ' ').uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = neu.amberGlow
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LeaderboardScope.entries.forEach { scopeOpt ->
                    val active = state.leaderboardScope == scopeOpt
                    NeumorphicButton(
                        onClick = { onSelectScope(scopeOpt) },
                        cornerRadius = 12.dp,
                        accentBorderColor = if (active) neu.emerald else null,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("leaderboard_scope_${scopeOpt.name.lowercase()}")
                    ) {
                        Text(
                            text = scopeOpt.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) neu.emerald else neu.mutedInk
                        )
                    }
                }
            }

            if (state.leaderboardEntries.isNotEmpty()) {
                HeritageSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Find a player…",
                    testTag = "leaderboard_search_bar"
                )
            }

            val visibleEntries = remember(state.leaderboardEntries, query) {
                val q = query.trim()
                if (q.isEmpty()) state.leaderboardEntries
                else state.leaderboardEntries.filter { it.displayName.contains(q, true) }
            }

            if (state.isLoadingLeaderboard) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = neu.emerald, modifier = Modifier.size(24.dp))
                }
            } else if (visibleEntries.isEmpty()) {
                Text(
                    text = if (state.leaderboardEntries.isEmpty()) {
                        "No ranked players recorded yet. Complete a live online match to appear on the real leaderboard."
                    } else {
                        "No players match \"$query\"."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = neu.mutedInk,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                visibleEntries.forEachIndexed { idx, entry ->
                    LeaderboardRow(
                        rank = idx + 1,
                        entry = entry,
                        isMe = entry.userId == currentUserId
                    )
                }
            }
        }
    }
}

@Composable
private fun LeaderboardRow(rank: Int, entry: LeaderboardEntry, isMe: Boolean) {
    val neu = LocalNeumorphicColors.current
    NeumorphicBox(
        isInset = !isMe,
        cornerRadius = 14.dp,
        accentBorderColor = if (isMe) neu.emerald else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "#$rank",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (rank <= 3) neu.amberGlow else neu.mutedInk
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isMe) "${entry.displayName} (You)" else entry.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    color = neu.ink
                )
                Text(
                    text = "${entry.wins}W · ${entry.losses}L · ${entry.draws}D · ${entry.seasonPoints} pts",
                    style = MaterialTheme.typography.labelSmall,
                    color = neu.mutedInk
                )
            }
            Text(
                text = entry.rating.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = neu.emerald
            )
        }
    }
}

@Composable
private fun MatchHistoryRow(match: MatchRecord) {
    val neu = LocalNeumorphicColors.current
    val badgeColor = when (match.outcome) {
        "WIN" -> neu.emerald
        "LOSS" -> neu.terracotta
        else -> neu.amberGlow
    }
    val delta = match.ratingAfter - match.ratingBefore
    val deltaText = when {
        match.mode != "ONLINE" -> null
        delta > 0 -> "+$delta Elo"
        delta < 0 -> "$delta Elo"
        else -> "0 Elo"
    }
    NeumorphicBox(
        isInset = true,
        cornerRadius = 14.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "vs ${match.opponentName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = neu.ink
                )
                val reasonSuffix = when (match.endedReason) {
                    OnlineEndReason.FORFEIT -> " · Forfeit"
                    OnlineEndReason.ABANDON_TIMEOUT -> " · Timeout"
                    OnlineEndReason.TAMPER_DETECTED -> " · Disputed"
                    else -> ""
                }
                Text(
                    text = "${match.playerCaptured} - ${match.opponentCaptured} · ${match.mode.replace('_', ' ')}$reasonSuffix",
                    style = MaterialTheme.typography.labelSmall,
                    color = neu.mutedInk
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (deltaText != null) {
                    Text(
                        text = deltaText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (delta >= 0) neu.emerald else neu.terracotta
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(badgeColor.copy(alpha = 0.18f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = match.outcome,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = badgeColor
                    )
                }
            }
        }
    }
}

@Composable
fun OnlineMatchScreen(
    viewModel: OnlineGameViewModel,
    state: OnlineUiState,
    skin: StoneSkin,
    onBackToLobby: () -> Unit
) {
    val room = state.activeRoom
    BackHandler {
        viewModel.leaveOrForfeitRoom(onBackToLobby)
    }

    val neu = LocalNeumorphicColors.current
    val context = LocalContext.current
    var showForfeitSheet by remember { mutableStateOf(false) }

    if (room == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(neu.surface)
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                if (state.errorMessage != null) {
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = neu.terracotta,
                        textAlign = TextAlign.Center
                    )
                    NeumorphicButton(
                        onClick = onBackToLobby,
                        cornerRadius = 16.dp,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(
                            text = "Back to Lobby",
                            modifier = Modifier.padding(horizontal = 20.dp),
                            color = neu.ink
                        )
                    }
                } else {
                    CircularProgressIndicator(color = neu.terracotta)
                    Text(text = "Connecting to room…", color = neu.mutedInk)
                }
            }
        }
        return
    }

    if (room.status == "WAITING" || room.status == "CANCELLED") {
        val pulse = rememberInfiniteTransition(label = "wait_pulse")
        val dotScale by pulse.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.18f,
            animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "wait_dot"
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(neu.surface)
                .displayCutoutPadding()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                NeumorphicBox(
                    cornerRadius = 28.dp,
                    elevation = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .graphicsLayer {
                                    scaleX = dotScale
                                    scaleY = dotScale
                                }
                                .clip(CircleShape)
                                .background(if (room.status == "CANCELLED") neu.terracotta else neu.emerald)
                        )
                        Text(
                            text = if (room.status == "CANCELLED") "Room Cancelled" else "Waiting for Opponent",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = neu.ink
                        )
                        Text(
                            text = "Share this room code with a friend",
                            style = MaterialTheme.typography.bodySmall,
                            color = neu.mutedInk
                        )

                        NeumorphicBox(
                            isInset = true,
                            cornerRadius = 20.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = room.roomCode,
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 6.sp
                                ),
                                color = neu.terracotta,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp)
                                    .testTag("waiting_room_code_text")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            NeumorphicButton(
                                onClick = {
                                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                    cm?.setPrimaryClip(android.content.ClipData.newPlainText("Room Code", room.roomCode))
                                },
                                cornerRadius = 16.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("copy_room_code_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = neu.ink,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(text = "Copy", color = neu.ink)
                                }
                            }

                            NeumorphicButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Join my Tsoro match! Room Code: ${room.roomCode}"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Tsoro Room"))
                                },
                                cornerRadius = 16.dp,
                                surfaceColor = neu.emerald,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("share_room_code_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(text = "Share", color = Color.White)
                                }
                            }
                        }

                        Text(
                            text = "${room.pitsPerRow}×4 board · ${room.startingStones} stones per pit · ${if (room.publicRoom) "Public" else "Private"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = neu.mutedInk
                        )

                        if (room.status == "WAITING") {
                            val amHost = room.hostId == viewModel.currentUserId
                            val amReady = if (amHost) room.hostReady else room.guestReady
                            NeumorphicButton(
                                onClick = { viewModel.toggleReady() },
                                cornerRadius = 14.dp,
                                accentBorderColor = if (amReady) neu.emerald else neu.amberGlow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("ready_toggle_button")
                            ) {
                                Text(
                                    text = if (amReady) "Ready ✓ (tap to pause)" else "Tap when Ready",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (amReady) neu.emerald else neu.amberGlow
                                )
                            }
                        }
                    }
                }

                NeumorphicButton(
                    onClick = { viewModel.leaveOrForfeitRoom(onBackToLobby) },
                    cornerRadius = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("cancel_waiting_room_button")
                ) {
                    Text(
                        text = if (room.status == "CANCELLED") "Back to Lobby" else "Cancel Room",
                        style = MaterialTheme.typography.labelLarge,
                        color = neu.terracotta
                    )
                }
            }
        }
        return
    }

    // Active PLAYING or FINISHED board (always oriented with signed-in user at the bottom!)
    val localBoard = remember(room) { viewModel.toLocalBoardState(room) }
    val cols = localBoard.rules.pitsPerRow
    val amHost = room.hostId == viewModel.currentUserId
    val opponentName = if (amHost) room.guestName.ifBlank { "Opponent" } else room.hostName
    val isMyTurn = room.status == "PLAYING" && room.currentTurnUid == viewModel.currentUserId && !state.isBusy
    val preview = state.movePreview

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(neu.surface)
            .displayCutoutPadding()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        val isCompactHeight = maxHeight < 680.dp
        val isNarrowWidth = maxWidth < 360.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .then(if (isCompactHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = if (isNarrowWidth) 8.dp else 14.dp, vertical = if (isCompactHeight) 6.dp else 10.dp),
            verticalArrangement = if (isCompactHeight) Arrangement.spacedBy(8.dp) else Arrangement.SpaceBetween
        ) {
            // Opponent Top Card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NeumorphicBox(
                    isInset = localBoard.currentTurn == Player.TOP && !localBoard.isGameOver,
                    cornerRadius = 18.dp,
                    accentBorderColor = if (localBoard.currentTurn == Player.TOP && !localBoard.isGameOver) neu.terracotta else null,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = opponentName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = neu.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                val presenceColor = when (state.opponentPresence) {
                                    OpponentConnectionStatus.ONLINE -> neu.emerald
                                    OpponentConnectionStatus.LAGGING -> neu.amberGlow
                                    OpponentConnectionStatus.DISCONNECTED,
                                    OpponentConnectionStatus.ABANDONABLE -> neu.terracotta
                                    OpponentConnectionStatus.UNKNOWN -> neu.mutedInk
                                }
                                Icon(
                                    imageVector = when (state.opponentPresence) {
                                        OpponentConnectionStatus.DISCONNECTED,
                                        OpponentConnectionStatus.ABANDONABLE -> Icons.Rounded.WifiOff
                                        else -> Icons.Rounded.Wifi
                                    },
                                    contentDescription = "Opponent connection status",
                                    tint = presenceColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            val presenceText = when (state.opponentPresence) {
                                OpponentConnectionStatus.ABANDONABLE -> "Disconnected ${state.opponentOfflineSeconds}s · Timeout eligible"
                                OpponentConnectionStatus.DISCONNECTED -> "Offline (${state.opponentOfflineSeconds}s)"
                                OpponentConnectionStatus.LAGGING -> "Reconnecting…"
                                else -> if (localBoard.currentTurn == Player.TOP && !localBoard.isGameOver) {
                                    "Opponent's Turn · v${room.stateVersion}"
                                } else {
                                    "Room ${room.roomCode} · v${room.stateVersion}"
                                }
                            }
                            Text(
                                text = presenceText,
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    state.opponentPresence == OpponentConnectionStatus.ABANDONABLE ||
                                        state.opponentPresence == OpponentConnectionStatus.DISCONNECTED -> neu.terracotta
                                    localBoard.currentTurn == Player.TOP -> neu.terracotta
                                    else -> neu.mutedInk
                                }
                            )
                        }
                        Text(
                            text = localBoard.topCaptured.toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = neu.terracotta
                        )
                    }
                }
            }

            // Abandonment timeout claim action when opponent disconnects >= 60s
            if (room.status == "PLAYING" && state.opponentPresence == OpponentConnectionStatus.ABANDONABLE) {
                Spacer(modifier = Modifier.height(4.dp))
                NeumorphicButton(
                    onClick = { viewModel.claimAbandonmentTimeout() },
                    enabled = !state.isBusy,
                    cornerRadius = 14.dp,
                    surfaceColor = neu.amberGlow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("claim_timeout_win_button")
                ) {
                    Text(
                        text = "Opponent Disconnected — Claim Timeout Win",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF1A1410)
                    )
                }
            }

            // Preview / Sync / Tamper Alert Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp),
                contentAlignment = Alignment.Center
            ) {
                val msg = when {
                    state.tamperWarning != null -> state.tamperWarning
                    preview != null && preview.willCapture -> "Preview: Captures +${preview.expectedCaptureCount}!"
                    preview != null && preview.cascadeCount > 0 -> "Preview: ${preview.cascadeCount}x Cascade"
                    preview != null -> "Preview: Release to sow"
                    state.isBusy -> "Syncing move…"
                    state.statusMessage != null -> state.statusMessage
                    state.errorMessage != null -> state.errorMessage
                    else -> null
                }
                if (msg != null) {
                    NeumorphicBox(isInset = true, cornerRadius = 14.dp) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelLarge,
                            color = when {
                                state.tamperWarning != null -> neu.terracotta
                                preview?.willCapture == true -> neu.emerald
                                else -> neu.ink
                            },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // 4-Row Synced Board
            NeumorphicBox(
                cornerRadius = 26.dp,
                elevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OnlinePitRow(
                        player = Player.TOP,
                        isInnerRow = false,
                        cols = cols,
                        board = localBoard,
                        skin = skin,
                        isInteractive = false,
                        preview = null,
                        onPreviewStart = {},
                        onPreviewCancel = {},
                        onTapPit = {}
                    )
                    OnlinePitRow(
                        player = Player.TOP,
                        isInnerRow = true,
                        cols = cols,
                        board = localBoard,
                        skin = skin,
                        isInteractive = false,
                        preview = null,
                        onPreviewStart = {},
                        onPreviewCancel = {},
                        onTapPit = {}
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp)
                                .height(2.5.dp)
                                .clip(CircleShape)
                                .background(neu.darkShadow.copy(alpha = 0.42f))
                        )
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = neu.mutedInk.copy(alpha = 0.55f),
                            modifier = Modifier.size(16.dp)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp)
                                .height(2.5.dp)
                                .clip(CircleShape)
                                .background(neu.darkShadow.copy(alpha = 0.42f))
                        )
                    }

                    OnlinePitRow(
                        player = Player.BOTTOM,
                        isInnerRow = true,
                        cols = cols,
                        board = localBoard,
                        skin = skin,
                        isInteractive = isMyTurn,
                        preview = if (isMyTurn) preview else null,
                        onPreviewStart = { viewModel.startPreview(it) },
                        onPreviewCancel = { viewModel.cancelPreview() },
                        onTapPit = { viewModel.submitLocalMove(it) }
                    )
                    OnlinePitRow(
                        player = Player.BOTTOM,
                        isInnerRow = false,
                        cols = cols,
                        board = localBoard,
                        skin = skin,
                        isInteractive = isMyTurn,
                        preview = if (isMyTurn) preview else null,
                        onPreviewStart = { viewModel.startPreview(it) },
                        onPreviewCancel = { viewModel.cancelPreview() },
                        onTapPit = { viewModel.submitLocalMove(it) }
                    )
                }
            }

            // Bottom Player Card + Leave/Forfeit
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NeumorphicBox(
                    isInset = localBoard.currentTurn == Player.BOTTOM && !localBoard.isGameOver,
                    cornerRadius = 18.dp,
                    accentBorderColor = if (localBoard.currentTurn == Player.BOTTOM && !localBoard.isGameOver) neu.emerald else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "You",
                                style = MaterialTheme.typography.titleMedium,
                                color = neu.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isMyTurn) "Your Turn · Hold to preview" else "Waiting for $opponentName…",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isMyTurn) neu.emerald else neu.mutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = localBoard.bottomCaptured.toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = neu.emerald
                        )
                    }
                }

                NeumorphicButton(
                    onClick = {
                        if (room.status == "FINISHED") {
                            viewModel.leaveOrForfeitRoom(onBackToLobby)
                        } else {
                            showForfeitSheet = true
                        }
                    },
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("online_forfeit_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = null,
                            tint = neu.terracotta,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (room.status == "FINISHED") "Back to Lobby" else "Forfeit Match",
                            style = MaterialTheme.typography.labelLarge,
                            color = neu.terracotta
                        )
                    }
                }
            }
        }

        if (showForfeitSheet) {
            HeritageActionSheet(
                title = "Forfeit active match?",
                subtitle = "Leaving room ${room.roomCode} while in progress awards the win to your opponent and updates Elo rating.",
                actions = listOf(
                    SheetActionItem(
                        label = "Forfeit Match",
                        subtitle = "Return to Online Arena lobby",
                        icon = Icons.Rounded.Flag,
                        isDestructive = true,
                        testTag = "confirm_forfeit_action",
                        onClick = { viewModel.leaveOrForfeitRoom(onBackToLobby) }
                    )
                ),
                onDismiss = { showForfeitSheet = false }
            )
        }

        if (room.status == "FINISHED") {
            val won = room.winnerUid == viewModel.currentUserId
            val draw = room.winnerUid.isBlank()
            val disputed = room.endReason == OnlineEndReason.TAMPER_DETECTED
            val myRematchRequested = if (amHost) room.hostRematchRequested else room.guestRematchRequested
            val oppRematchRequested = if (amHost) room.guestRematchRequested else room.hostRematchRequested
            val accent = when {
                disputed -> neu.terracotta
                draw -> neu.amberGlow
                won -> neu.emerald
                else -> neu.terracotta
            }
            Dialog(onDismissRequest = {}) {
                NeumorphicBox(
                    cornerRadius = 28.dp,
                    elevation = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = when {
                                disputed -> "Match Disputed"
                                draw -> "Honourable Draw"
                                won -> "Victory!"
                                else -> "Match Finished"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = neu.ink
                        )
                        Text(
                            text = "You ${localBoard.bottomCaptured}  –  ${localBoard.topCaptured} $opponentName",
                            style = MaterialTheme.typography.titleMedium,
                            color = neu.mutedInk
                        )
                        val reasonLabel = when (room.endReason) {
                            OnlineEndReason.FORFEIT -> "Ended by forfeit"
                            OnlineEndReason.ABANDON_TIMEOUT -> "Opponent abandoned (timeout)"
                            OnlineEndReason.TAMPER_DETECTED -> "State mismatch detected — unrated"
                            else -> null
                        }
                        if (reasonLabel != null) {
                            Text(
                                text = reasonLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = neu.mutedInk
                            )
                        }
                        state.lastEloUpdate?.let { elo ->
                            val deltaStr = if (elo.delta >= 0) "+${elo.delta}" else "${elo.delta}"
                            NeumorphicBox(isInset = true, cornerRadius = 14.dp) {
                                Text(
                                    text = "Rating: ${elo.ratingBefore} → ${elo.ratingAfter} ($deltaStr) · +${elo.seasonPointsEarned} pts",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (elo.delta >= 0) neu.emerald else neu.terracotta,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }

                        if (!disputed) {
                            val rematchLabel = when {
                                room.rematchRoomCode.isNotBlank() -> "Join Rematch (${room.rematchRoomCode})"
                                oppRematchRequested -> "Accept Rematch"
                                myRematchRequested -> "Waiting for Rematch…"
                                else -> "Request Rematch"
                            }
                            NeumorphicButton(
                                onClick = { viewModel.requestRematch {} },
                                enabled = !state.isBusy && (!myRematchRequested || room.rematchRoomCode.isNotBlank()),
                                cornerRadius = 18.dp,
                                surfaceColor = neu.amberGlow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("online_rematch_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Replay,
                                        contentDescription = null,
                                        tint = Color(0xFF1A1410),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = rematchLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFF1A1410)
                                    )
                                }
                            }
                        }

                        NeumorphicButton(
                            onClick = {
                                viewModel.detachRoom()
                                onBackToLobby()
                            },
                            cornerRadius = 18.dp,
                            surfaceColor = neu.emerald,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("online_summary_lobby_button")
                        ) {
                            Text(
                                text = "Back to Online Lobby",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlinePitRow(
    player: Player,
    isInnerRow: Boolean,
    cols: Int,
    board: com.example.engine.TsoroBoardState,
    skin: StoneSkin,
    isInteractive: Boolean,
    preview: com.example.engine.MovePreview?,
    onPreviewStart: (Int) -> Unit,
    onPreviewCancel: () -> Unit,
    onTapPit: (Int) -> Unit
) {
    val pits = board.pitsFor(player)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (cols == 8) 5.dp else 8.dp)
    ) {
        for (visualCol in 0 until cols) {
            val loopIdx = TsoroEngine.toLoopIndex(player, isInnerRow, visualCol, cols)
            GamePit(
                stoneCount = pits[loopIdx],
                skin = skin,
                isInteractive = isInteractive,
                isPreviewTarget = preview?.finalLandingPitIdx == loopIdx,
                isPreviewCapture = preview?.willCapture == true,
                isPreviewPath = preview?.visitedPits?.contains(loopIdx) == true,
                pitSeed = (if (player == Player.BOTTOM) 300 else 400) + loopIdx,
                testTagName = "online_pit_${player.name.lowercase()}_$loopIdx",
                onPreviewStart = { onPreviewStart(loopIdx) },
                onPreviewCancel = onPreviewCancel,
                onTapMove = { onTapPit(loopIdx) },
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(0.92f)
            )
        }
    }
}
