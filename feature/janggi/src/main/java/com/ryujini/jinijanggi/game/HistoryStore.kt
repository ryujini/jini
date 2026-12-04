package com.ryujini.jinijanggi.game

/**
 * 끝난 대국의 기보(대국이력).
 *
 * 대국이 끝날 때마다 날짜·진영·상대 급수·결과·총 수순·전체 수순을 한 줄로 담아
 * SharedPreferences 에 쌓아 둡니다. 홈 화면의 '대국이력'에서 목록을 보고,
 * 한 판을 골라 처음부터 한 수씩 되짚어 볼 수 있습니다.
 *
 * 이 파일은 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 검증합니다.
 */
data class GameRecord(
    val id: Long,
    val timeMs: Long,
    val mySide: Side,
    val levelLabel: String,
    val outcome: Outcome,
    val title: String,
    val myCharim: Charim,
    val aiCharim: Charim,
    val moves: List<Move>,
    /**
     * 이 기록이 나온 판의 고유 번호(대국을 시작할 때 하나 정해 끝까지 유지).
     * 같은 판이 이력에 두 번 쌓이지 않게 견주는 표식입니다. 예전 기록은 0 입니다.
     */
    val gameId: Long = 0L
) {
    val moveCount: Int get() = moves.size

    val outcomeLabel: String
        get() = when (outcome) {
            Outcome.WIN -> "승"
            Outcome.LOSE -> "패"
            Outcome.DRAW -> "무"
        }
}

/** 복기 화면에 넘길 한 장면. */
data class ReplayFrame(
    val board: Board,
    val lastMove: Move?,
    val turn: Side
)

object HistoryStore {

    private const val HEADER = "JINIH1"
    private const val MAX_RECORDS = 100

    /* ---------------- 목록 <-> 글자 ---------------- */

    fun encode(records: List<GameRecord>): String = buildString {
        append(HEADER).append('\n')
        for (r in records.take(MAX_RECORDS)) {
            append(r.id).append('|')
                .append(r.timeMs).append('|')
                .append(r.mySide.name).append('|')
                .append(sanitize(r.levelLabel)).append('|')
                .append(r.outcome.name).append('|')
                .append(sanitize(r.title)).append('|')
                .append(r.myCharim.name).append('|')
                .append(r.aiCharim.name).append('|')
                .append(r.moves.joinToString(",") { it.uci() }).append('|')
                // 판 고유 번호는 맨 뒤에 붙입니다 — 예전 기록(칸 9개)도 그대로 읽히게.
                .append(r.gameId)
                .append('\n')
        }
    }

    fun decode(text: String?): List<GameRecord> {
        if (text.isNullOrBlank() || !text.startsWith(HEADER)) return emptyList()
        val out = ArrayList<GameRecord>()
        for (line in text.split('\n')) {
            if (line.isBlank() || line == HEADER) continue
            val f = line.split('|')
            if (f.size < 9) continue
            val id = f[0].toLongOrNull() ?: continue
            val timeMs = f[1].toLongOrNull() ?: id
            val mySide = runCatching { Side.valueOf(f[2]) }.getOrNull() ?: continue
            val level = f[3]
            val outcome = runCatching { Outcome.valueOf(f[4]) }.getOrNull() ?: continue
            val title = f[5]
            val myCharim = runCatching { Charim.valueOf(f[6]) }.getOrNull() ?: Charim.MA_SANG_SANG_MA
            val aiCharim = runCatching { Charim.valueOf(f[7]) }.getOrNull() ?: Charim.MA_SANG_SANG_MA
            val moves = f[8].split(',').filter { it.isNotBlank() }.mapNotNull { parseUciMove(it) }
            val gameId = f.getOrNull(9)?.toLongOrNull() ?: 0L
            out.add(
                GameRecord(
                    id = id,
                    timeMs = timeMs,
                    mySide = mySide,
                    levelLabel = level,
                    outcome = outcome,
                    title = title,
                    myCharim = myCharim,
                    aiCharim = aiCharim,
                    moves = moves,
                    gameId = gameId
                )
            )
        }
        return out.sortedByDescending { it.timeMs }
    }

    /** 새 기록을 맨 앞에 넣고 최근 100판만 남깁니다. */
    fun prepend(record: GameRecord, existing: List<GameRecord>): List<GameRecord> =
        (listOf(record) + existing).take(MAX_RECORDS)

    /**
     * 같은 판(gameId)이 이미 이력에 있는가.
     * 예전 기록처럼 판 번호가 없는(0) 것은 견주지 않습니다.
     */
    fun hasGame(records: List<GameRecord>, gameId: Long): Boolean =
        gameId != 0L && records.any { it.gameId == gameId }

    /* ---------------- 복기 장면 만들기 ---------------- */

    /**
     * 처음 판부터 한 수씩 두어 장면 목록을 만듭니다.
     * 0번 장면은 시작 판, n번 장면은 n수를 둔 뒤의 판입니다.
     */
    fun frames(record: GameRecord): List<ReplayFrame> {
        val frames = ArrayList<ReplayFrame>(record.moves.size + 1)
        var board = Board.initial(record.myCharim, record.aiCharim)
        var turn = Side.CHO
        frames.add(ReplayFrame(board, null, turn))
        for (m in record.moves) {
            board = if (m.isPass) board else board.moved(m)
            turn = turn.other
            frames.add(ReplayFrame(board, m, turn))
        }
        return frames
    }

    private fun sanitize(text: String): String =
        text.replace('|', '/').replace('\n', ' ')
}
