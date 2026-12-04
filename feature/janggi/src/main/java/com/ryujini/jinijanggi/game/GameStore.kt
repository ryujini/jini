package com.ryujini.jinijanggi.game

/**
 * 진행 중인 대국을 SharedPreferences 에 글자로 담고 다시 꺼내는 곳.
 *
 * 판과 수순을 알고 있으면 나머지(먹은 기물, 무르기 기록)는 다시 계산할 수 있습니다.
 * 그래서 저장은 "지금 판" + "처음부터 둔 수 목록" 두 가지만 담고,
 * 읽을 때 수순을 처음부터 다시 두어 무르기 기록까지 그대로 되살립니다.
 *
 * 이 파일은 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 검증합니다.
 */

/** 무르기를 위해 남겨 두는 한 수 전의 상태. */
class StoredSnapshot(
    val board: Board,
    val turn: Side,
    val lastMove: Move?,
    val passStreak: Int,
    val choCaptured: List<Kind>,
    val hanCaptured: List<Kind>
)

/** SharedPreferences 에서 읽어 온 대국 한 판. */
class StoredGame(
    val board: Board,
    val turn: Side,
    val mySide: Side,
    val myCharim: Charim,
    val aiCharim: Charim,
    val levelGrade: String,
    val lastMove: Move?,
    val passStreak: Int,
    val choCaptured: List<Kind>,
    val hanCaptured: List<Kind>,
    val history: List<StoredSnapshot>,
    val moves: List<Move>,
    val timeControlId: String = TimeControl.DEFAULT.id,
    val choClock: PlayerClock? = null,
    val hanClock: PlayerClock? = null,
    /**
     * 저장된 시계 값을 찍은 시각(epoch ms). 앱을 닫아 둔 동안 흐른 시간을 여기서 계산합니다.
     * 0 이면 예전 저장(시각 없음)이라 흐른 시간을 셈하지 않습니다.
     */
    val clockAnchorAt: Long = 0L,
    /** 이 판의 고유 번호 — 복기 이력에 같은 판이 두 번 쌓이지 않는 표식. 예전 저장은 0. */
    val gameId: Long = 0L
)

object GameStore {

    private const val HEADER = "JINI1"

    /* ---------------- 판 <-> 글자 ---------------- */

    fun encodeBoard(board: Board): String {
        val sb = StringBuilder(Board.SQUARES * 2)
        for (y in 0 until Board.HEIGHT) for (x in 0 until Board.WIDTH) {
            val p = board.at(x, y)
            if (p == null) {
                sb.append("--")
            } else {
                sb.append(if (p.side == Side.CHO) 'c' else 'h').append(p.kind.fen)
            }
        }
        return sb.toString()
    }

    fun decodeBoard(text: String): Board? {
        if (text.length != Board.SQUARES * 2) return null
        val cells = ArrayList<Piece?>(Board.SQUARES)
        var i = 0
        while (i < text.length) {
            val s = text[i]
            val k = text[i + 1]
            i += 2
            if (s == '-') {
                cells.add(null)
                continue
            }
            val side = when (s) {
                'c', 'C' -> Side.CHO
                'h', 'H' -> Side.HAN
                else -> return null
            }
            val kind = Kind.values().firstOrNull { it.fen == k } ?: return null
            cells.add(Piece(side, kind))
        }
        return Board.from(cells)
    }

    /* ---------------- 대국 한 판 <-> 글자 ---------------- */

    fun encode(
        board: Board,
        turn: Side,
        mySide: Side,
        myCharim: Charim,
        aiCharim: Charim,
        levelGrade: String,
        lastMove: Move?,
        passStreak: Int,
        choCaptured: List<Kind>,
        hanCaptured: List<Kind>,
        moves: List<Move>,
        timeControlId: String = TimeControl.DEFAULT.id,
        choClock: PlayerClock? = null,
        hanClock: PlayerClock? = null,
        clockAnchorAt: Long = 0L,
        gameId: Long = 0L
    ): String = buildString {
        append(HEADER).append('\n')
        append("mySide=").append(mySide.name).append('\n')
        append("myCharim=").append(myCharim.name).append('\n')
        append("aiCharim=").append(aiCharim.name).append('\n')
        append("level=").append(levelGrade).append('\n')
        append("turn=").append(turn.name).append('\n')
        append("board=").append(encodeBoard(board)).append('\n')
        append("last=").append(lastMove?.uci() ?: "-").append('\n')
        append("pass=").append(passStreak).append('\n')
        append("choCap=").append(kindsToText(choCaptured)).append('\n')
        append("hanCap=").append(kindsToText(hanCaptured)).append('\n')
        append("time=").append(timeControlId).append('\n')
        append("choClock=").append(clockToText(choClock)).append('\n')
        append("hanClock=").append(clockToText(hanClock)).append('\n')
        append("clockAt=").append(clockAnchorAt).append('\n')
        append("gameId=").append(gameId).append('\n')
        append("moves=").append(moves.joinToString(",") { it.uci() })
    }

    fun decode(text: String?): StoredGame? {
        if (text.isNullOrBlank() || !text.startsWith(HEADER)) return null
        val map = HashMap<String, String>()
        for (line in text.split('\n')) {
            val at = line.indexOf('=')
            if (at <= 0) continue
            map[line.substring(0, at)] = line.substring(at + 1)
        }

        val mySide = runCatching { Side.valueOf(map["mySide"] ?: "") }.getOrNull() ?: return null
        val turn = runCatching { Side.valueOf(map["turn"] ?: "") }.getOrNull() ?: return null
        val myCharim = runCatching { Charim.valueOf(map["myCharim"] ?: "") }.getOrNull()
            ?: Charim.MA_SANG_SANG_MA
        val aiCharim = runCatching { Charim.valueOf(map["aiCharim"] ?: "") }.getOrNull()
            ?: Charim.MA_SANG_SANG_MA
        val levelGrade = map["level"] ?: Level.ALL[6].grade
        val board = decodeBoard(map["board"] ?: "") ?: return null
        val lastMove = map["last"]?.takeIf { it != "-" }?.let { parseUciMove(it) }
        val passStreak = map["pass"]?.toIntOrNull() ?: 0
        val choCaptured = textToKinds(map["choCap"] ?: "")
        val hanCaptured = textToKinds(map["hanCap"] ?: "")
        val moves = (map["moves"] ?: "").split(',')
            .filter { it.isNotBlank() }
            .mapNotNull { parseUciMove(it) }

        val replay = replay(myCharim, aiCharim, moves)
        val history = if (replay != null && Fen.of(replay.board, replay.turn) == Fen.of(board, turn)) {
            replay.history
        } else {
            emptyList()
        }

        return StoredGame(
            board = board,
            turn = turn,
            mySide = mySide,
            myCharim = myCharim,
            aiCharim = aiCharim,
            levelGrade = levelGrade,
            lastMove = lastMove,
            passStreak = passStreak,
            choCaptured = choCaptured,
            hanCaptured = hanCaptured,
            history = history,
            moves = moves,
            timeControlId = map["time"] ?: TimeControl.DEFAULT.id,
            choClock = textToClock(map["choClock"]),
            hanClock = textToClock(map["hanClock"]),
            clockAnchorAt = map["clockAt"]?.toLongOrNull() ?: 0L,
            gameId = map["gameId"]?.toLongOrNull() ?: 0L
        )
    }

    /* ---------------- 수순 되짚기 ---------------- */

    private class Replay(
        val board: Board,
        val turn: Side,
        val history: List<StoredSnapshot>
    )

    /**
     * 처음 판에서부터 수를 다시 두어 봅니다.
     * GameController 의 수 두기 순서와 같게 맞춰 두어야 무르기 기록이 정확해집니다.
     */
    private fun replay(myCharim: Charim, aiCharim: Charim, moves: List<Move>): Replay? {
        var board = Board.initial(myCharim, aiCharim)
        var turn = Side.CHO
        var lastMove: Move? = null
        var passStreak = 0
        var choCaptured: List<Kind> = emptyList()
        var hanCaptured: List<Kind> = emptyList()
        val history = ArrayList<StoredSnapshot>(moves.size)

        for (m in moves) {
            history.add(StoredSnapshot(board, turn, lastMove, passStreak, choCaptured, hanCaptured))
            val mover = board.at(m.fx, m.fy) ?: return null
            if (m.isPass) {
                lastMove = m
                passStreak += 1
            } else {
                val victim = board.at(m.tx, m.ty)
                board = board.moved(m)
                if (victim != null) {
                    if (mover.side == Side.CHO) choCaptured = choCaptured + victim.kind
                    else hanCaptured = hanCaptured + victim.kind
                }
                lastMove = m
                passStreak = 0
            }
            turn = turn.other
        }
        return Replay(board, turn, history)
    }

    /* ---------------- 도우미 ---------------- */

    private fun kindsToText(kinds: List<Kind>): String =
        kinds.joinToString("") { it.fen.toString() }

    private fun textToKinds(text: String): List<Kind> =
        text.mapNotNull { c -> Kind.values().firstOrNull { it.fen == c } }

    private fun clockToText(c: PlayerClock?): String =
        if (c == null) "-" else "${c.mainMs},${c.byoyomiLeft},${c.byoyomiMs},${if (c.inByoyomi) 1 else 0}"

    private fun textToClock(text: String?): PlayerClock? {
        if (text.isNullOrBlank() || text == "-") return null
        val f = text.split(',')
        if (f.size < 4) return null
        return PlayerClock(
            mainMs = f[0].toLongOrNull() ?: return null,
            byoyomiLeft = f[1].toIntOrNull() ?: 0,
            byoyomiMs = f[2].toLongOrNull() ?: 0L,
            inByoyomi = f[3] == "1"
        )
    }
}
