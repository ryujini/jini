package com.ryujini.jinijanggi.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween

/**
 * 차(車)가 잡힐 때 잡힌 자리에서 퍼지는 **충격파 임팩트**.
 *
 * v1.0.13 까지의 '판 쪼개짐'([SplitAnimation])은 판 그림을 찍어 조각내는 방식이라
 * 연출이 끝난 뒤에도 조각 이음매가 어색하고, 조각이 화면을 덮어 장기판이 지저분해 보였습니다.
 * v1.0.14 부터는 판을 건드리지 않고, 잡힌 자리 위에
 * **섬광 → 두 겹 충격파 테 → 사방으로 튀는 불꽃·파편**만 짧고 묵직하게 얹습니다.
 *
 * 진행 값은 0(터지기 직전) → 1(다 퍼져 사라짐) 이고, 끝나면 반드시 0 으로 돌려 둡니다.
 * 그래야 다음 연출이 처음부터 다시 터지고, 도중에 취소돼도 판 위에 아무것도 남지 않습니다.
 */
object ChariotImpact {

    /** 충격파가 가장 크게 퍼지는 때(ms). 이 뒤로는 잦아들기만 합니다. */
    const val PEAK_MS = 300

    /** 연출 전체 길이(ms). */
    const val TOTAL_MS = 620

    /** 판이 흔들리는 시간(ms) — 충격파보다 조금 짧게 끝납니다. */
    const val SHAKE_MS = 460

    /**
     * [progress] 를 0f → 1f 로 움직입니다. 끝나면 반드시 0f 입니다.
     * [onPeak] 은 가장 크게 퍼진 순간에 한 번 불립니다(시험에서 확인용).
     */
    suspend fun run(progress: Animatable<Float, AnimationVector1D>, onPeak: () -> Unit = {}) {
        try {
            progress.snapTo(0f)
            // 처음에는 빠르게 퍼지고, 끝으로 갈수록 부드럽게 잦아듭니다.
            progress.animateTo(1f, tween(TOTAL_MS, easing = FastOutSlowInEasing))
            onPeak()
        } finally {
            // 취소·예외로 끝나도 연출은 남지 않습니다.
            progress.snapTo(0f)
        }
    }

    /** 판 흔들림만 따로 쓸 때의 진행(0 → 1) — 화면이 진동 폭을 여기에 곱합니다. */
    suspend fun shake(progress: Animatable<Float, AnimationVector1D>) {
        try {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(SHAKE_MS, easing = LinearEasing))
        } finally {
            progress.snapTo(0f)
        }
    }
}
