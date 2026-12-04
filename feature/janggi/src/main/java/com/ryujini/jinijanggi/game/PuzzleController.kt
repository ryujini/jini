package com.ryujini.jinijanggi.game

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ryujini.jinijanggi.ui.Haptics
import com.ryujini.jinijanggi.ui.PieceSound
import com.ryujini.jinijanggi.ui.SoundFx
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 사활 문제 한 판의 진행 상태. */
enum class PuzzleState { PLAYING, SOLVED, FAILED }

/**
 * 사활 문제 풀이 진행.
 *
 * 사용자는 초(공격 측)로 두고, 한(수비)이 가장 오래 버티는 응수로 답합니다.
 * 수비의 응수는 장기 규칙 위에서 계산한 것이라(MateSearch) 인터넷 없이도 바로 돌아갑니다.
 */
class PuzzleController(context: Context) {

    private val app: Context = context.applicationContext
    private val prefs: SharedPreferences = app.getSharedPreferences("jini_janggi", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** 이미 푼 문제. */
    var solvedIds by mutableStateOf(loadSolved())
        private set

    var puzzle by mutableStateOf<Puzzle?>(null)
        private set
    var board by mutableStateOf(Board.EMPTY)
        private set
    var turn by mutableStateOf(Side.CHO)
        private set
    var selected by mutableStateOf<Int?>(null)
        private set
    var legalTargets by mutableStateOf<List<Move>>(emptyList())
        private set
    var lastMove by mutableStateOf<Move?>(null)
        private set
    var state by mutableStateOf(PuzzleState.PLAYING)
        private set
    var hint by mutableStateOf<Move?>(null)
        private set
    var notice by mutableStateOf("")
        private set
    var thinking by mutableStateOf(false)
        private set
    var checkSide by mutableStateOf<Side?>(null)
        private set

    /** 둔 반수(양쪽 합쳐). */
    var pliesUsed by mutableStateOf(0)
        private set

    /** 화면이 진동을 울릴 자리 — 대국 화면과 같은 종류를 그대로 넘깁니다. */
    var haptic: ((Haptics.Kind) -> Unit)? = null

    /** 착수음 설정 — 설정에서 고른 소리 그대로(없으면 기본). */
    var soundOn: Boolean = true
    var pieceSound: PieceSound = PieceSound.DEFAULT

    private fun pickSound() {
        SoundFx.pick(soundOn, pieceSound)
        haptic?.invoke(Haptics.Kind.PICK)
    }

    private fun moveSound(capture: Boolean) {
        SoundFx.move(soundOn, capture, pieceSound)
        haptic?.invoke(if (capture) Haptics.Kind.CAPTURE else Haptics.Kind.MOVE)
    }

    private var generation = 0

    val attacker: Side get() = puzzle?.attacker ?: Side.CHO
    val defender: Side get() = puzzle?.defender ?: Side.HAN

    /** 공격(사용자)이 쓸 수 있는 수. */
    val allowedAttackerMoves: Int get() = ((puzzle?.plies ?: 1) + 1) / 2

    val attackerMovesUsed: Int get() = (pliesUsed + 1) / 2

    val isMyTurn: Boolean
        get() = state == PuzzleState.PLAYING && !thinking && turn == attacker

    fun isSolved(p: Puzzle): Boolean = solvedIds.contains(p.id)

    fun start(p: Puzzle) {
        generation++
        puzzle = p
        board = p.board()
        turn = p.attacker
        selected = null
        legalTargets = emptyList()
        lastMove = null
        state = PuzzleState.PLAYING
        hint = null
        notice = ""
        thinking = false
        checkSide = null
        pliesUsed = 0
    }

    fun reset() {
        puzzle?.let { start(it) }
    }

    fun onSquare(index: Int) {
        if (!isMyTurn) return
        val x = Rules.xOf(index)
        val y = Rules.yOf(index)
        val piece = board.at(x, y)
        val chosen = selected
        if (chosen != null) {
            val target = legalTargets.firstOrNull { it.tx == x && it.ty == y }
            if (target != null) {
                playUserMove(target)
                return
            }
        }
        if (piece != null && piece.side == attacker) {
            if (chosen == index) {
                selected = null
                legalTargets = emptyList()
                return
            }
            selected = index
            legalTargets = Rules.legalMoves(board, attacker).filter { it.fx == x && it.fy == y }
            hint = null
            notice = ""
            pickSound()
        } else {
            selected = null
            legalTargets = emptyList()
        }
    }

    private fun playUserMove(m: Move) {
        val p = puzzle ?: return
        val captured = board.at(m.tx, m.ty) != null
        board = board.moved(m)
        lastMove = m
        selected = null
        legalTargets = emptyList()
        hint = null
        notice = ""
        pliesUsed += 1
        turn = defender
        moveSound(captured)
        if (finishIfMate()) return
        if (attackerMovesUsed >= allowedAttackerMoves) {
            fail("수 제한(${allowedAttackerMoves}수)을 넘겼습니다. 다시 풀어 보세요.")
            return
        }
        defenderMove(p)
    }

    private fun defenderMove(p: Puzzle) {
        val gen = generation
        val snapshot = board
        thinking = true
        scope.launch {
            // 사람이 잠깐 생각하는 것처럼 뜸을 들입니다.
            delay(380)
            val remaining = (p.plies - pliesUsed).coerceAtLeast(1)
            val reply = withContext(Dispatchers.Default) {
                MateSearch.toughestDefense(snapshot, p.defender, remaining)
            }
            if (gen != generation) return@launch
            thinking = false
            if (reply == null) {
                // 둘 곳이 없으면(장군이면 외통수, 아니면 무승부) 공격 측 승리로 봅니다.
                if (Rules.inCheck(snapshot, p.defender)) solve() else fail("상대가 둘 곳이 없어 무승부입니다. 다시 풀어 보세요.")
                return@launch
            }
            board = snapshot.moved(reply)
            lastMove = reply
            pliesUsed += 1
            turn = p.attacker
            moveSound(snapshot.at(reply.tx, reply.ty) != null)
            checkSide = if (Rules.inCheck(board, attacker)) attacker else null
            if (MateSearch.isMate(board, attacker)) {
                fail("내 궁이 잡혔습니다. 다시 풀어 보세요.")
                return@launch
            }
            if (attackerMovesUsed >= allowedAttackerMoves) {
                fail("수 제한(${allowedAttackerMoves}수) 안에 외통수를 만들지 못했습니다.")
            }
        }
    }

    private fun finishIfMate(): Boolean {
        if (MateSearch.isMate(board, defender)) {
            solve()
            return true
        }
        checkSide = if (Rules.inCheck(board, defender)) defender else null
        return false
    }

    private fun solve() {
        val p = puzzle ?: return
        state = PuzzleState.SOLVED
        checkSide = if (Rules.inCheck(board, defender)) defender else null
        notice = "${attackerMovesUsed}수 만에 외통수! 정답입니다."
        if (!solvedIds.contains(p.id)) {
            solvedIds = solvedIds + p.id
            prefs.edit().putStringSet(KEY_SOLVED, solvedIds).apply()
        }
    }

    private fun fail(message: String) {
        state = PuzzleState.FAILED
        notice = message
    }

    /** 정답 첫 수를 알려 줍니다(남은 수 안에 외통수가 있는 경우만). */
    fun showHint() {
        val p = puzzle ?: return
        if (!isMyTurn) return
        val gen = generation
        val snapshot = board
        val remaining = p.plies - pliesUsed
        notice = "정답 수를 찾는 중…"
        scope.launch {
            val move = withContext(Dispatchers.Default) {
                MateSearch.firstWinningMove(snapshot, attacker, remaining)
            }
            if (gen != generation) return@launch
            hint = move
            notice = if (move == null) {
                "지금 자리에서는 외통수가 없습니다. 다시 풀어 보세요."
            } else {
                "힌트: " + describe(move, snapshot)
            }
        }
    }

    fun describe(m: Move, on: Board): String {
        if (m.isPass) return "한수쉼"
        val piece = on.at(m.fx, m.fy)
        val name = piece?.kind?.korean ?: "기물"
        val from = "" + ('a' + m.fx) + (m.fy + 1)
        val to = "" + ('a' + m.tx) + (m.ty + 1)
        return "$name $from→$to"
    }

    fun close() {
        generation++
        scope.cancel()
    }

    private fun loadSolved(): Set<String> =
        runCatching { prefs.getStringSet(KEY_SOLVED, emptySet()) ?: emptySet() }
            .getOrDefault(emptySet())

    companion object {
        private const val KEY_SOLVED = "puzzleSolved"
    }
}
