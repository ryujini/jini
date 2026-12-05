package com.jinisoft.jini.jolraman.fx

import com.jinisoft.jini.jolraman.engine.SfxKind
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * 지니졸라맨 효과음 합성기.
 *
 * 저작권 음원 파일을 넣지 않고, 44.1kHz 모노 16비트 PCM 을 코드로 직접 만듭니다.
 * (용량 0 · 라이선스 걱정 없음 · 지니바구니와 같은 방식)
 *
 * 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트에서 파형을 그대로 검사합니다.
 * 같은 종류는 몇 번을 만들어도 완전히 같은 배열이 나옵니다(난수 고정).
 */
object SfxSynth {

    const val SAMPLE_RATE = 44100

    /** 마스터 볼륨. 효과음이 배경음보다 앞에 들리도록 조금 크게. */
    const val MASTER_GAIN = 0.92

    private val cache = HashMap<SfxKind, ShortArray>()

    /** 소리 길이(ms). 화면 흔들림·진동 길이를 맞출 때도 씁니다. */
    fun durationMs(kind: SfxKind): Int = (durationSec(kind) * 1000).toInt()

    /** 소리 길이(초). */
    fun durationSec(kind: SfxKind): Double = when (kind) {
        SfxKind.SWING -> 0.26
        SfxKind.HIT -> 0.22
        SfxKind.CRIT -> 0.55
        SfxKind.HURT -> 0.22
        SfxKind.POTION -> 0.42
        SfxKind.PICKUP -> 0.16
        SfxKind.LEVEL_UP -> 1.00
        SfxKind.ENHANCE_TRY -> 0.30
        SfxKind.ENHANCE_SUCCESS -> 0.85
        SfxKind.ENHANCE_FAIL -> 0.75
        SfxKind.FIREBALL -> 0.55
        SfxKind.HEAL -> 0.55
        SfxKind.DEATH -> 1.10
        SfxKind.PORTAL -> 0.55
    }

    @Synchronized
    fun render(kind: SfxKind): ShortArray = cache.getOrPut(kind) { normalize(build(kind)) }

    @Synchronized
    fun clearCache() = cache.clear()

    // ------------------------------------------------------------------ 음 만들기

    private fun build(kind: SfxKind): FloatArray {
        val mix = FloatArray((durationSec(kind) * SAMPLE_RATE).toInt().coerceAtLeast(1))
        val rng = Random(7_000 + kind.ordinal * 131)
        when (kind) {
            SfxKind.SWING -> {
                // 바람을 가르는 소리: 밝은 잡음이 짧게 쓸고 지나갑니다.
                addNoise(mix, 0.0, 0.24, 0.62, 7.0, rng, bright = true, sweep = true)
                addTone(mix, 0.0, 0.18, 900.0, 260.0, 0.12)
            }
            SfxKind.HIT -> {
                // 묵직한 한 방: 낮은 울림 + 짧은 충격 잡음.
                addTone(mix, 0.0, 0.20, 165.0, 52.0, 0.95, decay = 16.0)
                addNoise(mix, 0.0, 0.10, 0.55, 26.0, rng, bright = true)
            }
            SfxKind.CRIT -> {
                // 치명타: 훨씬 큰 울림 + 금속이 울리는 소리 + 긴 잡음 꼬리.
                addTone(mix, 0.0, 0.40, 175.0, 46.0, 1.15, decay = 9.0)
                addNoise(mix, 0.0, 0.34, 0.70, 7.5, rng, bright = true)
                addTone(mix, 0.0, 0.30, 1180.0, 1120.0, 0.30, decay = 10.0)
                addTone(mix, 0.02, 0.34, 1620.0, 1540.0, 0.24, decay = 12.0)
                addTone(mix, 0.04, 0.50, 2360.0, 2200.0, 0.12, decay = 8.0)
            }
            SfxKind.HURT -> {
                // 피격: 뭉툭하게 깨지는 소리.
                addTone(mix, 0.0, 0.18, 250.0, 120.0, 0.55, decay = 9.0, square = true)
                addNoise(mix, 0.0, 0.16, 0.48, 15.0, rng, bright = true)
            }
            SfxKind.POTION -> {
                // 물약: 보글보글 올라가는 세 방울.
                addTone(mix, 0.0, 0.14, 480.0, 920.0, 0.40, decay = 5.0, vibrato = 14.0)
                addTone(mix, 0.12, 0.14, 620.0, 1080.0, 0.34, decay = 6.0, vibrato = 16.0)
                addTone(mix, 0.24, 0.16, 760.0, 1240.0, 0.30, decay = 6.0, vibrato = 18.0)
                addTone(mix, 0.0, 0.34, 300.0, 460.0, 0.16)
            }
            SfxKind.PICKUP -> {
                // 줍기: 짧고 밝은 두 음.
                addTone(mix, 0.0, 0.09, 1046.0, 1046.0, 0.42, decay = 9.0)
                addTone(mix, 0.06, 0.10, 1568.0, 1568.0, 0.36, decay = 11.0)
            }
            SfxKind.LEVEL_UP -> {
                // 레벨업 팡파르: 도-미-솔-높은 도 + 반짝임.
                addTone(mix, 0.00, 0.34, 523.25, 523.25, 0.38, decay = 3.4, square = true)
                addTone(mix, 0.10, 0.34, 659.25, 659.25, 0.38, decay = 3.4, square = true)
                addTone(mix, 0.20, 0.36, 783.99, 783.99, 0.40, decay = 3.4, square = true)
                addTone(mix, 0.30, 0.60, 1046.50, 1046.50, 0.44, decay = 3.0, square = true)
                addTone(mix, 0.30, 0.66, 2093.00, 2093.00, 0.14, decay = 5.0)
                addTone(mix, 0.00, 0.70, 130.81, 130.81, 0.22, decay = 2.2)
            }
            SfxKind.ENHANCE_TRY -> {
                // 강화 시도: 주문서가 타오르는 듯한 상승 잡음 + 딸깍.
                addNoise(mix, 0.0, 0.28, 0.42, 3.0, rng, bright = true, sweep = true)
                addTone(mix, 0.20, 0.08, 880.0, 1320.0, 0.26, decay = 12.0)
                addTone(mix, 0.0, 0.26, 220.0, 520.0, 0.16)
            }
            SfxKind.ENHANCE_SUCCESS -> {
                // 성공: 빠르게 올라가는 화음 + 반짝이는 꼬리.
                addTone(mix, 0.00, 0.40, 659.25, 659.25, 0.36, decay = 3.0)
                addTone(mix, 0.07, 0.40, 830.61, 830.61, 0.36, decay = 3.0)
                addTone(mix, 0.14, 0.44, 987.77, 987.77, 0.38, decay = 3.0)
                addTone(mix, 0.21, 0.60, 1318.51, 1318.51, 0.42, decay = 2.6)
                addTone(mix, 0.21, 0.64, 2637.02, 2637.02, 0.12, decay = 4.5)
                addTone(mix, 0.00, 0.60, 164.81, 164.81, 0.24, decay = 1.8)
                addNoise(mix, 0.18, 0.30, 0.16, 5.0, rng, bright = true)
            }
            SfxKind.ENHANCE_FAIL -> {
                // 증발: 낮게 주저앉는 소리 + 무거운 잡음.
                addTone(mix, 0.0, 0.55, 320.0, 78.0, 0.55, decay = 3.2, square = true)
                addNoise(mix, 0.0, 0.62, 0.38, 4.5, rng, bright = false)
                addTone(mix, 0.0, 0.70, 110.0, 44.0, 0.45, decay = 3.0)
            }
            SfxKind.FIREBALL -> {
                // 파이어볼: 화염이 터지는 소리.
                addNoise(mix, 0.0, 0.42, 0.68, 5.5, rng, bright = true, sweep = true)
                addTone(mix, 0.0, 0.36, 130.0, 42.0, 0.72, decay = 8.0)
                addNoise(mix, 0.08, 0.20, 0.30, 9.0, rng, bright = true)
            }
            SfxKind.HEAL -> {
                // 힐: 부드럽게 올라가는 빛.
                addTone(mix, 0.0, 0.50, 660.0, 990.0, 0.34, vibrato = 5.0, decay = 1.2)
                addTone(mix, 0.12, 0.42, 990.0, 1320.0, 0.22, vibrato = 6.0, decay = 1.6)
                addTone(mix, 0.0, 0.50, 330.0, 330.0, 0.16, decay = 1.0)
            }
            SfxKind.DEATH -> {
                // 쓰러짐: 낮게 내려앉는 단조 화음.
                addTone(mix, 0.00, 0.40, 392.00, 392.00, 0.44, decay = 2.0, square = true)
                addTone(mix, 0.18, 0.44, 329.63, 329.63, 0.44, decay = 2.0, square = true)
                addTone(mix, 0.40, 0.50, 261.63, 261.63, 0.46, decay = 1.8, square = true)
                addTone(mix, 0.62, 0.46, 196.00, 196.00, 0.50, decay = 1.6, square = true)
                addNoise(mix, 0.0, 0.95, 0.16, 1.6, rng, bright = false)
            }
            SfxKind.PORTAL -> {
                // 워프: 위로 솟는 빛줄기.
                addTone(mix, 0.0, 0.50, 300.0, 1200.0, 0.36, vibrato = 7.0)
                addNoise(mix, 0.0, 0.40, 0.22, 4.0, rng, bright = true, sweep = true)
                addTone(mix, 0.24, 0.30, 1400.0, 1800.0, 0.16, decay = 5.0)
            }
        }
        return mix
    }

    // ------------------------------------------------------------------ 파형 도우미

    /** 음 하나. [f0]→[f1] 로 미끄러지고, [decay] 만큼 지수적으로 줄어듭니다. */
    private fun addTone(
        mix: FloatArray,
        startSec: Double,
        durSec: Double,
        f0: Double,
        f1: Double,
        amp: Double,
        attackSec: Double = 0.006,
        decay: Double = 0.0,
        square: Boolean = false,
        vibrato: Double = 0.0
    ) {
        val start = (startSec * SAMPLE_RATE).toInt()
        val count = (durSec * SAMPLE_RATE).toInt()
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            if (t >= durSec) break
            val f = f0 + (f1 - f0) * (t / durSec)
            val vibratoScale = if (vibrato > 0.0) 1.0 + sin(2.0 * PI * vibrato * t) * 0.02 else 1.0
            phase += f * vibratoScale / SAMPLE_RATE
            val p = phase - kotlin.math.floor(phase)
            val wave = if (square) (if (p < 0.5) 1.0 else -1.0) else sin(2.0 * PI * p)
            val envelope = attackAndTail(t, durSec, attackSec) * exp(-decay * t)
            val idx = (start + i).mod(mix.size)
            mix[idx] += (wave * amp * envelope).toFloat()
        }
    }

    /**
     * 잡음. [bright] 면 앞 샘플과의 차이를 써서 높은 소리만 남깁니다(바람·타격).
     * [sweep] 이면 소리가 지나가듯 앞쪽이 조금 늦게 커집니다.
     */
    private fun addNoise(
        mix: FloatArray,
        startSec: Double,
        durSec: Double,
        amp: Double,
        decay: Double,
        rng: Random,
        bright: Boolean,
        sweep: Boolean = false
    ) {
        val start = (startSec * SAMPLE_RATE).toInt()
        val count = (durSec * SAMPLE_RATE).toInt()
        var prev = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            if (t >= durSec) break
            val raw = rng.nextDouble() * 2.0 - 1.0
            val value = if (bright) raw - prev * 0.55 else raw * 0.7
            prev = raw
            val rise = if (sweep) {
                val q = (t / durSec).coerceIn(0.0, 1.0)
                sin(PI * q).let { it * it }
            } else {
                1.0
            }
            val envelope = attackAndTail(t, durSec, 0.004) * exp(-decay * t) * rise
            val idx = (start + i).mod(mix.size)
            mix[idx] += (value * amp * envelope).toFloat()
        }
    }

    /** 시작할 때 아주 짧게 올라가고, 끝에서 부드럽게 사라지는 음량 곡선. */
    private fun attackAndTail(t: Double, durSec: Double, attackSec: Double): Double {
        val attack = if (attackSec <= 0.0) 1.0 else (t / attackSec).coerceIn(0.0, 1.0)
        val tailStart = durSec * 0.72
        val tail = if (t <= tailStart) 1.0 else ((durSec - t) / (durSec - tailStart)).coerceIn(0.0, 1.0)
        return attack * tail
    }

    /** 너무 큰 소리가 찢어지지 않게 부드럽게 눌러 16비트로 바꿉니다. */
    private fun normalize(mix: FloatArray): ShortArray {
        var peak = 0f
        for (value in mix) if (kotlin.math.abs(value) > peak) peak = kotlin.math.abs(value)
        val gain = if (peak > MASTER_GAIN) MASTER_GAIN / peak else 1.0
        val out = ShortArray(mix.size)
        for (i in mix.indices) {
            val v = tanh(mix[i].toDouble() * gain) * 32767.0
            out[i] = v.toInt().coerceIn(-32768, 32767).toShort()
        }
        return out
    }
}
