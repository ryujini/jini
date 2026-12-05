package com.ryujini.jinijanggi.game

import kotlin.random.Random

/**
 * 대국 중 찾아오는 날씨·계절 연출.
 *
 * - [SNOW] 눈 — 하얀 눈송이가 내리고, 장기판 가장자리에 눈이 살짝 쌓였다가 서서히 녹습니다.
 * - [RAIN] 비 — 빗줄기가 내리고, 판 위에 맑은 물방울·물기가 은은하게 맺혔다가 마릅니다.
 * - [CHERRY] 벚꽃 — 분홍 꽃잎이 바람에 흔들리며 떨어지고, 가장자리에 꽃잎이 살짝 내려앉습니다.
 * - [LEAF] 나뭇잎 — 초록·단풍 잎사귀가 회전하며 날리고, 가장자리에 낙엽이 한두 장 놓입니다.
 *
 * 연출은 판의 선이나 알을 가리지 않을 만큼만 옅게 깔립니다.
 *
 * 이 파일은 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 검증합니다.
 */
enum class WeatherKind { NONE, SNOW, RAIN, CHERRY, LEAF }

/**
 * 설정 › 배경 효과에서 고르는 값.
 *
 * [AUTO] 는 예전 그대로 **가끔**(45~95초 쉼, 15~25초 연출) 네 가지 중 하나가 찾아옵니다.
 * 나머지를 고르면 그 효과가 **대국 내내 바로** 이어져, 보고 싶은 효과를 골라 확인할 수 있습니다.
 *
 * [kind] 가 null 이면 자동, [WeatherKind.NONE] 이면 효과 없음입니다.
 */
enum class WeatherChoice(
    val label: String,
    val note: String,
    val kind: WeatherKind?
) {
    AUTO("자동(랜덤)", "가끔 눈·비·벚꽃·낙엽", null),
    NONE("없음", "효과 끄기", WeatherKind.NONE),
    SNOW("눈", "눈송이가 내림", WeatherKind.SNOW),
    RAIN("비", "빗줄기가 내림", WeatherKind.RAIN),
    CHERRY("벚꽃", "분홍 꽃잎이 흩날림", WeatherKind.CHERRY),
    LEAF("나뭇잎", "낙엽이 회전하며 날림", WeatherKind.LEAF);

    /** 고른 효과가 대국 내내 이어지는가(자동·없음이 아닌가). */
    val isFixed: Boolean get() = kind != null && kind != WeatherKind.NONE

    companion object {
        fun byName(name: String?): WeatherChoice =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

object WeatherRules {

    /** 날씨가 한 번 찾아오기까지의 쉼(ms) — 4~7분에 한 번, 가끔만 나옵니다. */
    const val MIN_GAP_MS = 240_000L
    const val MAX_GAP_MS = 420_000L

    /** 한 번 찾아왔을 때 이어지는 시간(ms) — 15~25초. */
    const val MIN_DURATION_MS = 15_000L
    const val MAX_DURATION_MS = 25_000L

    /** 눈·물기·꽃잎이 스며드는 시간(ms). */
    const val RAMP_IN_MS = 4_000L

    /** 고른 효과가 판을 한 번 다 지나가는 데 걸리는 시간(ms) — 입자의 흐름 단위. */
    const val FIXED_PHASE_MS = 12_000L

    /** 녹아 없어지는 시간(ms). */
    const val MELT_MS = 6_000L

    /** 자동일 때 찾아오는 효과들 — 눈·비·벚꽃·낙엽. */
    val AUTO_KINDS: List<WeatherKind> = listOf(
        WeatherKind.SNOW,
        WeatherKind.RAIN,
        WeatherKind.CHERRY,
        WeatherKind.LEAF
    )

    /** 다음 날씨까지의 쉼 — 4~7분에 한 번만 찾아옵니다. */
    fun gapMs(random: Random = Random.Default): Long =
        MIN_GAP_MS + random.nextLong(0L, MAX_GAP_MS - MIN_GAP_MS + 1L)

    /** 이번 날씨가 이어지는 시간(15~25초). */
    fun durationMs(random: Random = Random.Default): Long =
        MIN_DURATION_MS + random.nextLong(0L, MAX_DURATION_MS - MIN_DURATION_MS + 1L)

    /** 눈인지 비인지 벚꽃인지 낙엽인지 — 넷 중 하나. */
    fun pick(random: Random = Random.Default): WeatherKind =
        AUTO_KINDS[random.nextInt(AUTO_KINDS.size)]

    /**
     * 날씨가 시작되고 [elapsedMs] 가 지났을 때 **판에 묻은 정도**(0~1).
     * 스며들 듯 올라가 한동안 머물다가, 끝나기 전에 서서히 녹습니다.
     */
    fun wetness(elapsedMs: Long, durationMs: Long): Float {
        if (elapsedMs <= 0L || durationMs <= 0L) return 0f
        if (elapsedMs >= durationMs) return 0f
        val inMs = minOf(RAMP_IN_MS, durationMs / 3L)
        val outMs = minOf(MELT_MS, durationMs / 2L)
        return when {
            elapsedMs < inMs -> (elapsedMs.toFloat() / inMs).coerceIn(0f, 1f)
            elapsedMs > durationMs - outMs -> ((durationMs - elapsedMs).toFloat() / outMs).coerceIn(0f, 1f)
            else -> 1f
        }
    }

    /**
     * 설정에서 고른 효과가 이어질 때의 정도(0~1).
     * 4초 동안 스며들고, 그 뒤로는 멈추지 않고 그대로 이어집니다(녹지 않음).
     */
    fun fixedWetness(elapsedMs: Long): Float {
        if (elapsedMs <= 0L) return 0f
        return (elapsedMs.toFloat() / RAMP_IN_MS).coerceIn(0f, 1f)
    }

    /**
     * 자동 연출에서 흐른 정도([progress] 0~1)에 따른 **옅어짐/짙어짐**(0~1).
     * 시작할 때 스르르 나타나고, 끝나기 전에 스르르 사라집니다.
     */
    fun envelope(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return minOf(p / 0.08f, (1f - p) / 0.12f).coerceIn(0f, 1f)
    }
}
