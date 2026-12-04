package com.ryujini.jinijanggi.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.jinisoft.jini.core.ui.JiniTheme
import com.jinisoft.jini.core.ui.rememberJiniDarkTheme

/**
 * 화면 테마(배경·표면·글자색). 대국 중 설정에서 즉시 바꿀 수 있고, 고른 값은 저장됩니다.
 *
 * - [DARK]    다크모드   — 지금까지의 어두운 밤빛(기본값)
 * - [LIGHT]   일반모드   — 밝고 깔끔한 흰 바탕
 * - [CLASSIC] 클래식모드 — 한지(韓紙)와 원목 빛의 전통적인 따뜻한 바탕
 */
enum class AppThemeMode(val label: String, val note: String) {
    DARK("다크모드", "어두운 밤빛"),
    LIGHT("일반모드", "밝고 깔끔"),
    CLASSIC("클래식모드", "한지·원목");

    val palette: Palette get() = when (this) {
        DARK -> Palette.dark
        LIGHT -> Palette.light
        CLASSIC -> Palette.classic
    }

    companion object {
        val DEFAULT: AppThemeMode = DARK

        fun byName(name: String?): AppThemeMode =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/**
 * 한 테마의 모든 색.
 *
 * `Ink` 로 읽어 쓰는 전역 이름은 [AppPalette] 가 들고 있는 지금 테마의 값입니다.
 * (그리기 코드처럼 Composable 밖에서도 색을 읽어야 하는 곳이 있어 이렇게 둡니다.)
 */
data class Palette(
    val light: Boolean,
    val night: Color,
    val nightSoft: Color,
    val card: Color,
    val cardLine: Color,
    val gold: Color,
    val goldDeep: Color,
    val cream: Color,
    val muted: Color,
    val onAccent: Color,
    val cho: Color,
    val han: Color,
    /** 화면 위 초·한 글자에 쓰는 밝기(다크/라이트에 맞춘 톤). */
    val choBright: Color,
    val hanBright: Color,
    /** 점수·시계 알약에 쓰는 초·한 강조색. */
    val choAccent: Color,
    val hanAccent: Color,

    val woodLight: Color,
    val woodFace: Color,
    val woodFaceDark: Color,
    val woodEdge: Color,
    val woodFrame: Color,
    val woodFrameLight: Color,

    /** 화면 전체 세로 그라데이션(위 → 아래). */
    val bg: List<Color>,
    /** 유리 카드(홈) 세로 그라데이션. */
    val glass: List<Color>,
    /** 유리 카드 테두리 세로 그라데이션. */
    val glassBorder: List<Color>,
    /** 배경에 번지는 빛 세 가지. */
    val glow: List<Color>,
    /** 카드 안에서 고르지 않은 칸의 바탕. */
    val chipFill: Color,
    /** 카드 안에서 고르지 않은 칸의 테두리. */
    val chipBorder: Color,
    /** 카드 안에서 고른 칸의 바탕(금빛·강조색 번짐). */
    val selectedFill: Color,
    /** 화면 아래 고정 바 그라데이션. */
    val bottom: List<Color>,
    /** 장기판 뒤에 은은하게 번지는 빛. */
    val boardHalo: Color
) {
    companion object {
        /** 지금까지의 어두운 밤빛 — 기본값. */
        val dark = Palette(
            light = false,
            night = Color(0xFF0E1511),
            nightSoft = Color(0xFF15211A),
            card = Color(0xFF1A2720),
            cardLine = Color(0xFF2C4033),
            gold = Color(0xFFD9B56E),
            goldDeep = Color(0xFFA9832F),
            cream = Color(0xFFF3E7CD),
            muted = Color(0xFF9DB0A2),
            onAccent = Color(0xFF211809),
            cho = Color(0xFF1C6B57),
            han = Color(0xFFA62B2A),
            choBright = Color(0xFF7FB2F0),
            hanBright = Color(0xFFE88B84),
            choAccent = Color(0xFF63B9A0),
            hanAccent = Color(0xFFE08A87),
            woodLight = Color(0xFFF2DDB4),
            woodFace = Color(0xFFE7C692),
            woodFaceDark = Color(0xFFD3A96E),
            woodEdge = Color(0xFF7B5531),
            woodFrame = Color(0xFF5B3A20),
            woodFrameLight = Color(0xFF7A5231),
            bg = listOf(Color(0xFF07110E), Color(0xFF0F231B), Color(0xFF07120F)),
            glass = listOf(Color(0x26FFFFFF), Color(0x0DFFFFFF), Color(0x14FFFFFF)),
            glassBorder = listOf(Color(0x59FFFFFF), Color(0x1AFFFFFF), Color(0x0DFFFFFF)),
            glow = listOf(
                Color(0xFF1E7A5E).copy(alpha = 0.45f),
                Color(0xFF8A6A2A).copy(alpha = 0.28f),
                Color(0xFF2A9C86).copy(alpha = 0.22f)
            ),
            chipFill = Color(0x14FFFFFF),
            chipBorder = Color(0x26FFFFFF),
            selectedFill = Color(0x33D9B56E),
            bottom = listOf(Color(0xE60A1512), Color(0xFF060D0B)),
            boardHalo = Color(0xFFD9B56E).copy(alpha = 0.10f)
        )

        /** 밝고 깔끔한 흰 바탕 — 낮에 보기 좋은 기본 모드. */
        val light = Palette(
            light = true,
            night = Color(0xFFF4F7F3),
            nightSoft = Color(0xFFE9EEE8),
            card = Color(0xFFFFFFFF),
            cardLine = Color(0xFFD7E0D8),
            gold = Color(0xFF1E7A5C),
            goldDeep = Color(0xFF14563F),
            cream = Color(0xFF17211B),
            muted = Color(0xFF66766C),
            onAccent = Color(0xFFFFFFFF),
            cho = Color(0xFF17705A),
            han = Color(0xFFA62B2A),
            choBright = Color(0xFF1B4C8A),
            hanBright = Color(0xFF9E2B26),
            choAccent = Color(0xFF1F7A62),
            hanAccent = Color(0xFFA5433E),
            woodLight = Color(0xFFF2DDB4),
            woodFace = Color(0xFFE7C692),
            woodFaceDark = Color(0xFFD3A96E),
            woodEdge = Color(0xFF7B5531),
            woodFrame = Color(0xFF5B3A20),
            woodFrameLight = Color(0xFF7A5231),
            bg = listOf(Color(0xFFFBFCF9), Color(0xFFF0F4EE), Color(0xFFF7F9F4)),
            glass = listOf(Color(0xF7FFFFFF), Color(0xE6FFFFFF), Color(0xF0FFFFFF)),
            glassBorder = listOf(Color(0xFFDDE5DD), Color(0xFFE7EDE7), Color(0xFFE1E8E1)),
            glow = listOf(
                Color(0xFF1E7A5E).copy(alpha = 0.14f),
                Color(0xFFC9A227).copy(alpha = 0.10f),
                Color(0xFF2A9C86).copy(alpha = 0.08f)
            ),
            chipFill = Color(0xFFF3F6F2),
            chipBorder = Color(0xFFE1E8E1),
            selectedFill = Color(0x261E7A5C),
            bottom = listOf(Color(0xF2FFFFFF), Color(0xFFFFFFFF)),
            boardHalo = Color(0xFF1E7A5C).copy(alpha = 0.10f)
        )

        /** 한지와 원목 빛 — 전통 장기판 느낌의 따뜻한 바탕. */
        val classic = Palette(
            light = true,
            night = Color(0xFFF3E6CB),
            nightSoft = Color(0xFFEAD8B5),
            card = Color(0xFFFBF2DE),
            cardLine = Color(0xFFD9C39A),
            gold = Color(0xFF8A6A2A),
            goldDeep = Color(0xFF6B4E1B),
            cream = Color(0xFF3A2A16),
            muted = Color(0xFF7C6A4C),
            onAccent = Color(0xFFFFF8E7),
            cho = Color(0xFF1C6B57),
            han = Color(0xFFA62B2A),
            choBright = Color(0xFF2B4C74),
            hanBright = Color(0xFF98302A),
            choAccent = Color(0xFF2F6B4F),
            hanAccent = Color(0xFF9C3B33),
            woodLight = Color(0xFFF2DDB4),
            woodFace = Color(0xFFE7C692),
            woodFaceDark = Color(0xFFD3A96E),
            woodEdge = Color(0xFF7B5531),
            woodFrame = Color(0xFF5B3A20),
            woodFrameLight = Color(0xFF7A5231),
            bg = listOf(Color(0xFFF8EED9), Color(0xFFEEDDBB), Color(0xFFF4E7CE)),
            glass = listOf(Color(0xD9FFFCF2), Color(0xBBFFFAEE), Color(0xCCFFFCF4)),
            glassBorder = listOf(Color(0xFFDCC69E), Color(0xFFE4D3B0), Color(0xFFDFCBA6)),
            glow = listOf(
                Color(0xFF8A6A2A).copy(alpha = 0.13f),
                Color(0xFFC08A3E).copy(alpha = 0.12f),
                Color(0xFF5E7A52).copy(alpha = 0.09f)
            ),
            chipFill = Color(0x66FFFDF4),
            chipBorder = Color(0x99C8B48C),
            selectedFill = Color(0x338A6A2A),
            bottom = listOf(Color(0xF2F8EED8), Color(0xFFF4E7CB)),
            boardHalo = Color(0xFF8A6A2A).copy(alpha = 0.14f)
        )
    }
}

/**
 * 지금 고른 테마. 화면(Compose)과 그리기 코드가 모두 같은 값을 봅니다.
 * 값이 바뀌면 이 값을 읽은 화면이 즉시 다시 그려집니다.
 */
object AppPalette {
    var mode: AppThemeMode by mutableStateOf(AppThemeMode.DEFAULT)
}

/** 지금 테마의 색 묶음. 예전 `Ink.cream` 같은 이름을 그대로 쓸 수 있게 둡니다. */
val Ink: Palette get() = AppPalette.mode.palette

private fun Palette.scheme(): ColorScheme {
    val base = if (light) lightColorScheme() else darkColorScheme()
    return base.copy(
        primary = gold,
        onPrimary = onAccent,
        secondary = if (light) Color(0xFF3F8A6E) else Color(0xFF7FB69C),
        onSecondary = if (light) Color.White else night,
        background = night,
        onBackground = cream,
        surface = card,
        onSurface = cream,
        surfaceVariant = nightSoft,
        onSurfaceVariant = muted,
        outline = cardLine,
        error = if (light) Color(0xFFB3261E) else Color(0xFFE38C8A)
    )
}

private val AppTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        letterSpacing = 2.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp
    )
)

/**
 * v1.0.3: 장기만의 세 테마(다크·일반·클래식)는 **주석으로 막아** 두고, 통합 앱에서는
 * 홈·설정에서 고른 공통 테마를 따릅니다.
 *
 * 장기판·기물은 색을 직접 그리므로(`Ink`), 통합 테마의 밝기(라이트/다크)에 맞춰
 * 다크/일반 팔레트만 골라 씁니다. 단독 앱으로 분리할 때 아래 주석을 풀면 예전 모습으로 돌아옵니다.
 */
@Composable
fun JiniJanggiTheme(
    @Suppress("UNUSED_PARAMETER") mode: AppThemeMode = AppThemeMode.DEFAULT,
    content: @Composable () -> Unit
) {
    // 자식 화면들이 그리는 동안 이 값만 보면 되도록, 그리기 전에 지금 테마를 세웁니다.
    // if (AppPalette.mode != mode) AppPalette.mode = mode
    // MaterialTheme(
    //     colorScheme = mode.palette.scheme(),
    //     typography = AppTypography,
    //     content = content
    // )
    val dark = rememberJiniDarkTheme()
    val mapped = if (dark) AppThemeMode.DARK else AppThemeMode.LIGHT
    if (AppPalette.mode != mapped) AppPalette.mode = mapped
    JiniTheme(content = content)
}
