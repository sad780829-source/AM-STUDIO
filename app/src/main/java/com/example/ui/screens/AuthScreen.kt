package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.supabase.SupabaseConnectionTestResult
import com.example.model.CreatorUser
import com.example.ui.components.StudioAvatar
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.GraphiticBorder
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SilverMist

@Composable
fun AuthScreen(
    existingUsers: List<CreatorUser>,
    isSupabaseConfigured: Boolean,
    isAuthLoading: Boolean,
    isTestingConnection: Boolean,
    connectionTestResult: SupabaseConnectionTestResult?,
    authError: String?,
    authInfo: String?,
    rememberSession: Boolean,
    pendingVerificationEmail: String?,
    isPasswordRecoveryMode: Boolean,
    passwordRecoveryEmail: String?,
    onRememberSessionChange: (Boolean) -> Unit,
    onClearAuthFeedback: () -> Unit,
    onTestConnection: () -> Unit,
    onSignInSupabase: (email: String, password: String, rememberSession: Boolean) -> Unit,
    onSignUpSupabase: (
        email: String,
        password: String,
        confirmPassword: String,
        displayName: String,
        handle: String,
        bio: String,
        avatarUri: String?,
        rememberSession: Boolean,
    ) -> Unit,
    onResendVerification: (email: String) -> Unit,
    onVerifySignupOtp: (email: String, code: String, rememberSession: Boolean) -> Unit,
    onDismissPendingVerification: () -> Unit,
    onSendPasswordReset: (email: String) -> Unit,
    onVerifyRecoveryCode: (email: String, code: String, rememberSession: Boolean) -> Unit,
    onCompletePasswordReset: (newPassword: String, confirmPassword: String, rememberSession: Boolean) -> Unit,
    onCancelPasswordRecovery: () -> Unit,
    onSignInExisting: (userId: String) -> Unit,
    onSignUpNewProfile: (displayName: String, handle: String, bio: String, avatarUri: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var mode by remember { mutableStateOf("Sign In") }
    var showForgotPassword by remember { mutableStateOf(false) }
    var useDemoOffline by remember(isSupabaseConfigured) { mutableStateOf(!isSupabaseConfigured) }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var displayName by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var avatarUri by remember { mutableStateOf<String?>(null) }

    var verificationOtp by remember { mutableStateOf("") }
    var resetEmail by remember { mutableStateOf("") }
    var recoveryCode by remember { mutableStateOf("") }
    var newResetPassword by remember { mutableStateOf("") }
    var confirmResetPassword by remember { mutableStateOf("") }
    var showResetPassword by remember { mutableStateOf(false) }

    LaunchedEffect(passwordRecoveryEmail) {
        if (!passwordRecoveryEmail.isNullOrBlank() && resetEmail.isBlank()) {
            resetEmail = passwordRecoveryEmail
        }
    }

    LaunchedEffect(isPasswordRecoveryMode) {
        if (isPasswordRecoveryMode) {
            useDemoOffline = false
            showForgotPassword = true
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) avatarUri = uri.toString()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "AM STUDIO",
                style = MaterialTheme.typography.displaySmall,
                color = PureWhite,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Monochrome Reels • Music Studio • Protected Creator Auth",
                style = MaterialTheme.typography.bodySmall,
                color = SilverMist,
            )

            Surface(
                color = CharcoalElevated,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, GraphiticBorder, RoundedCornerShape(16.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (isSupabaseConfigured) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                            contentDescription = null,
                            tint = if (isSupabaseConfigured) PureWhite else SilverMist,
                        )
                        Text(
                            text = if (isSupabaseConfigured) {
                                "Supabase Auth & RLS active via Project URL & Publishable Key. Secret keys stay off the client."
                            } else {
                                "Set SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in AI Studio Secrets for live Auth & Profiles, or explore Demo Mode below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMist,
                        )
                    }
                    OutlinedButton(
                        onClick = onTestConnection,
                        enabled = !isTestingConnection,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("test_supabase_connection_button"),
                    ) {
                        if (isTestingConnection) {
                            CircularProgressIndicator(
                                color = PureWhite,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Testing Supabase Connection...", color = PureWhite)
                        } else {
                            Icon(Icons.Filled.NetworkCheck, contentDescription = null, tint = PureWhite, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Test Supabase Connection", color = PureWhite)
                        }
                    }
                    connectionTestResult?.let { res ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianBlack)
                                .border(
                                    1.dp,
                                    if (res.isSuccess) PureWhite else SignalRed,
                                    RoundedCornerShape(10.dp),
                                )
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = if (res.isSuccess) "CONNECTED • ${res.latencyMs}ms (${res.keyKind})" else "CHECK CONFIG • ${res.keyKind}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (res.isSuccess) PureWhite else SignalRed,
                                fontWeight = FontWeight.Bold,
                            )
                            Text("Auth: ${res.authStatus}", style = MaterialTheme.typography.labelSmall, color = SilverMist)
                            Text("Database: ${res.databaseStatus}", style = MaterialTheme.typography.labelSmall, color = SilverMist)
                        }
                    }
                }
            }

            if (!authError.isNullOrBlank()) {
                Surface(
                    color = CharcoalElevated,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SignalRed, RoundedCornerShape(14.dp)),
                ) {
                    Text(
                        text = authError,
                        style = MaterialTheme.typography.bodySmall,
                        color = SignalRed,
                        modifier = Modifier
                            .padding(12.dp)
                            .testTag("auth_error_banner"),
                    )
                }
            }

            if (!authInfo.isNullOrBlank()) {
                Surface(
                    color = CharcoalElevated,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, PureWhite, RoundedCornerShape(14.dp)),
                ) {
                    Text(
                        text = authInfo,
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite,
                        modifier = Modifier
                            .padding(12.dp)
                            .testTag("auth_info_banner"),
                    )
                }
            }

            // Email Verification Card (shown after signup or when unconfirmed sign-in occurs)
            if (isSupabaseConfigured && !useDemoOffline && !pendingVerificationEmail.isNullOrBlank()) {
                Surface(
                    color = CharcoalElevated,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SignalRed, RoundedCornerShape(20.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.MarkEmailRead, contentDescription = null, tint = SignalRed)
                            Column {
                                Text("Verify Your Email", style = MaterialTheme.typography.titleMedium, color = PureWhite, fontWeight = FontWeight.Bold)
                                Text(pendingVerificationEmail, style = MaterialTheme.typography.labelSmall, color = SilverMist)
                            }
                        }
                        Text(
                            text = "Confirm your email using the link in your inbox or enter the 6-digit verification code below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMist,
                        )
                        OutlinedTextField(
                            value = verificationOtp,
                            onValueChange = { verificationOtp = it.filter { ch -> ch.isDigit() || ch.isLetter() }.take(8) },
                            label = { Text("Verification Code") },
                            placeholder = { Text("6-digit code") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verify_otp_input"),
                        )
                        Button(
                            onClick = { onVerifySignupOtp(pendingVerificationEmail, verificationOtp, rememberSession) },
                            enabled = !isAuthLoading,
                            colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("verify_otp_button"),
                        ) {
                            Text("Verify Email & Continue", fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            TextButton(
                                onClick = { onResendVerification(pendingVerificationEmail) },
                                enabled = !isAuthLoading,
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("resend_verification_button"),
                            ) {
                                Text("Resend Email", color = PureWhite)
                            }
                            TextButton(
                                onClick = {
                                    verificationOtp = ""
                                    onDismissPendingVerification()
                                },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Text("Back to Sign In", color = SilverMist)
                            }
                        }
                    }
                }
            }

            if (!showForgotPassword && !isPasswordRecoveryMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("Sign In", "Create Profile").forEach { tab ->
                        val selected = mode == tab
                        Surface(
                            color = if (selected) PureWhite else CharcoalElevated,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    mode = tab
                                    onClearAuthFeedback()
                                }
                                .testTag("auth_mode_${tab.lowercase().replace(" ", "_")}"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = tab,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) ObsidianBlack else SilverMist,
                                )
                            }
                        }
                    }
                }
            }

            if (isSupabaseConfigured && !useDemoOffline) {
                if (showForgotPassword || isPasswordRecoveryMode) {
                    // Forgot Password & Password Reset Flow
                    Surface(
                        color = CharcoalElevated,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GraphiticBorder, RoundedCornerShape(20.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                IconButton(
                                    onClick = {
                                        showForgotPassword = false
                                        onCancelPasswordRecovery()
                                    },
                                    modifier = Modifier.size(48.dp).testTag("forgot_password_back_button"),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to sign in", tint = PureWhite)
                                }
                                Column {
                                    Text(
                                        text = if (isPasswordRecoveryMode) "Set New Password" else "Reset Password",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PureWhite,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (isPasswordRecoveryMode) {
                                            "Recovery verified for ${passwordRecoveryEmail ?: resetEmail}"
                                        } else {
                                            "Receive a recovery link or 6-digit reset code"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverMist,
                                    )
                                }
                            }

                            if (isPasswordRecoveryMode) {
                                OutlinedTextField(
                                    value = newResetPassword,
                                    onValueChange = { newResetPassword = it },
                                    label = { Text("New Password") },
                                    placeholder = { Text("Minimum 6 characters") },
                                    visualTransformation = if (showResetPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showResetPassword = !showResetPassword }) {
                                            Icon(
                                                imageVector = if (showResetPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = "Toggle password visibility",
                                                tint = SilverMist,
                                            )
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("reset_new_password_input"),
                                )
                                OutlinedTextField(
                                    value = confirmResetPassword,
                                    onValueChange = { confirmResetPassword = it },
                                    label = { Text("Confirm New Password") },
                                    visualTransformation = if (showResetPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("reset_confirm_password_input"),
                                )
                                Button(
                                    onClick = { onCompletePasswordReset(newResetPassword, confirmResetPassword, rememberSession) },
                                    enabled = !isAuthLoading,
                                    colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("complete_password_reset_button"),
                                ) {
                                    if (isAuthLoading) {
                                        CircularProgressIndicator(color = PureWhite, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                    } else {
                                        Icon(Icons.Filled.Key, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Update Password & Sign In", fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = resetEmail,
                                    onValueChange = { resetEmail = it },
                                    label = { Text("Account Email") },
                                    placeholder = { Text("creator@amstudio.app") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("forgot_password_email_input"),
                                )
                                Button(
                                    onClick = { onSendPasswordReset(resetEmail) },
                                    enabled = !isAuthLoading,
                                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBlack),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("send_reset_email_button"),
                                ) {
                                    Text("Send Reset Email", fontWeight = FontWeight.Bold)
                                }

                                HorizontalDivider(color = GraphiticBorder)
                                Text(
                                    text = "Have a 6-digit recovery code?",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SilverMist,
                                )
                                OutlinedTextField(
                                    value = recoveryCode,
                                    onValueChange = { recoveryCode = it.filter { ch -> ch.isDigit() || ch.isLetter() }.take(8) },
                                    label = { Text("Recovery Code") },
                                    placeholder = { Text("6-digit code from email") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("recovery_otp_input"),
                                )
                                OutlinedButton(
                                    onClick = { onVerifyRecoveryCode(resetEmail, recoveryCode, rememberSession) },
                                    enabled = !isAuthLoading,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("verify_recovery_otp_button"),
                                ) {
                                    Text("Verify Recovery Code", color = PureWhite, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        color = CharcoalElevated,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GraphiticBorder, RoundedCornerShape(20.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (mode == "Create Profile") {
                                Box(
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianBlack)
                                        .border(1.dp, PureWhite, CircleShape)
                                        .clickable {
                                            avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        }
                                        .testTag("signup_avatar_picker"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (avatarUri != null) {
                                        StudioAvatar(displayName = displayName.ifBlank { "AM" }, avatarUri = avatarUri, size = 76.dp)
                                    } else {
                                        Icon(Icons.Filled.PhotoLibrary, contentDescription = "Pick avatar", tint = PureWhite)
                                    }
                                }
                                Text("Tap to pick profile photo (uploads to Supabase Storage)", style = MaterialTheme.typography.labelSmall, color = SilverMist)

                                OutlinedTextField(
                                    value = displayName,
                                    onValueChange = { displayName = it },
                                    label = { Text("Display Name") },
                                    placeholder = { Text("Elena Vance") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signup_name_input"),
                                )
                                OutlinedTextField(
                                    value = handle,
                                    onValueChange = { handle = it },
                                    label = { Text("Username") },
                                    placeholder = { Text("@elena.studio") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signup_handle_input"),
                                )
                                OutlinedTextField(
                                    value = bio,
                                    onValueChange = { if (it.length <= 300) bio = it },
                                    label = { Text("Bio (${bio.length}/300)") },
                                    placeholder = { Text("Cinematographer & sound designer") },
                                    minLines = 2,
                                    maxLines = 3,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signup_bio_input"),
                                )
                            }

                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("Email") },
                                placeholder = { Text("creator@amstudio.app") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("supabase_email_input"),
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Password") },
                                placeholder = { Text("Minimum 6 characters") },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showPassword = !showPassword },
                                        modifier = Modifier.testTag("toggle_password_visibility_button"),
                                    ) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showPassword) "Hide password" else "Show password",
                                            tint = SilverMist,
                                        )
                                    }
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("supabase_password_input"),
                            )

                            if (mode == "Create Profile") {
                                OutlinedTextField(
                                    value = confirmPassword,
                                    onValueChange = { confirmPassword = it },
                                    label = { Text("Confirm Password") },
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("supabase_confirm_password_input"),
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onRememberSessionChange(!rememberSession) }
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Remember login session", style = MaterialTheme.typography.bodySmall, color = PureWhite)
                                    Text(
                                        text = if (rememberSession) "Stay signed in across app restarts" else "Session clears when app closes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedAsh,
                                    )
                                }
                                Switch(
                                    checked = rememberSession,
                                    onCheckedChange = onRememberSessionChange,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = PureWhite,
                                        checkedTrackColor = SignalRed,
                                    ),
                                    modifier = Modifier.testTag("remember_session_switch"),
                                )
                            }

                            if (mode == "Sign In") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(
                                        onClick = {
                                            resetEmail = email
                                            showForgotPassword = true
                                            onClearAuthFeedback()
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("forgot_password_button"),
                                    ) {
                                        Text("Forgot Password?", color = SignalRed, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    if (mode == "Sign In") {
                                        onSignInSupabase(email, password, rememberSession)
                                    } else {
                                        onSignUpSupabase(
                                            email,
                                            password,
                                            confirmPassword,
                                            displayName,
                                            handle,
                                            bio,
                                            avatarUri,
                                            rememberSession,
                                        )
                                    }
                                },
                                enabled = !isAuthLoading,
                                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBlack),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("supabase_auth_submit_button"),
                            ) {
                                if (isAuthLoading) {
                                    CircularProgressIndicator(
                                        color = ObsidianBlack,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (mode == "Sign In") Icons.AutoMirrored.Filled.Login else Icons.Filled.PersonAdd,
                                        contentDescription = null,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (mode == "Sign In") "Sign In with Supabase" else "Create Supabase Account",
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }

                            HorizontalDivider(color = GraphiticBorder)
                            TextButton(
                                onClick = { useDemoOffline = true },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Text("Explore Offline Demo Mode instead", color = SilverMist)
                            }
                        }
                    }
                }
            } else {
                if (isSupabaseConfigured) {
                    OutlinedButton(
                        onClick = { useDemoOffline = false },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text("Switch to Live Supabase Sign In", color = PureWhite)
                    }
                }

                if (mode == "Sign In") {
                    Surface(
                        color = CharcoalElevated,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GraphiticBorder, RoundedCornerShape(20.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Select Demo Studio Account",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite,
                            )
                            existingUsers.take(4).forEach { user ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(ObsidianBlack)
                                        .border(1.dp, GraphiticBorder, RoundedCornerShape(14.dp))
                                        .clickable { onSignInExisting(user.id) }
                                        .padding(12.dp)
                                        .testTag("signin_user_${user.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    StudioAvatar(
                                        displayName = user.displayName,
                                        avatarRes = user.avatarRes,
                                        avatarUri = user.avatarUri,
                                        size = 44.dp,
                                        isVerified = user.isVerified,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(user.displayName, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                                        Text("${user.handle} • ${user.role.name}", style = MaterialTheme.typography.labelSmall, color = MutedAsh)
                                    }
                                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = "Sign in", tint = PureWhite)
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        color = CharcoalElevated,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GraphiticBorder, RoundedCornerShape(20.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(CircleShape)
                                    .background(ObsidianBlack)
                                    .border(1.dp, PureWhite, CircleShape)
                                    .clickable {
                                        avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (avatarUri != null) {
                                    StudioAvatar(displayName = displayName.ifBlank { "AM" }, avatarUri = avatarUri, size = 76.dp)
                                } else {
                                    Icon(Icons.Filled.PhotoLibrary, contentDescription = "Pick avatar", tint = PureWhite)
                                }
                            }
                            Text("Tap to pick profile photo", style = MaterialTheme.typography.labelSmall, color = SilverMist)

                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                label = { Text("Display Name") },
                                placeholder = { Text("Elena Vance") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("signup_name_input"),
                            )
                            OutlinedTextField(
                                value = handle,
                                onValueChange = { handle = it },
                                label = { Text("Username") },
                                placeholder = { Text("@elena.studio") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("signup_handle_input"),
                            )
                            OutlinedTextField(
                                value = bio,
                                onValueChange = { if (it.length <= 300) bio = it },
                                label = { Text("Bio (${bio.length}/300)") },
                                placeholder = { Text("Cinematographer & sound designer") },
                                minLines = 2,
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Button(
                                onClick = { onSignUpNewProfile(displayName, handle, bio, avatarUri) },
                                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBlack),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("create_profile_submit_button"),
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Create Demo Profile", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
