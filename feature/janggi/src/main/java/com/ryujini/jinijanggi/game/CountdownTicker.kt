package com.ryujini.jinijanggi.game

/**
 * 초읽기 초침 소리 규칙(v1.0.13).
 *
 * 초읽기 10초부터 1초까지, 남은 정수 초가 **바뀌는 순간에만** 한 번씩 "딱" 소리를 냅니다.
 * 같은 초 안에서 시계를 몇 번 깎든(0.1초마다) 소리는 한 번뿐입니다.
 *
 * 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 검증합니다.
 */
object CountdownTicker {

    /** 이 초부터 소리를 냅니다. */
    const val FROM_SECOND = 10

    /**
     * 이번에 울릴 초(1~10). 울릴 때가 아니면 null.
     *
     * @param byoyomiMs 남은 초읽기 시간(밀리초)
     * @param lastRung 이 진영에서 마지막으로 울린 초. 아직 없으면 -1.
     */
    fun secondToRing(byoyomiMs: Long, lastRung: Int): Int? {
        if (byoyomiMs <= 0L) return null
        // 9.9초 남았어도 화면에는 10초로 보이므로, 보이는 초를 기준으로 셉니다.
        val sec = ((byoyomiMs + 999L) / 1000L).toInt()
        if (sec !in 1..FROM_SECOND) return null
        return if (sec == lastRung) null else sec
    }
}
