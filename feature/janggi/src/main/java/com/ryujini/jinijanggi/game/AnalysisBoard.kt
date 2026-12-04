package com.ryujini.jinijanggi.game

/**
 * 복기 화면의 **놓아보기** — 기보의 한 장면에서 장기 규칙에 맞게 양쪽 말을 직접 두어 보는 판.
 *
 * - 복기로 보던 판면을 그대로 복사해 시작하고(기보는 건드리지 않음),
 * - 차례인 진영의 알을 골라 합법수 안에서만 둘 수 있으며, 한 수 두면 차례가 넘어갑니다.
 * - `undo()` 로 직접 둔 수를 하나씩 되돌리고, 화면에서 놓아보기를 끄면 원래 기보 수순으로 돌아갑니다.
 *
 * 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 검증합니다.
 */
class AnalysisBoard(
    start: Board,
    startTurn: Side
) {
    private class Step(val board: Board, val turn: Side, val lastMove: Move?)

    var board: Board = start
        private set
    var turn: Side = startTurn
        private set
    var selected: Int? = null
        private set
    var targets: List<Move> = emptyList()
        private set
    var lastMove: Move? = null
        private set

    /** 직접 둔 수. */
    var moveCount: Int = 0
        private set

    /** 값이 바뀔 때마다 1씩 늘어납니다. 화면(Compose)이 이 값을 읽어 다시 그립니다. */
    var version: Int = 0
        private set

    private val steps = ArrayList<Step>()

    /**
     * 한 수를 둘 때 화면이 소리·진동을 울릴 자리 — (둔 수, 옮긴 알, 잡힌 알).
     * 대국 화면과 같은 착수음·잡기음이 나오도록 연결합니다.
     */
    var onMove: ((move: Move, mover: Piece?, victim: Piece?) -> Unit)? = null

    /** 알을 집어 들을 때(가벼운 소리·진동). */
    var onPick: ((piece: Piece) -> Unit)? = null

    val canUndo: Boolean get() = steps.isNotEmpty()

    /** 지금 둘 차례인 진영. */
    val sideToMove: Side get() = turn

    /** 지금 둘 차례인 진영이 둘 수 있는 수가 하나도 없는가. */
    val stuck: Boolean get() = movesOf(turn).isEmpty()

    /** (x, y) 알이 지금 둘 수 있는 수. */
    fun movesFrom(x: Int, y: Int): List<Move> {
        if (board.at(x, y)?.side != turn) return emptyList()
        return movesOf(turn).filter { it.fx == x && it.fy == y }
    }

    /** 판을 눌렀을 때 — 알 고르기 / 그 자리로 두기. */
    fun tap(index: Int) {
        if (index < 0 || index >= Board.SQUARES) return
        val x = Rules.xOf(index)
        val y = Rules.yOf(index)

        val chosen = selected
        if (chosen != null) {
            val target = targets.firstOrNull { it.tx == x && it.ty == y }
            if (target != null) {
                play(target)
                return
            }
        }
        val piece = board.at(x, y)
        if (piece != null && piece.side == turn) {
            if (chosen == index) {
                clearSelection()
            } else {
                selected = index
                targets = movesFrom(x, y)
                version++
                onPick?.invoke(piece)
            }
        } else {
            clearSelection()
        }
    }

    /** 고른 알을 그 자리로 둡니다(합법수가 아니면 아무 것도 하지 않음). */
    fun play(m: Move): Boolean {
        if (m.isPass) return false
        val piece = board.at(m.fx, m.fy) ?: return false
        if (piece.side != turn) return false
        if (movesFrom(m.fx, m.fy).none { it == m }) return false
        val victim = board.at(m.tx, m.ty)

        steps.add(Step(board, turn, lastMove))
        board = board.moved(m)
        lastMove = m
        turn = turn.other
        moveCount++
        clearSelection()
        onMove?.invoke(m, piece, victim)
        return true
    }

    /** 직접 둔 마지막 수를 되돌립니다. */
    fun undo(): Boolean {
        val step = if (steps.isEmpty()) null else steps.removeAt(steps.size - 1)
        if (step == null) return false
        board = step.board
        turn = step.turn
        lastMove = step.lastMove
        if (moveCount > 0) moveCount--
        clearSelection()
        return true
    }

    private fun clearSelection() {
        selected = null
        targets = emptyList()
        version++
    }

    /** 그 진영의 합법수 — 상대 궁을 잡는 수는 넣지 않습니다(기보 복기용 판이라 승부를 내지 않음). */
    private fun movesOf(side: Side): List<Move> =
        Rules.legalMoves(board, side).filter { board.at(it.tx, it.ty)?.kind != Kind.GENERAL }
}
