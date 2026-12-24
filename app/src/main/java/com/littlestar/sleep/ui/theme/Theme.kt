package com.littlestar.sleep.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = NightIndigo,
    onPrimary = Color.White,
    primaryContainer = SoftLavender,
    onPrimaryContainer = DeepTwilight,
    secondary = WarmCoral,
    onSecondary = Color.White,
    secondaryContainer = SoftPeach,
    onSecondaryContainer = Color(0xFF5D2900),
    background = WarmSurface,
    onBackground = TextPrimary,
    surface = CardSurface,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFFEEF0F7),
    onSurfaceVariant = TextSecondary
)

@Composable
fun LittleStarSleepTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = AppTypography,
        content = content
    )
}
