package com.example.ui.screens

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.auth.AuthMode
import com.example.auth.RemaAccountUiState
import com.example.ui.components.NeumorphicBox
import com.example.ui.components.NeumorphicButton
import com.example.ui.theme.LocalNeumorphicColors
import com.example.ui.theme.TsoroRadius

/**
 * Reusable Email/Password Sign-In, Registration, Password Recovery, and
 * Email Verification panel placed alongside preserved Google Sign-In.
 */
@Composable
fun RemaEmailAuthPanel(
    state: RemaAccountUiState,
    onModeChange: (AuthMode) -> Unit,
    onSignIn: (email: String, password: String) -> Unit,
    onRegister: (email: String, password: String, displayName: String) -> Unit,
    onSendReset: (email: String) -> Unit,
    onResendVerification: () -> Unit,
    onRefreshVerification: () -> Unit,
    onContinueOffline: () -> Unit
) {
    val neu = LocalNeumorphicColors.current
    var email by remember { mutableStateOf(state.email.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf(state.profile.displayName) }
    var showPassword by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (state.authMode != AuthMode.VERIFY_EMAIL) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(neu.recessedSurface.copy(alpha = 0.85f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AuthSegmentChip(
                    label = "Sign In",
                    selected = state.authMode == AuthMode.SIGN_IN,
                    onClick = { onModeChange(AuthMode.SIGN_IN) },
                    testTag = "auth_tab_sign_in",
                    modifier = Modifier.weight(1f)
                )
                AuthSegmentChip(
                    label = "Create Account",
                    selected = state.authMode == AuthMode.REGISTER,
                    onClick = { onModeChange(AuthMode.REGISTER) },
                    testTag = "auth_tab_register",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (state.statusMessage != null) {
            NeumorphicBox(
                isInset = true,
                cornerRadius = 12.dp,
                accentBorderColor = neu.emerald.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = neu.emerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = state.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = neu.emerald
                    )
                }
            }
        }

        if (state.errorMessage != null) {
            NeumorphicBox(
                isInset = true,
                cornerRadius = 12.dp,
                accentBorderColor = neu.danger.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = neu.danger,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp)
                )
            }
        }

        AnimatedContent(
            targetState = state.authMode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "rema_auth_mode"
        ) { mode ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (mode) {
                    AuthMode.VERIFY_EMAIL -> {
                        NeumorphicBox(
                            isInset = true,
                            cornerRadius = 16.dp,
                            accentBorderColor = neu.amberGlow.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MarkEmailUnread,
                                    contentDescription = "Email verification pending",
                                    tint = neu.amberGlow,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "Verify your email",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = neu.ink
                                )
                                Text(
                                    text = "We sent a link to ${state.email ?: "your email"}. Open it to activate synced online features.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = neu.mutedInk,
                                    textAlign = TextAlign.Center
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    NeumorphicButton(
                                        onClick = onResendVerification,
                                        cornerRadius = TsoroRadius.button,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("auth_resend_verification_button")
                                    ) {
                                        Text(
                                            text = "Resend",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = neu.ink
                                        )
                                    }
                                    NeumorphicButton(
                                        onClick = onRefreshVerification,
                                        cornerRadius = TsoroRadius.button,
                                        surfaceColor = neu.emerald,
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .height(48.dp)
                                            .testTag("auth_refresh_verification_button")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "I've Verified",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                                TextButton(
                                    onClick = onContinueOffline,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Play Offline For Now", color = neu.mutedInk)
                                }
                            }
                        }
                    }

                    AuthMode.FORGOT_PASSWORD -> {
                        AuthTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = "Account Email",
                            leadingIcon = Icons.Rounded.Email,
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Done,
                            testTag = "auth_reset_email_input"
                        )
                        NeumorphicButton(
                            onClick = { onSendReset(email) },
                            cornerRadius = TsoroRadius.button,
                            surfaceColor = neu.terracotta,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("auth_send_reset_button")
                        ) {
                            if (state.isBusy) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            } else {
                                Text(
                                    text = "Send Reset Link",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                        TextButton(
                            onClick = { onModeChange(AuthMode.SIGN_IN) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("auth_back_to_sign_in_button")
                        ) {
                            Text("Back to Sign In", color = neu.mutedInk)
                        }
                    }

                    AuthMode.SIGN_IN, AuthMode.REGISTER -> {
                        if (mode == AuthMode.REGISTER) {
                            AuthTextField(
                                value = displayName,
                                onValueChange = { if (it.length <= 48) displayName = it },
                                label = "Display Name (optional)",
                                leadingIcon = Icons.Rounded.Person,
                                keyboardType = KeyboardType.Text,
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next,
                                testTag = "auth_display_name_input"
                            )
                        }
                        AuthTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = "Email Address",
                            leadingIcon = Icons.Rounded.Email,
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                            testTag = "auth_email_input"
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = neu.terracotta)
                            },
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showPassword) "Hide password" else "Show password",
                                        tint = neu.mutedInk
                                    )
                                }
                            },
                            supportingText = if (mode == AuthMode.REGISTER) {
                                { Text("Minimum 8 characters with letters and numbers") }
                            } else null,
                            singleLine = true,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            shape = RoundedCornerShape(TsoroRadius.input),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = neu.emerald,
                                unfocusedBorderColor = neu.border,
                                focusedTextColor = neu.ink,
                                unfocusedTextColor = neu.ink
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_password_input")
                        )

                        if (mode == AuthMode.SIGN_IN) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                TextButton(
                                    onClick = { onModeChange(AuthMode.FORGOT_PASSWORD) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("auth_forgot_password_button")
                                ) {
                                    Text(
                                        text = "Forgot password?",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = neu.terracotta
                                    )
                                }
                            }
                        }

                        NeumorphicButton(
                            onClick = {
                                if (mode == AuthMode.REGISTER) {
                                    onRegister(email, password, displayName)
                                } else {
                                    onSignIn(email, password)
                                }
                            },
                            cornerRadius = TsoroRadius.button,
                            surfaceColor = neu.emerald,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag(if (mode == AuthMode.REGISTER) "auth_register_submit_button" else "auth_sign_in_submit_button")
                        ) {
                            if (state.isBusy) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            } else {
                                Text(
                                    text = if (mode == AuthMode.REGISTER) "Create Rema Account" else "Sign In with Email",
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
}

@Composable
private fun AuthSegmentChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val neu = LocalNeumorphicColors.current
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) neu.surface else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) neu.emerald.copy(alpha = 0.45f) else Color.Transparent,
                shape = RoundedCornerShape(11.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) neu.emerald else neu.mutedInk
        )
    }
}

@Composable
private fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    testTag: String,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None
) {
    val neu = LocalNeumorphicColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(leadingIcon, contentDescription = null, tint = neu.emerald) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            capitalization = capitalization,
            imeAction = imeAction
        ),
        shape = RoundedCornerShape(TsoroRadius.input),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = neu.emerald,
            unfocusedBorderColor = neu.border,
            focusedTextColor = neu.ink,
            unfocusedTextColor = neu.ink
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}
