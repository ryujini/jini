package com.jinisoft.jini.core.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** 지니 디자인 시스템 색. 종이 같은 바탕에 짙은 초록 하나, 강조에 따뜻한 주황 하나. */
object JiniColors {
    val Paper = Color(0xFFFBF7F2)
    val Card = Color(0xFFFFFFFF)
    val Ink = Color(0xFF1B1B1B)
    val Muted = Color(0xFF6B6B6B)
    val Line = Color(0xFFE8E1D8)
    val Green = Color(0xFF1F6F5C)
    val GreenSoft = Color(0xFFE6F1ED)
    val Amber = Color(0xFFD98E2B)
    val AmberSoft = Color(0xFFFBEEDC)
    val Danger = Color(0xFFB3261E)
    val DangerSoft = Color(0xFFF9E3E1)

    val DarkPaper = Color(0xFF12100E)
    val DarkCard = Color(0xFF1E1B18)
    val DarkInk = Color(0xFFF2ECE4)
    val DarkMuted = Color(0xFFB3A99C)
    val DarkLine = Color(0xFF332E29)
    val DarkGreen = Color(0xFF7FC8B3)
    val DarkGreenSoft = Color(0xFF1B2E29)
}

private val LightScheme = lightColorScheme(
    primary = JiniColors.Green,
    onPrimary = Color.White,
    primaryContainer = JiniColors.GreenSoft,
    onPrimaryContainer = JiniColors.Green,
    secondary = JiniColors.Amber,
    onSecondary = Color.White,
    secondaryContainer = JiniColors.AmberSoft,
    onSecondaryContainer = Color(0xFF6B4310),
    background = JiniColors.Paper,
    onBackground = JiniColors.Ink,
    surface = JiniColors.Card,
    onSurface = JiniColors.Ink,
    surfaceVariant = JiniColors.GreenSoft,
    onSurfaceVariant = JiniColors.Muted,
    outline = JiniColors.Line,
    error = JiniColors.Danger,
    errorContainer = JiniColors.DangerSoft,
    onErrorContainer = JiniColors.Danger
)

private val DarkScheme = darkColorScheme(
    primary = JiniColors.DarkGreen,
    onPrimary = Color(0xFF0B211B),
    primaryContainer = JiniColors.DarkGreenSoft,
    onPrimaryContainer = JiniColors.DarkGreen,
    secondary = Color(0xFFE8B573),
    onSecondary = Color(0xFF3A2408),
    secondaryContainer = Color(0xFF3A2A12),
    onSecondaryContainer = Color(0xFFF6D9AE),
    background = JiniColors.DarkPaper,
    onBackground = JiniColors.DarkInk,
    surface = JiniColors.DarkCard,
    onSurface = JiniColors.DarkInk,
    surfaceVariant = JiniColors.DarkGreenSoft,
    onSurfaceVariant = JiniColors.DarkMuted,
    outline = JiniColors.DarkLine,
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF4E1512),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val JiniTypography = Typography(
    displaySmall = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 13.5.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp)
)

/**
 * 통합 테마 (v1.0.3).
 *
 * 인자를 주지 않으면 홈·설정에서 고른 테마([JiniAppearance])를 따릅니다. 그래서 예전처럼
 * `JiniTheme { ... }` 로 감싸기만 하면 여덟 프로그램이 모두 같은 색·표면 톤으로 보입니다.
 */
@Composable
fun JiniTheme(
    mode: JiniThemeMode = rememberJiniThemeMode(),
    content: @Composable () -> Unit
) {
    val darkTheme = JiniAppearance.isDark(mode, isSystemInDarkTheme())
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = JiniTypography,
        content = content
    )
}
