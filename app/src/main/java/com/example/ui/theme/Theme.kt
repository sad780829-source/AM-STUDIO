package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkMonochromeColorScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = ObsidianBlack,
    primaryContainer = CharcoalElevated,
    onPrimaryContainer = PureWhite,
    secondary = SilverMist,
    onSecondary = ObsidianBlack,
    secondaryContainer = CarbonSurface,
    onSecondaryContainer = SilverMist,
    tertiary = PureWhite,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = PureWhite,
    surface = CarbonSurface,
    onSurface = PureWhite,
    surfaceVariant = CharcoalElevated,
    onSurfaceVariant = MutedAsh,
    outline = GraphiticBorder,
    outlineVariant = DimSteel,
    error = SignalRed,
    onError = PureWhite,
)

private val LightMonochromeColorScheme = lightColorScheme(
    primary = InkBlack,
    onPrimary = PureWhite,
    primaryContainer = LightElevated,
    onPrimaryContainer = InkBlack,
    secondary = InkSecondary,
    onSecondary = PureWhite,
    secondaryContainer = LightSurface,
    onSecondaryContainer = InkBlack,
    tertiary = InkBlack,
    onTertiary = PureWhite,
    background = LightCanvas,
    onBackground = InkBlack,
    surface = LightSurface,
    onSurface = InkBlack,
    surfaceVariant = LightElevated,
    onSurfaceVariant = InkSecondary,
    outline = LightBorder,
    outlineVariant = SilverMist,
    error = SignalRed,
    onError = PureWhite,
)

val AMStudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AMStudioTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkMonochromeColorScheme else LightMonochromeColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AMStudioTypography,
        shapes = AMStudioShapes,
        content = content,
    )
}
