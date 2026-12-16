package com.example.ui.components

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.GraphiticBorder
import com.example.ui.theme.MutedAsh
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SilverMist
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun StudioAvatar(
    displayName: String,
    @DrawableRes avatarRes: Int? = null,
    avatarUri: String? = null,
    size: Dp = 44.dp,
    isVerified: Boolean = false,
    hasStoryRing: Boolean = false,
    isStoryViewed: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val ringBrush = when {
        !hasStoryRing -> null
        isStoryViewed -> Brush.linearGradient(listOf(GraphiticBorder, MutedAsh))
        else -> Brush.linearGradient(listOf(PureWhite, SilverMist, PureWhite))
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        val innerModifier = if (ringBrush != null) {
            Modifier
                .fillMaxSize()
                .border(width = 2.dp, brush = ringBrush, shape = CircleShape)
                .padding(3.dp)
                .clip(CircleShape)
        } else {
            Modifier
                .fillMaxSize()
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                .clip(CircleShape)
        }

        Box(
            modifier = innerModifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            when {
                !avatarUri.isNullOrBlank() -> {
                    AsyncImage(
                        model = Uri.parse(avatarUri),
                        contentDescription = "$displayName avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                avatarRes != null -> {
                    Image(
                        painter = painterResource(id = avatarRes),
                        contentDescription = "$displayName avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                else -> {
                    val initials = displayName
                        .split(" ")
                        .take(2)
                        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                        .joinToString("")
                        .ifEmpty { "AM" }
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        if (isVerified) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(ObsidianBlack)
                    .padding(1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Verified,
                    contentDescription = "Verified creator",
                    tint = PureWhite,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
fun MonochromeMediaSurface(
    @DrawableRes mediaRes: Int? = null,
    mediaUri: String? = null,
    filterStyle: String = "35mm Noir",
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val colorMatrix = remember(filterStyle) {
        ColorMatrix().apply {
            setToSaturation(0f)
        }
    }
    Box(
        modifier = modifier.background(ObsidianBlack),
        contentAlignment = Alignment.Center,
    ) {
        when {
            !mediaUri.isNullOrBlank() -> {
                AsyncImage(
                    model = Uri.parse(mediaUri),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.colorMatrix(colorMatrix),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            mediaRes != null -> {
                Image(
                    painter = painterResource(id = mediaRes),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.colorMatrix(colorMatrix),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFF1A1A20), Color(0xFF070709))
                        )
                    )
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.45f
                    for (i in 1..5) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.06f),
                            radius = size.minDimension * 0.12f * i,
                            center = Offset(cx, cy),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WaveformVisualizer(
    isPlaying: Boolean,
    seed: Int,
    barCount: Int = 28,
    accentColor: Color = PureWhite,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "waveform")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )

    Canvas(modifier = modifier) {
        val step = size.width / barCount
        val barWidth = (step * 0.55f).coerceAtLeast(2.dp.toPx())
        for (i in 0 until barCount) {
            val base = 0.25f + 0.55f * abs(sin((i + seed) * 0.65f))
            val animated = if (isPlaying) {
                (base * (0.65f + 0.35f * abs(sin(phase + i * 0.45f)))).coerceIn(0.18f, 1f)
            } else {
                base.coerceIn(0.18f, 0.85f)
            }
            val barHeight = size.height * animated
            val top = (size.height - barHeight) / 2f
            drawRoundRect(
                color = accentColor.copy(alpha = if (isPlaying) 0.92f else 0.55f),
                topLeft = Offset(i * step, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
fun ReportAndBlockDialog(
    targetLabel: String,
    canBlockUser: Boolean,
    onDismiss: () -> Unit,
    onSubmitReport: (reason: String) -> Unit,
    onBlockUser: () -> Unit,
) {
    val reasons = listOf(
        "Harassment or hate speech",
        "Spam or misleading promotion",
        "Copyright or unauthorized audio/video",
        "Privacy violation or impersonation",
    )
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var customNote by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalElevated,
        titleContentColor = PureWhite,
        textContentColor = SilverMist,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Flag, contentDescription = null, tint = PureWhite)
                Spacer(Modifier.width(8.dp))
                Text("Safety & Moderation", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Report $targetLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PureWhite,
                    fontWeight = FontWeight.SemiBold,
                )
                reasons.forEach { reason ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedReason = reason }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason },
                        )
                        Text(reason, style = MaterialTheme.typography.bodySmall, color = SilverMist)
                    }
                }
                OutlinedTextField(
                    value = customNote,
                    onValueChange = { customNote = it },
                    label = { Text("Additional details (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                if (canBlockUser) {
                    OutlinedButton(
                        onClick = {
                            onBlockUser()
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("block_user_button"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalRed),
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Block Account Immediately")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalReason = if (customNote.isBlank()) selectedReason else "$selectedReason — $customNote"
                    onSubmitReport(finalReason)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = ObsidianBlack),
                modifier = Modifier.testTag("submit_report_button"),
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SilverMist)
            }
        },
    )
}
