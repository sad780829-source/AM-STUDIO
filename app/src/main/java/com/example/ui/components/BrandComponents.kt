package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverMist
import com.example.ui.theme.StudioDeepSpace
import com.example.ui.theme.StudioElectricBlue
import com.example.ui.theme.StudioLavenderText
import com.example.ui.theme.StudioNeonViolet
import com.example.ui.theme.StudioRoyalPurple
import kotlinx.coroutines.delay

val StudioBrandGradient: Brush
    get() = Brush.linearGradient(
        colors = listOf(StudioElectricBlue, StudioRoyalPurple, StudioNeonViolet),
    )

@Composable
fun AMStudioBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(StudioBrandGradient),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.18f)) {
            val w = this.size.width
            val h = this.size.height
            val path = Path().apply {
                moveTo(w * 0.12f, h * 0.88f)
                lineTo(w * 0.36f, h * 0.14f)
                lineTo(w * 0.50f, h * 0.62f)
                lineTo(w * 0.66f, h * 0.14f)
                lineTo(w * 0.88f, h * 0.88f)
            }
            drawPath(
                path = path,
                color = PureWhite,
                style = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawCircle(
                color = PureWhite,
                radius = w * 0.08f,
                center = Offset(w * 0.50f, h * 0.84f),
            )
        }
    }
}

@Composable
fun StudioGradientPill(
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(StudioBrandGradient),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PureWhite,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun StudioGradientPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .background(StudioBrandGradient)
            .clickable { onClick() },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = PureWhite,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun AMStudioLaunchSplash(
    onFinished: () -> Unit,
) {
    var visible by remember { mutableStateOf(true) }
    var animateIn by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (animateIn) 1f else 0.84f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "splash_scale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (animateIn) 1f else 0f,
        animationSpec = tween(durationMillis = 360),
        label = "splash_alpha",
    )

    LaunchedEffect(Unit) {
        animateIn = true
        delay(850L)
        visible = false
        delay(260L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(animationSpec = tween(250)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(StudioRoyalPurple.copy(alpha = 0.25f), StudioDeepSpace),
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .scale(scale)
                    .alpha(alpha),
            ) {
                AMStudioBrandMark(size = 86.dp)
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "AM STUDIO",
                    color = PureWhite,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 3.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "SOCIAL • MUSIC • REELS • LIVE • CREATOR STUDIO",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioLavenderText,
                    letterSpacing = 1.2.sp,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StudioGradientPill("ANDROID • SUPABASE • REALTIME")
                }
            }
        }
    }
}
