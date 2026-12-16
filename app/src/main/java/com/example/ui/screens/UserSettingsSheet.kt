package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BackendArchitectureBlueprint
import com.example.data.supabase.SupabaseConnectionTestResult
import com.example.model.CreatorUser
import com.example.model.UserSettings
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.GraphiticBorder
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SilverMist
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserSettingsSheet(
    currentUser: CreatorUser,
    blockedUsers: List<CreatorUser>,
    userSettings: UserSettings,
    isSupabaseConfigured: Boolean,
    isLiveSupabaseSession: Boolean,
    isTestingConnection: Boolean,
    connectionTestResult: SupabaseConnectionTestResult?,
    authEmail: String? = null,
    isEmailVerified: Boolean = false,
    rememberSession: Boolean = true,
    onRememberSessionChange: (Boolean) -> Unit = {},
    onChangePassword: (newPassword: String, confirmPassword: String) -> Unit = { _, _ -> },
    onResendVerificationEmail: (email: String) -> Unit = {},
    onRefreshVerificationStatus: () -> Unit = {},
    onDismiss: () -> Unit,
    onUpdateUserSettings: ((UserSettings) -> UserSettings) -> Unit,
    onUpdatePrivacy: (Boolean) -> Unit,
    onClearRecentlyPlayed: () -> Unit,
    onUnblockUser: (String) -> Unit,
    onRefreshSupabase: () -> Unit,
    onTestConnection: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onOpenPolicies: () -> Unit = {},
    onSignOut: () -> Unit,
) {
    var showArchitectureDetails by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        contentColor = PureWhite,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Studio Settings", style = MaterialTheme.typography.headlineSmall, color = PureWhite, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (isLiveSupabaseSession) "Synced live with Supabase • ${currentUser.handle}" else "Local studio preferences • ${currentUser.handle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLiveSupabaseSession) SignalRed else SilverMist,
                        )
                    }
                    MusicTagBadge(
                        label = currentUser.role.name,
                        isRed = true,
                    )
                }

                // 0. Account & Security
                SettingsSectionHeader(title = "Account & Security", icon = Icons.Filled.VerifiedUser)
                Surface(
                    color = ObsidianBlack,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, GraphiticBorder, RoundedCornerShape(14.dp)),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (isLiveSupabaseSession && !authEmail.isNullOrBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(authEmail, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                                    Text(
                                        text = if (isEmailVerified) "Email verified" else "Email verification pending",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isEmailVerified) SilverMist else SignalRed,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.MarkEmailRead,
                                    contentDescription = if (isEmailVerified) "Email verified" else "Email pending",
                                    tint = if (isEmailVerified) PureWhite else SignalRed,
                                )
                            }
                            if (!isEmailVerified) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { onResendVerificationEmail(authEmail) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                                    ) {
                                        Text("Resend Email", color = PureWhite)
                                    }
                                    OutlinedButton(
                                        onClick = onRefreshVerificationStatus,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                                    ) {
                                        Text("Check Status", color = PureWhite)
                                    }
                                }
                            }
                            HorizontalDivider(color = GraphiticBorder)
                        }

                        SettingsInlineToggleRow(
                            title = "Remember Login Session",
                            subtitle = if (rememberSession) "Keep signed in on this device" else "Require sign-in next app launch",
                            checked = rememberSession,
                            onCheckedChange = onRememberSessionChange,
                            modifier = Modifier.testTag("settings_remember_session_switch"),
                        )

                        OutlinedButton(
                            onClick = { showChangePasswordDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("settings_change_password_button"),
                        ) {
                            Icon(Icons.Filled.Key, contentDescription = null, tint = SignalRed, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Change Password", color = PureWhite)
                        }
                    }
                }

                // 1. Appearance
                SettingsSectionHeader(title = "Appearance", icon = Icons.Filled.DarkMode)
                SettingsToggleCard(
                    title = "Theme Polarity",
                    subtitle = if (userSettings.darkTheme) "Obsidian Dark (Black & Red)" else "Editorial Light",
                    checked = userSettings.darkTheme,
                    onCheckedChange = { checked -> onUpdateUserSettings { it.copy(darkTheme = checked) } },
                    modifier = Modifier.testTag("settings_dark_theme_switch"),
                )

                // 2. Audio & Music Playback
                SettingsSectionHeader(title = "Audio & Music Playback", icon = Icons.Filled.GraphicEq)
                Surface(
                    color = ObsidianBlack,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, GraphiticBorder, RoundedCornerShape(14.dp)),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Default Playback Speed", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(0.85f, 1.0f, 1.25f, 1.5f).forEach { speed ->
                                val selected = abs(userSettings.defaultPlaybackSpeed - speed) < 0.03f
                                Surface(
                                    color = if (selected) SignalRed else CharcoalElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .border(1.dp, if (selected) SignalRed else GraphiticBorder, RoundedCornerShape(10.dp))
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onUpdateUserSettings { it.copy(defaultPlaybackSpeed = speed) }
                                        }
                                        .testTag("settings_speed_${formatSpeedLabel(speed)}"),
                                ) {
                                    Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                        Text("${formatSpeedLabel(speed)}x", style = MaterialTheme.typography.labelMedium, color = PureWhite, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = GraphiticBorder)

                        SettingsInlineToggleRow(
                            title = "Autoplay Next Track",
                            subtitle = "Automatically advance through albums & playlists",
                            checked = userSettings.autoplayNext,
                            onCheckedChange = { checked -> onUpdateUserSettings { it.copy(autoplayNext = checked) } },
                        )

                        SettingsInlineToggleRow(
                            title = "High-Quality Audio Streaming",
                            subtitle = "Prefer lossless / high-bitrate Supabase audio streams",
                            checked = userSettings.highQualityAudio,
                            onCheckedChange = { checked -> onUpdateUserSettings { it.copy(highQualityAudio = checked) } },
                        )

                        SettingsInlineToggleRow(
                            title = "Save Recently Played History",
                            subtitle = "Sync listening history across your studio devices",
                            checked = userSettings.saveListeningHistory,
                            onCheckedChange = { checked -> onUpdateUserSettings { it.copy(saveListeningHistory = checked) } },
                        )

                        OutlinedButton(
                            onClick = onClearRecentlyPlayed,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("settings_clear_history_button"),
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = SignalRed, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear Recently Played History", color = PureWhite)
                        }
                    }
                }

                // 3. Privacy & Safety
                SettingsSectionHeader(title = "Privacy & Safety", icon = Icons.Filled.Lock)
                SettingsToggleCard(
                    title = "Private Account",
                    subtitle = "Syncs profile visibility in Supabase",
                    checked = currentUser.isPrivateAccount,
                    onCheckedChange = onUpdatePrivacy,
                    modifier = Modifier.testTag("settings_private_account_switch"),
                )
                SettingsToggleCard(
                    title = "Show Online Status",
                    subtitle = "Allow contacts to see active presence in chat",
                    checked = userSettings.showOnlineStatus,
                    onCheckedChange = { checked -> onUpdateUserSettings { it.copy(showOnlineStatus = checked) } },
                    modifier = Modifier.testTag("settings_online_status_switch"),
                )

                Text("Blocked Accounts (${blockedUsers.size})", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                if (blockedUsers.isEmpty()) {
                    Text("No blocked accounts. You can block accounts from any post or chat.", style = MaterialTheme.typography.bodySmall, color = MutedAsh)
                } else {
                    blockedUsers.forEach { blocked ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianBlack)
                                .border(1.dp, GraphiticBorder, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(blocked.displayName, style = MaterialTheme.typography.bodyMedium, color = PureWhite)
                                Text(blocked.handle, style = MaterialTheme.typography.labelSmall, color = MutedAsh)
                            }
                            OutlinedButton(
                                onClick = { onUnblockUser(blocked.id) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Text("Unblock", color = PureWhite)
                            }
                        }
                    }
                }

                // 4. Notifications
                SettingsSectionHeader(title = "Notifications", icon = Icons.Filled.Notifications)
                Surface(
                    color = ObsidianBlack,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, GraphiticBorder, RoundedCornerShape(14.dp)),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SettingsInlineToggleRow(
                            title = "Likes & Comments",
                            subtitle = "Notify on reel & track engagement",
                            checked = userSettings.notifyLikesComments,
                            onCheckedChange = { checked -> onUpdateUserSettings { it.copy(notifyLikesComments = checked) } },
                        )
                        SettingsInlineToggleRow(
                            title = "New Followers",
                            subtitle = "Notify when creators follow your studio",
                            checked = userSettings.notifyFollowers,
                            onCheckedChange = { checked -> onUpdateUserSettings { it.copy(notifyFollowers = checked) } },
                        )
                        SettingsInlineToggleRow(
                            title = "Messages & Calls",
                            subtitle = "Real-time chat messages and WebRTC call alerts",
                            checked = userSettings.notifyMessagesCalls,
                            onCheckedChange = { checked -> onUpdateUserSettings { it.copy(notifyMessagesCalls = checked) } },
                        )
                    }
                }

                HorizontalDivider(color = GraphiticBorder)

                // 5. Supabase Sync & Architecture
                SettingsSectionHeader(title = "Supabase Cloud & Diagnostics", icon = Icons.Filled.CloudQueue)
                Text(
                    stringResource(R.string.firebase_ready_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverMist,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (isLiveSupabaseSession) {
                        Button(
                            onClick = onRefreshSupabase,
                            colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("settings_sync_now_button"),
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sync Now")
                        }
                    }
                    OutlinedButton(
                        onClick = onTestConnection,
                        enabled = !isTestingConnection,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("settings_test_supabase_button"),
                    ) {
                        Text(
                            text = if (isTestingConnection) "Testing..." else "Test Connection",
                            color = PureWhite,
                        )
                    }
                }

                connectionTestResult?.let { res ->
                    Surface(
                        color = ObsidianBlack,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (res.isSuccess) PureWhite else SignalRed, RoundedCornerShape(12.dp)),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = if (res.isSuccess) "Supabase Verified (${res.latencyMs}ms • ${res.keyKind})" else "Supabase Check (${res.keyKind})",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (res.isSuccess) PureWhite else SignalRed,
                            )
                            Text("Auth: ${res.authStatus}", style = MaterialTheme.typography.labelSmall, color = SilverMist)
                            Text("Database: ${res.databaseStatus}", style = MaterialTheme.typography.labelSmall, color = MutedAsh)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showArchitectureDetails = !showArchitectureDetails }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Architecture Layers", style = MaterialTheme.typography.titleSmall, color = PureWhite)
                    Icon(
                        imageVector = if (showArchitectureDetails) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Toggle architecture details",
                        tint = SilverMist,
                    )
                }

                AnimatedVisibility(visible = showArchitectureDetails) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BackendArchitectureBlueprint.buildLayers(
                            isSupabaseConfigured = isSupabaseConfigured,
                            isLiveSession = isLiveSupabaseSession,
                        ).forEach { layer ->
                            Surface(
                                color = ObsidianBlack,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, GraphiticBorder, RoundedCornerShape(12.dp)),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(layer.title, style = MaterialTheme.typography.labelLarge, color = PureWhite)
                                        Text(layer.statusLabel, style = MaterialTheme.typography.labelSmall, color = SilverMist)
                                    }
                                    Text(layer.technology, style = MaterialTheme.typography.bodySmall, color = PureWhite)
                                    Text(layer.securityModel, style = MaterialTheme.typography.labelSmall, color = MutedAsh)
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = GraphiticBorder)

                // Quick Navigation & Sign Out
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenWallet()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("settings_open_studio_button"),
                    ) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp), tint = PureWhite)
                        Spacer(Modifier.width(6.dp))
                        Text("Creator Studio", color = PureWhite)
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenAdminPanel()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("settings_open_admin_button"),
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp), tint = PureWhite)
                        Spacer(Modifier.width(6.dp))
                        Text("Admin", color = PureWhite)
                    }
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenPolicies()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_open_policies_button"),
                ) {
                    Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(16.dp), tint = PureWhite)
                    Spacer(Modifier.width(6.dp))
                    Text("Policies, Copyright & Appeals", color = PureWhite)
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onSignOut()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = SignalRed, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out / Switch Studio Account", color = SignalRed)
                }
            }
        }
    }

    if (showChangePasswordDialog) {
        var newPass by remember { mutableStateOf("") }
        var confirmPass by remember { mutableStateOf("") }
        var showPass by remember { mutableStateOf(false) }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showChangePasswordDialog = false },
            containerColor = CharcoalElevated,
            titleContentColor = PureWhite,
            textContentColor = SilverMist,
            title = { Text("Update Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = {
                            newPass = it
                            errorMsg = null
                        },
                        label = { Text("New Password") },
                        placeholder = { Text("Minimum 6 characters") },
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(
                                    imageVector = if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = "Toggle password visibility",
                                    tint = SilverMist,
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_new_password_input"),
                    )
                    OutlinedTextField(
                        value = confirmPass,
                        onValueChange = {
                            confirmPass = it
                            errorMsg = null
                        },
                        label = { Text("Confirm Password") },
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_confirm_password_input"),
                    )
                    if (!errorMsg.isNullOrBlank()) {
                        Text(errorMsg!!, style = MaterialTheme.typography.labelSmall, color = SignalRed)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val err = com.example.data.supabase.AuthValidator.validatePassword(newPass, confirmPass)
                        if (err != null) {
                            errorMsg = err
                        } else {
                            onChangePassword(newPass, confirmPass)
                            showChangePasswordDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalRed, contentColor = PureWhite),
                    modifier = Modifier.testTag("settings_save_password_button"),
                ) {
                    Text("Update")
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangePasswordDialog = false }) {
                    Text("Cancel", color = SilverMist)
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionHeader(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = SignalRed, modifier = Modifier.size(18.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = PureWhite, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SettingsToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = ObsidianBlack,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, GraphiticBorder, RoundedCornerShape(14.dp)),
    ) {
        SettingsInlineToggleRow(
            title = title,
            subtitle = subtitle,
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier.padding(14.dp),
        )
    }
}

@Composable
private fun SettingsInlineToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = PureWhite)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = SilverMist)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = SignalRed,
            ),
        )
    }
}
