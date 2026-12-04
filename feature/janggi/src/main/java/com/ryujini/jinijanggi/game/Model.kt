package com.ryujini.jinijanggi.game

/** 진영. 초(楚)가 선공이고 엔진에서는 백(white)입니다. */
enum class Side(val cho: Boolean, val label: String) {
    CHO(true, "초"),
    HAN(false, "한");

    val other: Side get() = if (this == CHO) HAN else CHO
    val korean: String get() = if (this == CHO) "초" else "한"
    val fenSide: String get() = if (this == CHO) "w" else "b"
}

/** 기물 종류. 점수는 한국 장기 공식 점수(차13·포7·마5·상3·사3·졸병2)입니다. */
enum class Kind(val fen: Char, val score: Int) {
    GENERAL('k', 0),
    CHARIOT('r', 13),
    CANNON('c', 7),
    HORSE('n', 5),
    ELEPHANT('b', 3),
    ADVISOR('a', 3),
    SOLDIER('p', 2);

    /** 장기알에 새기는 한자. 궁과 졸/병은 진영에 따라 다릅니다. */
    fun hanja(side: Side): String = when (this) {
        GENERAL -> if (side == Side.CHO) "楚" else "漢"
        CHARIOT -> "車"
        CANNON -> "包"
        HORSE -> "馬"
        ELEPHANT -> "象"
        ADVISOR -> "士"
        SOLDIER -> if (side == Side.CHO) "卒" else "兵"
    }

    val korean: String
        get() = when (this) {
            GENERAL -> "궁"
            CHARIOT -> "차"
            CANNON -> "포"
            HORSE -> "마"
            ELEPHANT -> "상"
            ADVISOR -> "사"
            SOLDIER -> "졸"
        }
}

data class Piece(val side: Side, val kind: Kind)

/**
 * 상차림. 이름은 왼쪽부터 b·c·g·h 네 자리에 놓이는 기물을 그대로 읽은 것입니다.
 * (예: 마상상마 = b마, c상, g상, h마 → 양쪽 상이 안쪽 = 안상)
 */
enum class Charim(
    val label: String,
    val note: String,
    val x1: Kind,
    val x2: Kind,
    val x6: Kind,
    val x7: Kind
) {
    MA_SANG_MA_SANG("마상마상", "왼마상", Kind.HORSE, Kind.ELEPHANT, Kind.HORSE, Kind.ELEPHANT),
    SANG_MA_SANG_MA("상마상마", "왼상마", Kind.ELEPHANT, Kind.HORSE, Kind.ELEPHANT, Kind.HORSE),
    MA_SANG_SANG_MA("마상상마", "안상", Kind.HORSE, Kind.ELEPHANT, Kind.ELEPHANT, Kind.HORSE),
    SANG_MA_MA_SANG("상마마상", "바깥상", Kind.ELEPHANT, Kind.HORSE, Kind.HORSE, Kind.ELEPHANT);

    fun at(x: Int): Kind? = when (x) {
        1 -> x1
        2 -> x2
        6 -> x6
        7 -> x7
        else -> null
    }
}

/** 한 수. 한수쉼(패스)은 출발과 도착이 같은 칸입니다. */
data class Move(val fx: Int, val fy: Int, val tx: Int, val ty: Int) {
    val isPass: Boolean get() = fx == tx && fy == ty

    /** UCI 표기: b1c3, 그리고 한수쉼은 제자리(e2e2). */
    fun uci(): String = "" + ('a' + fx) + (fy + 1) + ('a' + tx) + (ty + 1)

    companion object {
        fun pass(x: Int, y: Int) = Move(x, y, x, y)
    }
}

/** 9(가로) × 10(세로) 장기판. x는 왼쪽부터 0..8, y는 아래(초 진영)부터 0..9. */
class Board private constructor(val cells: List<Piece?>) {

    fun at(x: Int, y: Int): Piece? =
        if (x in 0 until WIDTH && y in 0 until HEIGHT) cells[y * WIDTH + x] else null

    fun moved(m: Move): Board {
        if (m.isPass) return this
        val next = cells.toMutableList()
        val p = next[m.fy * WIDTH + m.fx] ?: return this
        next[m.ty * WIDTH + m.tx] = p
        next[m.fy * WIDTH + m.fx] = null
        return Board(next)
    }

    fun kingSquare(side: Side): Int {
        for (y in 0 until HEIGHT) for (x in 0 until WIDTH) {
            val p = cells[y * WIDTH + x]
            if (p != null && p.side == side && p.kind == Kind.GENERAL) return y * WIDTH + x
        }
        return -1
    }

    fun pieces(side: Side): List<Pair<Int, Piece>> {
        val out = ArrayList<Pair<Int, Piece>>(20)
        for (i in cells.indices) {
            val p = cells[i] ?: continue
            if (p.side == side) out.add(i to p)
        }
        return out
    }

    companion object {
        const val WIDTH = 9
        const val HEIGHT = 10
        const val SQUARES = WIDTH * HEIGHT

        val EMPTY = Board(List(SQUARES) { null })

        /** 이미 만들어 둔 90칸 목록으로 판을 되살립니다(저장된 대국 불러오기). */
        fun from(cells: List<Piece?>): Board {
            require(cells.size == SQUARES) { "판은 ${SQUARES}칸이어야 합니다: ${cells.size}" }
            return Board(cells.toList())
        }

        fun build(setup: (Int, Int) -> Piece?): Board {
            val cells = ArrayList<Piece?>(SQUARES)
            for (y in 0 until HEIGHT) for (x in 0 until WIDTH) cells.add(setup(x, y))
            return Board(cells)
        }

        /** 차림 두 개로 시작 판을 만듭니다. */
        fun initial(cho: Charim, han: Charim): Board = build { x, y ->
            when (y) {
                0 -> choRank(cho, x, Side.CHO)
                9 -> choRank(han, x, Side.HAN)
                1 -> if (x == 4) Piece(Side.CHO, Kind.GENERAL) else null
                8 -> if (x == 4) Piece(Side.HAN, Kind.GENERAL) else null
                2 -> if (x == 1 || x == 7) Piece(Side.CHO, Kind.CANNON) else null
                7 -> if (x == 1 || x == 7) Piece(Side.HAN, Kind.CANNON) else null
                3 -> if (x % 2 == 0) Piece(Side.CHO, Kind.SOLDIER) else null
                6 -> if (x % 2 == 0) Piece(Side.HAN, Kind.SOLDIER) else null
                else -> null
            }
        }

        private fun choRank(charim: Charim, x: Int, side: Side): Piece? = when (x) {
            0, 8 -> Piece(side, Kind.CHARIOT)
            3, 5 -> Piece(side, Kind.ADVISOR)
            4 -> null
            else -> charim.at(x)?.let { Piece(side, it) }
        }
    }
}

/** 판을 UCI/Fairy-Stockfish 가 읽는 FEN 으로 바꿉니다. */
object Fen {
    fun of(board: Board, turn: Side): String {
        val sb = StringBuilder()
        for (y in Board.HEIGHT - 1 downTo 0) {
            var empty = 0
            for (x in 0 until Board.WIDTH) {
                val p = board.at(x, y)
                if (p == null) {
                    empty++
                } else {
                    if (empty > 0) {
                        sb.append(empty)
                        empty = 0
                    }
                    val c = p.kind.fen
                    sb.append(if (p.side == Side.CHO) c.uppercaseChar() else c)
                }
            }
            if (empty > 0) sb.append(empty)
            if (y > 0) sb.append('/')
        }
        sb.append(' ').append(turn.fenSide).append(" - - 0 1")
        return sb.toString()
    }
}

/**
 * UCI 수 표기("b3c3", "a10a9", 한수쉼 "e2e2")를 판 위 수로 바꿉니다.
 * 10번 줄은 두 글자라서 글자 위치를 고정하면 안 됩니다.
 */
fun parseUciMove(text: String): Move? {
    val s = text.trim()
    if (s.isEmpty() || s == "0000" || s == "resign" || s == "(none)") return Move.pass(0, 0)
    val first = parseSquare(s, 0) ?: return null
    val second = parseSquare(s, first.second) ?: return null
    if (second.second != s.length) return null
    val fx = first.first.first
    val fy = first.first.second
    val tx = second.first.first
    val ty = second.first.second
    if (fx !in 0 until Board.WIDTH || tx !in 0 until Board.WIDTH) return null
    if (fy !in 0 until Board.HEIGHT || ty !in 0 until Board.HEIGHT) return null
    return Move(fx, fy, tx, ty)
}

/** s[start] 부터 한 칸(예: "b3", "a10")을 읽고, 그 좌표와 다음 위치를 돌려줍니다. */
private fun parseSquare(s: String, start: Int): Pair<Pair<Int, Int>, Int>? {
    if (start + 1 >= s.length) return null
    val file = s[start] - 'a'
    var i = start + 1
    var rank = 0
    var digits = 0
    while (i < s.length && s[i].isDigit() && digits < 2) {
        rank = rank * 10 + (s[i] - '0')
        i++
        digits++
    }
    if (digits == 0) return null
    return Pair(Pair(file, rank - 1), i)
}
