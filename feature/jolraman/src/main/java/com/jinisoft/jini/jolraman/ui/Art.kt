package com.jinisoft.jini.jolraman.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.jinisoft.jini.jolraman.engine.EnhanceLook
import com.jinisoft.jini.jolraman.engine.EnhanceTier
import com.jinisoft.jini.jolraman.engine.Job
import com.jinisoft.jini.jolraman.engine.MonsterKind
import com.jinisoft.jini.jolraman.engine.NpcRole
import com.jinisoft.jini.jolraman.engine.Tendency
import com.jinisoft.jini.jolraman.engine.WeaponLook
import com.jinisoft.jini.jolraman.engine.WingTier
import com.jinisoft.jini.jolraman.engine.Wings
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** 화면 색. 리니지1 의 어두운 남색·금색 느낌을 빌렸습니다. */
object GameColors {
    val Grass = Color(0xFF3F6B3A)
    val GrassDark = Color(0xFF345B30)
    val GrassLight = Color(0xFF5A8A4C)
    val Dirt = Color(0xFF6B563E)
    val Path = Color(0xFF8B7C64)
    val Sand = Color(0xFF9C8A5E)
    val Water = Color(0xFF2C5C7A)
    val WaterLight = Color(0xFF5FA8C8)
    val Stone = Color(0xFF6C6B74)
    val DarkStone = Color(0xFF2A2A33)
    val Wall = Color(0xFF1B1B22)
    val TreeCanopy = Color(0xFF2C5530)
    val TreeTrunk = Color(0xFF4B3524)
    val Rock = Color(0xFF6A6A70)
    val HouseRoof = Color(0xFF2E5A8A)
    val HouseRoofLight = Color(0xFF4679B0)
    val HouseWall = Color(0xFF9A8C74)
    val Fountain = Color(0xFF2E6A92)

    val Gold = Color(0xFFE8C97A)
    val Parchment = Color(0xFFF2E4C4)
    val Ink = Color(0xFF1A1610)
    val Blood = Color(0xFFD24B3E)
    val HpGreen = Color(0xFF63C24A)
    val MpBlue = Color(0xFF4C8FE0)
    val ExpYellow = Color(0xFFE7C44A)
    val Skill = Color(0xFFE07A3A)
    val Heal = Color(0xFF6ED08A)

    /** 블랙 펄 머리. */
    val Pearl = Color(0xFF17171C)
    val PearlRim = Color(0xFF3B3B48)
    val PearlShine = Color(0xFFF4F6FA)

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

    /** 직업별 망토 색. */
    fun cape(job: Job): Color = when (job) {
        Job.MONARCH -> Color(0xFF8E2320)
        Job.KNIGHT -> Color(0xFFB0322A)
        Job.ELF -> Color(0xFF2E6B45)
        Job.WIZARD -> Color(0xFF4B3B7A)
    }

    /** 직업별 발밑 마법진 색. */
    fun circle(job: Job): Color = when (job) {
        Job.MONARCH -> Color(0xFFFFD466)
        Job.KNIGHT -> Color(0xFFFF9A3C)
        Job.ELF -> Color(0xFF6FE08A)
        Job.WIZARD -> Color(0xFF6EA8FF)
    }
}

/**
 * 블랙 펄 머리.
 *
 * 시안처럼 검은 구체에 왼쪽 위 흰 광택과 외곽선을 넣어, 단순한 동그라미가 아니라
 * 매끈한 유리구슬처럼 보이게 합니다.
 */
fun DrawScope.drawPearlHead(center: Offset, radius: Float, rimColor: Color = GameColors.PearlRim) {
    // 뒤쪽 옅은 빛무리
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x33B9C7DC), Color.Transparent),
            center = center,
            radius = radius * 1.8f
        ),
        radius = radius * 1.8f,
        center = center
    )
    // 구체
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF33333C), Color(0xFF111116), Color(0xFF050508)),
            center = Offset(center.x - radius * 0.28f, center.y - radius * 0.32f),
            radius = radius * 1.5f
        ),
        radius = radius,
        center = center
    )
    // 외곽선
    drawCircle(rimColor.copy(alpha = 0.9f), radius, center, style = Stroke(radius * 0.14f))
    // 왼쪽 위 광택(주 하이라이트)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xF2FFFFFF), Color(0x66FFFFFF), Color.Transparent),
            center = Offset(center.x - radius * 0.34f, center.y - radius * 0.40f),
            radius = radius * 0.9f
        ),
        topLeft = Offset(center.x - radius * 0.62f, center.y - radius * 0.76f),
        size = Size(radius * 0.78f, radius * 0.55f)
    )
    // 작은 보조 광택
    drawCircle(
        Color(0xB3FFFFFF),
        radius * 0.16f,
        Offset(center.x - radius * 0.52f, center.y - radius * 0.05f)
    )
    // 바닥 반사광
    drawArc(
        color = Color(0x557FA8D8),
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(center.x - radius * 0.8f, center.y - radius * 0.1f),
        size = Size(radius * 1.6f, radius * 1.5f),
        style = Stroke(radius * 0.10f)
    )
}

/**
 * 졸라맨 캐릭터.
 *
 * [cx] 는 발의 가로 위치, [groundY] 는 발이 닿는 땅의 y, [height] 는 머리끝까지의 높이입니다.
 * [phase] 는 걷기 애니메이션 위상(라디안), [attack] 은 0..1 공격 동작 진행도입니다.
 *
 * 강화 수치([weaponLevel]·[armorLevel])가 오르면 발밑 마법진이 돌고 등 뒤에 날개가 돋습니다.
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
    alpha: Float = 1f,
    /** 든 무기의 강화 수치. 오를수록 길고 두껍고 화려해집니다. */
    weaponLevel: Int = 0,
    /** 걸친 갑옷의 강화 수치. 방어 오라가 생깁니다. */
    armorLevel: Int = 0,
    timeMs: Long = 0
) {
    val accent = GameColors.job(job)
    val capeColor = GameColors.cape(job)
    val circleColor = GameColors.circle(job)
    val dir = if (facingLeft) -1f else 1f
    val stroke = (height * 0.072f).coerceAtLeast(1.7f)
    val body = if (hitFlash) Color(0xFFFF8A8A) else Color(0xFFE9E4DA)
    val bodyDark = if (hitFlash) Color(0xFFB85A5A) else Color(0xFF8C8478)

    val headR = height * 0.135f
    val hipY = groundY - height * 0.42f
    val headY = groundY - height * 0.80f
    val shoulderY = groundY - height * 0.66f
    val swing = if (moving) sin(phase) else 0f
    val bob = if (moving) (abs(cos(phase)) * height * 0.022f) else sin(timeMs / 620.0).toFloat() * height * 0.006f

    val wingTier = Wings.tierOf(weaponLevel, armorLevel)
    val circleTier = Wings.circleTier(weaponLevel, armorLevel)

    // 발밑 그림자(부드러운 이중 타원)
    drawOval(Color(0x44000000), Offset(cx - height * 0.23f, groundY - height * 0.045f), Size(height * 0.46f, height * 0.105f))
    drawOval(Color(0x66000000), Offset(cx - height * 0.15f, groundY - height * 0.032f), Size(height * 0.30f, height * 0.07f))

    // 발밑 마법진(강화 단계에 따라 회전·발광)
    drawMagicCircle(cx, groundY, height * 0.34f, circleColor, timeMs, circleTier)

    // 갑옷 오라(몸 뒤).
    drawArmorAura(cx, groundY, height, armorLevel, timeMs)

    // 날개(등 뒤) — +5 부터.
    drawWings(cx, shoulderY - bob, height, wingTier, accent, timeMs, dir)

    val hip = Offset(cx, hipY - bob)
    val shoulder = Offset(cx, shoulderY - bob)
    val headCenter = Offset(cx, headY - bob - headR * 0.15f)

    // 망토(어깨 뒤에서 펄럭임)
    drawCape(cx, shoulder, groundY, height, dir, phase, capeColor, timeMs)

    // 다리 (바깥 굵은 선 + 안쪽 밝은 선으로 입체감)
    val leftFoot = Offset(cx + dir * swing * height * 0.10f, groundY)
    val rightFoot = Offset(cx - dir * swing * height * 0.10f, groundY)
    drawLimb(hip, leftFoot, stroke * 1.05f, bodyDark, body)
    drawLimb(hip, rightFoot, stroke * 1.05f, bodyDark, body)
    // 발
    drawOval(Color(0xFF3A3128), Offset(leftFoot.x - height * 0.045f, groundY - height * 0.022f), Size(height * 0.09f, height * 0.045f))
    drawOval(Color(0xFF3A3128), Offset(rightFoot.x - height * 0.045f, groundY - height * 0.022f), Size(height * 0.09f, height * 0.045f))
    // 무릎 관절
    drawCircle(body, stroke * 0.62f, Offset(cx + dir * swing * height * 0.05f, groundY - height * 0.21f))
    drawCircle(body, stroke * 0.62f, Offset(cx - dir * swing * height * 0.05f, groundY - height * 0.21f))

    // 몸통 + 흉갑
    drawLimb(hip, shoulder, stroke * 1.15f, bodyDark, body)
    drawArmorPlate(job, cx, shoulder.y, hip.y, height, accent, facingLeft)

    // 팔 + 무기 각도
    val attackAngle = (PI / 2.2 * attack).toFloat()
    val armLen = height * 0.26f
    val leftArmEnd: Offset
    val rightArmEnd: Offset
    when (job) {
        Job.ELF -> {
            leftArmEnd = Offset(shoulder.x + dir * height * 0.21f, shoulder.y + height * 0.02f)
            rightArmEnd = Offset(shoulder.x + dir * height * 0.17f, shoulder.y + height * 0.12f)
        }
        else -> {
            leftArmEnd = Offset(cx - dir * swing * height * 0.09f, shoulder.y + armLen * 0.9f)
            rightArmEnd = Offset(
                shoulder.x + dir * (height * 0.10f + armLen * 0.5f * sin(attackAngle)),
                shoulder.y + armLen * cos(attackAngle) * 0.8f
            )
        }
    }
    drawLimb(shoulder, leftArmEnd, stroke * 0.86f, bodyDark, body)
    drawLimb(shoulder, rightArmEnd, stroke * 0.86f, bodyDark, body)
    drawCircle(body, stroke * 0.55f, leftArmEnd)
    drawCircle(body, stroke * 0.55f, rightArmEnd)
    // 팔꿈치 관절
    drawCircle(body, stroke * 0.5f, Offset((shoulder.x + leftArmEnd.x) / 2, (shoulder.y + leftArmEnd.y) / 2))
    drawCircle(body, stroke * 0.5f, Offset((shoulder.x + rightArmEnd.x) / 2, (shoulder.y + rightArmEnd.y) / 2))

    // 머리: 블랙 펄
    drawPearlHead(headCenter, headR)

    when (job) {
        Job.MONARCH -> {
            drawCrown(headCenter, headR, GameColors.Gold)
            drawSwordWeapon(
                level = weaponLevel, hand = rightArmEnd, dir = dir,
                height = height, attackAngle = attackAngle, stroke = stroke, timeMs = timeMs,
                reach = 0.30f, rise = 0.36f, tint = accent
            )
        }
        Job.KNIGHT -> {
            drawKnightHelm(headCenter, headR, accent)
            // 방패: 테두리·가운데 보스 장식까지 입체감 있게
            drawKiteShield(
                Offset(cx - dir * height * 0.19f, shoulder.y + height * 0.13f),
                height * 0.145f * (1f + 0.02f * armorLevel.coerceAtMost(10)),
                if (EnhanceLook.armor(armorLevel).tier == EnhanceTier.PLAIN) GameColors.Gold else tierColor(EnhanceLook.armor(armorLevel).auraArgb, EnhanceLook.armor(armorLevel).rainbow, timeMs),
                timeMs
            )
            drawSwordWeapon(
                level = weaponLevel, hand = rightArmEnd, dir = dir,
                height = height, attackAngle = attackAngle, stroke = stroke, timeMs = timeMs,
                reach = 0.32f, rise = 0.32f, tint = accent
            )
        }
        Job.ELF -> {
            // 긴 포니테일(에메랄드)
            drawPonytail(headCenter, headR, phase, Color(0xFFCFE8C0), Color(0xFF6FBF7A))
            val ear = Path().apply {
                moveTo(headCenter.x - headR * 0.8f, headCenter.y - headR * 0.2f)
                lineTo(headCenter.x - headR * 1.7f, headCenter.y - headR * 0.95f)
                lineTo(headCenter.x - headR * 0.5f, headCenter.y + headR * 0.1f)
                close()
            }
            drawPath(ear, body)
            drawBowWeapon(
                level = weaponLevel, cx = cx, shoulder = shoulder, height = height,
                stroke = stroke, dir = dir, timeMs = timeMs
            )
        }
        Job.WIZARD -> {
            drawWizardHat(headCenter, headR, Color(0xFF4A3B6B), accent)
            drawStaffWeapon(
                level = weaponLevel, cx = cx, shoulder = shoulder, groundY = groundY,
                height = height, stroke = stroke, dir = dir, timeMs = timeMs, accent = accent
            )
        }
    }

    // 피격 시 붉은 번짐
    if (hitFlash) {
        drawCircle(Color(0x55FF5555), headR * 1.8f, headCenter)
    }
}

// ------------------------------------------------------------------ 캐릭터 세부

/** 어깨·가슴 갑옷. 직업마다 모양이 다릅니다. */
private fun DrawScope.drawArmorPlate(
    job: Job,
    cx: Float,
    shoulderY: Float,
    hipY: Float,
    height: Float,
    accent: Color,
    facingLeft: Boolean
) {
    val dir = if (facingLeft) -1f else 1f
    val chestH = (hipY - shoulderY) * 0.9f
    when (job) {
        Job.KNIGHT -> {
            // 중갑: 가슴판 + 어깨갑옷
            val plate = Path().apply {
                moveTo(cx - height * 0.085f, shoulderY)
                lineTo(cx + height * 0.085f, shoulderY)
                lineTo(cx + height * 0.070f, shoulderY + chestH)
                lineTo(cx, shoulderY + chestH * 1.18f)
                lineTo(cx - height * 0.070f, shoulderY + chestH)
                close()
            }
            drawPath(plate, Color(0xFF7C8794))
            drawPath(plate, Color(0xFFB8C2CE).copy(alpha = 0.55f), style = Stroke(height * 0.008f))
            drawLine(Color(0xFF5A6572), Offset(cx, shoulderY + height * 0.01f), Offset(cx, shoulderY + chestH), height * 0.009f)
            // 어깨갑옷(양쪽)
            drawOval(Color(0xFF9AA6B4), Offset(cx - height * 0.135f, shoulderY - height * 0.045f), Size(height * 0.12f, height * 0.095f))
            drawOval(Color(0xFF9AA6B4), Offset(cx + height * 0.015f, shoulderY - height * 0.045f), Size(height * 0.12f, height * 0.095f))
            drawOval(accent.copy(alpha = 0.5f), Offset(cx - height * 0.125f, shoulderY - height * 0.035f), Size(height * 0.07f, height * 0.055f))
        }
        Job.MONARCH -> {
            // 금장 흉갑 + 어깨 망토 고정구
            val plate = Path().apply {
                moveTo(cx - height * 0.075f, shoulderY)
                lineTo(cx + height * 0.075f, shoulderY)
                lineTo(cx + height * 0.055f, hipY - height * 0.02f)
                lineTo(cx - height * 0.055f, hipY - height * 0.02f)
                close()
            }
            drawPath(plate, Color(0xFF3C332A))
            drawPath(plate, GameColors.Gold.copy(alpha = 0.85f), style = Stroke(height * 0.009f))
            drawCircle(GameColors.Gold, height * 0.022f, Offset(cx, shoulderY + chestH * 0.45f))
            drawCircle(Color(0xFFB02A2A), height * 0.013f, Offset(cx, shoulderY + chestH * 0.45f))
        }
        Job.ELF -> {
            // 가벼운 가죽 흉갑 + 잎 장식
            drawOval(Color(0xFF3F5B3E), Offset(cx - height * 0.065f, shoulderY - height * 0.005f), Size(height * 0.13f, height * 0.12f))
            drawOval(Color(0xFF6FA060).copy(alpha = 0.7f), Offset(cx - height * 0.04f, shoulderY + height * 0.005f), Size(height * 0.08f, height * 0.07f))
            drawLine(Color(0xFF8FD48A), Offset(cx - dir * height * 0.05f, shoulderY + height * 0.01f), Offset(cx - dir * height * 0.02f, hipY - height * 0.03f), height * 0.008f)
        }
        Job.WIZARD -> {
            // 로브: 아래로 퍼지는 천 + 금장 띠
            val robe = Path().apply {
                moveTo(cx - height * 0.075f, shoulderY)
                lineTo(cx + height * 0.075f, shoulderY)
                lineTo(cx + height * 0.12f, hipY + height * 0.10f)
                lineTo(cx - height * 0.12f, hipY + height * 0.10f)
                close()
            }
            drawPath(robe, Color(0xFF3E3363))
            drawPath(robe, Color(0xFF6A55A8).copy(alpha = 0.75f), style = Stroke(height * 0.010f))
            drawLine(GameColors.Gold.copy(alpha = 0.8f), Offset(cx - height * 0.06f, shoulderY + height * 0.06f), Offset(cx + height * 0.06f, shoulderY + height * 0.06f), height * 0.012f)
            drawCircle(Color(0xFF8FE0FF), height * 0.02f, Offset(cx, shoulderY + height * 0.06f))
        }
    }
}

/** 굵은 외곽선 위에 밝은 선을 얹어 막대에 입체감을 줍니다. */
private fun DrawScope.drawLimb(from: Offset, to: Offset, width: Float, outline: Color, fill: Color) {
    drawLine(outline, from, to, width, StrokeCap.Round)
    drawLine(fill, from, to, width * 0.62f, StrokeCap.Round)
    // 위쪽 하이라이트
    drawLine(
        Color(0x66FFFFFF),
        Offset(from.x - width * 0.12f, from.y - width * 0.06f),
        Offset(to.x - width * 0.12f, to.y - width * 0.06f),
        width * 0.18f,
        StrokeCap.Round
    )
}

/** 펄럭이는 망토. */
private fun DrawScope.drawCape(
    cx: Float,
    shoulder: Offset,
    groundY: Float,
    height: Float,
    dir: Float,
    phase: Float,
    color: Color,
    timeMs: Long
) {
    val sway = sin(phase * 0.9f + timeMs / 520.0).toFloat()
    val flutter = sin(timeMs / 240.0).toFloat()
    val left = shoulder.x - dir * height * 0.09f
    val path = Path().apply {
        moveTo(left, shoulder.y - height * 0.02f)
        cubicTo(
            left - dir * height * 0.10f, shoulder.y + height * 0.14f,
            left - dir * height * (0.14f + 0.02f * sway), groundY - height * 0.16f,
            left - dir * height * (0.05f + 0.03f * flutter), groundY - height * 0.03f
        )
        lineTo(cx + dir * height * (0.10f + 0.02f * sway), groundY - height * 0.06f)
        lineTo(cx + dir * height * 0.06f, shoulder.y + height * 0.02f)
        close()
    }
    drawPath(path, color.copy(alpha = 0.92f))
    // 안쪽 그늘
    drawPath(
        Path().apply {
            moveTo(left, shoulder.y + height * 0.02f)
            cubicTo(
                left - dir * height * 0.06f, shoulder.y + height * 0.16f,
                left - dir * height * 0.09f, groundY - height * 0.14f,
                left - dir * height * 0.02f, groundY - height * 0.05f
            )
            lineTo(cx + dir * height * 0.04f, groundY - height * 0.07f)
            lineTo(cx + dir * height * 0.04f, shoulder.y + height * 0.04f)
            close()
        },
        Color(0x33000000)
    )
    // 금장 테두리
    drawPath(path, GameColors.Gold.copy(alpha = 0.35f), style = Stroke(height * 0.006f))
}

/** 발밑 마법진. tier 0 이면 아무것도 그리지 않습니다. */
fun DrawScope.drawMagicCircle(cx: Float, groundY: Float, radius: Float, color: Color, timeMs: Long, tier: Int) {
    if (tier <= 0) return
    val spin = (timeMs / 40.0).toFloat() * (if (tier >= 3) 1.6f else 1f)
    val pulse = 0.75f + 0.25f * sin(timeMs / 320.0).toFloat()
    val alpha = (0.28f + tier * 0.12f) * pulse
    // 바닥 빛
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = alpha * 0.55f), Color.Transparent),
            center = Offset(cx, groundY),
            radius = radius * 1.5f
        ),
        topLeft = Offset(cx - radius * 1.4f, groundY - radius * 0.62f),
        size = Size(radius * 2.8f, radius * 1.24f)
    )
    rotate(degrees = spin, pivot = Offset(cx, groundY)) {
        // 이중 고리
        drawOval(
            color.copy(alpha = 0.65f),
            topLeft = Offset(cx - radius, groundY - radius * 0.46f),
            size = Size(radius * 2f, radius * 0.92f),
            style = Stroke(radius * 0.055f)
        )
        drawOval(
            color.copy(alpha = 0.40f),
            topLeft = Offset(cx - radius * 0.68f, groundY - radius * 0.31f),
            size = Size(radius * 1.36f, radius * 0.62f),
            style = Stroke(radius * 0.035f)
        )
        // 룬 눈금
        val runes = 6 + tier * 3
        for (i in 0 until runes) {
            val angle = i * (2 * PI / runes)
            val x = cx + cos(angle).toFloat() * radius * 0.84f
            val y = groundY + sin(angle).toFloat() * radius * 0.38f
            drawLine(
                color.copy(alpha = 0.75f),
                Offset(x, y - radius * 0.05f),
                Offset(x, y + radius * 0.05f),
                radius * 0.028f,
                StrokeCap.Round
            )
        }
        if (tier >= 2) {
            // 별 문양
            val star = Path()
            for (i in 0 until 5) {
                val a1 = -PI / 2 + i * (4 * PI / 5)
                val a2 = -PI / 2 + (i + 1) * (4 * PI / 5)
                val p1 = Offset(cx + cos(a1).toFloat() * radius * 0.55f, groundY + sin(a1).toFloat() * radius * 0.25f)
                val p2 = Offset(cx + cos(a2).toFloat() * radius * 0.55f, groundY + sin(a2).toFloat() * radius * 0.25f)
                if (i == 0) star.moveTo(p1.x, p1.y) else star.lineTo(p1.x, p1.y)
                star.lineTo(p2.x, p2.y)
            }
            drawPath(star, color.copy(alpha = 0.30f), style = Stroke(radius * 0.025f))
        }
    }
    if (tier >= 3) {
        // +9 이상: 솟아오르는 빛기둥
        drawRect(
            Brush.verticalGradient(
                listOf(color.copy(alpha = 0.22f), Color.Transparent),
                startY = groundY - radius * 3.2f,
                endY = groundY
            ),
            topLeft = Offset(cx - radius * 0.7f, groundY - radius * 3.2f),
            size = Size(radius * 1.4f, radius * 3.2f)
        )
    }
}

/** 강화 단계별 날개. 어깨 뒤에서 돋아납니다. */
fun DrawScope.drawWings(cx: Float, shoulderY: Float, height: Float, tier: WingTier, accent: Color, timeMs: Long, dir: Float) {
    if (tier == WingTier.NONE) return
    val scale = Wings.spanScale(tier)
    val flap = sin(timeMs / 300.0).toFloat() * 0.10f
    val (baseColor, tipColor, glow) = when (tier) {
        WingTier.FEATHER -> Triple(Color(0xFFDCEBFA), Color(0xFF8FC6F0), Color(0x664FA8E8))
        WingTier.GRAND -> Triple(Color(0xFFFFE9A8), Color(0xFFB07CFF), Color(0x88B07CFF))
        WingTier.ANGEL -> Triple(Color(0xFFFFF0B8), Color(0xFFFFA22E), Color(0xAAFF8A2E))
        WingTier.NONE -> Triple(Color.Transparent, Color.Transparent, Color.Transparent)
    }
    val span = height * 0.62f * scale
    val rise = height * 0.55f * scale
    for (side in intArrayOf(-1, 1)) {
        // 큰 날개 전체 모양
        val root = Offset(cx + side * height * 0.04f, shoulderY)
        val wing = Path().apply {
            moveTo(root.x, root.y)
            cubicTo(
                root.x + side * span * 0.55f, root.y - rise * (0.72f + flap),
                root.x + side * span * 0.95f, root.y - rise * (0.35f + flap * 0.5f),
                root.x + side * span * 0.80f, root.y + rise * 0.10f
            )
            cubicTo(
                root.x + side * span * 0.55f, root.y - rise * 0.05f,
                root.x + side * span * 0.30f, root.y + rise * 0.16f,
                root.x, root.y + rise * 0.12f
            )
            close()
        }
        drawPath(wing, Brush.linearGradient(
            listOf(baseColor.copy(alpha = 0.92f), tipColor.copy(alpha = 0.55f), Color.Transparent),
            start = root,
            end =Offset(root.x + side * span, root.y - rise)
        ))
        // 깃털 결
        for (i in 1..tier.feathers) {
            val q = i / (tier.feathers + 1f)
            val from = Offset(root.x + side * span * q * 0.8f, root.y - rise * q * 0.55f)
            val to = Offset(root.x + side * span * (q * 0.9f), root.y + rise * (0.02f + flap * 0.2f))
            drawLine(tipColor.copy(alpha = 0.35f), from, to, height * 0.008f, StrokeCap.Round)
        }
        drawPath(wing, Color.White.copy(alpha = 0.18f), style = Stroke(height * 0.008f))
    }
    if (tier == WingTier.ANGEL) {
        // 불타는 날개: 뒤에서 타오르는 불꽃 입자
        for (i in 0 until 10) {
            val a = timeMs / 260.0 + i * 0.7
            val x = cx + cos(a).toFloat() * span * 0.7f
            val y = shoulderY - rise * 0.35f + sin(a * 1.4).toFloat() * rise * 0.3f
            drawCircle(
                Color(0x99FFA640).copy(alpha = 0.35f + 0.35f * sin(a).toFloat()),
                height * 0.012f,
                Offset(x, y)
            )
        }
    }
    drawCircle(glow.copy(alpha = 0.35f), span * 0.55f, Offset(cx, shoulderY - rise * 0.25f))
}

private fun DrawScope.drawCrown(headCenter: Offset, headR: Float, gold: Color) {
    val crownY = headCenter.y - headR * 0.88f
    val path = Path().apply {
        moveTo(headCenter.x - headR * 0.95f, crownY)
        lineTo(headCenter.x - headR * 0.62f, crownY - headR * 0.78f)
        lineTo(headCenter.x - headR * 0.28f, crownY - headR * 0.18f)
        lineTo(headCenter.x, crownY - headR * 0.95f)
        lineTo(headCenter.x + headR * 0.28f, crownY - headR * 0.18f)
        lineTo(headCenter.x + headR * 0.62f, crownY - headR * 0.78f)
        lineTo(headCenter.x + headR * 0.95f, crownY)
        close()
    }
    drawPath(path, gold)
    drawPath(path, Color(0xFF8A6A20).copy(alpha = 0.8f), style = Stroke(headR * 0.08f))
    // 보석
    drawCircle(Color(0xFFE04040), headR * 0.10f, Offset(headCenter.x, crownY - headR * 0.12f))
    drawCircle(Color(0xFF4C8FE0), headR * 0.07f, Offset(headCenter.x - headR * 0.55f, crownY - headR * 0.18f))
    drawCircle(Color(0xFF4C8FE0), headR * 0.07f, Offset(headCenter.x + headR * 0.55f, crownY - headR * 0.18f))
    // 광택
    drawLine(Color(0x99FFFFFF), Offset(headCenter.x - headR * 0.5f, crownY - headR * 0.55f), Offset(headCenter.x - headR * 0.2f, crownY - headR * 0.2f), headR * 0.06f)
}

private fun DrawScope.drawKnightHelm(headCenter: Offset, headR: Float, accent: Color) {
    // 투구: 머리 위 반원 + 얼굴 가리개
    drawArc(
        color = Color(0xFF8E99A6),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(headCenter.x - headR * 1.12f, headCenter.y - headR * 1.25f),
        size = Size(headR * 2.24f, headR * 2.05f)
    )
    drawArc(
        color = Color(0xFFCED8E2).copy(alpha = 0.7f),
        startAngle = 195f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(headCenter.x - headR * 0.95f, headCenter.y - headR * 1.16f),
        size = Size(headR * 1.9f, headR * 1.55f),
        style = Stroke(headR * 0.10f)
    )
    // 얼굴 가리개 + 눈 틈
    drawRoundRect(
        color = Color(0xFF6F7986),
        topLeft = Offset(headCenter.x - headR * 0.85f, headCenter.y - headR * 0.18f),
        size = Size(headR * 1.7f, headR * 0.85f),
        cornerRadius = CornerRadius(headR * 0.18f)
    )
    drawRect(Color(0xFF10131A), Offset(headCenter.x - headR * 0.62f, headCenter.y + headR * 0.02f), Size(headR * 1.24f, headR * 0.16f))
    drawLine(accent, Offset(headCenter.x, headCenter.y - headR * 0.95f), Offset(headCenter.x, headCenter.y - headR * 0.2f), headR * 0.10f)
    // 볼깃(붉은 깃털)
    val plume = Path().apply {
        moveTo(headCenter.x, headCenter.y - headR * 1.18f)
        cubicTo(
            headCenter.x + headR * 0.35f, headCenter.y - headR * 1.75f,
            headCenter.x - headR * 0.9f, headCenter.y - headR * 1.8f,
            headCenter.x - headR * 0.75f, headCenter.y - headR * 1.35f
        )
        close()
    }
    drawPath(plume, Color(0xFFC23A2E))
}

private fun DrawScope.drawWizardHat(headCenter: Offset, headR: Float, hatColor: Color, accent: Color) {
    val hat = Path().apply {
        moveTo(headCenter.x - headR * 1.55f, headCenter.y - headR * 0.55f)
        cubicTo(
            headCenter.x - headR * 0.6f, headCenter.y - headR * 2.1f,
            headCenter.x + headR * 0.5f, headCenter.y - headR * 2.5f,
            headCenter.x + headR * 0.55f, headCenter.y - headR * 2.9f
        )
        cubicTo(
            headCenter.x + headR * 0.9f, headCenter.y - headR * 2.1f,
            headCenter.x + headR * 1.1f, headCenter.y - headR * 0.9f,
            headCenter.x + headR * 1.55f, headCenter.y - headR * 0.55f
        )
        close()
    }
    drawPath(hat, hatColor)
    drawPath(hat, Color(0xFF7F6AB8).copy(alpha = 0.8f), style = Stroke(headR * 0.08f))
    // 챙
    drawOval(hatColor, Offset(headCenter.x - headR * 1.7f, headCenter.y - headR * 0.7f), Size(headR * 3.4f, headR * 0.42f))
    drawRect(
        color = GameColors.Gold.copy(alpha = 0.9f),
        topLeft = Offset(headCenter.x - headR * 1.35f, headCenter.y - headR * 0.78f),
        size = Size(headR * 2.7f, headR * 0.20f)
    )
    drawCircle(accent, headR * 0.16f, Offset(headCenter.x + headR * 0.18f, headCenter.y - headR * 1.28f))
    drawCircle(Color(0xCCFFFFFF), headR * 0.06f, Offset(headCenter.x + headR * 0.14f, headCenter.y - headR * 1.33f))
}

private fun DrawScope.drawPonytail(headCenter: Offset, headR: Float, phase: Float, hair: Color, shade: Color) {
    val sway = sin(phase * 0.8f).toFloat()
    val tail = Path().apply {
        moveTo(headCenter.x + headR * 0.5f, headCenter.y - headR * 0.75f)
        cubicTo(
            headCenter.x + headR * 1.7f, headCenter.y - headR * (1.0f + 0.1f * sway),
            headCenter.x + headR * 1.55f, headCenter.y + headR * (0.9f + 0.15f * sway),
            headCenter.x + headR * 0.55f, headCenter.y + headR * 0.75f
        )
        cubicTo(
            headCenter.x + headR * 1.25f, headCenter.y + headR * 0.35f,
            headCenter.x + headR * 1.1f, headCenter.y - headR * 0.55f,
            headCenter.x + headR * 0.5f, headCenter.y - headR * 0.75f
        )
        close()
    }
    drawPath(tail, hair)
    drawPath(tail, shade.copy(alpha = 0.55f), style = Stroke(headR * 0.10f))
    drawLine(shade.copy(alpha = 0.4f), Offset(headCenter.x + headR * 0.7f, headCenter.y - headR * 0.5f), Offset(headCenter.x + headR * 1.3f, headCenter.y + headR * 0.4f), headR * 0.06f)
}

private fun DrawScope.drawKiteShield(center: Offset, radius: Float, rim: Color, timeMs: Long) {
    val face = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius, center.y - radius * 0.45f)
        lineTo(center.x + radius * 0.78f, center.y + radius * 0.75f)
        lineTo(center.x, center.y + radius * 1.2f)
        lineTo(center.x - radius * 0.78f, center.y + radius * 0.75f)
        lineTo(center.x - radius, center.y - radius * 0.45f)
        close()
    }
    drawPath(face, Color(0xFF3A4A5E))
    drawPath(face, Color(0xFF7E93AA).copy(alpha = 0.55f), style = Stroke(radius * 0.16f))
    drawPath(face, rim.copy(alpha = 0.95f), style = Stroke(radius * 0.10f))
    // 가운데 보스
    drawCircle(Color(0xFFB8C6D6), radius * 0.22f, center)
    drawCircle(rim, radius * 0.12f, center)
    // 대각 광택
    drawLine(Color(0x66FFFFFF), Offset(center.x - radius * 0.4f, center.y - radius * 0.3f), Offset(center.x + radius * 0.3f, center.y + radius * 0.45f), radius * 0.08f)
    val shine = sin(timeMs / 500.0).toFloat() * 0.5f + 0.5f
    drawCircle(rim.copy(alpha = 0.25f * shine), radius * 0.65f, center)
}

/** 등급 색. 전설은 시간에 따라 무지개빛으로 흐릅니다. */
private fun tierColor(argb: Long, rainbow: Boolean, timeMs: Long): Color =
    if (!rainbow) Color(argb) else Color.hsv(((timeMs / 18) % 360).toFloat(), 0.62f, 1f)

/**
 * 캐릭터가 든 검. 강화 수치가 오를수록 길고 두꺼워지고, 검신 색·오라·스파크가 단계별로 화려해집니다.
 */
private fun DrawScope.drawSwordWeapon(
    level: Int,
    hand: Offset,
    dir: Float,
    height: Float,
    attackAngle: Float,
    stroke: Float,
    timeMs: Long,
    reach: Float,
    rise: Float,
    tint: Color
) {
    val look = EnhanceLook.weapon(level)
    val blade = tierColor(look.bladeArgb, look.rainbow, timeMs)
    val edge = tierColor(look.edgeArgb, look.rainbow, timeMs + 400)
    val glow = tierColor(if (look.glowArgb == 0L) look.bladeArgb else look.glowArgb, look.rainbow, timeMs)
    val tip = Offset(
        hand.x + dir * height * reach * look.lengthScale,
        hand.y - height * rise * look.lengthScale + attackAngle * height * 0.16f
    )
    val width = stroke * 0.95f * look.thicknessScale

    // 강화 오라: 손잡이에서 퍼지는 빛 + 검신을 감싸는 빛줄기
    if (look.glowAlpha > 0f) {
        val r = height * (0.13f + look.auraRadius * 0.24f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = look.glowAlpha * 0.55f), Color.Transparent),
                center = hand,
                radius = r
            ),
            radius = r,
            center = hand
        )
        drawLine(glow.copy(alpha = look.glowAlpha * 0.45f), hand, tip, width * 2.6f, StrokeCap.Round)
    }

    // 검신(사각뿔 모양)
    val dx = tip.x - hand.x
    val dy = tip.y - hand.y
    val len = kotlin.math.hypot(dx, dy).coerceAtLeast(0.001f)
    val nx = -dy / len
    val ny = dx / len
    val guard = Offset(hand.x + dx * 0.13f, hand.y + dy * 0.13f)
    val bladePath = Path().apply {
        moveTo(guard.x + nx * width * 0.55f, guard.y + ny * width * 0.55f)
        lineTo(tip.x + nx * width * 0.18f, tip.y + ny * width * 0.18f)
        lineTo(tip.x, tip.y)
        lineTo(tip.x - nx * width * 0.18f, tip.y - ny * width * 0.18f)
        lineTo(guard.x - nx * width * 0.55f, guard.y - ny * width * 0.55f)
        close()
    }
    drawPath(bladePath, blade)
    // 날 하이라이트
    drawLine(edge.copy(alpha = 0.85f), guard, tip, width * 0.28f, StrokeCap.Round)
    drawLine(Color(0x55FFFFFF), Offset(guard.x - nx * width * 0.2f, guard.y - ny * width * 0.2f), Offset(tip.x - nx * width * 0.08f, tip.y - ny * width * 0.08f), width * 0.12f, StrokeCap.Round)
    // 손잡이·가드·보석
    drawLine(Color(0xFF4A3624), hand, Offset(hand.x - dx * 0.10f, hand.y - dy * 0.10f), width * 1.1f, StrokeCap.Round)
    drawLine(
        tint,
        Offset(guard.x + nx * width * 1.1f, guard.y + ny * width * 1.1f),
        Offset(guard.x - nx * width * 1.1f, guard.y - ny * width * 1.1f),
        width * 0.55f,
        StrokeCap.Round
    )
    drawCircle(GameColors.Gold, width * 0.36f, Offset(hand.x - dx * 0.12f, hand.y - dy * 0.12f))

    drawWeaponSparks(look, guard, tip, glow, height, timeMs)
}

/** 활. 강화가 오르면 활대가 길어지고 빛나는 화살이 붙습니다. */
private fun DrawScope.drawBowWeapon(
    level: Int,
    cx: Float,
    shoulder: Offset,
    height: Float,
    stroke: Float,
    dir: Float,
    timeMs: Long
) {
    val look = EnhanceLook.weapon(level)
    val scale = look.lengthScale
    val bow = if (level >= 5) tierColor(look.bladeArgb, look.rainbow, timeMs) else Color(0xFFB08A50)
    val string = tierColor(if (look.edgeArgb == 0L) 0xFFE8E8E8 else look.edgeArgb, look.rainbow, timeMs)
    val glow = tierColor(if (look.glowArgb == 0L) look.bladeArgb else look.glowArgb, look.rainbow, timeMs)
    val bowX = cx + dir * height * 0.21f

    if (look.glowAlpha > 0f) {
        val r = height * (0.16f + look.auraRadius * 0.22f)
        val center = Offset(bowX, shoulder.y)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = look.glowAlpha * 0.50f), Color.Transparent),
                center = center,
                radius = r
            ),
            radius = r,
            center = center
        )
    }

    drawArc(
        color = bow,
        startAngle = if (dir > 0) 280f else 80f,
        sweepAngle = 160f,
        useCenter = false,
        topLeft = Offset(bowX - height * 0.14f * scale, shoulder.y - height * 0.24f * scale),
        size = Size(height * 0.28f * scale, height * 0.48f * scale),
        style = Stroke(stroke * 0.62f * look.thicknessScale, cap = StrokeCap.Round)
    )
    // 활대 하이라이트
    drawArc(
        color = Color(0x88FFFFFF),
        startAngle = if (dir > 0) 292f else 92f,
        sweepAngle = 136f,
        useCenter = false,
        topLeft = Offset(bowX - height * 0.125f * scale, shoulder.y - height * 0.225f * scale),
        size = Size(height * 0.25f * scale, height * 0.45f * scale),
        style = Stroke(stroke * 0.22f, cap = StrokeCap.Round)
    )
    drawLine(
        string.copy(alpha = 0.9f),
        Offset(bowX, shoulder.y - height * 0.22f * scale),
        Offset(bowX, shoulder.y + height * 0.22f * scale),
        stroke * 0.22f
    )
    if (level > 0) {
        val arrowTip = Offset(bowX + dir * height * (0.10f + 0.012f * level), shoulder.y)
        drawLine(glow.copy(alpha = 0.55f), Offset(bowX, shoulder.y), arrowTip, stroke * 0.5f, StrokeCap.Round)
        drawLine(string, Offset(bowX, shoulder.y), arrowTip, stroke * 0.22f, StrokeCap.Round)
        // 화살촉
        drawLine(glow, arrowTip, Offset(arrowTip.x - dir * stroke * 0.9f, arrowTip.y - stroke * 0.6f), stroke * 0.3f)
        drawLine(glow, arrowTip, Offset(arrowTip.x - dir * stroke * 0.9f, arrowTip.y + stroke * 0.6f), stroke * 0.3f)
    }
    drawWeaponSparks(look, Offset(bowX, shoulder.y - height * 0.2f), Offset(bowX, shoulder.y + height * 0.2f), glow, height, timeMs)
}

/** 지팡이. 강화가 오르면 길어지고 구슬이 커지며 빛이 돕니다. */
private fun DrawScope.drawStaffWeapon(
    level: Int,
    cx: Float,
    shoulder: Offset,
    groundY: Float,
    height: Float,
    stroke: Float,
    dir: Float,
    timeMs: Long,
    accent: Color
) {
    val look = EnhanceLook.weapon(level)
    val scale = look.lengthScale
    val staffTop = Offset(cx + dir * height * 0.23f, shoulder.y - height * 0.34f * scale)
    val staffBottom = Offset(cx + dir * height * 0.18f, groundY - height * 0.04f)
    val orb = if (level >= 5) tierColor(look.bladeArgb, look.rainbow, timeMs) else accent
    val glow = tierColor(if (look.glowArgb == 0L) look.bladeArgb else look.glowArgb, look.rainbow, timeMs)
    val orbCenter = Offset(staffTop.x, staffTop.y - height * 0.02f)
    val orbR = height * 0.065f * (1f + 0.04f * level)

    if (look.glowAlpha > 0f) {
        val r = orbR + height * (0.08f + look.auraRadius * 0.24f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = look.glowAlpha * 0.65f), Color.Transparent),
                center = orbCenter,
                radius = r
            ),
            radius = r,
            center = orbCenter
        )
    }

    // 자루(나무 결)
    drawLine(Color(0xFF5A4028), staffBottom, staffTop, stroke * 0.62f * look.thicknessScale, StrokeCap.Round)
    drawLine(Color(0xFF8A6A42), staffBottom, staffTop, stroke * 0.26f * look.thicknessScale, StrokeCap.Round)
    // 구슬 걸이
    drawArc(
        color = GameColors.Gold,
        startAngle = 300f,
        sweepAngle = 300f,
        useCenter = false,
        topLeft = Offset(orbCenter.x - orbR * 1.35f, orbCenter.y - orbR * 1.35f),
        size = Size(orbR * 2.7f, orbR * 2.7f),
        style = Stroke(stroke * 0.22f)
    )
    drawCircle(orb, orbR, orbCenter)
    drawCircle(Color(0xCCFFFFFF).copy(alpha = 0.8f), orbR * 0.35f, Offset(orbCenter.x - orbR * 0.3f, orbCenter.y - orbR * 0.35f))
    drawCircle(
        tierColor(look.edgeArgb, look.rainbow, timeMs).copy(alpha = 0.85f),
        orbR,
        orbCenter,
        style = Stroke(stroke * 0.20f)
    )
    // 구슬 주변을 도는 작은 별
    val stars = look.sparks / 2
    for (i in 0 until stars) {
        val angle = timeMs / 700.0 + i * (PI * 2 / stars.coerceAtLeast(1))
        val px = orbCenter.x + cos(angle).toFloat() * orbR * 1.9f
        val py = orbCenter.y + sin(angle).toFloat() * orbR * 1.4f
        drawCircle(glow.copy(alpha = 0.8f), height * 0.008f, Offset(px, py))
    }
}

/** 검 주변에서 반짝이는 스파크. 등급이 높을수록 개수가 많습니다. */
private fun DrawScope.drawWeaponSparks(
    look: WeaponLook,
    from: Offset,
    to: Offset,
    color: Color,
    height: Float,
    timeMs: Long
) {
    if (look.sparks <= 0) return
    val dx = to.x - from.x
    val dy = to.y - from.y
    val len = kotlin.math.hypot(dx, dy).coerceAtLeast(0.001f)
    val px = -dy / len
    val py = dx / len
    for (i in 0 until look.sparks) {
        val frac = (0.12f + ((i * 0.37f) % 0.82f)).coerceAtMost(0.98f)
        val wobble = sin(timeMs / 240.0 + i * 1.7).toFloat()
        val offset = wobble * height * 0.016f + height * 0.006f * (i % 3)
        val x = from.x + dx * frac + px * offset
        val y = from.y + dy * frac + py * offset
        val twinkle = sin(timeMs / 170.0 + i * 2.1).toFloat() * 0.5f + 0.5f
        val alpha = (0.30f + twinkle * 0.70f) * look.glowAlpha.coerceAtLeast(0.30f)
        drawCircle(color.copy(alpha = alpha), height * (0.006f + 0.004f * (i % 3)), Offset(x, y))
    }
}

/** 갑옷 강화 오라: 은빛 → 푸른빛 → 황금빛 → 신화(무지개). */
private fun DrawScope.drawArmorAura(cx: Float, groundY: Float, height: Float, level: Int, timeMs: Long) {
    val look = EnhanceLook.armor(level)
    if (look.auraAlpha <= 0f) return
    val pulse = 0.80f + 0.20f * sin(timeMs / 430.0).toFloat()
    val color = tierColor(look.auraArgb, look.rainbow, timeMs)
    val r = height * (0.50f + 0.025f * level.coerceIn(0, 10))
    val center = Offset(cx, groundY - height * 0.48f)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = look.auraAlpha * pulse), Color.Transparent),
            center = center,
            radius = r
        ),
        topLeft = Offset(center.x - r, center.y - r * 0.95f),
        size = Size(r * 2f, r * 1.9f)
    )
    drawOval(
        color.copy(alpha = look.auraAlpha * 0.85f),
        topLeft = Offset(cx - height * 0.24f, groundY - height * 0.055f),
        size = Size(height * 0.48f, height * 0.11f),
        style = Stroke(height * 0.011f)
    )
    for (i in 0 until look.sparks) {
        val rise = ((timeMs * 0.0004 + i * 0.29) % 1.0).toFloat()
        val angle = i * 2.399f
        val x = cx + cos(angle).toFloat() * height * 0.20f
        val y = groundY - height * (0.04f + rise * 0.55f)
        drawCircle(color.copy(alpha = (1f - rise) * look.auraAlpha * 1.4f), height * 0.009f, Offset(x, y))
    }
}

// ------------------------------------------------------------------ 몬스터

/** 몬스터. [size] 는 타일 크기 대비 몸집입니다. */
fun DrawScope.drawMonster(
    kind: MonsterKind,
    cx: Float,
    groundY: Float,
    size: Float,
    phase: Float,
    hitFlash: Boolean,
    attacking: Boolean,
    timeMs: Long = 0L
) {
    val base = if (hitFlash) Color(0xFFFFB0A0) else null
    val bodyH = size * 0.55f
    val breath = sin(phase) * size * 0.025f
    val bob = breath
    // 그림자(이중)
    drawOval(Color(0x44000000), Offset(cx - size * 0.34f, groundY - size * 0.075f), Size(size * 0.68f, size * 0.16f))
    drawOval(Color(0x60000000), Offset(cx - size * 0.24f, groundY - size * 0.055f), Size(size * 0.48f, size * 0.11f))
    when (kind) {
        MonsterKind.SLIME -> {
            val color = base ?: Color(0xFF6FBF5A)
            val squash = if (attacking) 1.05f else 0.88f + sin(phase) * 0.05f
            // 몸통: 아래가 둥글고 위가 볼록한 물방울
            val body = Path().apply {
                moveTo(cx - size * 0.32f, groundY)
                cubicTo(cx - size * 0.36f, groundY - bodyH * squash * 1.1f, cx + size * 0.36f, groundY - bodyH * squash * 1.1f, cx + size * 0.32f, groundY)
                close()
            }
            drawPath(body, color)
            // 반투명 하이라이트
            drawOval(Color(0x55FFFFFF), Offset(cx - size * 0.20f, groundY - bodyH * squash * 0.78f), Size(size * 0.22f, size * 0.12f))
            drawCircle(Color(0xFF2B3A22), size * 0.05f, Offset(cx - size * 0.10f, groundY - bodyH * 0.6f + bob))
            drawCircle(Color(0xFF2B3A22), size * 0.05f, Offset(cx + size * 0.10f, groundY - bodyH * 0.6f + bob))
            drawCircle(Color(0xAAFFFFFF), size * 0.018f, Offset(cx - size * 0.11f, groundY - bodyH * 0.62f + bob))
            drawCircle(Color(0xAAFFFFFF), size * 0.018f, Offset(cx + size * 0.09f, groundY - bodyH * 0.62f + bob))
            drawArc(
                Color(0xFF2B3A22), 20f, 140f, false,
                topLeft = Offset(cx - size * 0.10f, groundY - bodyH * 0.46f + bob),
                size = Size(size * 0.2f, size * 0.12f),
                style = Stroke(size * 0.02f)
            )
            // 젤리 반짝임
            drawCircle(Color(0x88FFFFFF), size * 0.02f, Offset(cx + size * 0.15f, groundY - bodyH * 0.8f))
        }
        MonsterKind.ORC -> {
            val skin = base ?: Color(0xFF7C9A46)
            val hipY = groundY - bodyH * 0.45f
            val headY = groundY - bodyH * 1.02f
            // 다리
            drawLine(Color(0xFF4E6428), Offset(cx - size * 0.08f, hipY), Offset(cx - size * 0.12f, groundY), size * 0.12f, StrokeCap.Round)
            drawLine(Color(0xFF4E6428), Offset(cx + size * 0.08f, hipY), Offset(cx + size * 0.14f, groundY), size * 0.12f, StrokeCap.Round)
            // 몸통 + 어깨 갑옷
            drawOval(skin, Offset(cx - size * 0.20f, hipY - size * 0.26f), Size(size * 0.40f, size * 0.34f))
            drawOval(Color(0xFF5A4A38), Offset(cx - size * 0.26f, hipY - size * 0.30f), Size(size * 0.22f, size * 0.14f))
            drawOval(Color(0xFF5A4A38), Offset(cx + size * 0.04f, hipY - size * 0.30f), Size(size * 0.22f, size * 0.14f))
            // 머리 + 턱 + 엄니
            drawCircle(skin, size * 0.17f, Offset(cx, headY + bob))
            drawOval(Color(0xFF6B853B), Offset(cx - size * 0.12f, headY + bob + size * 0.06f), Size(size * 0.24f, size * 0.12f))
            drawLine(Color(0xFFEDE7D0), Offset(cx - size * 0.08f, headY + size * 0.10f + bob), Offset(cx - size * 0.06f, headY + size * 0.17f + bob), size * 0.025f)
            drawLine(Color(0xFFEDE7D0), Offset(cx + size * 0.08f, headY + size * 0.10f + bob), Offset(cx + size * 0.06f, headY + size * 0.17f + bob), size * 0.025f)
            // 눈(노란 빛)
            drawCircle(Color(0x66FFD040), size * 0.055f, Offset(cx - size * 0.06f, headY - size * 0.02f + bob))
            drawCircle(Color(0x66FFD040), size * 0.055f, Offset(cx + size * 0.06f, headY - size * 0.02f + bob))
            drawCircle(Color(0xFFFFE066), size * 0.030f, Offset(cx - size * 0.06f, headY - size * 0.02f + bob))
            drawCircle(Color(0xFFFFE066), size * 0.030f, Offset(cx + size * 0.06f, headY - size * 0.02f + bob))
            // 도끼
            val hand = Offset(cx + size * 0.20f, groundY - bodyH * 0.75f)
            drawLine(Color(0xFF6C4B2B), hand, Offset(hand.x + size * 0.13f, hand.y - size * 0.24f), size * 0.055f)
            val axe = Path().apply {
                moveTo(hand.x + size * 0.11f, hand.y - size * 0.28f)
                lineTo(hand.x + size * 0.22f, hand.y - size * 0.30f)
                lineTo(hand.x + size * 0.20f, hand.y - size * 0.15f)
                lineTo(hand.x + size * 0.10f, hand.y - size * 0.19f)
                close()
            }
            drawPath(axe, Color(0xFFB8BEC6))
            drawPath(axe, Color(0x66FFFFFF), style = Stroke(size * 0.012f))
        }
        MonsterKind.WEREWOLF -> {
            val fur = base ?: Color(0xFF7A6A58)
            val darkFur = Color(0xFF55483C)
            val hipY = groundY - bodyH * 0.45f
            // 꼬리
            val tail = Path().apply {
                moveTo(cx - size * 0.20f, hipY)
                cubicTo(cx - size * 0.45f, hipY - size * 0.05f, cx - size * 0.48f, hipY + size * 0.18f, cx - size * 0.30f, hipY + size * 0.10f)
                close()
            }
            drawPath(tail, darkFur)
            // 몸통(네 발 느낌)
            drawOval(fur, Offset(cx - size * 0.24f, hipY - size * 0.05f), Size(size * 0.48f, bodyH * 0.72f))
            drawOval(darkFur, Offset(cx - size * 0.20f, hipY + size * 0.02f), Size(size * 0.34f, bodyH * 0.35f))
            // 머리 + 갈기
            val mane = Path().apply {
                moveTo(cx + size * 0.02f, groundY - bodyH * 0.80f)
                lineTo(cx - size * 0.18f, groundY - bodyH * 1.18f)
                lineTo(cx + size * 0.04f, groundY - bodyH * 1.05f)
                lineTo(cx + size * 0.10f, groundY - bodyH * 1.30f)
                lineTo(cx + size * 0.20f, groundY - bodyH * 1.02f)
                close()
            }
            drawPath(mane, darkFur)
            drawCircle(fur, size * 0.18f, Offset(cx + size * 0.12f, groundY - bodyH * 0.98f + bob))
            // 주둥이 + 송곳니
            drawOval(Color(0xFF4A3D32), Offset(cx + size * 0.18f, groundY - bodyH * 0.92f + bob), Size(size * 0.16f, size * 0.09f))
            drawLine(Color(0xFFEDE7D8), Offset(cx + size * 0.28f, groundY - bodyH * 0.90f + bob), Offset(cx + size * 0.27f, groundY - bodyH * 0.84f + bob), size * 0.018f)
            // 눈(붉은 빛)
            drawCircle(Color(0x55FF5A3C), size * 0.06f, Offset(cx + size * 0.16f, groundY - bodyH * 1.02f + bob))
            drawCircle(Color(0xFFFF5A3C), size * 0.028f, Offset(cx + size * 0.16f, groundY - bodyH * 1.02f + bob))
            // 다리 + 발톱
            for (i in 0..3) {
                val legX = cx - size * 0.20f + i * size * 0.12f
                drawLine(fur, Offset(legX, groundY - bodyH * 0.42f), Offset(legX - size * 0.01f, groundY), size * 0.055f, StrokeCap.Round)
                drawLine(Color(0xFFEDE7D8), Offset(legX - size * 0.02f, groundY), Offset(legX + size * 0.03f, groundY - size * 0.01f), size * 0.012f)
            }
        }
        MonsterKind.BULL -> {
            val hide = base ?: Color(0xFF9A7A56)
            val darkHide = Color(0xFF6B5338)
            val hipY = groundY - bodyH * 0.5f
            drawOval(hide, Offset(cx - size * 0.32f, hipY - size * 0.18f), Size(size * 0.64f, bodyH * 0.78f))
            drawOval(darkHide, Offset(cx - size * 0.26f, hipY + size * 0.02f), Size(size * 0.5f, bodyH * 0.3f))
            // 머리
            val head = Offset(cx - size * 0.30f, groundY - bodyH * 0.80f + bob)
            drawCircle(hide, size * 0.16f, head)
            drawOval(Color(0xFF7A5C3E), Offset(head.x - size * 0.18f, head.y + size * 0.03f), Size(size * 0.20f, size * 0.11f))
            // 뿔(입체)
            val horn = Path().apply {
                moveTo(head.x - size * 0.10f, head.y - size * 0.10f)
                cubicTo(head.x - size * 0.26f, head.y - size * 0.24f, head.x - size * 0.34f, head.y - size * 0.16f, head.x - size * 0.30f, head.y - size * 0.03f)
                cubicTo(head.x - size * 0.24f, head.y - size * 0.10f, head.x - size * 0.18f, head.y - size * 0.06f, head.x - size * 0.10f, head.y - size * 0.04f)
                close()
            }
            drawPath(horn, Color(0xFFE8DCC0))
            drawPath(horn, Color(0xFFB8A888).copy(alpha = 0.7f), style = Stroke(size * 0.012f))
            drawCircle(Color(0xFF2A1E14), size * 0.025f, Offset(head.x - size * 0.16f, head.y + size * 0.04f))
            // 다리 + 발굽
            for (i in 0..1) {
                val legX = cx + (if (i == 0) -size * 0.22f else size * 0.22f)
                drawLine(darkHide, Offset(legX, hipY + size * 0.10f), Offset(legX, groundY), size * 0.06f)
                drawRect(Color(0xFF2A1E14), Offset(legX - size * 0.035f, groundY - size * 0.03f), Size(size * 0.07f, size * 0.03f))
            }
        }
        MonsterKind.SKELETON -> {
            val bone = base ?: Color(0xFFE4E0D2)
            val shade = Color(0xFFA8A492)
            val hipY = groundY - bodyH * 0.42f
            // 갈비뼈(둥근 곡선)
            drawLine(shade, Offset(cx, hipY), Offset(cx, groundY - bodyH * 0.85f), size * 0.075f, StrokeCap.Round)
            for (i in 0..2) {
                val y = groundY - bodyH * (0.55f + i * 0.10f)
                drawArc(bone, 200f, 140f, false, Offset(cx - size * 0.15f, y - size * 0.05f), Size(size * 0.30f, size * 0.12f), style = Stroke(size * 0.035f))
            }
            drawLine(bone, Offset(cx, hipY), Offset(cx - size * 0.12f, groundY), size * 0.05f)
            drawLine(bone, Offset(cx, hipY), Offset(cx + size * 0.12f, groundY), size * 0.05f)
            // 팔
            drawLine(bone, Offset(cx, groundY - bodyH * 0.78f), Offset(cx - size * 0.18f, groundY - bodyH * 0.5f), size * 0.045f)
            drawLine(bone, Offset(cx, groundY - bodyH * 0.78f), Offset(cx + size * 0.16f, groundY - bodyH * 0.55f), size * 0.045f)
            // 해골 머리
            val head = Offset(cx, groundY - bodyH * 0.98f + bob)
            drawCircle(bone, size * 0.145f, head)
            drawOval(Color(0xFF5A5548), Offset(head.x - size * 0.09f, head.y + size * 0.06f), Size(size * 0.18f, size * 0.07f))
            // 눈구멍(푸른 빛)
            drawCircle(Color(0x66BFE8FF), size * 0.055f, Offset(head.x - size * 0.055f, head.y - size * 0.01f))
            drawCircle(Color(0x66BFE8FF), size * 0.055f, Offset(head.x + size * 0.055f, head.y - size * 0.01f))
            drawCircle(Color(0xFFE8FBFF), size * 0.024f, Offset(head.x - size * 0.055f, head.y - size * 0.01f))
            drawCircle(Color(0xFFE8FBFF), size * 0.024f, Offset(head.x + size * 0.055f, head.y - size * 0.01f))
            // 이빨
            for (i in -1..1) {
                drawLine(shade, Offset(head.x + i * size * 0.035f, head.y + size * 0.06f), Offset(head.x + i * size * 0.035f, head.y + size * 0.10f), size * 0.012f)
            }
            // 낡은 검 + 해골 방패
            val hand = Offset(cx + size * 0.16f, groundY - bodyH * 0.55f)
            drawLine(Color(0xFF8A7A60), hand, Offset(hand.x + size * 0.12f, hand.y - size * 0.05f), size * 0.035f)
            drawLine(Color(0xFFB0B6BE), Offset(hand.x + size * 0.12f, hand.y - size * 0.05f), Offset(hand.x + size * 0.26f, hand.y + size * 0.20f), size * 0.04f)
            drawLine(Color(0x88FFFFFF), Offset(hand.x + size * 0.14f, hand.y - size * 0.04f), Offset(hand.x + size * 0.24f, hand.y + size * 0.16f), size * 0.012f)
            // 왼팔 해골 방패(뼈 테두리 + 가운데 해골)
            val shieldCenter = Offset(cx - size * 0.26f, groundY - bodyH * 0.55f)
            val shield = Path().apply {
                moveTo(shieldCenter.x, shieldCenter.y - size * 0.16f)
                lineTo(shieldCenter.x + size * 0.14f, shieldCenter.y - size * 0.08f)
                lineTo(shieldCenter.x + size * 0.11f, shieldCenter.y + size * 0.12f)
                lineTo(shieldCenter.x, shieldCenter.y + size * 0.18f)
                lineTo(shieldCenter.x - size * 0.11f, shieldCenter.y + size * 0.12f)
                lineTo(shieldCenter.x - size * 0.14f, shieldCenter.y - size * 0.08f)
                close()
            }
            drawPath(shield, Color(0xFF4A443A))
            drawPath(shield, bone.copy(alpha = 0.9f), style = Stroke(size * 0.02f))
            drawPath(
                Path().apply {
                    moveTo(shieldCenter.x, shieldCenter.y - size * 0.09f)
                    lineTo(shieldCenter.x + size * 0.07f, shieldCenter.y - size * 0.03f)
                    lineTo(shieldCenter.x + size * 0.05f, shieldCenter.y + size * 0.06f)
                    lineTo(shieldCenter.x - size * 0.05f, shieldCenter.y + size * 0.06f)
                    lineTo(shieldCenter.x - size * 0.07f, shieldCenter.y - size * 0.03f)
                    close()
                },
                bone
            )
            drawCircle(Color(0xFF30200E), size * 0.018f, Offset(shieldCenter.x - size * 0.03f, shieldCenter.y))
            drawCircle(Color(0xFF30200E), size * 0.018f, Offset(shieldCenter.x + size * 0.03f, shieldCenter.y))
        }
        MonsterKind.GHOUL -> {
            val flesh = base ?: Color(0xFF7E8B6A)
            val dark = Color(0xFF55603F)
            val hipY = groundY - bodyH * 0.38f
            // 굽은 몸통
            val body = Path().apply {
                moveTo(cx - size * 0.18f, groundY)
                cubicTo(cx - size * 0.26f, groundY - bodyH * 0.8f, cx + size * 0.10f, groundY - bodyH * 1.0f, cx + size * 0.20f, groundY - bodyH * 0.55f)
                cubicTo(cx + size * 0.16f, groundY - bodyH * 0.2f, cx + size * 0.08f, groundY - bodyH * 0.05f, cx + size * 0.02f, groundY)
                close()
            }
            drawPath(body, flesh)
            // 찢어진 천
            val cloth = Path().apply {
                moveTo(cx - size * 0.16f, groundY - bodyH * 0.5f)
                lineTo(cx + size * 0.18f, groundY - bodyH * 0.55f)
                lineTo(cx + size * 0.12f, groundY - bodyH * 0.18f)
                lineTo(cx + size * 0.04f, groundY - bodyH * 0.30f)
                lineTo(cx - size * 0.04f, groundY - bodyH * 0.14f)
                lineTo(cx - size * 0.14f, groundY - bodyH * 0.24f)
                close()
            }
            drawPath(cloth, Color(0xFF4A4436))
            // 머리
            val head = Offset(cx + size * 0.08f, groundY - bodyH * 0.98f + bob)
            drawCircle(flesh, size * 0.15f, head)
            drawCircle(dark, size * 0.10f, Offset(head.x - size * 0.05f, head.y + size * 0.05f))
            // 붉게 빛나는 눈
            drawCircle(Color(0x55FF3A2A), size * 0.06f, Offset(head.x - size * 0.055f, head.y - size * 0.01f))
            drawCircle(Color(0x55FF3A2A), size * 0.06f, Offset(head.x + size * 0.055f, head.y - size * 0.01f))
            drawCircle(Color(0xFFFF4A3C), size * 0.026f, Offset(head.x - size * 0.055f, head.y - size * 0.01f))
            drawCircle(Color(0xFFFF4A3C), size * 0.026f, Offset(head.x + size * 0.055f, head.y - size * 0.01f))
            // 긴 팔 + 발톱
            drawLine(dark, Offset(cx - size * 0.05f, groundY - bodyH * 0.75f), Offset(cx - size * 0.30f, groundY - bodyH * 0.35f), size * 0.07f, StrokeCap.Round)
            drawLine(dark, Offset(cx + size * 0.10f, groundY - bodyH * 0.72f), Offset(cx + size * 0.32f, groundY - bodyH * 0.3f), size * 0.07f, StrokeCap.Round)
            for (i in 0..2) {
                drawLine(Color(0xFF2A2418), Offset(cx - size * 0.30f, groundY - bodyH * 0.35f), Offset(cx - size * (0.34f + i * 0.02f), groundY - bodyH * (0.27f - i * 0.03f)), size * 0.018f)
                drawLine(Color(0xFF2A2418), Offset(cx + size * 0.32f, groundY - bodyH * 0.3f), Offset(cx + size * (0.36f + i * 0.02f), groundY - bodyH * (0.22f - i * 0.03f)), size * 0.018f)
            }
        }
        MonsterKind.DEATH_KNIGHT -> {
            val armor = base ?: Color(0xFF3A3A48)
            val steel = Color(0xFF6A6A80)
            val hipY = groundY - size * 0.28f
            val headY = groundY - size * 0.86f
            // 보라·붉은 보스 오라
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x66A040FF), Color(0x33FF2A2A), Color.Transparent),
                    center = Offset(cx, groundY - size * 0.45f),
                    radius = size * 0.85f
                ),
                topLeft = Offset(cx - size * 0.85f, groundY - size * 1.3f),
                size = Size(size * 1.7f, size * 1.9f)
            )
            // 발밑 붉은 보스 마법진
            drawBossCircle(cx, groundY, size, phase)
            // 거대한 붉은 박쥐 날개
            drawBatWings(cx, groundY - size * 0.72f, size, phase)
            // 망토
            val cape = Path().apply {
                moveTo(cx - size * 0.16f, headY + size * 0.10f)
                lineTo(cx - size * 0.42f, groundY - size * 0.03f)
                lineTo(cx - size * 0.02f, groundY - size * 0.14f)
                close()
            }
            drawPath(cape, Color(0xFF2A1B3A))
            drawPath(cape, Color(0x66A040FF), style = Stroke(size * 0.012f))
            // 다리
            drawLine(armor, Offset(cx - size * 0.10f, hipY), Offset(cx - size * 0.14f, groundY), size * 0.13f, StrokeCap.Round)
            drawLine(armor, Offset(cx + size * 0.10f, hipY), Offset(cx + size * 0.14f, groundY), size * 0.13f, StrokeCap.Round)
            drawLine(steel, Offset(cx - size * 0.14f, groundY), Offset(cx - size * 0.14f, groundY - size * 0.05f), size * 0.08f)
            drawLine(steel, Offset(cx + size * 0.14f, groundY), Offset(cx + size * 0.14f, groundY - size * 0.05f), size * 0.08f)
            // 몸통 + 가슴 장식
            drawRoundRectBody(cx, hipY, size * 0.46f, size * 0.44f, armor)
            drawLine(steel, Offset(cx - size * 0.14f, hipY - size * 0.05f), Offset(cx + size * 0.14f, hipY - size * 0.05f), size * 0.02f)
            drawCircle(Color(0xFF8A50C8), size * 0.035f, Offset(cx, hipY - size * 0.22f))
            // 어깨 뾰족 갑옷
            drawPath(
                Path().apply {
                    moveTo(cx - size * 0.26f, hipY - size * 0.30f)
                    lineTo(cx - size * 0.40f, hipY - size * 0.38f)
                    lineTo(cx - size * 0.20f, hipY - size * 0.18f)
                    close()
                },
                steel
            )
            drawPath(
                Path().apply {
                    moveTo(cx + size * 0.26f, hipY - size * 0.30f)
                    lineTo(cx + size * 0.40f, hipY - size * 0.38f)
                    lineTo(cx + size * 0.20f, hipY - size * 0.18f)
                    close()
                },
                steel
            )
            // 투구
            drawCircle(armor, size * 0.16f, Offset(cx, headY + bob))
            drawCircle(Color(0xFF20202A), size * 0.13f, Offset(cx, headY + size * 0.03f + bob))
            // 뿔 투구
            val horn = Path().apply {
                moveTo(cx - size * 0.14f, headY - size * 0.1f)
                lineTo(cx - size * 0.30f, headY - size * 0.36f)
                lineTo(cx - size * 0.06f, headY - size * 0.18f)
                close()
            }
            drawPath(horn, Color(0xFFC9C2A8))
            val horn2 = Path().apply {
                moveTo(cx + size * 0.14f, headY - size * 0.1f)
                lineTo(cx + size * 0.30f, headY - size * 0.36f)
                lineTo(cx + size * 0.06f, headY - size * 0.18f)
                close()
            }
            drawPath(horn2, Color(0xFFC9C2A8))
            // 붉게 빛나는 눈
            drawCircle(Color(0x55FF2A1A), size * 0.09f, Offset(cx - size * 0.05f, headY + bob))
            drawCircle(Color(0x55FF2A1A), size * 0.09f, Offset(cx + size * 0.05f, headY + bob))
            drawCircle(Color(0xFFFF3B2F), size * 0.035f, Offset(cx - size * 0.05f, headY + bob))
            drawCircle(Color(0xFFFF3B2F), size * 0.035f, Offset(cx + size * 0.05f, headY + bob))
            // 대검 + 검기
            val hand = Offset(cx + size * 0.26f, groundY - size * 0.55f)
            val tip = Offset(hand.x + size * 0.18f, groundY - size * 1.05f - if (attacking) size * 0.12f else 0f)
            drawLine(Color(0x66B040FF), hand, tip, size * 0.16f, StrokeCap.Round)
            drawLine(Color(0xFF9FA8B4), hand, tip, size * 0.085f, StrokeCap.Round)
            drawLine(Color(0x66FFFFFF), hand, tip, size * 0.028f, StrokeCap.Round)
            drawLine(Color(0xFF5A2A2A), hand, Offset(hand.x, groundY - size * 0.42f), size * 0.06f)
            drawLine(GameColors.Blood.copy(alpha = 0.7f), Offset(hand.x, hand.y - size * 0.1f), Offset(tip.x, tip.y), size * 0.02f)
            // 발밑 어둠
            drawOval(Color(0x66A040FF), Offset(cx - size * 0.34f, groundY - size * 0.06f), Size(size * 0.68f, size * 0.14f), style = Stroke(size * 0.02f))
        }
        else -> {
            // 새로 추가된 몬스터(고블린·늑대·마룡)의 도형 대체 그림.
            drawOval(base ?: Color(0xFF6A5A7A), Offset(cx - size * 0.26f, groundY - bodyH * 0.62f), Size(size * 0.52f, bodyH * 0.66f))
            drawCircle(base ?: Color(0xFF8A7A9A), size * 0.15f, Offset(cx, groundY - bodyH * 0.82f))
        }
    }
}

private fun DrawScope.drawRoundRectBody(cx: Float, hipY: Float, w: Float, h: Float, color: Color) {
    drawRoundRect(
        color = color,
        topLeft = Offset(cx - w / 2, hipY - h),
        size = Size(w, h),
        cornerRadius = CornerRadius(w * 0.2f)
    )
    drawRoundRect(
        color = Color(0x55FFFFFF),
        topLeft = Offset(cx - w / 2, hipY - h),
        size = Size(w, h),
        cornerRadius = CornerRadius(w * 0.2f),
        style = Stroke(w * 0.04f)
    )
}

/** 마을 NPC. 역할마다 다른 소품을 듭니다. */
fun DrawScope.drawNpc(role: NpcRole, cx: Float, groundY: Float, size: Float, phase: Float) {
    val body = Color(0xFFD9CDB8)
    val accent = when (role) {
        NpcRole.TELEPORTER -> Color(0xFF4C6FD0)
        NpcRole.SHOP -> Color(0xFFC98B3A)
        NpcRole.WAREHOUSE -> Color(0xFF6A8FA8)
        NpcRole.BLACKSMITH -> Color(0xFF8A5A3A)
    }
    val h = size * 1.15f
    val headR = h * 0.13f
    val hip = Offset(cx, groundY - h * 0.42f)
    val shoulder = Offset(cx, groundY - h * 0.66f)
    val head = Offset(cx, groundY - h * 0.82f)
    drawOval(Color(0x55000000), Offset(cx - h * 0.20f, groundY - h * 0.035f), Size(h * 0.40f, h * 0.09f))
    // 다리·몸통
    drawLine(accent, hip, Offset(cx - h * 0.07f, groundY), h * 0.08f, StrokeCap.Round)
    drawLine(accent, hip, Offset(cx + h * 0.07f, groundY), h * 0.08f, StrokeCap.Round)
    drawLine(body, hip, shoulder, h * 0.10f, StrokeCap.Round)
    // 두건/모자
    drawPearlHead(head, headR)
    drawArc(accent, 180f, 180f, true, Offset(head.x - headR * 1.1f, head.y - headR * 1.15f), Size(headR * 2.2f, headR * 1.7f))
    // 팔
    drawLine(body, shoulder, Offset(cx - h * 0.17f, shoulder.y + h * 0.20f), h * 0.065f, StrokeCap.Round)
    drawLine(body, shoulder, Offset(cx + h * 0.17f, shoulder.y + h * 0.20f + sin(phase) * h * 0.02f), h * 0.065f, StrokeCap.Round)
    when (role) {
        NpcRole.SHOP -> {
            // 보따리 + 앞치마
            drawCircle(Color(0xFFB07A3A), h * 0.10f, Offset(cx + h * 0.22f, shoulder.y + h * 0.24f))
            drawRect(accent.copy(alpha = 0.8f), Offset(cx - h * 0.10f, hip.y - h * 0.02f), Size(h * 0.20f, h * 0.22f))
        }
        NpcRole.WAREHOUSE -> {
            drawRect(Color(0xFF7A5A3A), Offset(cx - h * 0.24f, shoulder.y + h * 0.12f), Size(h * 0.19f, h * 0.17f))
        }
        NpcRole.TELEPORTER -> {
            // 지팡이 + 발밑 푸른 빛
            drawLine(Color(0xFF6A4A2A), Offset(cx + h * 0.18f, shoulder.y + h * 0.26f), Offset(cx + h * 0.28f, shoulder.y - h * 0.28f), h * 0.045f)
            drawCircle(Color(0xAA8FD0FF), h * 0.07f, Offset(cx + h * 0.28f, shoulder.y - h * 0.32f))
            drawOval(Color(0x554C8FE0), Offset(cx - h * 0.22f, groundY - h * 0.05f), Size(h * 0.44f, h * 0.12f))
        }
        NpcRole.BLACKSMITH -> {
            // 망치 + 앞치마
            drawLine(Color(0xFF6C4B2B), Offset(cx + h * 0.17f, shoulder.y + h * 0.20f), Offset(cx + h * 0.32f, shoulder.y - h * 0.06f), h * 0.045f)
            drawRect(Color(0xFF9AA0A8), Offset(cx + h * 0.29f, shoulder.y - h * 0.15f), Size(h * 0.10f, h * 0.10f))
            drawRect(Color(0xFF5A3A22), Offset(cx - h * 0.09f, hip.y), Size(h * 0.18f, h * 0.26f))
        }
    }
}

// ------------------------------------------------------------------ 마을 소품

/** 땅 위에 세우는 나무. 잎을 여러 겹 겹쳐 입체감을 냅니다. */
fun DrawScope.drawTree(x: Float, groundY: Float, size: Float, variant: Int) {
    val trunkW = size * 0.13f
    val sway = sin((variant % 7) * 0.9f + groundY * 0.01f) * size * 0.02f
    drawOval(Color(0x44000000), Offset(x - size * 0.30f, groundY - size * 0.05f), Size(size * 0.60f, size * 0.14f))
    // 줄기(아래 굵게)
    drawLine(Color(0xFF3A291C), Offset(x, groundY), Offset(x + sway * 0.4f, groundY - size * 0.52f), trunkW * 1.35f, StrokeCap.Round)
    drawLine(GameColors.TreeTrunk, Offset(x, groundY), Offset(x + sway * 0.4f, groundY - size * 0.52f), trunkW * 0.8f, StrokeCap.Round)
    // 그늘진 아래 잎
    drawCircle(Color(0xFF1F3D25), size * 0.38f, Offset(x, groundY - size * 0.72f))
    // 밝은 잎 덩어리
    val canopy = if (variant % 2 == 0) GameColors.TreeCanopy else Color(0xFF325E36)
    drawCircle(canopy, size * 0.34f, Offset(x + sway * 0.5f, groundY - size * 0.78f))
    drawCircle(canopy.copy(alpha = 0.95f), size * 0.26f, Offset(x - size * 0.21f, groundY - size * 0.62f))
    drawCircle(canopy.copy(alpha = 0.95f), size * 0.25f, Offset(x + size * 0.21f, groundY - size * 0.66f))
    // 윗면 하이라이트
    drawCircle(GameColors.GrassLight.copy(alpha = 0.45f), size * 0.16f, Offset(x - size * 0.06f, groundY - size * 0.90f))
    drawCircle(Color(0x33F2F7C8), size * 0.07f, Offset(x + size * 0.10f, groundY - size * 0.84f))
}

fun DrawScope.drawRock(x: Float, groundY: Float, size: Float) {
    drawOval(Color(0x44000000), Offset(x - size * 0.30f, groundY - size * 0.04f), Size(size * 0.60f, size * 0.12f))
    val p = Path().apply {
        moveTo(x - size * 0.32f, groundY)
        lineTo(x - size * 0.24f, groundY - size * 0.30f)
        lineTo(x - size * 0.04f, groundY - size * 0.42f)
        lineTo(x + size * 0.24f, groundY - size * 0.22f)
        lineTo(x + size * 0.32f, groundY)
        close()
    }
    drawPath(p, GameColors.Rock)
    // 밝은 면
    drawPath(
        Path().apply {
            moveTo(x - size * 0.24f, groundY - size * 0.30f)
            lineTo(x - size * 0.04f, groundY - size * 0.42f)
            lineTo(x + size * 0.06f, groundY - size * 0.26f)
            lineTo(x - size * 0.14f, groundY - size * 0.18f)
            close()
        },
        Color(0xFF8A8A94)
    )
    // 이끼
    drawCircle(Color(0x663F6B3A), size * 0.09f, Offset(x + size * 0.12f, groundY - size * 0.08f))
    drawPath(p, Color(0x33000000), style = Stroke(size * 0.02f))
}

fun DrawScope.drawHouse(roofLeft: Float, roofTop: Float, w: Float, h: Float) {
    // 벽(석조)
    drawRect(GameColors.HouseWall, Offset(roofLeft, roofTop), Size(w, h))
    drawRect(Color(0x33000000), Offset(roofLeft, roofTop + h * 0.55f), Size(w, h * 0.45f))
    // 돌 결
    drawLine(Color(0x55907F62), Offset(roofLeft, roofTop + h * 0.30f), Offset(roofLeft + w, roofTop + h * 0.30f), 1.5f)
    drawLine(Color(0x55907F62), Offset(roofLeft, roofTop + h * 0.62f), Offset(roofLeft + w, roofTop + h * 0.62f), 1.5f)
    // 파란 지붕
    val roof = Path().apply {
        moveTo(roofLeft - w * 0.10f, roofTop)
        lineTo(roofLeft + w * 0.5f, roofTop - h * 0.50f)
        lineTo(roofLeft + w * 1.10f, roofTop)
        close()
    }
    drawPath(roof, GameColors.HouseRoof)
    drawPath(
        Path().apply {
            moveTo(roofLeft - w * 0.02f, roofTop)
            lineTo(roofLeft + w * 0.5f, roofTop - h * 0.42f)
            lineTo(roofLeft + w * 0.70f, roofTop)
            close()
        },
        GameColors.HouseRoofLight.copy(alpha = 0.55f)
    )
    // 기와 줄
    for (i in 1..3) {
        val q = i / 4f
        drawLine(
            Color(0x55001A33),
            Offset(roofLeft - w * 0.10f + w * 0.55f * q, roofTop - h * 0.50f + h * 0.50f * q),
            Offset(roofLeft + w * 1.10f - w * 0.50f * q, roofTop - h * 0.50f + h * 0.50f * q),
            1.2f
        )
    }
    // 문 + 창(따뜻한 불빛)
    drawRect(Color(0xFF3B2A1E), Offset(roofLeft + w * 0.40f, roofTop + h * 0.52f), Size(w * 0.20f, h * 0.48f))
    drawRect(Color(0x99FFC46A), Offset(roofLeft + w * 0.14f, roofTop + h * 0.26f), Size(w * 0.18f, h * 0.20f))
    drawRect(Color(0x99FFC46A), Offset(roofLeft + w * 0.68f, roofTop + h * 0.26f), Size(w * 0.18f, h * 0.20f))
    drawLine(Color(0xFF2A1E14), Offset(roofLeft + w * 0.23f, roofTop + h * 0.26f), Offset(roofLeft + w * 0.23f, roofTop + h * 0.46f), 1.5f)
    drawLine(Color(0xFF2A1E14), Offset(roofLeft + w * 0.77f, roofTop + h * 0.26f), Offset(roofLeft + w * 0.77f, roofTop + h * 0.46f), 1.5f)
}

/** 여신상 분수: 하늘로 뻗은 여신상 + 푸른 물빛. */
fun DrawScope.drawFountain(cx: Float, groundY: Float, size: Float, timeMs: Long) {
    // 바닥 원
    drawOval(Color(0x55000000), Offset(cx - size * 0.52f, groundY - size * 0.06f), Size(size * 1.04f, size * 0.18f))
    drawOval(GameColors.Stone, Offset(cx - size * 0.50f, groundY - size * 0.34f), Size(size, size * 0.44f))
    drawOval(Color(0xFF84828E), Offset(cx - size * 0.50f, groundY - size * 0.36f), Size(size, size * 0.20f))
    // 물
    drawOval(GameColors.Fountain, Offset(cx - size * 0.40f, groundY - size * 0.30f), Size(size * 0.8f, size * 0.30f))
    drawOval(
        Color(0x884FC8FF),
        Offset(cx - size * 0.34f, groundY - size * 0.28f),
        Size(size * 0.68f, size * 0.20f)
    )
    // 파문
    for (i in 0..1) {
        val ripple = ((timeMs % 2000) / 2000f + i * 0.5f) % 1f
        drawOval(
            Color(0x66BFE9FF).copy(alpha = (1 - ripple) * 0.55f),
            Offset(cx - size * (0.20f + ripple * 0.22f), groundY - size * (0.28f + ripple * 0.02f)),
            Size(size * (0.40f + ripple * 0.44f), size * (0.16f + ripple * 0.10f)),
            style = Stroke(size * 0.018f)
        )
    }
    // 기둥
    drawRect(Color(0xFF9A98A4), Offset(cx - size * 0.055f, groundY - size * 0.66f), Size(size * 0.11f, size * 0.36f))
    drawOval(Color(0xFFB8B6C2), Offset(cx - size * 0.14f, groundY - size * 0.42f), Size(size * 0.28f, size * 0.10f))
    // 여신상(날개 + 머리)
    drawCircle(Color(0xFFE8EEF6), size * 0.075f, Offset(cx, groundY - size * 0.74f))
    val wing = Path().apply {
        moveTo(cx - size * 0.03f, groundY - size * 0.70f)
        cubicTo(cx - size * 0.26f, groundY - size * 0.90f, cx - size * 0.24f, groundY - size * 0.58f, cx - size * 0.04f, groundY - size * 0.60f)
        close()
    }
    drawPath(wing, Color(0xDDEEF4FF))
    val wing2 = Path().apply {
        moveTo(cx + size * 0.03f, groundY - size * 0.70f)
        cubicTo(cx + size * 0.26f, groundY - size * 0.90f, cx + size * 0.24f, groundY - size * 0.58f, cx + size * 0.04f, groundY - size * 0.60f)
        close()
    }
    drawPath(wing2, Color(0xDDEEF4FF))
    // 푸른 빛기둥
    val glow = 0.75f + 0.25f * sin(timeMs / 420.0).toFloat()
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0x664FC8FF).copy(alpha = 0.30f * glow), Color.Transparent),
            startY = groundY - size * 1.9f,
            endY = groundY - size * 0.3f
        ),
        topLeft = Offset(cx - size * 0.32f, groundY - size * 1.9f),
        size = Size(size * 0.64f, size * 1.6f)
    )
    // 물방울
    for (i in 0 until 8) {
        val t = ((timeMs / 900.0 + i * 0.37) % 1.0).toFloat()
        val h = 1 - abs(t * 2 - 1)
        val dx = sin(i * 2.1 + timeMs / 500.0).toFloat() * size * 0.22f
        drawCircle(
            Color(0xCCBFE9FF).copy(alpha = 0.7f - t * 0.4f),
            size * 0.016f,
            Offset(cx + dx, groundY - size * (0.62f + h * 0.30f))
        )
    }
}

/** 움직이는 불꽃(대장장이 화덕·횃불). */
fun DrawScope.drawFlame(x: Float, groundY: Float, size: Float, timeMs: Long) {
    val flicker = (sin(timeMs / 140.0 + x).toFloat() * 0.5f + 0.5f)
    // 촛농 받침
    drawRect(Color(0xFF3A3028), Offset(x - size * 0.045f, groundY - size * 0.30f), Size(size * 0.09f, size * 0.30f))
    // 빛무리
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x55FFB44A), Color.Transparent),
            center = Offset(x, groundY - size * 0.42f),
            radius = size * (0.55f + flicker * 0.15f)
        ),
        radius = size * (0.55f + flicker * 0.15f),
        center = Offset(x, groundY - size * 0.42f)
    )
    // 불꽃
    val flame = Path().apply {
        moveTo(x - size * 0.10f, groundY - size * 0.30f)
        cubicTo(
            x - size * (0.16f + flicker * 0.03f), groundY - size * 0.52f,
            x + size * 0.02f, groundY - size * (0.62f + flicker * 0.08f),
            x, groundY - size * (0.78f + flicker * 0.08f)
        )
        cubicTo(
            x + size * 0.05f, groundY - size * 0.60f,
            x + size * (0.16f + flicker * 0.03f), groundY - size * 0.50f,
            x + size * 0.10f, groundY - size * 0.30f
        )
        close()
    }
    drawPath(flame, Color(0xE6FF7A2A))
    drawPath(
        Path().apply {
            moveTo(x - size * 0.05f, groundY - size * 0.30f)
            cubicTo(x - size * 0.07f, groundY - size * 0.44f, x + size * 0.03f, groundY - size * 0.50f, x + size * 0.01f, groundY - size * 0.58f)
            cubicTo(x + size * 0.06f, groundY - size * 0.48f, x + size * 0.07f, groundY - size * 0.38f, x + size * 0.05f, groundY - size * 0.30f)
            close()
        },
        Color(0xFFFFE08A)
    )
    // 불티
    for (i in 0 until 3) {
        val t = ((timeMs / 700.0 + i * 0.33) % 1.0).toFloat()
        drawCircle(
            Color(0xCCFFC46A).copy(alpha = 1 - t),
            size * 0.012f,
            Offset(x + sin(i * 2.0 + timeMs / 300.0).toFloat() * size * 0.08f, groundY - size * (0.5f + t * 0.5f))
        )
    }
}

/** 성향 표시용 작은 색 점. */
fun DrawScope.drawTendencyDot(x: Float, y: Float, r: Float, color: Color) {
    drawCircle(Color(0xFF10100C), r * 1.4f, Offset(x, y))
    drawCircle(color, r, Offset(x, y))
}

/** 강화 패널 미리보기용: 갑옷 판 + 방어 오라. */
fun DrawScope.drawArmorShowcase(level: Int, cx: Float, groundY: Float, height: Float, timeMs: Long) {
    val look = EnhanceLook.armor(level)
    drawArmorAura(cx, groundY, height, level, timeMs)
    val w = height * 0.46f
    val h = height * 0.52f
    val top = groundY - h - height * 0.06f
    val plate = Path().apply {
        moveTo(cx - w * 0.5f, top)
        lineTo(cx + w * 0.5f, top)
        lineTo(cx + w * 0.42f, top + h * 0.62f)
        lineTo(cx, top + h)
        lineTo(cx - w * 0.42f, top + h * 0.62f)
        close()
    }
    drawPath(plate, Color(0xFF6E7683))
    drawPath(plate, Color(0xFF9AA6B4).copy(alpha = 0.5f), style = Stroke(height * 0.018f))
    drawPath(
        plate,
        tierColor(look.rimArgb, look.rainbow, timeMs).copy(alpha = 0.90f),
        style = Stroke(height * 0.028f)
    )
    drawCircle(
        tierColor(look.auraArgb, look.rainbow, timeMs).copy(alpha = 0.8f),
        height * 0.035f,
        Offset(cx, top + h * 0.42f)
    )
}

/** 강화 패널 미리보기용: 캐릭터 없이 무기만 크게 그립니다. */
fun DrawScope.drawWeaponShowcase(job: Job, level: Int, cx: Float, groundY: Float, height: Float, timeMs: Long) {
    val thick = height * 0.055f
    val look = EnhanceLook.weapon(level)
    if (look.glowAlpha > 0f) {
        val glow = tierColor(if (look.glowArgb == 0L) look.bladeArgb else look.glowArgb, look.rainbow, timeMs)
        val r = height * (0.42f + look.auraRadius * 0.20f)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = look.glowAlpha * 0.35f), Color.Transparent),
                center = Offset(cx, groundY - height * 0.45f),
                radius = r
            ),
            topLeft = Offset(cx - r, groundY - height * 0.45f - r),
            size = Size(r * 2f, r * 2f)
        )
    }
    when (job) {
        Job.ELF -> drawBowWeapon(level, cx, Offset(cx, groundY - height * 0.55f), height, thick, 1f, timeMs)
        Job.WIZARD -> drawStaffWeapon(
            level, cx, Offset(cx, groundY - height * 0.55f), groundY, height, thick, 1f, timeMs, GameColors.job(job)
        )
        else -> drawSwordWeapon(
            level = level,
            hand = Offset(cx - height * 0.34f, groundY - height * 0.20f),
            dir = 1f,
            height = height,
            attackAngle = 0f,
            stroke = thick,
            timeMs = timeMs,
            reach = 0.74f,
            rise = 0.78f,
            tint = GameColors.job(job)
        )
    }
}

/** 보스(데스나이트)의 거대한 붉은 박쥐 날개. */
fun DrawScope.drawBatWings(cx: Float, shoulderY: Float, size: Float, phase: Float) {
    val flap = sin(phase * 0.7f).toFloat() * 0.10f
    for (side in intArrayOf(-1, 1)) {
        val root = Offset(cx + side * size * 0.06f, shoulderY)
        val span = size * 0.78f
        val rise = size * (0.62f + flap)
        val wing = Path().apply {
            moveTo(root.x, root.y)
            cubicTo(
                root.x + side * span * 0.35f, root.y - rise * 1.05f,
                root.x + side * span * 0.85f, root.y - rise * 0.95f,
                root.x + side * span * 0.95f, root.y - rise * 0.35f
            )
            // 박쥐 날개 뾰족한 세 갈래
            lineTo(root.x + side * span * 0.72f, root.y - rise * 0.18f)
            lineTo(root.x + side * span * 0.80f, root.y + rise * 0.10f)
            lineTo(root.x + side * span * 0.52f, root.y - rise * 0.02f)
            lineTo(root.x + side * span * 0.40f, root.y + rise * 0.22f)
            lineTo(root.x + side * span * 0.18f, root.y + rise * 0.02f)
            close()
        }
        drawPath(
            wing,
            Brush.linearGradient(
                colors = listOf(Color(0xFF7A1414), Color(0xFFB0261E), Color(0xCC2A0A0A)),
                start = root,
                end = Offset(root.x + side * span, root.y - rise * 0.4f)
            )
        )
        drawPath(wing, Color(0x66FF3B2F), style = Stroke(size * 0.012f))
        // 날개 뼈대
        for (i in 1..3) {
            val q = i / 4f
            drawLine(
                Color(0x555A1010),
                root,
                Offset(root.x + side * span * (0.35f + q * 0.55f), root.y - rise * (0.9f - q * 0.7f)),
                size * 0.014f
            )
        }
    }
}

/** 보스 발밑의 붉은 마법진(보라·붉은 광채). */
fun DrawScope.drawBossCircle(cx: Float, groundY: Float, size: Float, phase: Float) {
    val pulse = 0.7f + 0.3f * sin(phase * 0.9f).toFloat()
    val radius = size * 0.62f
    drawOval(
        Brush.radialGradient(
            listOf(Color(0x55FF2A1A), Color(0x22A040FF), Color.Transparent),
            center = Offset(cx, groundY),
            radius = radius * 1.6f
        ),
        topLeft = Offset(cx - radius * 1.6f, groundY - radius * 0.7f),
        size = Size(radius * 3.2f, radius * 1.4f)
    )
    drawOval(
        Color(0xCCFF3B2F).copy(alpha = 0.75f * pulse),
        topLeft = Offset(cx - radius, groundY - radius * 0.46f),
        size = Size(radius * 2f, radius * 0.92f),
        style = Stroke(size * 0.035f)
    )
    drawOval(
        Color(0x88A040FF),
        topLeft = Offset(cx - radius * 0.62f, groundY - radius * 0.29f),
        size = Size(radius * 1.24f, radius * 0.58f),
        style = Stroke(size * 0.022f)
    )
    for (i in 0 until 8) {
        val a = i * (2 * PI / 8) + phase * 0.2
        val x = cx + cos(a).toFloat() * radius * 0.82f
        val y = groundY + sin(a).toFloat() * radius * 0.38f
        drawCircle(Color(0xCCFF5A3C), size * 0.018f, Offset(x, y))
    }
}

/** 회전을 이용한 공격 궤적: 시안의 초승달 검기.
 *
 * [startDeg] 로 회전시킨 자리에, 바깥 호와 안쪽 호를 이은 초승달 모양을 채우고
 * 가장자리에 밝은 선을 얹습니다. 강화 등급이 오르면 겹과 두께가 늘어납니다.
 */
fun DrawScope.drawSlash(
    cx: Float,
    cy: Float,
    radius: Float,
    startDeg: Float,
    color: Color,
    widthScale: Float = 1f,
    arcs: Int = 1,
    edge: Color? = null
) {
    rotate(degrees = startDeg, pivot = Offset(cx, cy)) {
        for (i in 0 until arcs.coerceAtLeast(1)) {
            val shrink = 1f - i * 0.16f
            val alpha = (0.85f - i * 0.18f).coerceAtLeast(0.12f)
            val outer = radius * shrink
            val inner = outer * 0.62f
            val crescent = Path().apply {
                // 바깥 호(-64° → 64°)
                arcTo(
                    Rect(Offset(cx - outer, cy - outer), Size(outer * 2f, outer * 2f)),
                    startAngleDegrees = -64f,
                    sweepAngleDegrees = 128f,
                    forceMoveTo = true
                )
                // 안쪽 호(64° → -64°)
                arcTo(
                    Rect(Offset(cx - inner, cy - inner), Size(inner * 2f, inner * 2f)),
                    startAngleDegrees = 64f,
                    sweepAngleDegrees = -128f,
                    forceMoveTo = false
                )
                close()
            }
            drawPath(
                crescent,
                Brush.linearGradient(
                    colors = listOf(
                        color.copy(alpha = alpha * 0.15f),
                        color.copy(alpha = alpha),
                        Color.White.copy(alpha = alpha * 0.75f)
                    ),
                    start = Offset(cx - outer, cy),
                    end = Offset(cx + outer, cy)
                )
            )
            if (edge != null) {
                drawArc(
                    color = edge.copy(alpha = 0.9f),
                    startAngle = -60f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(cx - outer, cy - outer),
                    size = Size(outer * 2f, outer * 2f),
                    style = Stroke(outer * 0.035f * widthScale, cap = StrokeCap.Round)
                )
            }
        }
    }
}

/** 힐·버프 때 몸을 감싸는 푸른 육각형 방어막. */
fun DrawScope.drawHexShield(cx: Float, cy: Float, radius: Float, alphaValue: Float, timeMs: Long) {
    if (radius <= 0f) return
    val rotateDeg = (timeMs / 45.0).toFloat()
    rotate(degrees = rotateDeg, pivot = Offset(cx, cy)) {
        val hex = Path()
        for (i in 0 until 6) {
            val angle = -PI / 2 + i * (PI / 3)
            val x = cx + cos(angle).toFloat() * radius
            val y = cy + sin(angle).toFloat() * radius
            if (i == 0) hex.moveTo(x, y) else hex.lineTo(x, y)
        }
        hex.close()
        drawPath(
            hex,
            Brush.radialGradient(
                colors = listOf(Color(0x332E8EFF), Color(0x884FB8FF), Color(0xCC9FE0FF)),
                center = Offset(cx, cy),
                radius = radius
            ),
            style = Stroke(radius * 0.075f)
        )
        drawPath(hex, Color(0x332E8EFF))
        // 안쪽 육각형
        val inner = Path()
        for (i in 0 until 6) {
            val angle = -PI / 2 + i * (PI / 3)
            val x = cx + cos(angle).toFloat() * radius * 0.78f
            val y = cy + sin(angle).toFloat() * radius * 0.78f
            if (i == 0) inner.moveTo(x, y) else inner.lineTo(x, y)
        }
        inner.close()
        drawPath(inner, Color(0x6675D8FF).copy(alpha = 0.5f * alphaValue), style = Stroke(radius * 0.025f))
    }
    // 위로 떠오르는 빛 입자
    for (i in 0 until 6) {
        val t = ((timeMs / 700.0 + i * 0.17) % 1.0).toFloat()
        val angle = i * 1.05f
        drawCircle(
            Color(0xCCBFE9FF).copy(alpha = (1 - t) * 0.8f * alphaValue),
            radius * 0.035f,
            Offset(cx + cos(angle).toFloat() * radius * 0.8f, cy + sin(angle).toFloat() * radius * 0.8f - t * radius * 1.2f)
        )
    }
}

/** 바닥 광역 마법진(파이어볼 착탄). */
fun DrawScope.drawGroundAoe(cx: Float, groundY: Float, radius: Float, progress: Float, timeMs: Long) {
    val grow = (progress * 1.4f).coerceIn(0f, 1f)
    val fade = (1f - progress).coerceIn(0f, 1f)
    val r = radius * grow
    // 퍼지는 고리
    drawOval(
        Color(0xCCFF8A3C).copy(alpha = 0.75f * fade),
        topLeft = Offset(cx - r, groundY - r * 0.46f),
        size = Size(r * 2f, r * 0.92f),
        style = Stroke(radius * 0.06f)
    )
    drawOval(
        Color(0xFFFFE0A0).copy(alpha = 0.55f * fade),
        topLeft = Offset(cx - r * 0.7f, groundY - r * 0.32f),
        size = Size(r * 1.4f, r * 0.64f),
        style = Stroke(radius * 0.035f)
    )
    // 바닥 문양
    rotate(degrees = timeMs / 30.0f, pivot = Offset(cx, groundY)) {
        for (i in 0 until 6) {
            val angle = i * (PI / 3)
            val x = cx + cos(angle).toFloat() * r * 0.8f
            val y = groundY + sin(angle).toFloat() * r * 0.36f
            drawLine(Color(0x99FF9A4A).copy(alpha = fade), Offset(cx, groundY), Offset(x, y), radius * 0.025f)
        }
    }
    // 불티
    for (i in 0 until 8) {
        val a = i * 0.8f + timeMs / 200.0
        val x = cx + cos(a).toFloat() * r
        val y = groundY + sin(a).toFloat() * r * 0.45f
        drawCircle(Color(0xCCFFC46A).copy(alpha = fade), radius * 0.035f, Offset(x, y))
    }
}
