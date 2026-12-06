package com.jinisoft.jini.core.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 지니 통합앱의 **리퀴드 글래스(Liquid Glass)** 디자인 시스템 (2026-12-06).
 *
 * iOS 26 의 유리 표면을 이렇게 구현했습니다.
 *
 * 1. **실시간 배경 흐림** — 화면 바탕([LiquidBackdrop])을 유리 패널 안에서 `26dp` 로 흐리게
 *    다시 그립니다(`Modifier.blur`). 안드로이드 12(API 31) 미만에서는 흐림이 자동으로 무시되어
 *    크래시 없이 반투명 유리만 남습니다.
 * 2. **투명도·틴트** — 라이트 `White 22%`, 다크 `#1E1E24 35%`.
 * 3. **스페큘러 테두리** — 1dp 대각선 그라데이션(흰색 65% → 15% → 35%).
 * 4. **주변 그림자** — 바탕색을 머금은 `ambientShadowColor`·`spotShadowColor`.
 * 5. **유체 모션** — 누르면 `0.94` 로 눌렸다가 `DampingRatioLowBouncy`·`StiffnessLow` 스프링으로
 *    탱글하게 돌아옵니다.
 *
 * 사용법은 화면을 [LiquidScreen] 으로 감싸고, 그 안의 카드·툴바를 [LiquidGlassSurface] 로 그리는
 * 것입니다. [JiniCard] 는 [LiquidScreen] 안에서 자동으로 유리 카드가 됩니다.
 */

// ── 색·치수 ──────────────────────────────────────────────────────────

/** 유리 표면의 치수와 기본 색. */
object LiquidGlass {

    /** 배경 블러 반경 (20~30dp 권장). */
    val BlurRadius: Dp = 26.dp

    /** 일반 카드 모서리. */
    val CardRadius: Dp = 24.dp

    /** 플로팅 바·알약 모서리. */
    val PillRadius: Dp = 28.dp

    /** 스페큘러 테두리 두께. */
    val RimWidth: Dp = 1.dp

    /** 눌렸을 때 축소 비율. */
    const val PressedScale = 0.94f

    /** 라이트 모드 틴트. */
    val LightTint: Color = Color.White.copy(alpha = 0.22f)

    /** 다크 모드 틴트. */
    val DarkTint: Color = Color(0xFF1E1E24).copy(alpha = 0.35f)

    fun tint(dark: Boolean): Color = if (dark) DarkTint else LightTint

    /** 대각선 스페큘러 테두리(왼위 밝음 → 가운데 옅음 → 오른아래 살짝 밝음). */
    fun rim(dark: Boolean): Brush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (dark) 0.55f else 0.65f),
            Color.White.copy(alpha = 0.15f),
            Color.White.copy(alpha = if (dark) 0.26f else 0.35f)
        )
    )

    /** 유리 위쪽의 은은한 빛 번짐. */
    fun sheen(dark: Boolean): Brush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (dark) 0.09f else 0.22f),
            Color.Transparent,
            Color.White.copy(alpha = if (dark) 0.03f else 0.05f)
        )
    )

    /** 탱글한 눌림 복원 스프링. */
    fun springScale() = spring<Float>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessLow
    )

    /** 같은 성격의 값을 위한 스프링(색·크기 등). */
    fun <T> springy() = spring<T>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessLow
    )
}

/**
 * 바탕 캔버스 색 한 벌. 단색 대신 은은한 메쉬 그라데이션과 천천히 떠다니는 오브를 그립니다.
 */
@Immutable
data class LiquidBackdropColors(
    val dark: Boolean,
    val baseTop: Color,
    val baseMid: Color,
    val baseBottom: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbTertiary: Color,
    val orbAlpha: Float
)

/** 라이트·다크 바탕 팔레트. */
fun liquidBackdropColors(dark: Boolean): LiquidBackdropColors = if (dark) {
    LiquidBackdropColors(
        dark = true,
        baseTop = Color(0xFF0B0E13),
        baseMid = Color(0xFF121A21),
        baseBottom = Color(0xFF1B1520),
        orbPrimary = Color(0xFF2C8C74),
        orbSecondary = Color(0xFF4A5FB4),
        orbTertiary = Color(0xFF8E6236),
        orbAlpha = 0.42f
    )
} else {
    LiquidBackdropColors(
        dark = false,
        baseTop = Color(0xFFF8F4EF),
        baseMid = Color(0xFFECF4F0),
        baseBottom = Color(0xFFF7EFF8),
        orbPrimary = Color(0xFF93D8C3),
        orbSecondary = Color(0xFFA9C7F1),
        orbTertiary = Color(0xFFF1CFAB),
        orbAlpha = 0.5f
    )
}

// ── 바탕 캔버스 ──────────────────────────────────────────────────────

/**
 * 바탕 캔버스 상태. [LiquidGlassSurface] 가 이 상태를 읽어 자기 뒤쪽 바탕을 흐리게 다시 그립니다.
 */
@Stable
class LiquidBackdropState internal constructor(val colors: LiquidBackdropColors) {

    /** 현재 애니메이션 위상(0~2π). */
    internal var phaseProvider: () -> Float = { 0f }

    /** 화면 전체 크기. 유리 패널이 자기 위치만큼 잘라 그리는 데 씁니다. */
    var screenSize: Size by mutableStateOf(Size.Zero)
        internal set

    /** [origin] 만큼 옮겨 화면 바탕을 그립니다(패널 안에서는 패널 위치의 음수). */
    fun draw(scope: DrawScope, origin: Offset = Offset.Zero) {
        val screen = screenSize
        if (screen.width <= 1f || screen.height <= 1f) return
        val t = phaseProvider()
        val w = screen.width
        val h = screen.height

        scope.withTransform({ translate(origin.x, origin.y) }) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(colors.baseTop, colors.baseMid, colors.baseBottom),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                ),
                topLeft = Offset.Zero,
                size = screen
            )

            fun orb(cx: Float, cy: Float, radius: Float, color: Color) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            color.copy(alpha = colors.orbAlpha),
                            color.copy(alpha = 0f)
                        ),
                        center = Offset(cx, cy),
                        radius = radius
                    ),
                    radius = radius,
                    center = Offset(cx, cy)
                )
            }

            orb(
                cx = w * (0.16f + 0.06f * sin(t)),
                cy = h * (0.18f + 0.05f * cos(t * 0.8f)),
                radius = w * 0.62f,
                color = colors.orbPrimary
            )
            orb(
                cx = w * (0.88f + 0.05f * cos(t * 0.7f)),
                cy = h * (0.30f + 0.06f * sin(t * 1.1f)),
                radius = w * 0.55f,
                color = colors.orbSecondary
            )
            orb(
                cx = w * (0.32f + 0.06f * cos(t * 0.9f)),
                cy = h * (0.86f + 0.04f * sin(t * 0.6f)),
                radius = w * 0.6f,
                color = colors.orbTertiary
            )
        }
    }
}

/** 화면 안에서 지금 쓰이는 바탕 캔버스(없으면 null → 유리가 반투명 카드로 대체). */
val LocalLiquidBackdrop = staticCompositionLocalOf<LiquidBackdropState?> { null }

/**
 * 화면 전체에 깔리는 **Layer 0** 바탕. 메쉬 그라데이션 + 천천히 떠다니는 오브.
 * 이 안의 [LiquidGlassSurface] 들이 같은 바탕을 흐리게 비춥니다.
 */
@Composable
fun LiquidBackdrop(
    modifier: Modifier = Modifier,
    dark: Boolean = isSystemInDarkTheme(),
    colors: LiquidBackdropColors = remember(dark) { liquidBackdropColors(dark) },
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "liquid-backdrop")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 36000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "liquid-phase"
    )
    val state = remember(colors) { LiquidBackdropState(colors) }
    state.phaseProvider = { phase.value }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { state.screenSize = it.size.toSize() }
            .drawBehind { state.draw(this) }
    ) {
        androidx.compose.runtime.CompositionLocalProvider(LocalLiquidBackdrop provides state) {
            content()
        }
    }
}

/**
 * 화면 하나를 통째로 리퀴드 글래스로 감쌉니다.
 *
 * ```
 * LiquidScreen(dark = dark) { Column { ... } }
 * ```
 */
@Composable
fun LiquidScreen(
    modifier: Modifier = Modifier,
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable BoxScope.() -> Unit
) {
    LiquidBackdrop(modifier = modifier, dark = dark, content = content)
}

// ── 유리 표면 ────────────────────────────────────────────────────────

/**
 * **Layer 1·2** 유리 표면. 카드·툴바·시트·FAB 어디에나 씁니다.
 *
 * [onClick] 을 주면 누를 수 있고, 누르는 동안 0.94 로 작아졌다가 스프링으로 돌아옵니다.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(LiquidGlass.CardRadius),
    tint: Color? = null,
    blurRadius: Dp = LiquidGlass.BlurRadius,
    /** 뒤쪽 바탕을 흐려 비출지. 기본은 끄고(가벼움), 떠 있는 조작부만 켭니다. */
    backdropBlur: Boolean = false,
    elevation: Dp = 12.dp,
    /**
     * 가독성 바탕. 뒤에 **글자**가 지나가는 자리(본문 위에 얹히는 목록 판·시트·툴바)는
     * 유리만 그리면 뒤 글자가 비쳐 내 글자와 겹쳐 보입니다. 그럴 때 켜면 화면 표면색을
     * 불투명에 가깝게 한 겹 더 깔아, 유리 느낌은 남기고 글자는 또렷하게 읽힙니다.
     */
    readability: Boolean = false,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val backdrop = LocalLiquidBackdrop.current
    val dark = backdrop?.colors?.dark ?: isSystemInDarkTheme()
    val surfaceTint = tint ?: LiquidGlass.tint(dark)

    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) LiquidGlass.PressedScale else 1f,
        animationSpec = LiquidGlass.springScale(),
        label = "liquid-press"
    )
    var panelPosition by remember { mutableStateOf(Offset.Zero) }

    // 주변 그림자는 바탕색을 머금습니다(라이트: 오브 색, 다크: 검정).
    val shadowColor = if (dark) {
        Color.Black.copy(alpha = 0.55f)
    } else {
        (backdrop?.colors?.orbPrimary ?: MaterialTheme.colorScheme.primary).copy(alpha = 0.38f)
    }

    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
    } else {
        Modifier
    }

    // 패널 위치는 뒤 바탕을 흐려 비출 때만 추적합니다. 목록 카드(블러 없음)까지 매 프레임
    // 위치를 상태로 쓰면 스크롤할 때 카드가 계속 다시 그려지므로 피합니다.
    val positionModifier = if (backdropBlur) {
        Modifier.onGloballyPositioned { panelPosition = it.positionInRoot() }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(positionModifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.shape = shape
                shadowElevation = elevation.toPx()
                ambientShadowColor = shadowColor
                spotShadowColor = shadowColor
                clip = false
            }
            .clip(shape)
            .then(clickModifier)
    ) {
        // 1) 뒤쪽 바탕을 흐려 비추기 (API 31+ 에서만 실제로 흐려지고, 그 아래에서는 그대로 그려집니다).
        if (backdrop != null && backdropBlur) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .blur(radius = blurRadius, edgeTreatment = BlurredEdgeTreatment.Unbounded)
            ) {
                backdrop.draw(this, origin = Offset(-panelPosition.x, -panelPosition.y))
            }
        }
        // 2) 투명도·틴트
        Box(Modifier.matchParentSize().background(surfaceTint))
        // 2-1) 가독성 바탕 — 뒤에 글자가 비쳐 겹쳐 보이지 않도록 표면색을 한 겹 더 깝니다.
        if (readability) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = if (dark) 0.82f else 0.88f))
            )
        }
        // 3) 유리 위쪽 빛 번짐
        Box(Modifier.matchParentSize().background(LiquidGlass.sheen(dark)))
        // 4) 스페큘러 테두리
        Box(
            Modifier
                .matchParentSize()
                .border(
                    BorderStroke(LiquidGlass.RimWidth, LiquidGlass.rim(dark)),
                    shape
                )
        )
        // 5) 내용
        Box(Modifier.padding(contentPadding)) {
            content()
        }
    }
}

/** 유리 카드(스크롤·클릭이 없는 단순 카드). */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(LiquidGlass.CardRadius),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit
) {
    LiquidGlassSurface(
        modifier = modifier,
        shape = shape,
        // 카드는 뒤 바탕을 그대로 비추기만 합니다(블러 레이어를 만들지 않아 목록에서도 가볍습니다).
        backdropBlur = false,
        contentPadding = contentPadding,
        content = content
    )
}

// ── Layer 2: 떠 있는 조작부 ──────────────────────────────────────────

/** 화면 맨 위에 붙지 않고 살짝 떠 있는 유리 알약 툴바. */
@Composable
fun LiquidGlassTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp)
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(LiquidGlass.PillRadius),
            backdropBlur = true,
            elevation = 16.dp,
            // 떠 있는 툴바는 늘 내용 위에 얹히므로 뒤 글자가 비치지 않게 합니다.
            readability = true
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .padding(start = 6.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (navigationIcon != null) {
                    navigationIcon()
                    Spacer(Modifier.width(2.dp))
                }
                Box(Modifier.weight(1f)) { title() }
                actions()
            }
        }
    }
}

/** 유리 위에 놓는 작은 원형 아이콘 단추(바깥 테두리 없이 가볍게). */
@Composable
fun LiquidGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else tint.copy(alpha = 0.35f),
            modifier = Modifier.size(22.dp)
        )
    }
}

/** 유리 알약 배지(제목 옆 상태 표시 등). */
@Composable
fun LiquidGlassPill(
    text: String,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    leading: (@Composable () -> Unit)? = null
) {
    LiquidGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        tint = tint ?: LiquidGlass.tint(isSystemInDarkTheme()),
        elevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = text,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 유리 바닥 조작부(플로팅 알약). 화면 끝에 붙이지 않고 여백을 두고 띄웁니다. */
@Composable
fun LiquidGlassBottomBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 10.dp)
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(LiquidGlass.PillRadius),
            backdropBlur = true,
            elevation = 18.dp,
            // 바닥 조작부도 내용 위에 떠 있으므로 뒤 글자가 비치지 않게 합니다.
            readability = true
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = content
            )
        }
    }
}

/** 유리 알약 단추(주요 동작). */
@Composable
fun LiquidGlassButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    prominent: Boolean = false,
    leading: (@Composable () -> Unit)? = null
) {
    val dark = isSystemInDarkTheme()
    LiquidGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        tint = if (prominent) {
            MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.55f else 0.72f)
        } else {
            null
        },
        elevation = 8.dp,
        onClick = onClick,
        enabled = enabled
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (prominent) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** 화면 아래쪽에 붙는 유리 FAB. */
@Composable
fun LiquidGlassFab(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    LiquidGlassSurface(
        modifier = modifier.size(60.dp),
        shape = CircleShape,
        tint = MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.6f else 0.82f),
        backdropBlur = true,
        elevation = 18.dp,
        onClick = onClick
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

/** 유리 바닥 시트(모달). 위 모서리만 크게 둥글게 그립니다. */
@Composable
fun LiquidGlassSheet(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    LiquidGlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        backdropBlur = true,
        elevation = 22.dp,
        // 본문 위로 올라오는 시트라 뒤 글자가 비치지 않게 합니다.
        readability = true,
        content = content
    )
}
