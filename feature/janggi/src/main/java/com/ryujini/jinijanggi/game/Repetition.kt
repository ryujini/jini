package com.ryujini.jinijanggi.game

/**
 * 같은 판면(기물 배치 + 차례)의 반복을 세는 곳.
 *
 * 한국 장기 규칙:
 *  - 같은 판면이 3회 반복되게 만드는 **연속 장군**은 둘 수 없습니다(반칙).
 *  - 장군이 아닌 **3회 동수 반복**은 무승부입니다(빅장과 같은 처리).
 *
 * 판면은 "기물 배치 + 둘 차례"로만 만들고, 수 번호·잡은 알 같은 것은 넣지 않습니다.
 */
object PositionKey {
    fun of(board: Board, turn: Side): String {
        val sb = StringBuilder(Board.SQUARES + 1)
        for (i in 0 until Board.SQUARES) {
            val p = board.cells[i]
            if (p == null) {
                sb.append('.')
            } else {
                if (p.side == Side.CHO) sb.append(p.kind.fen.uppercaseChar()) else sb.append(p.kind.fen)
            }
        }
        sb.append(if (turn == Side.CHO) 'w' else 'b')
        return sb.toString()
    }
}

/** 한 판의 판면 목록을 처음부터 지금까지 들고 있으면서 반복을 판정합니다. */
class RepetitionState {

    private val positions = ArrayList<String>()
    private val moveChecks = ArrayList<Boolean>()
    private val movers = ArrayList<Side>()

    /** 지금까지 둔 수(한수쉼 포함). */
    val plyCount: Int get() = moveChecks.size

    fun reset(board: Board, turn: Side) {
        positions.clear()
        moveChecks.clear()
        movers.clear()
        positions.add(PositionKey.of(board, turn))
    }

    /** 수를 하나 기록합니다. [after] 는 그 수를 둔 뒤의 판, [nextTurn] 은 그 뒤 차례. */
    fun record(after: Board, nextTurn: Side, mover: Side) {
        val gaveCheck = !Rules.isBikjang(after) && Rules.inCheck(after, nextTurn)
        positions.add(PositionKey.of(after, nextTurn))
        moveChecks.add(gaveCheck)
        movers.add(mover)
    }

    /** 처음 판에서 수순을 다시 두어 판면 목록을 되살립니다(이어하기·무르기). */
    fun replay(initial: Board, moves: List<Move>, firstTurn: Side = Side.CHO) {
        reset(initial, firstTurn)
        var b = initial
        var turn = firstTurn
        for (m in moves) {
            if (!m.isPass) b = b.moved(m)
            val mover = turn
            turn = turn.other
            record(b, turn, mover)
        }
    }

    /** 마지막 [plies] 수만 남깁니다(무르기). */
    fun trim(plies: Int) {
        val keep = plies.coerceIn(0, moveChecks.size)
        while (moveChecks.size > keep) {
            moveChecks.removeAt(moveChecks.size - 1)
            movers.removeAt(movers.size - 1)
            positions.removeAt(positions.size - 1)
        }
    }

    fun clear() {
        positions.clear()
        moveChecks.clear()
        movers.clear()
    }

    /** 지금까지 나온 판면 중 [after]/[nextTurn] 과 같은 것이 몇 번 있었는지. */
    fun occurrences(after: Board, nextTurn: Side): Int {
        val k = PositionKey.of(after, nextTurn)
        return positions.count { it == k }
    }

    /** 지금 기록된 마지막 판면이 3회째 반복인지(이미 이 판면을 기록한 상태). */
    fun isThirdRepetition(after: Board, nextTurn: Side): Boolean = occurrences(after, nextTurn) >= 3

    /** 다음 수로 이 판면을 두면 3회째가 되는지(아직 기록하기 전). */
    fun wouldBeThirdRepetition(after: Board, nextTurn: Side): Boolean = occurrences(after, nextTurn) >= 2

    /**
     * [mover] 가 [move] 를 두면 같은 판면이 3회 반복되고, 그 사이 자기 수가 모두 장군이었는지
     * (= 연속 장군으로 인한 반복인지).
     */
    fun isContinuousCheckRepeat(board: Board, mover: Side, move: Move): Boolean {
        if (move.isPass) return false
        val after = board.moved(move)
        val nextTurn = mover.other
        if (!Rules.inCheck(after, nextTurn)) return false
        val k = PositionKey.of(after, nextTurn)
        val lastSame = positions.indexOfLast { it == k }
        if (lastSame < 0) return false
        if (positions.count { it == k } + 1 < 3) return false
        // 지난번 같은 판면 이후 mover 가 둔 수는 모두 장군이어야 '연속 장군'입니다.
        for (i in lastSame until moveChecks.size) {
            if (movers[i] == mover && !moveChecks[i]) return false
        }
        return true
    }

    /** 이 수를 두면 연속 장군 3회 반복이 되어 둘 수 없는지. */
    fun isForbidden(board: Board, mover: Side, move: Move): Boolean =
        isContinuousCheckRepeat(board, mover, move)

    /** 이 수를 두면 (장군 여부와 상관없이) 같은 판면이 3회 반복되는지 — AI 가 피할 때 씁니다. */
    fun wouldRepeat(board: Board, mover: Side, move: Move): Boolean {
        if (move.isPass) return false
        return wouldBeThirdRepetition(board.moved(move), mover.other)
    }

    /** 지금 판면이 몇 번 나왔는지(디버그·테스트용). */
    fun occurrenceCount(board: Board, turn: Side): Int = occurrences(board, turn)
}
