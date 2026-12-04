package com.ryujini.jinijanggi.game

/**
 * 외통수(사활) 탐색 — 정해진 반수 안에 공격 측이 **강제로** 외통수를 만들 수 있는지 찾습니다.
 *
 * 사활 문제의 정답 여부와 힌트, 그리고 상대(수비)의 가장 질긴 응수를 모두 이 계산으로 정합니다.
 * 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 검증합니다.
 */
object MateSearch {

    /** 외통수인가 — 장군을 당했는데 둘 곳이 없는 자리. */
    fun isMate(board: Board, side: Side): Boolean =
        Rules.inCheck(board, side) && !Rules.hasLegalMove(board, side)

    /**
     * 공격 측이 [plies] 반수 안에 외통수를 강제할 수 있으면 그 수순(첫 수부터)을 돌려줍니다.
     * [plies] 는 공격 측의 수부터 세는 반수입니다(1 = 한 수 외통, 3 = 석 수, 5 = 다섯 수).
     */
    fun forcedMate(board: Board, attacker: Side, plies: Int): List<Move>? =
        attackerWin(board, attacker, plies, 0)

    /** 공격 측의 정답 첫 수(힌트용). */
    fun firstWinningMove(board: Board, attacker: Side, plies: Int): Move? =
        forcedMate(board, attacker, plies)?.firstOrNull()

    /**
     * 수비 측이 가장 오래 버티는 응수. 같은 판에서 외통수까지 남은 반수를 최대로 만드는 수입니다.
     * 외통수를 피할 수 없더라도 최대한 버티는 쪽으로 둡니다(사람과 두는 느낌).
     */
    fun toughestDefense(board: Board, defender: Side, plies: Int): Move? {
        val replies = orderedMoves(board, defender)
        if (replies.isEmpty()) return null
        var best: Move? = null
        var bestScore = -1
        for (m in replies) {
            val after = board.moved(m)
            if (Rules.isBikjang(after)) {
                // 빅장은 무승부라 공격 측 입장에서 실패 — 수비가 가장 좋아하는 수입니다.
                return m
            }
            val survival = survivePlies(after, defender.other, plies - 1)
            if (survival > bestScore) {
                bestScore = survival
                best = m
            }
        }
        return best
    }

    /**
     * 수비가 [plies] 반수 안에 외통수를 당하지 않게 버티는 힘 — 공격이 외통수까지 써야 하는 반수입니다.
     *
     * 클수록 오래 버티는 응수입니다. 공격이 [plies] 안에 외통수를 낼 수 있으면 그 수순은
     * 공격 측 수 [win.size]번과 수비 응수 [win.size]-1번으로 이루어지므로 **반수로는 `2*win.size-1`** 입니다.
     * (예전에는 `plies - (2*win.size-1)` 로 뒤집어 세는 바람에, 수비가 **더 빨리 지는** 응수를
     *  고르는 일이 있었습니다. 그래서 정해 둔 수보다 짧게 끝나는 판이 생겼습니다.)
     */
    private fun survivePlies(board: Board, attacker: Side, plies: Int): Int {
        if (plies <= 0) return 0
        if (isMate(board, attacker.other)) return 0
        val win = attackerWin(board, attacker, plies, 0) ?: return plies
        return (2 * win.size - 1).coerceAtMost(plies)
    }

    /** 공격 측 입장에서 이기는 수순 찾기. [guard] 는 무한 재귀를 막는 안전장치. */
    private fun attackerWin(board: Board, attacker: Side, plies: Int, guard: Int): List<Move>? {
        if (plies < 1 || guard > 6) return null
        val defender = attacker.other
        for (m in orderedMoves(board, attacker)) {
            val after = board.moved(m)
            if (Rules.isBikjang(after)) continue
            val replies = Rules.legalMoves(after, defender)
            if (replies.isEmpty()) {
                // 장군인데 둘 곳이 없으면 외통수, 아니면 무승부(스테일메이트)라 정답이 아닙니다.
                if (Rules.inCheck(after, defender)) return listOf(m)
                continue
            }
            if (plies < 3) continue
            var sub: List<Move>? = null
            var allGood = true
            for (reply in orderedMoves(after, defender)) {
                val after2 = after.moved(reply)
                if (Rules.isBikjang(after2)) {
                    allGood = false
                    break
                }
                val line = attackerWin(after2, attacker, plies - 2, guard + 1)
                if (line == null) {
                    allGood = false
                    break
                }
                if (sub == null) sub = line
            }
            if (allGood && sub != null) return listOf(m) + sub
        }
        return null
    }

    /**
     * 수를 고르는 순서 — 장군을 거는 수와 기물을 잡는 수를 먼저 보면 같은 깊이를 훨씬 빨리 봅니다.
     */
    private fun orderedMoves(board: Board, side: Side): List<Move> {
        val legal = Rules.legalMoves(board, side)
        if (legal.isEmpty()) return legal
        return legal.sortedByDescending { m ->
            val after = board.moved(m)
            val check = if (Rules.inCheck(after, side.other)) 2 else 0
            val capture = if (board.at(m.tx, m.ty) != null) 1 else 0
            check + capture
        }
    }
}
