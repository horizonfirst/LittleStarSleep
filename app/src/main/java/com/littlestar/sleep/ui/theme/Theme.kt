package com.littlestar.sleep.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.littlestar.sleep.data.ThemeMode

data class GlassColors(
    val isDark: Boolean,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassBorder: Color,
    val navBarFill: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val chipSurface: Color,
    val refreshedBg: Color,
    val mildBg: Color,
    val heavyBg: Color,
    val pendingBg: Color
)

val LocalGlassColors = staticCompositionLocalOf {
    DayGlassColors
}

private val DayGlassColors = GlassColors(
    isDark = false,
    bgTop = CartoonDayBgTop,
    bgMid = CartoonDayBgMid,
    bgBottom = CartoonDayBgBottom,
    glassFillTop = Color(0xCCFFFFFF),
    glassFillBottom = Color(0x99FFFFFF),
    glassBorder = Color(0xE6FFFFFF),
    navBarFill = Color(0xDCFFFFFF),
    textPrimary = Color(0xFF23254A),
    textSecondary = Color(0xFF5D6384),
    chipSurface = Color(0x99EEF2FF),
    refreshedBg = StatusRefreshedBgDay,
    mildBg = StatusMildBgDay,
    heavyBg = StatusHeavyBgDay,
    pendingBg = StatusPendingBgDay
)

private val NightGlassColors = GlassColors(
    isDark = true,
    bgTop = CartoonNightBgTop,
    bgMid = CartoonNightBgMid,
    bgBottom = CartoonNightBgBottom,
    glassFillTop = Color(0x38FFFFFF),
    glassFillBottom = Color(0x1EFFFFFF),
    glassBorder = Color(0x45FFFFFF),
    navBarFill = Color(0xCC1E2248),
    textPrimary = Color(0xFFF3F4FF),
    textSecondary = Color(0xFFB4BCD9),
    chipSurface = Color(0x33A5B4FC),
    refreshedBg = StatusRefreshedBgNight,
    mildBg = StatusMildBgNight,
    heavyBg = StatusHeavyBgNight,
    pendingBg = StatusPendingBgNight
)

private val DayMaterialScheme = lightColorScheme(
    primary = CartoonPrimaryDay,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = CartoonPrimaryDark,
    secondary = CartoonPink,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE4EE),
    onSecondaryContainer = Color(0xFF831843),
    tertiary = CartoonMint,
    background = CartoonDayBgMid,
    onBackground = Color(0xFF23254A),
    surface = Color(0xE6FFFFFF),
    onSurface = Color(0xFF23254A),
    surfaceVariant = Color(0x99EEF2FF),
    onSurfaceVariant = Color(0xFF5D6384)
)

private val NightMaterialScheme = darkColorScheme(
    primary = CartoonPrimaryNight,
    onPrimary = Color(0xFF1A1D42),
    primaryContainer = Color(0xFF31356E),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFFFF9EBB),
    onSecondary = Color(0xFF3E1023),
    secondaryContainer = Color(0xFF5A2541),
    onSecondaryContainer = Color(0xFFFFD8E4),
    tertiary = Color(0xFF5EEAD4),
    background = CartoonNightBgMid,
    onBackground = Color(0xFFF3F4FF),
    surface = Color(0xFF242856),
    onSurface = Color(0xFFF3F4FF),
    surfaceVariant = Color(0xFF32376E),
    onSurfaceVariant = Color(0xFFB4BCD9)
)

@Composable
fun LittleStarSleepTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DAY -> false
        ThemeMode.NIGHT -> true
    }
    val glassColors = if (useDark) NightGlassColors else DayGlassColors
    val scheme = if (useDark) NightMaterialScheme else DayMaterialScheme

    CompositionLocalProvider(LocalGlassColors provides glassColors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            content = content
        )
    }
}
