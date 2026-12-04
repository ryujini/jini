package com.jini.meeting

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.jinisoft.jini.core.ui.JiniTheme

/** 회의실에서 눈이 편한 어두운 화면을 기본으로 씁니다. */
private val DarkColors = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF04202E),
    primaryContainer = Color(0xFF0B3A4F),
    onPrimaryContainer = Color(0xFFCDEFFF),
    secondary = Color(0xFFA78BFA),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE6EDF7),
    surface = Color(0xFF131C2E),
    onSurface = Color(0xFFE6EDF7),
    surfaceVariant = Color(0xFF1D293F),
    onSurfaceVariant = Color(0xFFAFC0D8),
    error = Color(0xFFF87171)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0369A1),
    secondary = Color(0xFF6D28D9)
)

/** 화자 라벨 색. A, B, C … 순서대로 돌려 씁니다. */
val SpeakerColors: List<Color> = listOf(
    Color(0xFF38BDF8),
    Color(0xFFF472B6),
    Color(0xFF34D399),
    Color(0xFFFBBF24),
    Color(0xFFA78BFA),
    Color(0xFFFB7185)
)

fun speakerColor(speaker: String): Color {
    val index = (speaker.firstOrNull() ?: 'A') - 'A'
    return SpeakerColors[((index % SpeakerColors.size) + SpeakerColors.size) % SpeakerColors.size]
}

/**
 * v1.0.3: 회의만의 남색 테마는 **주석으로 막아** 두고, 통합 앱에서는 홈·설정에서 고른
 * 공통 테마를 따릅니다. (단독 앱으로 분리할 때 아래 주석을 풀면 예전 모습으로 돌아옵니다.)
 */
@Composable
fun JiniMeetingTheme(content: @Composable () -> Unit) {
    // MaterialTheme(
    //     colorScheme = if (isSystemInDarkTheme()) DarkColors else DarkColors,
    //     content = content
    // )
    JiniTheme(content = content)
}
