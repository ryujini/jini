package com.jinisoft.jini.jolraman.engine

import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin

/**
 * 효과음 종류.
 *
 * 소리는 앱 쪽(`fx/SfxSynth`)에서 직접 합성하고, 엔진은 "무슨 소리가 났는지"만 알립니다.
 * 이렇게 나눠 두면 엔진(순수 Kotlin)을 안드로이드 없이 테스트할 수 있습니다.
 */
enum class SfxKind {
    SWING, HIT, CRIT, HURT, POTION, PICKUP, LEVEL_UP,
    ENHANCE_TRY, ENHANCE_SUCCESS, ENHANCE_FAIL, FIREBALL, HEAL, DEATH, PORTAL
}

/** 진동 종류. 세기·리듬은 `fx/Haptics` 가 정합니다. */
enum class HapticKind { TAP, CRIT, WARNING, LEVEL_UP, SUCCESS, FAIL, PICKUP }

/**
 * 한 번의 감각 신호(소리 + 진동 + 화면 흔들림).
 *
 * 엔진이 [GameState.cues] 에 쌓고, 화면이 매 프레임 비워 가며 재생합니다.
 * 소리를 끄고 진동만 켜는 식으로 따로 끌 수 있게 소리와 진동을 나눠 담습니다.
 */
data class FxCue(
    val sfx: SfxKind? = null,
    val haptic: HapticKind? = null,
    val shakeMs: Long = 0,
    val shakePower: Float = 0f
)

/** 상황 → 감각 신호 매핑. 순수 계산이라 단위 테스트로 그대로 확인합니다. */
object Feedback {

    /** 칼을 휘두를 때(맞았든 빗나갔든). */
    val swing = FxCue(sfx = SfxKind.SWING)

    /** 내 공격이 맞았을 때. 치명타는 더 강한 소리·진동·흔들림. */
    fun hit(critical: Boolean): FxCue =
        if (critical) {
            FxCue(SfxKind.CRIT, HapticKind.CRIT, 240L, 0.85f)
        } else {
            FxCue(SfxKind.HIT, HapticKind.TAP, 90L, 0.32f)
        }

    /** 내가 맞았을 때. */
    val hurt = FxCue(SfxKind.HURT, HapticKind.WARNING, 150L, 0.55f)

    /** HP 가 낮을 때의 경고(소리 없이 진동만). */
    val warning = FxCue(haptic = HapticKind.WARNING)

    val levelUp = FxCue(SfxKind.LEVEL_UP, HapticKind.LEVEL_UP, 260L, 0.70f)

    /** 강화 시도(주문서를 바르는 순간). */
    val enhanceTry = FxCue(sfx = SfxKind.ENHANCE_TRY)

    fun enhanceSuccess(level: Int): FxCue =
        FxCue(
            sfx = SfxKind.ENHANCE_SUCCESS,
            haptic = HapticKind.SUCCESS,
            shakeMs = if (level >= 7) 340L else 220L,
            shakePower = if (level >= 7) 1f else 0.65f
        )

    /** 강화 실패로 장비가 증발했을 때: 길고 묵직한 진동. */
    val enhanceFail = FxCue(SfxKind.ENHANCE_FAIL, HapticKind.FAIL, 430L, 1f)

    val potion = FxCue(sfx = SfxKind.POTION)
    val pickup = FxCue(SfxKind.PICKUP, HapticKind.PICKUP)
    val fireball = FxCue(SfxKind.FIREBALL, HapticKind.TAP, 110L, 0.38f)
    val heal = FxCue(sfx = SfxKind.HEAL)
    val death = FxCue(SfxKind.DEATH, HapticKind.FAIL, 430L, 0.9f)
    val portal = FxCue(sfx = SfxKind.PORTAL)
}

/**
 * 화면 흔들림 계산.
 *
 * 엔진은 "언제 얼마나"만 정하고, 실제 픽셀 흔들림은 화면이 계산합니다.
 * 남은 시간이 줄수록 흔들림도 줄어 자연스럽게 멈춥니다.
 */
object Shake {

    /** 지금 흔들림보다 새 흔들림이 더 강한가. 약한 흔들림이 강한 흔들림을 깎지 않게 합니다. */
    fun stronger(currentMs: Long, currentPower: Float, ms: Long, power: Float): Boolean =
        currentMs <= 0 || power > currentPower + 0.0001f

    /** 남은 시간 비율(0..1). */
    fun fade(remainMs: Long, totalMs: Long): Float =
        if (totalMs <= 0L || remainMs <= 0L) 0f else (remainMs.toFloat() / totalMs).coerceIn(0f, 1f)

    /** -power..power 사이의 가로 흔들림(월드 타일 단위). */
    fun offsetX(elapsedMs: Long, remainMs: Long, totalMs: Long, power: Float): Float {
        val amp = power * fade(remainMs, totalMs)
        if (amp <= 0f) return 0f
        return (sin(elapsedMs * 0.115) * amp).toFloat()
    }

    /** 세로 흔들림은 가로보다 조금 작게. */
    fun offsetY(elapsedMs: Long, remainMs: Long, totalMs: Long, power: Float): Float {
        val amp = power * fade(remainMs, totalMs)
        if (amp <= 0f) return 0f
        return (sin(elapsedMs * 0.147 + 1.3) * amp * 0.55).toFloat()
    }
}

/**
 * 떠오르는 피해 숫자(플로팅 데미지) 생명주기.
 *
 * - 태어나면 [Effect.ageMs] 가 0 에서 시작해 조금씩 떠오릅니다.
 * - [Effect.lifeMs] 가 지나면 목록에서 사라집니다.
 * - 처음 0.2초는 살짝 크게 튀었다가 제 크기로 돌아옵니다(타격감).
 */
object Floating {

    /** 떠오르는 속도(타일/ms). */
    const val RISE_PER_MS = 0.00045

    /** 살아 있는 효과를 나이 먹이고, 수명이 다한 것을 지웁니다. */
    fun age(effects: MutableList<Effect>, dtMs: Long) {
        if (dtMs <= 0L) return
        val iterator = effects.iterator()
        while (iterator.hasNext()) {
            val effect = iterator.next()
            effect.ageMs += dtMs
            // SPARK 는 그 자리에서 터지고, LEVEL 은 크게 제자리에 뜹니다.
            if (effect.kind != EffectKind.SPARK && effect.kind != EffectKind.LEVEL) {
                effect.y -= dtMs * RISE_PER_MS
            }
            if (effect.ageMs >= effect.lifeMs) iterator.remove()
        }
    }

    /** 남은 밝기(1 → 0). */
    fun alpha(effect: Effect): Float =
        (1f - effect.ageMs.toFloat() / effect.lifeMs.coerceAtLeast(1L)).coerceIn(0f, 1f)

    /** 나타날 때 살짝 튀는 크기 배율(0.6 → 1.15 → 1.0). */
    fun popScale(effect: Effect): Float {
        val t = (effect.ageMs.toFloat() / effect.lifeMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
        return if (t < 0.16f) {
            0.65f + (t / 0.16f) * 0.50f
        } else {
            1.15f - ((t - 0.16f) / 0.84f) * 0.15f
        }
    }
}

/**
 * 바닥 드랍 아이템 계산: 떨어질 때 튀는 높이, 가까이 가면 빨려 오는 자석, 줍는 거리.
 */
object Drops {

    /** 이 거리 안에 들어오면 아이템이 플레이어 쪽으로 빨려 옵니다(타일). */
    const val MAGNET_RADIUS = 2.6

    /** 이 거리 안이면 주워집니다(타일). */
    const val PICKUP_RADIUS = 0.55

    /** 한 존에 바닥에 둘 수 있는 최대 개수(오래된 것부터 정리). */
    const val MAX_PER_ZONE = 140

    /** 떨어질 때 튀는 시간(ms). */
    const val TOSS_MS = 380L

    /** 자석 속도(타일/초). 가까울수록 더 빠르게 빨려 옵니다. */
    fun magnetSpeed(distance: Double): Double =
        2.0 + (MAGNET_RADIUS - distance).coerceIn(0.0, MAGNET_RADIUS) * 2.6

    /**
     * 아이템을 플레이어 쪽으로 한 걸음 옮깁니다.
     * 플레이어 자리에 닿았으면 true.
     */
    fun magnetize(item: GroundItem, px: Double, py: Double, dtMs: Long): Boolean {
        if (dtMs <= 0L) return false
        val dx = px - item.x
        val dy = py - item.y
        val distance = hypot(dx, dy)
        if (distance < 0.0001) {
            item.x = px
            item.y = py
            return true
        }
        val step = magnetSpeed(distance) * dtMs / 1000.0
        if (step >= distance) {
            item.x = px
            item.y = py
            return true
        }
        item.x += dx / distance * step
        item.y += dy / distance * step
        return false
    }

    /** 떨어질 때 위로 튀는 높이(1 → 0). */
    fun tossLift(ageMs: Long): Float {
        if (ageMs <= 0L || ageMs >= TOSS_MS) return 0f
        return sin(PI * ageMs / TOSS_MS).toFloat()
    }

    /** 바닥에서 살짝 떠 있는 느낌(그림용). */
    fun bob(ageMs: Long): Float = sin(ageMs / 260.0).toFloat()
}

/** 맞은 몬스터가 뒤로 밀리는 넉백 계산. */
object Knockback {

    /** 1ms 마다 줄어드는 비율. */
    const val DECAY_PER_MS = 0.0032

    /** 때린 방향으로 밀어낼 거리(타일). */
    fun impulse(fromX: Double, fromY: Double, toX: Double, toY: Double, power: Double = 0.36): Pair<Double, Double> {
        val dx = toX - fromX
        val dy = toY - fromY
        val len = hypot(dx, dy)
        if (len < 0.0001) return 0.0 to 0.0
        return (dx / len * power) to (dy / len * power)
    }

    /** 남은 밀림을 줄입니다. */
    fun decay(value: Double, dtMs: Long): Double {
        if (value == 0.0 || dtMs <= 0L) return value
        val shrink = 1.0 - DECAY_PER_MS * dtMs
        if (shrink <= 0.0) return 0.0
        val next = value * shrink
        return if (kotlin.math.abs(next) < 0.002) 0.0 else next
    }
}
