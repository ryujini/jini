package com.ryujini.jinijanggi.game

/**
 * 한국 장기 규칙.
 *
 * AI( Fairy-Stockfish, janggi 변형 )와 판정이 어긋나지 않도록 같은 규칙을 씁니다:
 *  - 포는 기물 하나를 넘어야 움직이고 잡을 수 있으며, 포를 넘거나 포를 잡을 수 없습니다.
 *  - 마는 발목(직선 한 칸)이 막히면 못 갑니다.
 *  - 상은 길목 두 칸(직선 한 칸, 대각선 중간)이 모두 비어야 갑니다.
 *  - 사·궁은 궁성 안에서만, 궁성 사선도 이용합니다.
 *  - 차·포는 궁성 사선을 따라갈 수 있습니다.
 *  - 졸·병은 앞·옆으로 가고, 상대 궁성 사선에서는 앞쪽 대각선으로 잡을 수 있습니다.
 *  - 한수쉼(패스)이 있고, 빅장은 무승부입니다.
 */
object Rules {

    private val ORTHO = arrayOf(
        intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1)
    )
    private val DIAG = arrayOf(
        intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )
    /** 마: 도착 offset 두 개 + 발목(막히는 칸) offset. */
    private val HORSE_STEPS = arrayOf(
        intArrayOf(2, 1, 1, 0), intArrayOf(2, -1, 1, 0),
        intArrayOf(-2, 1, -1, 0), intArrayOf(-2, -1, -1, 0),
        intArrayOf(1, 2, 0, 1), intArrayOf(-1, 2, 0, 1),
        intArrayOf(1, -2, 0, -1), intArrayOf(-1, -2, 0, -1)
    )

    /** 상: 도착 offset 두 개 + 길목 두 칸. */
    private val ELEPHANT_STEPS = arrayOf(
        intArrayOf(3, 2, 1, 0, 2, 1), intArrayOf(3, -2, 1, 0, 2, -1),
        intArrayOf(-3, 2, -1, 0, -2, 1), intArrayOf(-3, -2, -1, 0, -2, -1),
        intArrayOf(2, 3, 0, 1, 1, 2), intArrayOf(2, -3, 0, -1, 1, -2),
        intArrayOf(-2, 3, 0, 1, -1, 2), intArrayOf(-2, -3, 0, -1, -1, -2)
    )

    fun inside(x: Int, y: Int): Boolean = x in 0 until Board.WIDTH && y in 0 until Board.HEIGHT

    /** 그 진영의 궁성(3×3) 안인가. */
    fun inPalace(side: Side, x: Int, y: Int): Boolean {
        if (x !in 3..5) return false
        return if (side == Side.CHO) y in 0..2 else y in 7..9
    }

    /** 궁성 사선 위의 교차점인가(두 궁성 모두). */
    fun onDiagonal(x: Int, y: Int): Boolean {
        if (x !in 3..5) return false
        val cy = when (y) {
            0, 1, 2 -> 1
            7, 8, 9 -> 8
            else -> return false
        }
        return (x == 4) == (y == cy)
    }

    /**
     * (x, y)에 있는 기물이 갈 수 있는 수.
     * capturesOnly = true 이면 잡는 수만(공격 판정용).
     */
    fun movesFor(board: Board, x: Int, y: Int, capturesOnly: Boolean = false): List<Move> {
        val p = board.at(x, y) ?: return emptyList()
        val out = ArrayList<Move>(20)

        fun add(nx: Int, ny: Int) {
            if (!inside(nx, ny)) return
            val t = board.at(nx, ny)
            if (t == null) {
                if (!capturesOnly) out.add(Move(x, y, nx, ny))
            } else if (t.side != p.side) {
                out.add(Move(x, y, nx, ny))
            }
        }

        /** 궁성 사선으로 한 칸씩. destCheck 로 사선 위인지 확인. */
        fun slideDiagonal() {
            for (d in DIAG) {
                var nx = x + d[0]
                var ny = y + d[1]
                while (onDiagonal(nx, ny)) {
                    val t = board.at(nx, ny)
                    if (t == null) {
                        if (!capturesOnly) out.add(Move(x, y, nx, ny))
                        nx += d[0]
                        ny += d[1]
                    } else {
                        if (t.side != p.side) out.add(Move(x, y, nx, ny))
                        break
                    }
                }
            }
        }

        when (p.kind) {
            // 궁과 사는 궁성 안에서 직선 한 칸, 그리고 궁성에 그어진 사선(X)을 따라서만 대각선으로 갑니다.
            Kind.GENERAL, Kind.ADVISOR -> {
                for (d in ORTHO) {
                    val nx = x + d[0]
                    val ny = y + d[1]
                    if (inPalace(p.side, nx, ny)) add(nx, ny)
                }
                if (onDiagonal(x, y)) for (d in DIAG) {
                    val nx = x + d[0]
                    val ny = y + d[1]
                    if (inPalace(p.side, nx, ny) && onDiagonal(nx, ny)) add(nx, ny)
                }
            }

            Kind.HORSE -> for (s in HORSE_STEPS) {
                if (board.at(x + s[2], y + s[3]) != null) continue
                add(x + s[0], y + s[1])
            }

            Kind.ELEPHANT -> for (s in ELEPHANT_STEPS) {
                if (!inside(x + s[0], y + s[1])) continue
                if (board.at(x + s[2], y + s[3]) != null) continue
                if (board.at(x + s[4], y + s[5]) != null) continue
                add(x + s[0], y + s[1])
            }

            Kind.CHARIOT -> {
                for (d in ORTHO) {
                    var nx = x + d[0]
                    var ny = y + d[1]
                    while (inside(nx, ny)) {
                        val t = board.at(nx, ny)
                        if (t == null) {
                            if (!capturesOnly) out.add(Move(x, y, nx, ny))
                        } else {
                            if (t.side != p.side) out.add(Move(x, y, nx, ny))
                            break
                        }
                        nx += d[0]
                        ny += d[1]
                    }
                }
                if (onDiagonal(x, y)) slideDiagonal()
            }

            Kind.CANNON -> {
                fun cannonLine(dx: Int, dy: Int, diagonal: Boolean) {
                    var nx = x + dx
                    var ny = y + dy
                    var hasScreen = false
                    while (inside(nx, ny)) {
                        if (diagonal && !onDiagonal(nx, ny)) return
                        val t = board.at(nx, ny)
                        if (!hasScreen) {
                            if (t != null) {
                                if (t.kind == Kind.CANNON) return
                                hasScreen = true
                            }
                        } else {
                            if (t == null) {
                                if (!capturesOnly) out.add(Move(x, y, nx, ny))
                            } else {
                                if (t.side != p.side && t.kind != Kind.CANNON) {
                                    out.add(Move(x, y, nx, ny))
                                }
                                return
                            }
                        }
                        nx += dx
                        ny += dy
                    }
                }
                for (d in ORTHO) cannonLine(d[0], d[1], false)
                if (onDiagonal(x, y)) for (d in DIAG) cannonLine(d[0], d[1], true)
            }

            Kind.SOLDIER -> {
                val fwd = if (p.side == Side.CHO) 1 else -1
                add(x, y + fwd)
                add(x - 1, y)
                add(x + 1, y)
                // 상대 궁성 사선에서는 앞쪽 대각선으로 잡을 수 있다.
                if (onDiagonal(x, y)) {
                    for (dx in intArrayOf(-1, 1)) {
                        val nx = x + dx
                        val ny = y + fwd
                        if (!onDiagonal(nx, ny)) continue
                        val t = board.at(nx, ny)
                        if (t != null && t.side != p.side) out.add(Move(x, y, nx, ny))
                    }
                }
            }
        }
        return out
    }

    /** (x, y)가 by 진영에게 공격받고 있는가. */
    fun isAttacked(board: Board, x: Int, y: Int, by: Side): Boolean {
        for ((idx, _) in board.pieces(by)) {
            val px = idx % Board.WIDTH
            val py = idx / Board.WIDTH
            val moves = movesFor(board, px, py, true)
            for (m in moves) if (m.tx == x && m.ty == y) return true
        }
        return false
    }

    fun inCheck(board: Board, side: Side): Boolean {
        val k = board.kingSquare(side)
        if (k < 0) return false
        return isAttacked(board, k % Board.WIDTH, k / Board.WIDTH, side.other)
    }

    /** 합법수(한수쉼 제외). */
    fun legalMoves(board: Board, side: Side): List<Move> {
        val out = ArrayList<Move>(64)
        for ((idx, _) in board.pieces(side)) {
            val x = idx % Board.WIDTH
            val y = idx / Board.WIDTH
            for (m in movesFor(board, x, y)) {
                val after = board.moved(m)
                val k = after.kingSquare(side)
                if (k < 0) continue
                if (!isAttacked(after, k % Board.WIDTH, k / Board.WIDTH, side.other)) out.add(m)
            }
        }
        return out
    }

    fun hasLegalMove(board: Board, side: Side): Boolean {
        for ((idx, _) in board.pieces(side)) {
            val x = idx % Board.WIDTH
            val y = idx / Board.WIDTH
            for (m in movesFor(board, x, y)) {
                val after = board.moved(m)
                val k = after.kingSquare(side)
                if (k < 0) continue
                if (!isAttacked(after, k % Board.WIDTH, k / Board.WIDTH, side.other)) return true
            }
        }
        return false
    }

    /** 두 궁이 같은 세로줄에서 사이에 아무 기물도 없이 마주 보는가(빅장). */
    fun isBikjang(board: Board): Boolean {
        val a = board.kingSquare(Side.CHO)
        val b = board.kingSquare(Side.HAN)
        if (a < 0 || b < 0) return false
        val ax = a % Board.WIDTH
        val ay = a / Board.WIDTH
        val bx = b % Board.WIDTH
        val by = b / Board.WIDTH
        if (ax != bx) return false
        val from = minOf(ay, by) + 1
        val to = maxOf(ay, by) - 1
        for (y in from..to) if (board.at(ax, y) != null) return false
        return true
    }

    fun material(board: Board, side: Side): Int =
        board.pieces(side).sumOf { it.second.kind.score }

    /** 한(漢)은 후공이라 1.5점 덤을 받습니다. */
    fun score(board: Board, side: Side): Double =
        material(board, side) + if (side == Side.HAN) 1.5 else 0.0

    /** 판 위 좌표를 0..89 번호로. */
    fun index(x: Int, y: Int): Int = y * Board.WIDTH + x
    fun xOf(index: Int): Int = index % Board.WIDTH
    fun yOf(index: Int): Int = index / Board.WIDTH
}
