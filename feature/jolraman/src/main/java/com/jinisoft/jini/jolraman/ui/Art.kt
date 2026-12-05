package com.jinisoft.jini.jolraman.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.jinisoft.jini.jolraman.engine.Job
import com.jinisoft.jini.jolraman.engine.MonsterKind
import com.jinisoft.jini.jolraman.engine.NpcRole
import com.jinisoft.jini.jolraman.engine.Tendency
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 화면 색. 리니지1 의 어두운 남색·금색 느낌을 조금만 빌렸습니다. */
object GameColors {
    val Grass = Color(0xFF3F6B3A)
    val GrassDark = Color(0xFF345B30)
    val GrassLight = Color(0xFF4E7C45)
    val Dirt = Color(0xFF6B563E)
    val Path = Color(0xFF7A6647)
    val Sand = Color(0xFF9C8A5E)
    val Water = Color(0xFF2C5C7A)
    val WaterLight = Color(0xFF3E7A9C)
    val Stone = Color(0xFF4A4A52)
    val DarkStone = Color(0xFF2A2A33)
    val Wall = Color(0xFF1B1B22)
    val TreeCanopy = Color(0xFF27492A)
    val TreeTrunk = Color(0xFF4B3524)
    val Rock = Color(0xFF6A6A70)
    val HouseRoof = Color(0xFF5A3A34)
    val HouseWall = Color(0xFF8A7358)
    val Fountain = Color(0xFF3A6E8A)

    val Gold = Color(0xFFE8C97A)
    val Parchment = Color(0xFFF2E4C4)
    val Ink = Color(0xFF1A1610)
    val Blood = Color(0xFFD24B3E)
    val HpGreen = Color(0xFF63C24A)
    val MpBlue = Color(0xFF4C8FE0)
    val ExpYellow = Color(0xFFE7C44A)
    val Skill = Color(0xFFE07A3A)
    val Heal = Color(0xFF6ED08A)

    fun tendency(tendency: Tendency): Color = when (tendency) {
        Tendency.LAWFUL -> Color(0xFF7FC7FF)
        Tendency.NEUTRAL -> Color(0xFFF2F2F2)
        Tendency.CHAOTIC -> Color(0xFFFF6B6B)
    }

    fun job(job: Job): Color = when (job) {
        Job.MONARCH -> Color(0xFFE7C24A)
        Job.KNIGHT -> Color(0xFFC9D2DC)
        Job.ELF -> Color(0xFF8FD48A)
        Job.WIZARD -> Color(0xFF9C8CE8)
    }
}

/**
 * 졸라맨 캐릭터.
 *
 * [cx] 는 발의 가로 위치, [groundY] 는 발이 닿는 땅의 y, [height] 는 머리끝까지의 높이입니다.
 * [phase] 는 걷기 애니메이션 위상(라디안), [attack] 은 0..1 공격 동작 진행도입니다.
 */
fun DrawScope.drawStickman(
    job: Job,
    cx: Float,
    groundY: Float,
    height: Float,
    phase: Float,
    moving: Boolean,
    attack: Float,
    hitFlash: Boolean,
    facingLeft: Boolean,
    alpha: Float = 1f
) {
    val body = if (hitFlash) Color(0xFFFF8080) else Color(0xFFF4EFE6)
    val accent = GameColors.job(job)
    val stroke = (height * 0.075f).coerceAtLeast(1.6f)
    val dir = if (facingLeft) -1f else 1f

    val headR = height * 0.115f
    val hipY = groundY - height * 0.42f
    val headY = groundY - height * 0.80f
    val shoulderY = groundY - height * 0.68f
    val swing = if (moving) sin(phase) else 0f
    val bob = if (moving) (kotlin.math.abs(cos(phase)) * height * 0.02f) else 0f

    // 그림자
    drawOval(
        color = Color(0x55000000),
        topLeft = Offset(cx - height * 0.20f, groundY - height * 0.035f),
        size = Size(height * 0.40f, height * 0.09f)
    )

    val hip = Offset(cx, hipY - bob)
    val shoulder = Offset(cx, shoulderY - bob)
    val headCenter = Offset(cx, headY - bob - headR * 0.2f)

    // 다리
    drawLine(body, hip, Offset(cx + dir * swing * height * 0.10f, groundY), stroke, StrokeCap.Round)
    drawLine(body, hip, Offset(cx - dir * swing * height * 0.10f, groundY), stroke, StrokeCap.Round)
    // 몸통
    drawLine(body, hip, shoulder, stroke, StrokeCap.Round)
    // 머리
    drawCircle(body, headR, headCenter)
    drawCircle(accent.copy(alpha = 0.85f * alpha), headR, headCenter, style = Stroke(stroke * 0.35f))

    // 팔 + 무기 각도
    val attackAngle = (PI / 2.2 * attack).toFloat()
    val armLen = height * 0.26f
    val leftArmEnd: Offset
    val rightArmEnd: Offset
    when (job) {
        Job.ELF -> {
            // 활을 든 두 팔
            leftArmEnd = Offset(shoulder.x + dir * height * 0.20f, shoulder.y + height * 0.02f)
            rightArmEnd = Offset(shoulder.x + dir * height * 0.16f, shoulder.y + height * 0.12f)
        }
        else -> {
            leftArmEnd = Offset(cx - dir * swing * height * 0.09f, shoulder.y + armLen * 0.9f)
            rightArmEnd = Offset(
                shoulder.x + dir * (height * 0.10f + armLen * 0.5f * sin(attackAngle)),
                shoulder.y + armLen * cos(attackAngle) * 0.8f
            )
        }
    }
    drawLine(body, shoulder, leftArmEnd, stroke * 0.85f, StrokeCap.Round)
    drawLine(body, shoulder, rightArmEnd, stroke * 0.85f, StrokeCap.Round)

    when (job) {
        Job.MONARCH -> {
            // 왕관
            val crownY = headCenter.y - headR * 0.9f
            val p = Path().apply {
                moveTo(cx - headR, crownY)
                lineTo(cx - headR * 0.55f, crownY - headR * 0.75f)
                lineTo(cx - headR * 0.1f, crownY - headR * 0.25f)
                lineTo(cx + headR * 0.35f, crownY - headR * 0.8f)
                lineTo(cx + headR, crownY)
                close()
            }
            drawPath(p, GameColors.Gold)
            // 검
            val swordStart = rightArmEnd
            val tip = Offset(swordStart.x + dir * height * 0.28f, swordStart.y - height * 0.34f + attackAngle * height * 0.1f)
            drawLine(Color(0xFFD8DEE6), swordStart, tip, stroke * 0.65f, StrokeCap.Round)
            drawLine(accent, swordStart, Offset((swordStart.x + tip.x) / 2, (swordStart.y + tip.y) / 2), stroke * 0.35f, StrokeCap.Round)
        }
        Job.KNIGHT -> {
            // 투구
            drawArc(
                color = accent,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(headCenter.x - headR * 1.05f, headCenter.y - headR * 1.15f),
                size = Size(headR * 2.1f, headR * 2.0f)
            )
            drawLine(accent, Offset(headCenter.x, headCenter.y - headR), Offset(headCenter.x, headCenter.y + headR * 0.2f), stroke * 0.5f)
            // 방패
            val shieldCenter = Offset(cx - dir * height * 0.16f, shoulder.y + height * 0.12f)
            drawRoundRectShield(shieldCenter, height * 0.14f, GameColors.Gold.copy(alpha = 0.9f))
            // 검
            val swordStart = rightArmEnd
            val tip = Offset(swordStart.x + dir * height * 0.30f, swordStart.y - height * 0.30f + attackAngle * height * 0.16f)
            drawLine(Color(0xFFE6EBF1), swordStart, tip, stroke * 0.7f, StrokeCap.Round)
            drawLine(GameColors.Gold, swordStart, Offset(swordStart.x + dir * 4f, swordStart.y - 4f), stroke)
        }
        Job.ELF -> {
            // 망토
            val cloak = Path().apply {
                moveTo(shoulder.x - headR * 0.8f, shoulder.y)
                lineTo(shoulder.x - dir * height * 0.22f, groundY - height * 0.05f)
                lineTo(shoulder.x + headR * 0.6f, groundY - height * 0.12f)
                close()
            }
            drawPath(cloak, Color(0xFF3D6B48))
            // 활
            val bowX = cx + dir * height * 0.20f
            drawArc(
                color = Color(0xFFC8A464),
                startAngle = if (dir > 0) 280f else 80f,
                sweepAngle = 160f,
                useCenter = false,
                topLeft = Offset(bowX - height * 0.13f, shoulder.y - height * 0.22f),
                size = Size(height * 0.26f, height * 0.44f),
                style = Stroke(stroke * 0.55f)
            )
            drawLine(Color(0xFFEDE7D8), Offset(bowX, shoulder.y - height * 0.2f), Offset(bowX, shoulder.y + height * 0.2f), stroke * 0.25f)
            // 귀(뾰족)
            val ear = Path().apply {
                moveTo(headCenter.x - headR * 0.8f, headCenter.y - headR * 0.2f)
                lineTo(headCenter.x - headR * 1.6f, headCenter.y - headR * 0.9f)
                lineTo(headCenter.x - headR * 0.5f, headCenter.y + headR * 0.1f)
                close()
            }
            drawPath(ear, body)
        }
        Job.WIZARD -> {
            // 모자
            val hat = Path().apply {
                moveTo(cx - headR * 1.5f, headCenter.y - headR * 0.7f)
                lineTo(cx, headCenter.y - headR * 2.6f)
                lineTo(cx + headR * 1.5f, headCenter.y - headR * 0.7f)
                close()
            }
            drawPath(hat, Color(0xFF4A3B6B))
            drawRect(
                color = GameColors.Gold.copy(alpha = 0.8f),
                topLeft = Offset(cx - headR * 1.5f, headCenter.y - headR * 0.8f),
                size = Size(headR * 3f, headR * 0.3f)
            )
            // 지팡이
            val staffTop = Offset(cx + dir * height * 0.22f, shoulder.y - height * 0.30f)
            val staffBottom = Offset(cx + dir * height * 0.18f, groundY - height * 0.04f)
            drawLine(Color(0xFF7A5A3A), staffTop, staffBottom, stroke * 0.55f)
            drawCircle(accent, height * 0.06f, Offset(staffTop.x, staffTop.y - height * 0.02f))
        }
    }
    // 피격 시 붉은 테두리
    if (hitFlash) {
        drawCircle(Color(0x66FF5555), headR * 1.5f, headCenter)
    }
}

private fun DrawScope.drawRoundRectShield(center: Offset, radius: Float, color: Color) {
    val p = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius, center.y - radius * 0.5f)
        lineTo(center.x + radius * 0.8f, center.y + radius * 0.8f)
        lineTo(center.x, center.y + radius * 1.2f)
        lineTo(center.x - radius * 0.8f, center.y + radius * 0.8f)
        lineTo(center.x - radius, center.y - radius * 0.5f)
        close()
    }
    drawPath(p, color)
}

/** 몬스터. [size] 는 타일 크기 대비 몸집입니다. */
fun DrawScope.drawMonster(
    kind: MonsterKind,
    cx: Float,
    groundY: Float,
    size: Float,
    phase: Float,
    hitFlash: Boolean,
    attacking: Boolean
) {
    val base = if (hitFlash) Color(0xFFFFB0A0) else null
    val bodyH = size * 0.55f
    val bob = sin(phase) * size * 0.03f
    drawOval(
        color = Color(0x55000000),
        topLeft = Offset(cx - size * 0.3f, groundY - size * 0.08f),
        size = Size(size * 0.6f, size * 0.14f)
    )
    when (kind) {
        MonsterKind.SLIME -> {
            val color = base ?: Color(0xFF6FBF5A)
            val squash = if (attacking) 1f else 0.85f + sin(phase) * 0.05f
            drawOval(
                color = color,
                topLeft = Offset(cx - size * 0.32f, groundY - bodyH * squash),
                size = Size(size * 0.64f, bodyH * squash)
            )
            drawCircle(Color(0xFF2B3A22), size * 0.05f, Offset(cx - size * 0.10f, groundY - bodyH * 0.6f))
            drawCircle(Color(0xFF2B3A22), size * 0.05f, Offset(cx + size * 0.10f, groundY - bodyH * 0.6f))
            drawArc(
                Color(0xFF2B3A22), 20f, 140f, false,
                topLeft = Offset(cx - size * 0.10f, groundY - bodyH * 0.48f),
                size = Size(size * 0.2f, size * 0.12f),
                style = Stroke(size * 0.02f)
            )
        }
        MonsterKind.ORC -> {
            val skin = base ?: Color(0xFF7C9A46)
            val hipY = groundY - bodyH * 0.45f
            val headY = groundY - bodyH * 1.02f
            drawLine(skin, Offset(cx - size * 0.08f, hipY), Offset(cx - size * 0.12f, groundY), size * 0.10f, StrokeCap.Round)
            drawLine(skin, Offset(cx + size * 0.08f, hipY), Offset(cx + size * 0.14f, groundY), size * 0.10f, StrokeCap.Round)
            drawLine(skin, Offset(cx, hipY), Offset(cx, groundY - bodyH * 0.78f), size * 0.16f, StrokeCap.Round)
            drawCircle(skin, size * 0.16f, Offset(cx, headY + bob))
            drawCircle(Color(0xFFFFE066), size * 0.03f, Offset(cx - size * 0.06f, headY + bob - size * 0.02f))
            drawCircle(Color(0xFFFFE066), size * 0.03f, Offset(cx + size * 0.06f, headY + bob - size * 0.02f))
            // 도끼
            val hand = Offset(cx + size * 0.18f, groundY - bodyH * 0.75f)
            drawLine(Color(0xFF6C4B2B), hand, Offset(hand.x + size * 0.12f, hand.y - size * 0.22f), size * 0.05f)
            drawCircle(Color(0xFFB8BEC6), size * 0.08f, Offset(hand.x + size * 0.16f, hand.y - size * 0.24f))
        }
        MonsterKind.WEREWOLF -> {
            val fur = base ?: Color(0xFF7A6A58)
            val hipY = groundY - bodyH * 0.45f
            drawOval(fur, Offset(cx - size * 0.22f, hipY - size * 0.05f), Size(size * 0.44f, bodyH * 0.7f))
            drawCircle(fur, size * 0.17f, Offset(cx + size * 0.10f, groundY - bodyH * 0.95f + bob))
            val earL = Path().apply {
                moveTo(cx + size * 0.02f, groundY - bodyH * 1.02f)
                lineTo(cx - size * 0.02f, groundY - bodyH * 1.28f)
                lineTo(cx + size * 0.10f, groundY - bodyH * 1.05f)
                close()
            }
            drawPath(earL, fur)
            drawCircle(Color(0xFFFF5A3C), size * 0.025f, Offset(cx + size * 0.16f, groundY - bodyH * 1.0f))
            for (i in 0..3) {
                drawLine(fur, Offset(cx - size * 0.18f + i * size * 0.1f, groundY - bodyH * 0.35f), Offset(cx - size * 0.2f + i * size * 0.1f, groundY), size * 0.05f)
            }
            drawArc(Color(0xFFEDE7D8), 200f, 60f, false, Offset(cx + size * 0.10f, groundY - bodyH * 0.9f), Size(size * 0.12f, size * 0.1f), style = Stroke(size * 0.02f))
        }
        MonsterKind.BULL -> {
            val hide = base ?: Color(0xFF9A7A56)
            drawOval(hide, Offset(cx - size * 0.3f, groundY - bodyH * 0.75f), Size(size * 0.6f, bodyH * 0.7f))
            drawCircle(hide, size * 0.14f, Offset(cx - size * 0.30f, groundY - bodyH * 0.78f + bob))
            drawArc(Color(0xFFE8DCC0), 160f, 80f, false, Offset(cx - size * 0.44f, groundY - bodyH * 1.0f), Size(size * 0.16f, size * 0.16f), style = Stroke(size * 0.025f))
            drawLine(Color(0xFF4A3A28), Offset(cx - size * 0.22f, groundY - bodyH * 0.2f), Offset(cx - size * 0.22f, groundY), size * 0.05f)
            drawLine(Color(0xFF4A3A28), Offset(cx + size * 0.22f, groundY - bodyH * 0.2f), Offset(cx + size * 0.22f, groundY), size * 0.05f)
        }
        MonsterKind.SKELETON -> {
            val bone = base ?: Color(0xFFE4E0D2)
            val hipY = groundY - bodyH * 0.42f
            drawLine(bone, Offset(cx, hipY), Offset(cx, groundY - bodyH * 0.85f), size * 0.07f)
            for (i in 0..2) {
                drawLine(bone, Offset(cx - size * 0.13f, groundY - bodyH * (0.55f + i * 0.09f)), Offset(cx + size * 0.13f, groundY - bodyH * (0.55f + i * 0.09f)), size * 0.04f)
            }
            drawLine(bone, Offset(cx, hipY), Offset(cx - size * 0.12f, groundY), size * 0.05f)
            drawLine(bone, Offset(cx, hipY), Offset(cx + size * 0.12f, groundY), size * 0.05f)
            drawCircle(bone, size * 0.14f, Offset(cx, groundY - bodyH * 0.98f + bob))
            drawCircle(Color(0xFF30200E), size * 0.04f, Offset(cx - size * 0.05f, groundY - bodyH * 1.0f))
            drawCircle(Color(0xFF30200E), size * 0.04f, Offset(cx + size * 0.05f, groundY - bodyH * 1.0f))
            // 낡은 검
            drawLine(Color(0xFFB0B6BE), Offset(cx + size * 0.16f, groundY - bodyH * 0.7f), Offset(cx + size * 0.30f, groundY - bodyH * 1.0f), size * 0.045f)
        }
        MonsterKind.GHOUL -> {
            val flesh = base ?: Color(0xFF7E8B6A)
            val hipY = groundY - bodyH * 0.38f
            drawOval(flesh, Offset(cx - size * 0.2f, groundY - bodyH * 0.85f), Size(size * 0.4f, bodyH * 0.8f))
            drawCircle(flesh, size * 0.15f, Offset(cx, groundY - bodyH * 0.98f + bob))
            drawCircle(Color(0xFFE64A3C), size * 0.035f, Offset(cx - size * 0.06f, groundY - bodyH * 1.0f))
            drawCircle(Color(0xFFE64A3C), size * 0.035f, Offset(cx + size * 0.06f, groundY - bodyH * 1.0f))
            drawLine(flesh, Offset(cx - size * 0.12f, groundY - bodyH * 0.8f), Offset(cx - size * 0.26f, groundY - bodyH * 0.45f), size * 0.07f)
            drawLine(flesh, Offset(cx + size * 0.12f, groundY - bodyH * 0.8f), Offset(cx + size * 0.26f, groundY - bodyH * 0.45f), size * 0.07f)
            drawLine(flesh, Offset(cx - size * 0.08f, hipY), Offset(cx - size * 0.10f, groundY), size * 0.07f)
            drawLine(flesh, Offset(cx + size * 0.08f, hipY), Offset(cx + size * 0.12f, groundY), size * 0.07f)
        }
        MonsterKind.DEATH_KNIGHT -> {
            val armor = base ?: Color(0xFF3A3A48)
            val hipY = groundY - size * 0.28f
            val headY = groundY - size * 0.86f
            drawOval(Color(0x88000000), Offset(cx - size * 0.28f, groundY - size * 0.05f), Size(size * 0.56f, size * 0.12f))
            drawLine(armor, Offset(cx - size * 0.10f, hipY), Offset(cx - size * 0.14f, groundY), size * 0.12f, StrokeCap.Round)
            drawLine(armor, Offset(cx + size * 0.10f, hipY), Offset(cx + size * 0.14f, groundY), size * 0.12f, StrokeCap.Round)
            // 몸통
            drawRoundRectBody(cx, hipY, size * 0.44f, size * 0.42f, armor)
            drawCircle(armor, size * 0.16f, Offset(cx, headY + bob))
            // 뿔 투구
            val horn = Path().apply {
                moveTo(cx - size * 0.14f, headY - size * 0.1f)
                lineTo(cx - size * 0.26f, headY - size * 0.32f)
                lineTo(cx - size * 0.06f, headY - size * 0.18f)
                close()
            }
            drawPath(horn, Color(0xFFC9C2A8))
            drawCircle(Color(0xFFFF3B2F), size * 0.035f, Offset(cx - size * 0.05f, headY))
            drawCircle(Color(0xFFFF3B2F), size * 0.035f, Offset(cx + size * 0.05f, headY))
            // 대검
            val hand = Offset(cx + size * 0.24f, groundY - size * 0.55f)
            val tip = Offset(hand.x + size * 0.16f, groundY - size * 1.05f - if (attacking) size * 0.1f else 0f)
            drawLine(Color(0xFF9FA8B4), hand, tip, size * 0.07f, StrokeCap.Round)
            drawLine(Color(0xFF5A2A2A), hand, Offset(hand.x, groundY - size * 0.42f), size * 0.05f)
            drawLine(GameColors.Blood.copy(alpha = 0.7f), Offset(hand.x, hand.y - size * 0.1f), Offset(tip.x, tip.y), size * 0.02f)
        }
    }
}

private fun DrawScope.drawRoundRectBody(cx: Float, hipY: Float, w: Float, h: Float, color: Color) {
    drawRoundRect(
        color = color,
        topLeft = Offset(cx - w / 2, hipY - h),
        size = Size(w, h),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.2f)
    )
}

/** 마을 NPC. 역할마다 다른 소품을 듭니다. */
fun DrawScope.drawNpc(role: NpcRole, cx: Float, groundY: Float, size: Float, phase: Float) {
    val body = Color(0xFFD9CDB8)
    val accent = when (role) {
        NpcRole.SHOP -> Color(0xFFC98B3A)
        NpcRole.WAREHOUSE -> Color(0xFF6A8FA8)
        NpcRole.BLACKSMITH -> Color(0xFF8A5A3A)
    }
    val h = size * 1.15f
    val headR = h * 0.11f
    val hip = Offset(cx, groundY - h * 0.42f)
    val shoulder = Offset(cx, groundY - h * 0.66f)
    val head = Offset(cx, groundY - h * 0.80f)
    drawOval(Color(0x55000000), Offset(cx - h * 0.18f, groundY - h * 0.03f), Size(h * 0.36f, h * 0.08f))
    drawLine(color = accent, start = hip, end = Offset(cx - h * 0.07f, groundY), strokeWidth = h * 0.07f, cap = StrokeCap.Round)
    drawLine(color = accent, start = hip, end = Offset(cx + h * 0.07f, groundY), strokeWidth = h * 0.07f, cap = StrokeCap.Round)
    drawLine(body, hip, shoulder, h * 0.09f, StrokeCap.Round)
    drawCircle(body, headR, head)
    // 모자·두건
    drawArc(accent, 180f, 180f, true, Offset(head.x - headR, head.y - headR * 1.1f), Size(headR * 2, headR * 1.6f))
    drawLine(body, shoulder, Offset(cx - h * 0.16f, shoulder.y + h * 0.18f), h * 0.06f, StrokeCap.Round)
    drawLine(body, shoulder, Offset(cx + h * 0.16f, shoulder.y + h * 0.18f + sin(phase) * h * 0.02f), h * 0.06f, StrokeCap.Round)
    when (role) {
        NpcRole.SHOP -> {
            // 보따리
            drawCircle(Color(0xFFB07A3A), h * 0.09f, Offset(cx + h * 0.20f, shoulder.y + h * 0.22f))
        }
        NpcRole.WAREHOUSE -> {
            drawRect(Color(0xFF7A5A3A), Offset(cx - h * 0.22f, shoulder.y + h * 0.12f), Size(h * 0.18f, h * 0.16f))
        }
        NpcRole.BLACKSMITH -> {
            // 망치
            drawLine(Color(0xFF6C4B2B), Offset(cx + h * 0.16f, shoulder.y + h * 0.18f), Offset(cx + h * 0.3f, shoulder.y - h * 0.05f), h * 0.04f)
            drawCircle(Color(0xFF9AA0A8), h * 0.06f, Offset(cx + h * 0.32f, shoulder.y - h * 0.08f))
        }
    }
}

/** 땅 위에 세우는 나무·바위·집 같은 소품. */
fun DrawScope.drawTree(x: Float, groundY: Float, size: Float, variant: Int) {
    val trunkW = size * 0.12f
    drawRect(GameColors.TreeTrunk, Offset(x - trunkW / 2, groundY - size * 0.55f), Size(trunkW, size * 0.55f))
    val canopy = if (variant % 2 == 0) GameColors.TreeCanopy else GameColors.TreeCanopy.copy(alpha = 0.92f)
    drawCircle(canopy, size * 0.34f, Offset(x, groundY - size * 0.78f))
    drawCircle(canopy.copy(alpha = 0.85f), size * 0.26f, Offset(x - size * 0.20f, groundY - size * 0.62f))
    drawCircle(canopy.copy(alpha = 0.85f), size * 0.24f, Offset(x + size * 0.20f, groundY - size * 0.66f))
    drawCircle(GameColors.GrassLight.copy(alpha = 0.35f), size * 0.14f, Offset(x - size * 0.08f, groundY - size * 0.88f))
}

fun DrawScope.drawRock(x: Float, groundY: Float, size: Float) {
    val p = Path().apply {
        moveTo(x - size * 0.3f, groundY)
        lineTo(x - size * 0.22f, groundY - size * 0.28f)
        lineTo(x - size * 0.02f, groundY - size * 0.38f)
        lineTo(x + size * 0.22f, groundY - size * 0.2f)
        lineTo(x + size * 0.3f, groundY)
        close()
    }
    drawPath(p, GameColors.Rock)
    drawPath(
        Path().apply {
            moveTo(x - size * 0.22f, groundY - size * 0.28f)
            lineTo(x - size * 0.02f, groundY - size * 0.38f)
            lineTo(x + size * 0.04f, groundY - size * 0.26f)
            lineTo(x - size * 0.12f, groundY - size * 0.2f)
            close()
        },
        Color(0xFF8A8A92)
    )
}

fun DrawScope.drawHouse(roofLeft: Float, roofTop: Float, w: Float, h: Float) {
    drawRect(GameColors.HouseWall, Offset(roofLeft, roofTop), Size(w, h))
    val roof = Path().apply {
        moveTo(roofLeft - w * 0.08f, roofTop)
        lineTo(roofLeft + w * 0.5f, roofTop - h * 0.45f)
        lineTo(roofLeft + w * 1.08f, roofTop)
        close()
    }
    drawPath(roof, GameColors.HouseRoof)
    // 문
    drawRect(Color(0xFF3B2A1E), Offset(roofLeft + w * 0.40f, roofTop + h * 0.55f), Size(w * 0.20f, h * 0.45f))
    // 창
    drawRect(GameColors.Gold.copy(alpha = 0.65f), Offset(roofLeft + w * 0.16f, roofTop + h * 0.28f), Size(w * 0.16f, h * 0.18f))
    drawRect(GameColors.Gold.copy(alpha = 0.65f), Offset(roofLeft + w * 0.68f, roofTop + h * 0.28f), Size(w * 0.16f, h * 0.18f))
}

fun DrawScope.drawFountain(cx: Float, groundY: Float, size: Float, timeMs: Long) {
    drawOval(GameColors.Stone, Offset(cx - size * 0.5f, groundY - size * 0.32f), Size(size, size * 0.42f))
    drawOval(GameColors.Fountain, Offset(cx - size * 0.40f, groundY - size * 0.28f), Size(size * 0.8f, size * 0.30f))
    val ripple = ((timeMs % 1600) / 1600f)
    drawCircle(GameColors.WaterLight.copy(alpha = 0.5f * (1 - ripple)), size * (0.10f + ripple * 0.25f), Offset(cx, groundY - size * 0.18f), style = Stroke(size * 0.02f))
    drawRect(GameColors.Stone, Offset(cx - size * 0.05f, groundY - size * 0.62f), Size(size * 0.1f, size * 0.34f))
    drawCircle(GameColors.WaterLight, size * 0.09f, Offset(cx, groundY - size * 0.66f))
}

fun DrawScope.drawFlame(x: Float, groundY: Float, size: Float, timeMs: Long) {
    val flicker = (sin(timeMs / 140.0 + x).toFloat() * 0.5f + 0.5f)
    drawCircle(Color(0xFFFF8A2A).copy(alpha = 0.8f), size * (0.10f + flicker * 0.04f), Offset(x, groundY - size * 0.35f))
    drawCircle(Color(0xFFFFD970), size * 0.06f, Offset(x, groundY - size * 0.40f))
    drawRect(Color(0xFF3A3028), Offset(x - size * 0.03f, groundY - size * 0.3f), Size(size * 0.06f, size * 0.3f))
}

/** 성향 표시용 작은 색 점. */
fun DrawScope.drawTendencyDot(x: Float, y: Float, r: Float, color: Color) {
    drawCircle(Color(0xFF10100C), r * 1.4f, Offset(x, y))
    drawCircle(color, r, Offset(x, y))
}

/** 회전을 이용한 공격 궤적(휘두르는 효과). */
fun DrawScope.drawSlash(cx: Float, cy: Float, radius: Float, startDeg: Float, color: Color) {
    rotate(degrees = startDeg, pivot = Offset(cx, cy)) {
        drawArc(
            color = color,
            startAngle = -50f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = Offset(cx - radius, cy - radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(radius * 0.12f, cap = StrokeCap.Round)
        )
    }
}
