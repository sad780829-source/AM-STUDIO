package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.calls.WebRtcVideoSurface
import com.example.model.ActiveCallState
import com.example.model.CallStatus
import com.example.ui.components.StudioAvatar
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.GraphiticBorder
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SilverMist
import org.webrtc.EglBase
import org.webrtc.VideoTrack

@Composable
fun ActiveCallOverlay(
    call: ActiveCallState,
    localVideoTrack: VideoTrack?,
    remoteVideoTrack: VideoTrack?,
    eglContext: EglBase.Context?,
    onAcceptCall: () -> Unit,
    onRejectCall: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onFlipCamera: () -> Unit,
    onEndCall: () -> Unit,
) {
    val context = LocalContext.current
    var pendingAcceptAfterPermission by remember(call.callId) { mutableStateOf(false) }

    fun hasMediaPermissions(): Boolean {
        val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        val camOk = !call.isVideo || ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        return micOk && camOk
    }

    fun buildNeededPermissions(): Array<String> = buildList {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            add(Manifest.permission.RECORD_AUDIO)
        }
        if (call.isVideo && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            add(Manifest.permission.CAMERA)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        if (pendingAcceptAfterPermission) {
            pendingAcceptAfterPermission = false
            if (hasMediaPermissions()) {
                onAcceptCall()
            }
        }
    }

    BackHandler(enabled = true) {
        if (call.status == CallStatus.INCOMING_RINGING) {
            onRejectCall()
        } else {
            onEndCall()
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "call_pulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(tween(1050), RepeatMode.Reverse),
        label = "pulse_scale",
    )

    val statusText = when (call.status) {
        CallStatus.INCOMING_RINGING -> if (call.isVideo) "Incoming encrypted video call" else "Incoming encrypted voice call"
        CallStatus.RINGING -> call.iceStateLabel.ifBlank { "Ringing ${call.peerName}..." }
        CallStatus.CONNECTING -> call.iceStateLabel.ifBlank { "Negotiating DTLS-SRTP..." }
        CallStatus.CONNECTED -> {
            val m = call.durationSec / 60
            val s = call.durationSec % 60
            "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
        }
        CallStatus.FAILED -> call.errorMessage ?: "WebRTC call failed"
        CallStatus.REJECTED -> "Call declined"
        CallStatus.MISSED -> "No answer"
        else -> "Call ended"
    }

    val showRemoteVideo = call.isVideo && remoteVideoTrack != null && eglContext != null
    val showLocalPip = call.isVideo && localVideoTrack != null && eglContext != null && call.isCameraEnabled

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF141418), ObsidianBlack)
                )
            ),
    ) {
        if (showRemoteVideo) {
            WebRtcVideoSurface(
                videoTrack = remoteVideoTrack,
                eglContext = eglContext,
                mirror = false,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("remote_video_surface"),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                ObsidianBlack.copy(alpha = 0.65f),
                                Color.Transparent,
                                ObsidianBlack.copy(alpha = 0.78f),
                            )
                        )
                    ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                color = CharcoalElevated.copy(alpha = 0.92f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.border(1.dp, GraphiticBorder, RoundedCornerShape(20.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = PureWhite, modifier = Modifier.size(14.dp))
                    Text(
                        text = if (call.status == CallStatus.INCOMING_RINGING) {
                            "${if (call.isVideo) "INCOMING VIDEO" else "INCOMING VOICE"} • ${call.securityFingerprint}"
                        } else {
                            call.securityFingerprint
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMist,
                    )
                }
            }

            if (showLocalPip) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    Surface(
                        color = ObsidianBlack,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(width = 112.dp, height = 160.dp)
                            .border(1.dp, GraphiticBorder, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("local_video_pip"),
                    ) {
                        WebRtcVideoSurface(
                            videoTrack = localVideoTrack,
                            eglContext = eglContext,
                            mirror = call.isFrontCamera,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            if (!showRemoteVideo) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(136.dp)
                                .scale(
                                    if (call.status == CallStatus.RINGING || call.status == CallStatus.INCOMING_RINGING) {
                                        pulse
                                    } else {
                                        1f
                                    }
                                )
                                .clip(CircleShape)
                                .border(
                                    width = 1.5.dp,
                                    color = if (call.status == CallStatus.INCOMING_RINGING) OnlineGreen.copy(alpha = 0.5f) else PureWhite.copy(alpha = 0.25f),
                                    shape = CircleShape,
                                ),
                        )
                        StudioAvatar(
                            displayName = call.peerName,
                            size = 104.dp,
                            isVerified = true,
                        )
                    }

                    Text(
                        text = call.peerName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = PureWhite,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = call.peerHandle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverMist,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (call.status == CallStatus.FAILED) SignalRed else PureWhite,
                        textAlign = TextAlign.Center,
                    )

                    if (call.errorMessage != null) {
                        Surface(
                            color = CharcoalElevated,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .widthIn(max = 360.dp)
                                .border(1.dp, SignalRed.copy(alpha = 0.7f), RoundedCornerShape(16.dp)),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = SignalRed, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = call.errorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PureWhite,
                                    )
                                }
                                if (!hasMediaPermissions()) {
                                    Button(
                                        onClick = {
                                            pendingAcceptAfterPermission = call.status == CallStatus.INCOMING_RINGING
                                            val missing = buildNeededPermissions()
                                            if (missing.isNotEmpty()) {
                                                permissionsLauncher.launch(missing)
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = PureWhite,
                                            contentColor = ObsidianBlack,
                                        ),
                                        modifier = Modifier.testTag("grant_call_permissions_button"),
                                    ) {
                                        Text("Grant Permissions")
                                    }
                                }
                            }
                        }
                    } else if (call.isVideo) {
                        Surface(
                            color = CharcoalElevated.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.border(1.dp, GraphiticBorder, RoundedCornerShape(16.dp)),
                        ) {
                            Text(
                                text = when {
                                    call.status == CallStatus.INCOMING_RINGING -> "Encrypted 1-to-1 Video Ring"
                                    !call.isCameraEnabled -> "Camera Off"
                                    call.hasLocalVideo -> "Camera Active (${if (call.isFrontCamera) "Front" else "Rear"}) • Waiting for peer video"
                                    else -> "Preparing WebRTC Video Stream"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = SilverMist,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(call.peerName, style = MaterialTheme.typography.titleLarge, color = PureWhite)
                    Text(statusText, style = MaterialTheme.typography.labelLarge, color = PureWhite)
                }
            }

            if (call.status == CallStatus.INCOMING_RINGING) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = onRejectCall,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(SignalRed)
                                .testTag("reject_call_button"),
                        ) {
                            Icon(
                                Icons.Filled.CallEnd,
                                contentDescription = "Reject call",
                                tint = PureWhite,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Reject", style = MaterialTheme.typography.labelMedium, color = SilverMist)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = {
                                val missing = buildNeededPermissions()
                                if (hasMediaPermissions()) {
                                    if (missing.isNotEmpty()) {
                                        permissionsLauncher.launch(missing)
                                    }
                                    onAcceptCall()
                                } else {
                                    pendingAcceptAfterPermission = true
                                    permissionsLauncher.launch(missing)
                                }
                            },
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(OnlineGreen)
                                .testTag("accept_call_button"),
                        ) {
                            Icon(
                                if (call.isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                                contentDescription = "Accept call",
                                tint = ObsidianBlack,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Accept", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CallControlButton(
                            icon = if (call.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                            label = if (call.isMuted) "Unmute" else "Mute",
                            active = call.isMuted,
                            onClick = onToggleMute,
                            tag = "call_mute_button",
                        )
                        CallControlButton(
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            label = "Speaker",
                            active = call.isSpeakerOn,
                            onClick = onToggleSpeaker,
                            tag = "call_speaker_button",
                        )
                        if (call.isVideo) {
                            CallControlButton(
                                icon = if (call.isCameraEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                label = if (call.isCameraEnabled) "Camera" else "Cam Off",
                                active = !call.isCameraEnabled,
                                onClick = onToggleCamera,
                                tag = "call_camera_button",
                            )
                            CallControlButton(
                                icon = Icons.Filled.Cameraswitch,
                                label = "Flip",
                                active = false,
                                onClick = onFlipCamera,
                                tag = "call_flip_button",
                            )
                        }
                    }

                    IconButton(
                        onClick = onEndCall,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(SignalRed)
                            .testTag("end_call_button"),
                    ) {
                        Icon(
                            Icons.Filled.CallEnd,
                            contentDescription = "End call",
                            tint = PureWhite,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CallControlButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(if (active) PureWhite else CharcoalElevated)
                .border(1.dp, GraphiticBorder, CircleShape)
                .testTag(tag),
        ) {
            Icon(icon, contentDescription = label, tint = if (active) ObsidianBlack else PureWhite)
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = SilverMist)
    }
}
