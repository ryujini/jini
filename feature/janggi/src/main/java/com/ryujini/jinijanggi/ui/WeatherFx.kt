package com.ryujini.jinijanggi.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import com.ryujini.jinijanggi.game.WeatherKind
import com.ryujini.jinijanggi.game.WeatherRules
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * 대국 중 찾아오는 눈·비·벚꽃·낙엽 연출.
 *
 * [phase] 는 입자가 흘러간 정도입니다. 값이 커질수록 입자가 아래로 내려가고,
 * 1 이면 한 번 판을 다 지나간 셈입니다. 고른 효과를 계속 보여 줄 때는 이 값을
 * 끊김 없이 늘려 주기만 하면 됩니다.
 *
 * [alpha] 는 연출의 짙기(0~1) — 시작할 때 스르르 나타나고 끝날 때 스르르 사라집니다.
 * 입자는 판 위를 지나가되, 알이나 격자선을 가리지 않을 만큼 가늘고 옅습니다.
 */
@Composable
fun WeatherOverlay(
    kind: WeatherKind,
    phase: Float,
    alpha: Float,
    seed: Int,
    modifier: Modifier = Modifier,
    /** 작은 미리보기에서 꽃잎·낙엽을 조금 크게 보여 줄 때 씁니다(기본 1). */
    sizeScale: Float = 1f
) {
    if (kind == WeatherKind.NONE || alpha <= 0.01f) return
    Canvas(modifier = modifier) {
        val a = alpha.coerceIn(0f, 1f)
        when (kind) {
            WeatherKind.SNOW -> drawSnow(phase, seed, a)
            WeatherKind.RAIN -> drawRain(phase, seed, a)
            WeatherKind.CHERRY -> drawCherry(phase, seed, a, sizeScale)
            WeatherKind.LEAF -> drawLeaf(phase, seed, a, sizeScale)
            WeatherKind.NONE -> Unit
        }
    }
}

/**
 * 설정에서 고른 효과를 대국 내내 이어서 그리는 층.
 *
 * 위상을 스스로 계속 흘려보내므로, 화면이 멈춰 있지 않는 한 입자가 끊기지 않고 날립니다.
 * 시작할 때 4초 동안 스르르 나타나고, 그 뒤로는 계속 이어집니다.
 * (자동 연출은 [WeatherOverlay] 를 진행도와 함께 그대로 씁니다.)
 */
@Composable
fun LoopingWeatherOverlay(
    kind: WeatherKind,
    seed: Int,
    modifier: Modifier = Modifier
) {
    if (kind == WeatherKind.NONE) return
    val transition = rememberInfiniteTransition(label = "weatherLoop")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = LOOP_PHASE_MAX,
        animationSpec = infiniteRepeatable(
            tween((LOOP_PHASE_MAX * WeatherRules.FIXED_PHASE_MS).toInt(), easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "weatherLoopPhase"
    )
    val fade = remember { Animatable(0f) }
    LaunchedEffect(kind) {
        fade.snapTo(0f)
        fade.animateTo(1f, tween(WeatherRules.RAMP_IN_MS.toInt(), easing = LinearEasing))
    }
    WeatherOverlay(
        kind = kind,
        phase = phase,
        alpha = fade.value,
        seed = seed,
        modifier = modifier
    )
}

/** 한 번의 흐름에 입자가 판을 몇 번 지나가는지 — 12초에 한 번꼴로 내려옵니다. */
private const val LOOP_PHASE_MAX = 150f

private data class Flake(
    val x: Float,
    val y0: Float,
    val speed: Float,
    val size: Float,
    val drift: Float,
    val phase: Float,
    val tone: Int = 0
)

private fun DrawScope.drawSnow(phase: Float, seed: Int, alpha: Float) {
    val rnd = Random(seed * 131 + 7)
    val flakes = List(78) {
        Flake(
            x = rnd.nextFloat(),
            y0 = rnd.nextFloat(),
            speed = 0.55f + rnd.nextFloat() * 0.85f,
            size = 1.1f + rnd.nextFloat() * 2.0f,
            drift = 0.006f + rnd.nextFloat() * 0.020f,
            phase = rnd.nextFloat() * 6.283f
        )
    }
    flakes.forEach { f ->
        val y = ((f.y0 + phase * f.speed) % 1.08f) * size.height - size.height * 0.04f
        val x = f.x * size.width + sin((phase * 2.6f + f.phase).toDouble() * PI).toFloat() * size.width * f.drift
        val a = (0.42f + 0.42f * (1f - f.speed / 1.4f)) * alpha
        drawCircle(Color.White.copy(alpha = a.coerceIn(0f, 0.9f)), f.size, Offset(x, y))
        // 아주 옅은 번짐 — 눈송이가 부드럽게 보이도록
        drawCircle(Color.White.copy(alpha = a * 0.22f), f.size * 2.4f, Offset(x, y))
    }
}

private fun DrawScope.drawRain(phase: Float, seed: Int, alpha: Float) {
    val rnd = Random(seed * 197 + 11)
    val drops = List(88) {
        Flake(
            x = rnd.nextFloat(),
            y0 = rnd.nextFloat(),
            speed = 1.7f + rnd.nextFloat() * 1.3f,
            size = 0.010f + rnd.nextFloat() * 0.022f,
            drift = -0.10f - rnd.nextFloat() * 0.06f,
            phase = 0f
        )
    }
    drops.forEach { d ->
        val y = ((d.y0 + phase * d.speed) % 1.10f) * size.height - size.height * 0.05f
        val x = d.x * size.width
        val len = size.height * d.size
        drawLine(
            color = Color(0xFFD8ECF6).copy(alpha = (0.30f * alpha).coerceIn(0f, 0.45f)),
            start = Offset(x, y),
            end = Offset(x + size.width * d.drift * 0.35f, y + len),
            strokeWidth = 1.3f,
            cap = StrokeCap.Round
        )
    }
}

/** 벚꽃 꽃잎 — 분홍 꽃잎이 바람에 흔들리며 하늘하늘 떨어집니다. */
private fun DrawScope.drawCherry(phase: Float, seed: Int, alpha: Float, sizeScale: Float = 1f) {
    val rnd = Random(seed * 179 + 23)
    val s = min(size.width, size.height) * sizeScale.coerceIn(0.5f, 4f)
    val tones = intArrayOf(0xFFFFC2D4.toInt(), 0xFFFFD6E2.toInt(), 0xFFFFAFC9.toInt(), 0xFFFCE6EC.toInt())
    val petals = List(60) {
        Flake(
            x = rnd.nextFloat(),
            y0 = rnd.nextFloat(),
            speed = 0.42f + rnd.nextFloat() * 0.75f,
            size = s * (0.010f + rnd.nextFloat() * 0.013f),
            drift = 0.020f + rnd.nextFloat() * 0.055f,
            phase = rnd.nextFloat() * 6.283f,
            tone = rnd.nextInt(tones.size)
        )
    }
    petals.forEach { p ->
        val y = ((p.y0 + phase * p.speed) % 1.10f) * size.height - size.height * 0.05f
        val x = p.x * size.width +
            sin((phase * 1.7f + p.phase).toDouble() * PI).toFloat() * size.width * p.drift
        val spin = (p.phase * 57f) + phase * (70f + p.speed * 90f)
        val color = Color(tones[p.tone]).copy(alpha = (0.62f * alpha).coerceIn(0f, 0.8f))
        rotate(spin, pivot = Offset(x, y)) {
            drawPath(petalPath(Offset(x, y), p.size), color)
            // 꽃잎 가운데의 아주 옅은 결
            drawLine(
                Color(0xFFFFFFFF).copy(alpha = 0.22f * alpha),
                Offset(x, y - p.size * 0.55f),
                Offset(x, y + p.size * 0.55f),
                strokeWidth = 0.8f,
                cap = StrokeCap.Round
            )
        }
    }
}

/** 나뭇잎 — 초록·단풍 잎사귀가 제각각 회전하며 바람에 날립니다. */
private fun DrawScope.drawLeaf(phase: Float, seed: Int, alpha: Float, sizeScale: Float = 1f) {
    val rnd = Random(seed * 223 + 31)
    val s = min(size.width, size.height) * sizeScale.coerceIn(0.5f, 4f)
    val tones = intArrayOf(
        0xFF8CBE62.toInt(),
        0xFFA8CC72.toInt(),
        0xFFE3A63F.toInt(),
        0xFFCB6B33.toInt(),
        0xFFA8442E.toInt()
    )
    val leaves = List(46) {
        Flake(
            x = rnd.nextFloat(),
            y0 = rnd.nextFloat(),
            speed = 0.48f + rnd.nextFloat() * 0.72f,
            size = s * (0.013f + rnd.nextFloat() * 0.015f),
            drift = 0.025f + rnd.nextFloat() * 0.060f,
            phase = rnd.nextFloat() * 6.283f,
            tone = rnd.nextInt(tones.size)
        )
    }
    leaves.forEach { l ->
        val y = ((l.y0 + phase * l.speed) % 1.12f) * size.height - size.height * 0.06f
        val x = l.x * size.width +
            sin((phase * 2.1f + l.phase).toDouble() * PI).toFloat() * size.width * l.drift
        val spin = (l.phase * 63f) + phase * (110f + l.speed * 130f)
        val color = Color(tones[l.tone]).copy(alpha = (0.66f * alpha).coerceIn(0f, 0.85f))
        rotate(spin, pivot = Offset(x, y)) {
            drawPath(leafPath(Offset(x, y), l.size), color)
            drawLine(
                Color(0xFF3A2A12).copy(alpha = 0.28f * alpha),
                Offset(x, y - l.size * 0.80f),
                Offset(x, y + l.size * 0.85f),
                strokeWidth = 0.9f,
                cap = StrokeCap.Round
            )
        }
    }
}

/** 끝이 뾰족한 꽃잎 하나. */
internal fun petalPath(c: Offset, r: Float): Path = Path().apply {
    moveTo(c.x, c.y - r * 0.98f)
    cubicTo(
        c.x + r * 1.12f, c.y - r * 0.62f,
        c.x + r * 0.92f, c.y + r * 0.72f,
        c.x, c.y + r * 0.96f
    )
    cubicTo(
        c.x - r * 0.92f, c.y + r * 0.72f,
        c.x - r * 1.12f, c.y - r * 0.62f,
        c.x, c.y - r * 0.98f
    )
    close()
}

/** 양 끝이 뾰족한 나뭇잎 하나. */
internal fun leafPath(c: Offset, r: Float): Path = Path().apply {
    moveTo(c.x, c.y - r)
    quadraticBezierTo(c.x + r * 1.00f, c.y - r * 0.18f, c.x, c.y + r)
    quadraticBezierTo(c.x - r * 1.00f, c.y - r * 0.18f, c.x, c.y - r)
    close()
}
