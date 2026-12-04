package com.ryujini.jinijanggi.game

/**
 * AI 기권 판단.
 *
 * 아무 때나 기권하면 대국이 시시해지므로, **되돌릴 수 없이 불리해졌을 때만** 기권합니다.
 *   1. 어느 정도 수가 진행된 뒤(24수 이상)이고
 *   2. AI 가 기물에서 한 차(13점) 이상 밀리고 있거나, 장군을 당한 채 둘 곳이 거의 없으며
 *   3. 엔진(Fairy-Stockfish) 평가가 -1800cp 이하로 **두 차례 연속** 나올 때
 *
 * 또 외통수가 확정된 자리(엔진이 `score mate -N` 을 주는 자리)는 바로 기권합니다.
 *
 * 이 파일은 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 검증합니다.
 */
object AiResign {

    /** 이 수 이상 진행된 뒤에만 기권을 생각합니다(초반 항복 방지). */
    const val MIN_PLY = 24

    /** AI 가 이만큼(차 하나 = 13점) 이상 밀리면 평가를 물어봅니다. */
    const val MATERIAL_GAP = 13.0

    /** 이 점수(cp) 이하면 '되돌릴 수 없이 불리'로 봅니다. */
    const val HOPELESS_CP = -1800

    /** 이만큼 연속으로 나와야 기권합니다. */
    const val STREAK = 2

    /**
     * 엔진에 평가를 물어볼 만한 자리인가(비용을 아끼는 1차 거름).
     * 여기서 false 면 엔진을 돌리지 않으므로 평소 대국 속도에 영향이 없습니다.
     */
    fun shouldEvaluate(board: Board, aiSide: Side, ply: Int): Boolean {
        if (ply < MIN_PLY) return false
        val gap = Rules.score(board, aiSide.other) - Rules.score(board, aiSide)
        if (gap >= MATERIAL_GAP) return true
        // 장군을 당한 채 둘 곳이 한두 개뿐이면 외통수 위협을 확인합니다.
        if (Rules.inCheck(board, aiSide) && Rules.legalMoves(board, aiSide).size <= 2) return true
        return false
    }

    /** 엔진 평가가 희망이 없는 값인가. [mateIn] 이 음수면 AI 가 외통수로 지는 자리입니다. */
    fun isHopeless(scoreCp: Int?, mateIn: Int?): Boolean {
        if (mateIn != null && mateIn < 0) return true
        return scoreCp != null && scoreCp <= HOPELESS_CP
    }

    /** 연속으로 불리한 평가가 [STREAK] 번 나왔고 수가 충분히 진행됐으면 기권합니다. */
    fun shouldResign(ply: Int, hopelessStreak: Int): Boolean =
        ply >= MIN_PLY && hopelessStreak >= STREAK
}
