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
    val isUltraDark: Boolean,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassBorder: Color,
    val dialogFillTop: Color,
    val dialogFillBottom: Color,
    val dialogBorder: Color,
    val navBarFill: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val chipSurface: Color,
    val refreshedBg: Color,
    val mildBg: Color,
    val heavyBg: Color,
    val pendingBg: Color
)

val LocalGlassColors = staticCompositionLocalOf { DayGlassColors }

private val DayGlassColors = GlassColors(
    isDark = false,
    isUltraDark = false,
    bgTop = CartoonDayBgTop,
    bgMid = CartoonDayBgMid,
    bgBottom = CartoonDayBgBottom,
    glassFillTop = Color(0xCCFFFFFF),
    glassFillBottom = Color(0x99FFFFFF),
    glassBorder = Color(0xE6FFFFFF),
    dialogFillTop = Color(0xFAF7F9FF),
    dialogFillBottom = Color(0xFAF2EEFF),
    dialogBorder = Color(0xFFFFFFFF),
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
    isUltraDark = false,
    bgTop = CartoonNightBgTop,
    bgMid = CartoonNightBgMid,
    bgBottom = CartoonNightBgBottom,
    glassFillTop = Color(0x38FFFFFF),
    glassFillBottom = Color(0x1EFFFFFF),
    glassBorder = Color(0x45FFFFFF),
    dialogFillTop = Color(0xFC222752),
    dialogFillBottom = Color(0xFC191D42),
    dialogBorder = Color(0x66A5B4FC),
    navBarFill = Color(0xCC1E2248),
    textPrimary = Color(0xFFF3F4FF),
    textSecondary = Color(0xFFB4BCD9),
    chipSurface = Color(0x33A5B4FC),
    refreshedBg = StatusRefreshedBgNight,
    mildBg = StatusMildBgNight,
    heavyBg = StatusHeavyBgNight,
    pendingBg = StatusPendingBgNight
)

/** 卧室极暗护眼模式（深邃低亮度 OLED 友好色，半夜单手打卡绝不刺眼） */
private val UltraDarkGlassColors = GlassColors(
    isDark = true,
    isUltraDark = true,
    bgTop = Color(0xFF06070D),
    bgMid = Color(0xFF0A0C16),
    bgBottom = Color(0xFF07080F),
    glassFillTop = Color(0x16FFFFFF),
    glassFillBottom = Color(0x0DFFFFFF),
    glassBorder = Color(0x22FFFFFF),
    dialogFillTop = Color(0xFE111424),
    dialogFillBottom = Color(0xFE0B0D18),
    dialogBorder = Color(0x38818CF8),
    navBarFill = Color(0xE60D0F1B),
    textPrimary = Color(0xFFC5CBE0),
    textSecondary = Color(0xFF7D85A3),
    chipSurface = Color(0x20818CF8),
    refreshedBg = Color(0x222E9E5B),
    mildBg = Color(0x22F59E0B),
    heavyBg = Color(0x22EF476F),
    pendingBg = Color(0x227C85A2)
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
    surface = Color(0xFAFFFFFF),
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

private val UltraDarkMaterialScheme = darkColorScheme(
    primary = Color(0xFF818CF8),
    onPrimary = Color(0xFF0A0C16),
    primaryContainer = Color(0xFF1A1E38),
    onPrimaryContainer = Color(0xFFC5CBE0),
    secondary = Color(0xFFD47B96),
    onSecondary = Color(0xFF1A0A10),
    secondaryContainer = Color(0xFF2A1822),
    onSecondaryContainer = Color(0xFFD8B4C2),
    tertiary = Color(0xFF4CA69A),
    background = Color(0xFF080A12),
    onBackground = Color(0xFFC5CBE0),
    surface = Color(0xFF111424),
    onSurface = Color(0xFFC5CBE0),
    surfaceVariant = Color(0xFF181C30),
    onSurfaceVariant = Color(0xFF7D85A3)
)

@Composable
fun LittleStarSleepTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    ultraDarkNight: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DAY -> false
        ThemeMode.NIGHT -> true
    }
    val glassColors = when {
        !useDark -> DayGlassColors
        ultraDarkNight -> UltraDarkGlassColors
        else -> NightGlassColors
    }
    val scheme = when {
        !useDark -> DayMaterialScheme
        ultraDarkNight -> UltraDarkMaterialScheme
        else -> NightMaterialScheme
    }

    CompositionLocalProvider(LocalGlassColors provides glassColors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            content = content
        )
    }
}
