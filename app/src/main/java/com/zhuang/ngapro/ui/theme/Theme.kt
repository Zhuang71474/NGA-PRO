package com.zhuang.ngapro.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.zhuang.ngapro.core.data.model.ThemeMode

@Immutable
data class NgaColors(
    val isDark: Boolean,
    val topBarBg: Color,
    val topBarContent: Color,
    val topBarMuted: Color,
    val canvasBg: Color,
    val cardBg: Color,
    val railBg: Color,
    val quoteBg: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val authorGold: Color,
    val accentGold: Color,
    val stickyRed: Color,
    val fabBg: Color,
    val fabIcon: Color,
    val bottomBarBg: Color,
    val statsCardBg: Color
)

val OfficialParchmentColors = NgaColors(
    isDark = false,
    topBarBg = Color(0xFF1A1A1A),
    topBarContent = Color(0xFFFFFFFF),
    topBarMuted = Color(0xFFA0A0A0),
    canvasBg = Color(0xFFF3ECCE),
    cardBg = Color(0xFFFFF8E7),
    railBg = Color(0xFFEDE4C8),
    quoteBg = Color(0xFFF3EBD3),
    divider = Color(0xFFE5DCB9),
    textPrimary = Color(0xFF2B251B),
    textSecondary = Color(0xFF8C826E),
    authorGold = Color(0xFFC7933E),
    accentGold = Color(0xFFE5A93C),
    stickyRed = Color(0xFFC84333),
    fabBg = Color(0xFF1E1E1E),
    fabIcon = Color(0xFFE5A93C),
    bottomBarBg = Color(0xFFF5EED8),
    statsCardBg = Color(0xFF262626)
)

val AmoledDarkColors = NgaColors(
    isDark = true,
    topBarBg = Color(0xFF0A0A0A),
    topBarContent = Color(0xFFF3ECE0),
    topBarMuted = Color(0xFF8C8C8C),
    canvasBg = Color(0xFF000000),
    cardBg = Color(0xFF121212),
    railBg = Color(0xFF0D0D0D),
    quoteBg = Color(0xFF1C1B18),
    divider = Color(0xFF242424),
    textPrimary = Color(0xFFEAE2D0),
    textSecondary = Color(0xFF8E8778),
    authorGold = Color(0xFFE5B153),
    accentGold = Color(0xFFE5A93C),
    stickyRed = Color(0xFFE56455),
    fabBg = Color(0xFF222222),
    fabIcon = Color(0xFFE5A93C),
    bottomBarBg = Color(0xFF0D0D0D),
    statsCardBg = Color(0xFF1B1B1B)
)

val LocalNgaColors = staticCompositionLocalOf { OfficialParchmentColors }

private val NgaLightMaterialScheme = lightColorScheme(
    primary = Color(0xFFD49B35),
    onPrimary = Color(0xFF1A1A1A),
    secondary = Color(0xFF591804),
    onSecondary = Color(0xFFFFF8E7),
    background = Color(0xFFF3ECCE),
    onBackground = Color(0xFF2B251B),
    surface = Color(0xFFFFF8E7),
    onSurface = Color(0xFF2B251B),
    surfaceVariant = Color(0xFFEDE4C8),
    onSurfaceVariant = Color(0xFF8C826E),
    outline = Color(0xFFE5DCB9)
)

private val NgaDarkMaterialScheme = darkColorScheme(
    primary = Color(0xFFE5A93C),
    onPrimary = Color(0xFF1A1A1A),
    secondary = Color(0xFFC7933E),
    onSecondary = Color(0xFF000000),
    background = Color(0xFF000000),
    onBackground = Color(0xFFEAE2D0),
    surface = Color(0xFF121212),
    onSurface = Color(0xFFEAE2D0),
    surfaceVariant = Color(0xFF1C1C1C),
    onSurfaceVariant = Color(0xFF8E8778),
    outline = Color(0xFF282828)
)

private val NgaTypography = Typography(
    titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, lineHeight = 23.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 21.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Normal, lineHeight = 14.sp)
)

@Composable
fun NgaProTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.PARCHMENT -> false
        ThemeMode.AMOLED_DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val ngaColors = if (useDark) AmoledDarkColors else OfficialParchmentColors
    val materialScheme = if (useDark) NgaDarkMaterialScheme else NgaLightMaterialScheme

    CompositionLocalProvider(LocalNgaColors provides ngaColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = NgaTypography,
            content = content
        )
    }
}
