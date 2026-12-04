package com.ryujini.jinijanggi.game

/**
 * 자동 급수 — **하나의 점수**(-5 ~ 0 ~ +5)로 오르내립니다.
 *
 * - 이기면 `+1`, 지면 `-1`, 비기면 그대로(0).
 * - `+5` 에 닿으면 한 급수 승급하고 점수는 `0` 으로 돌아갑니다.
 * - `-5` 에 닿으면 한 급수 강등하고 점수는 `0` 으로 돌아갑니다.
 * - 화면에는 승·패 숫자 대신 **점수**를 함께 씁니다 — `자동 5급 (+2)`.
 *   (`v1.0.10` 까지는 급수만 보였지만, v1.0.11 부터 `0` 을 가운데 둔 -5~+5 게이지 바와 함께 보여 줍니다.)
 * - 시작 급수는 최초 1회만 정할 수 있고 그 뒤로 잠깁니다([AutoLevelState] 를 만들 때 한 번).
 *
 * 이 파일은 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 검증합니다.
 */
data class AutoLevelState(
    val grade: String,
    /** -5 ~ +5. 0 에서 시작합니다. */
    val score: Int = 0
) {
    /** 점수 표기 — `0` · `+2` · `-3`. */
    val scoreLabel: String get() = if (score > 0) "+$score" else "$score"

    /** `5급 (+2)` 처럼 급수와 점수를 함께. */
    val gradeWithScore: String get() = "$grade ($scoreLabel)"

    /** 화면에 그대로 쓰는 한 줄 — 숫자 없이 급수만. */
    val summary: String get() = grade

    /** 대국 화면·홈에 붙는 이름 — `자동 5급 (+2)`. */
    val summaryWithScore: String get() = "자동 $gradeWithScore"

    /** 대국 화면·홈에 붙는 이름. */
    val label: String get() = "자동 $grade"
}

/** 한 판의 결과를 반영한 뒤의 자동 급수 상태. [steps] 는 급수 변화(+1 승급 / -1 강등 / 0 그대로). */
data class AutoLevelChange(val state: AutoLevelState, val steps: Int)

object AutoLevelRules {

    /** 승급 지점(+5). */
    const val PROMOTE_AT = 5

    /** 강등 지점(-5). */
    const val DEMOTE_AT = -5

    /** 점수가 움직일 수 있는 범위. */
    const val MIN_SCORE = -5
    const val MAX_SCORE = 5

    fun initial(grade: String): AutoLevelState = AutoLevelState(grade, 0)

    /**
     * 한 판의 결과를 자동 급수에 반영합니다.
     * 이기면 +1, 지면 -1, 비기면 그대로. +5/-5 에 닿으면 급수가 한 칸 움직이고 점수는 0 이 됩니다.
     */
    fun apply(state: AutoLevelState, outcome: Outcome): AutoLevelChange = when (outcome) {
        Outcome.WIN -> {
            val score = state.score + 1
            if (score >= PROMOTE_AT) {
                val next = raise(state.grade)
                AutoLevelChange(AutoLevelState(next, 0), if (next == state.grade) 0 else 1)
            } else {
                AutoLevelChange(state.copy(score = score), 0)
            }
        }

        Outcome.LOSE -> {
            val score = state.score - 1
            if (score <= DEMOTE_AT) {
                val next = lower(state.grade)
                AutoLevelChange(AutoLevelState(next, 0), if (next == state.grade) 0 else -1)
            } else {
                AutoLevelChange(state.copy(score = score), 0)
            }
        }

        Outcome.DRAW -> AutoLevelChange(state, 0)
    }

    /** 한 급수 위(더 강한 쪽). 9단이면 그대로. */
    fun raise(grade: String): String {
        val i = Level.ALL.indexOfFirst { it.grade == grade }
        if (i < 0 || i >= Level.ALL.lastIndex) return grade
        return Level.ALL[i + 1].grade
    }

    /** 한 급수 아래(더 쉬운 쪽). 18급이면 그대로. */
    fun lower(grade: String): String {
        val i = Level.ALL.indexOfFirst { it.grade == grade }
        if (i <= 0) return grade
        return Level.ALL[i - 1].grade
    }

    /**
     * 저장된 글자에서 상태를 되살립니다.
     *
     * - 지금 형식: `"v2,8급,3"` (급수, 점수)
     * - v1.0.9 까지 형식: `"8급,2,1"` (급수, 승리 수, 패배 수) — 점수가 없던 때라
     *   승리 수 − 패배 수를 점수로 삼아 이어 갑니다(하위 호환).
     */
    fun decode(text: String?): AutoLevelState? {
        if (text.isNullOrBlank()) return null
        val f = text.split(',')
        if (f.size >= 3 && f[0].trim() == VERSION) {
            val grade = f[1].trim().takeIf { g -> Level.ALL.any { it.grade == g } } ?: return null
            val score = f[2].trim().toIntOrNull() ?: return null
            return AutoLevelState(grade, score.coerceIn(MIN_SCORE, MAX_SCORE))
        }
        if (f.size < 3) return null
        val grade = f[0].trim().takeIf { g -> Level.ALL.any { it.grade == g } } ?: return null
        val wins = f[1].trim().toIntOrNull() ?: return null
        val losses = f[2].trim().toIntOrNull() ?: return null
        return AutoLevelState(grade, (wins - losses).coerceIn(MIN_SCORE, MAX_SCORE))
    }

    fun encode(state: AutoLevelState): String =
        "$VERSION,${state.grade},${state.score.coerceIn(MIN_SCORE, MAX_SCORE)}"

    private const val VERSION = "v2"
}
