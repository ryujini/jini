package com.ryujini.jinijanggi.game

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ryujini.jinijanggi.engine.FallbackAi
import com.ryujini.jinijanggi.engine.UciEngine
import com.ryujini.jinijanggi.net.NetworkPolicy
import com.ryujini.jinijanggi.ui.AppThemeMode
import com.ryujini.jinijanggi.ui.BoardStyle
import com.ryujini.jinijanggi.ui.Haptics
import com.ryujini.jinijanggi.ui.MusicPlayer
import com.ryujini.jinijanggi.ui.PieceSound
import com.ryujini.jinijanggi.ui.PieceStyle
import com.ryujini.jinijanggi.ui.SoundFx
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.random.Random

/** 화면이 그릴 수 있게 넘겨주는 "지금 움직이는 알". */
data class ActiveAnimation(
    val id: Int,
    val move: Move,
    val piece: Piece,
    val captured: Piece?
)

/**
 * 대국 한 판의 상태와 진행을 모두 들고 있는 곳.
 * 화면(Compose)은 이 객체의 상태만 읽고, 사용자의 입력은 여기의 함수로 들어옵니다.
 */
class GameController(context: Context) {

    private val app: Context = context.applicationContext
    private val prefs: SharedPreferences = app.getSharedPreferences("jini_janggi", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /* ---------- 새 대국 설정 ---------- */

    var mySide by mutableStateOf(Side.CHO)
        private set
    var myCharim by mutableStateOf(Charim.MA_SANG_SANG_MA)
        private set
    var aiCharim by mutableStateOf(Charim.MA_SANG_SANG_MA)
        private set
    var level by mutableStateOf(Level.DEFAULT)
        private set
    var soundOn by mutableStateOf(true)
        private set
    var timeControl by mutableStateOf(TimeControl.DEFAULT)
        private set

    /* ---------- 보기 설정(테마·착수음·배경음악) ---------- */

    /** 화면 테마 — 다크모드 · 일반모드 · 클래식모드. */
    var theme by mutableStateOf(AppThemeMode.DEFAULT)
        private set
    var boardStyle by mutableStateOf(BoardStyle.PRESSED_WOOD)
        private set
    var pieceStyle by mutableStateOf(PieceStyle.IVORY_3D)
        private set
    /** 착수음 — 돌 소리(기본) · 나무 소리. */
    var pieceSound by mutableStateOf(PieceSound.STONE)
        private set
    var bgm by mutableStateOf(MusicPlayer.Track.NONE)
        private set

    /** 크리스마스 이브·크리스마스(12/24~25)에 캐럴을 틀지 — 설정의 🎄 스위치(기본 켜짐). */
    var christmasCarol by mutableStateOf(true)
        private set

    /**
     * 배경 효과(날씨) — 자동(랜덤)·없음·눈·비·벚꽃·나뭇잎.
     * 자동이면 예전처럼 가끔 찾아오고, 나머지를 고르면 대국 내내 그 효과가 이어집니다.
     */
    var weatherChoice by mutableStateOf(WeatherChoice.AUTO)
        private set

    /**
     * 설정 › **외부 인터넷 연결 허용** (기본 켜짐).
     *
     * 끄면 자동 업데이트 확인·APK 내려받기·AdMob 광고 요청을 모두 멈추고, 대국·복기·사활·
     * 사진첩 같은 로컬 기능만 씁니다. 값은 [NetworkPolicy] 가 들고 있어 화면 밖(서비스·광고)도
     * 같은 값을 봅니다.
     */
    val internetAllowed: Boolean get() = NetworkPolicy.isAllowed()

    /** 이 스위치가 바뀌었을 때 앱이 할 정리(진행 중인 내려받기 취소 등) — MainActivity 가 연결합니다. */
    var onInternetAllowedChanged: ((Boolean) -> Unit)? = null

    fun setInternetAllowed(on: Boolean) {
        if (NetworkPolicy.isAllowed() == on) return
        NetworkPolicy.set(app, on)
        runCatching { onInternetAllowedChanged?.invoke(on) }
    }

    fun selectSide(side: Side) {
        mySide = side
        save()
    }

    fun selectMyCharim(c: Charim) {
        myCharim = c
        save()
    }

    fun selectAiCharim(c: Charim) {
        aiCharim = c
        save()
    }

    fun selectLevel(l: Level) {
        // 급수를 직접 고르면 자동 급수는 꺼집니다.
        autoMode = false
        level = l
        save()
    }

    fun selectTimeControl(tc: TimeControl) {
        timeControl = tc
        save()
    }

    fun setSoundEnabled(on: Boolean) {
        soundOn = on
        save()
    }

    fun selectTheme(t: AppThemeMode) {
        theme = t
        save()
    }

    fun selectBoardStyle(s: BoardStyle) {
        boardStyle = s
        save()
    }

    fun selectPieceSound(s: PieceSound) {
        pieceSound = s
        save()
    }

    fun selectPieceStyle(s: PieceStyle) {
        pieceStyle = s
        save()
    }

    fun selectBgm(track: MusicPlayer.Track) {
        bgm = track
        save()
        MusicPlayer.select(track)
    }

    /** 🎄 크리스마스 캐럴 스위치 — 지금 바로 반영합니다(끄면 일반 배경음악으로). */
    fun setChristmasCarolEnabled(on: Boolean) {
        christmasCarol = on
        save()
        MusicPlayer.setCarolEnabled(on)
    }

    /** 배경 효과 선택 — 고른 효과는 대국 화면에 바로 나옵니다. */
    fun selectWeatherChoice(choice: WeatherChoice) {
        weatherChoice = choice
        save()
    }

    /* ---------- 자동 급수 ---------- */

    /** 자동 급수를 쓰는 중인가. */
    var autoMode by mutableStateOf(false)
        private set

    /** 최초 1회 정한 시작 급수. 한 번 정하면 잠깁니다(변경 불가). */
    var autoStartGrade by mutableStateOf<String?>(null)
        private set

    /** 지금 자동 급수와 누적 승패. */
    var autoState by mutableStateOf<AutoLevelState?>(null)
        private set

    /** 이번 판에서 승급·강등이 있었는지 결과창에 보여 줄 한 줄. */
    var autoLevelNotice by mutableStateOf("")
        private set

    /** 시작 급수를 이미 정했는가. */
    val autoConfigured: Boolean get() = autoStartGrade != null

    /**
     * 자동 급수가 잠겼는가 — 한 번 정한 시작 급수는 바꿀 수 없습니다.
     * 잠긴 뒤에는 홈의 `AI 급수` 칸을 눌러도 드롭다운이 열리지 않습니다.
     */
    val autoLevelLocked: Boolean get() = autoMode && autoStartGrade != null

    /**
     * 홈·대국 화면에 늘 보여 줄 한 줄: **"자동 5급 (+2)"**.
     * (v1.0.10 에서 숨겼던 점수를 v1.0.11 부터 괄호로 다시 보여 주고, 그 옆에 0 기준 게이지 바를 그립니다.)
     */
    val autoSummary: String
        get() {
            val start = autoStartGrade
            val st = autoState
            return when {
                st != null -> st.summaryWithScore
                start != null -> "자동 $start (0)"
                else -> "자동 · 시작 급수 미설정"
            }
        }

    /** 자동 급수의 지금 점수(-5~+5). 아직 자동 급수가 아니면 null. */
    val autoScore: Int? get() = autoState?.score

    /**
     * '자동'을 골랐을 때 부릅니다.
     * 시작 급수를 아직 정하지 않았으면 false 를 돌려주고, 화면이 시작 급수 입력창을 띄웁니다.
     */
    fun requestAutoLevel(): Boolean {
        val start = autoStartGrade ?: return false
        autoMode = true
        val st = autoState ?: AutoLevelRules.initial(start)
        autoState = st
        level = Level.byGrade(st.grade)
        save()
        return true
    }

    /**
     * 자동 급수의 시작 급수를 **처음 한 번만** 정합니다. 그 뒤로는 아무리 눌러도 바뀌지 않습니다.
     */
    fun lockAutoStartGrade(grade: String) {
        if (autoStartGrade != null) return
        autoStartGrade = grade
        val st = AutoLevelRules.initial(grade)
        autoState = st
        autoMode = true
        level = Level.byGrade(st.grade)
        autoLevelNotice = ""
        save()
    }

    /* ---------- 5승 사진 보상 ---------- */

    /** 보상 사진 진행도(사진 3장 · 한 장당 5구역). */
    var reward by mutableStateOf(RewardRules.INITIAL)
        private set

    /**
     * 이겼을 때 **단독으로 크게** 보여 줄 보상 사진의 모습.
     * 5승째로 사진이 완성되면 다음 사진의 빈 모습이 아니라 방금 완성된 사진(전부 공개)을 보여 줍니다.
     */
    var rewardShow by mutableStateOf<RewardProgress?>(null)
        private set

    /** 한 판 이겨서 보상 칸이 늘었음을 화면에 알리는 신호. */
    var rewardSeq by mutableStateOf(0)
        private set

    /* ---------- 차(車)가 잡힐 때의 임팩트 ---------- */

    /**
     * 차(車)가 잡힐 때마다 하나씩 늘어납니다. 화면이 충격파 임팩트 연출을 띄우는 신호.
     * (v1.0.14 — 예전의 판 쪼개짐 연출을 걷어 내고 충격파·섬광·파편으로 바꿨습니다.)
     */
    var impactSeq by mutableStateOf(0)
        private set

    /**
     * 차(車)가 **잡힌 자리**(판 번호 0..89). -1 이면 아직 없습니다.
     * 화면은 이 자리에서 충격파가 퍼지게 그립니다.
     */
    var impactPos by mutableStateOf(-1)
        private set

    /* ---------- 대국 상태 ---------- */

    var board by mutableStateOf(Board.initial(myCharim, aiCharim))
        private set
    var turn by mutableStateOf(Side.CHO)
        private set
    var selected by mutableStateOf<Int?>(null)
        private set
    var legalTargets by mutableStateOf<List<Move>>(emptyList())
        private set
    var lastMove by mutableStateOf<Move?>(null)
        private set
    var status by mutableStateOf(GameStatus.PLAYING)
        private set
    var thinking by mutableStateOf(false)
        private set
    var hint by mutableStateOf<Move?>(null)
        private set
    var notice by mutableStateOf("")
        private set
    var inGame by mutableStateOf(false)
        private set
    var engineName by mutableStateOf("")
        private set
    var engineFallback by mutableStateOf(false)
        private set
    var passStreak by mutableStateOf(0)
        private set
    var checkSide by mutableStateOf<Side?>(null)
        private set

    /** 장군이 선언될 때마다 하나씩 늘어납니다. 화면이 배너·흔들림을 띄우는 신호. */
    var checkSeq by mutableStateOf(0)
        private set

    /** 진영별로 잡은 기물(잡힌 순서). */
    var choCaptured by mutableStateOf<List<Kind>>(emptyList())
        private set
    var hanCaptured by mutableStateOf<List<Kind>>(emptyList())
        private set

    /* ---------- 대국 시간 ---------- */

    var choClock by mutableStateOf(PlayerClock.fresh(TimeControl.DEFAULT))
        private set
    var hanClock by mutableStateOf(PlayerClock.fresh(TimeControl.DEFAULT))
        private set

    private var clockJob: Job? = null
    private var lastTickSecond = mapOf(Side.CHO to -1, Side.HAN to -1)

    /** 저장된 시계 값을 찍은 시각(epoch ms). 이 시각부터 흐른 시간을 시계에서 깎습니다. */
    private var clockAnchorAt = 0L

    /** AI 가 "희망 없다"는 평가를 연속으로 받은 횟수. */
    private var aiHopelessStreak = 0

    /** 장군 임팩트 연출이 끝나는 시각(epoch ms). 그 전에는 AI 가 다음 수를 두지 않습니다. */
    private var checkImpactUntil = 0L

    /** 내 차례가 된 시각(epoch ms) — 사용자가 한 수에 쓴 시간을 재는 기준입니다. */
    private var userTurnStartedAt = 0L

    /** 사용자가 한 수에 쓴 시간의 평균(ms)과 그 표본 수. */
    private var userPaceAvgMs = 0.0
    private var userPaceSamples = 0

    /* ---------- 대국이력 ---------- */

    var records by mutableStateOf<List<GameRecord>>(emptyList())
        private set

    /**
     * 이번 판의 고유 번호 — 대국을 시작할 때 하나 정해 끝까지 그대로 씁니다.
     * 복기 이력에 같은 판이 두 번 쌓이지 않게 견주는 표식입니다(앱을 다시 켜도 유지).
     */
    private var gameId = 0L

    /** 이미 복기 이력에 남긴 판 번호 — 한 판은 한 번만 남깁니다. */
    private var recordedGameId = 0L

    /** 지금까지 붙인 판 번호 중 가장 큰 값 — 같은 순간에 시작해도 번호가 겹치지 않게. */
    private var lastGameId = 0L

    fun clockOf(side: Side): PlayerClock = if (side == Side.CHO) choClock else hanClock

    /** 내가 잡은 상대 기물 (내 진영이 아닌 쪽 기물). */
    val myCaptured: List<Kind>
        get() = if (mySide == Side.CHO) choCaptured else hanCaptured

    /** 상대(AI)가 잡아 간 내 기물. */
    val aiCaptured: List<Kind>
        get() = if (mySide == Side.CHO) hanCaptured else choCaptured

    /** 화면에 이어하기가 보여야 하는지 — 저장된 진행 중 대국이 있는가. */
    var hasSaved by mutableStateOf(false)
        private set

    /** 알이 미끄러지는 애니메이션을 화면이 시작할 수 있게 알려 주는 신호. */
    var animSeq by mutableStateOf(0)
        private set
    var anim by mutableStateOf<ActiveAnimation?>(null)
        private set

    /** 화면이 진동을 울릴 수 있게 연결해 주는 자리 — 종류별로 손맛을 달리합니다. */
    var haptics: ((Haptics.Kind) -> Unit)? = null

    private fun haptic(kind: Haptics.Kind) {
        runCatching { haptics?.invoke(kind) }
    }

    /** 지금까지 둔 수(양쪽 모두). 전광판의 `42 / 200수` 가 이 값입니다. */
    var moveCount by mutableStateOf(0)
        private set

    private val moves = ArrayList<Move>()

    /** 같은 판면의 반복(연속 장군 금지·3회 동수 무승부)을 세는 곳. */
    private val repetition = RepetitionState()
    private var engine: UciEngine? = null
    private val engineLock = Mutex()
    private var engineAttempted = false
    private var generation = 0
    private var hintToken = 0
    private var recordedGeneration = -1

    init {
        NetworkPolicy.load(app)
        load()
        board = Board.initial(myCharim, aiCharim)
        hasSaved = GameStore.decode(prefs.getString(KEY_SAVED, null)) != null
        records = HistoryStore.decode(prefs.getString(KEY_HISTORY, null))
        val tc = timeControl
        choClock = PlayerClock.fresh(tc)
        hanClock = PlayerClock.fresh(tc)
    }

    val canPass: Boolean
        get() = inGame && !status.over && !thinking && turn == mySide && !Rules.inCheck(board, turn)

    val canHint: Boolean
        get() = inGame && !status.over && !thinking && turn == mySide

    val hintShowing: Boolean get() = hint != null

    /** 지금 두어야 하는 쪽의 남은 시간(무제한이면 null). */
    val activeClock: PlayerClock? get() = if (timeControl.unlimited) null else clockOf(turn)

    /* ---------- 새 대국 ---------- */

    fun startGame() {
        generation++
        recordedGeneration = generation
        gameId = nextGameId()
        recordedGameId = 0L
        moves.clear()
        board = Board.initial(myCharim, aiCharim)
        turn = Side.CHO
        selected = null
        legalTargets = emptyList()
        lastMove = null
        status = GameStatus.PLAYING
        hint = null
        notice = ""
        passStreak = 0
        thinking = false
        inGame = true
        checkSide = null
        checkSeq = 0
        choCaptured = emptyList()
        hanCaptured = emptyList()
        anim = null
        // 이전 판의 차 임팩트 신호가 남아 있으면 대국을 시작하자마자 연출이 터집니다.
        // 새 판에서는 신호(seq)와 자리(pos)를 반드시 함께 처음으로 돌립니다.
        impactSeq = 0
        impactPos = -1
        checkImpactUntil = 0L
        userPaceSamples = 0
        userPaceAvgMs = 0.0
        moveCount = 0
        choClock = PlayerClock.fresh(timeControl)
        hanClock = PlayerClock.fresh(timeControl)
        lastTickSecond = mapOf(Side.CHO to -1, Side.HAN to -1)
        clockAnchorAt = System.currentTimeMillis()
        autoLevelNotice = ""
        repetition.reset(board, turn)
        clearSaved()
        startClock()
        userTurnStartedAt = System.currentTimeMillis()
        scope.launch { getEngine() }
        if (mySide == Side.HAN) aiTurn()
    }

    fun leaveGame() {
        generation++
        inGame = false
        thinking = false
        hint = null
        selected = null
        legalTargets = emptyList()
        anim = null
        stopClock()
        // 저장된 대국은 지우지 않습니다. 홈에서 '이어하기'로 돌아올 수 있습니다.
    }

    /** 저장해 둔 대국을 이어서 둡니다. 성공하면 true. */
    fun resumeGame(): Boolean {
        val g = GameStore.decode(prefs.getString(KEY_SAVED, null)) ?: return false
        generation++
        recordedGeneration = generation
        // 이어 두는 판은 저장할 때 정해 둔 판 번호를 그대로 이어받습니다.
        // (예전 저장에는 번호가 없으므로 이때 하나 정합니다.)
        gameId = if (g.gameId != 0L) g.gameId else nextGameId()
        recordedGameId = 0L
        mySide = g.mySide
        myCharim = g.myCharim
        aiCharim = g.aiCharim
        level = Level.byGrade(g.levelGrade)
        timeControl = TimeControl.byId(g.timeControlId)
        board = g.board
        turn = g.turn
        lastMove = g.lastMove
        passStreak = g.passStreak
        choCaptured = g.choCaptured
        hanCaptured = g.hanCaptured
        moves.clear()
        moves.addAll(g.moves)
        moveCount = moves.size
        // 수순을 처음부터 다시 두어 판면 반복 상태를 되살립니다.
        repetition.replay(Board.initial(myCharim, aiCharim), g.moves)
        selected = null
        legalTargets = emptyList()
        hint = null
        status = GameStatus.PLAYING
        notice = ""
        thinking = false
        checkSide = null
        checkSeq = 0
        anim = null
        // 이전 판의 임팩트 신호가 남아 대국을 이어가자마자 연출이 터지지 않게 함께 처음으로 돌립니다.
        impactSeq = 0
        impactPos = -1
        checkImpactUntil = 0L
        userTurnStartedAt = System.currentTimeMillis()
        inGame = true
        choClock = g.choClock ?: PlayerClock.fresh(timeControl)
        hanClock = g.hanClock ?: PlayerClock.fresh(timeControl)
        lastTickSecond = mapOf(Side.CHO to -1, Side.HAN to -1)
        clockAnchorAt = System.currentTimeMillis()
        save()
        // 앱을 내리거나 완전히 닫아 둔 사이에 흐른 시간만큼 시계를 깎습니다.
        val anchor = g.clockAnchorAt
        val now = System.currentTimeMillis()
        if (anchor in 1 until now) applyElapsed(turn, now - anchor)
        // 닫아 둔 사이에 시간을 다 써서 이미 시간패로 끝난 판이면 그 결과를 그대로 보여 줍니다.
        if (status.over) {
            updateCheck(silent = true)
            return true
        }
        startClock()
        updateCheck(silent = true)
        scope.launch { getEngine() }
        if (turn != mySide) aiTurn()
        return true
    }

    /* ---------- 사용자 입력 ---------- */

    fun onSquare(index: Int) {
        if (!inGame || status.over || thinking || turn != mySide) return
        val x = Rules.xOf(index)
        val y = Rules.yOf(index)
        val piece = board.at(x, y)

        val chosen = selected
        if (chosen != null) {
            val target = legalTargets.firstOrNull { it.tx == x && it.ty == y }
            if (target != null) {
                // 연속 장군으로 같은 판면을 3회 반복시키는 수는 둘 수 없습니다.
                if (repetition.isForbidden(board, mySide, target)) {
                    selected = null
                    legalTargets = emptyList()
                    notice = FORBID_REPEAT_NOTICE
                    return
                }
                playMove(target, mySide)
                return
            }
        }
        if (piece != null && piece.side == mySide) {
            if (chosen == index) {
                selected = null
                legalTargets = emptyList()
                return
            }
            selected = index
            legalTargets = Rules.legalMoves(board, mySide).filter { it.fx == x && it.fy == y }
            hint = null
            notice = ""
            SoundFx.pick(soundOn, pieceSound)
            haptic(Haptics.Kind.PICK)
        } else {
            selected = null
            legalTargets = emptyList()
        }
    }

    /* ---------- 특수 동작 ---------- */

    fun pass() {
        if (!canPass) return
        doPass(mySide)
    }

    fun resign() {
        if (!inGame || status.over) return
        generation++
        // 기권도 한 판의 결과이므로 이 세대의 대국을 기록에 남깁니다.
        recordedGeneration = generation
        thinking = false
        endGame(
            GameStatus(
                EndKind.RESIGN,
                mySide.other,
                "${mySide.other.korean} 승",
                "${mySide.korean} 기권"
            )
        )
    }

    /** 힌트 버튼: 켜져 있으면 끄고, 꺼져 있으면 찾습니다. */
    fun toggleHint() {
        hintToken += 1
        if (hint != null) {
            hint = null
            if (notice.startsWith("힌트")) notice = ""
            return
        }
        requestHint(hintToken)
    }

    fun requestHint(token: Int = hintToken) {
        if (!canHint) return
        val gen = generation
        val snapshot = board
        val side = mySide
        notice = "힌트를 찾는 중…"
        scope.launch {
            val e = getEngine()
            var found: Move? = null
            if (e != null) {
                val fen = Fen.of(snapshot, side)
                val best = withContext(Dispatchers.IO) {
                    engineLock.withLock { e.bestMove(fen, 900, 20, false, null) }
                }
                val parsed = best?.let { parseEngineMove(it) }
                if (parsed != null && (parsed.isPass || isLegal(snapshot, side, parsed))) found = parsed
            }
            if (found == null) found = FallbackAi.choose(snapshot, side, Level.ALL.last())
            if (gen != generation || token != hintToken) return@launch
            val mv = found
            hint = mv
            notice = if (mv == null) "힌트를 찾지 못했습니다" else "힌트: " + describe(mv, snapshot)
        }
    }

    /* ---------- 수 두기 ---------- */

    private fun playMove(m: Move, side: Side) {
        if (!m.isPass && repetition.isForbidden(board, side, m)) {
            selected = null
            legalTargets = emptyList()
            notice = FORBID_REPEAT_NOTICE
            return
        }
        val victim = board.at(m.tx, m.ty)
        val mover = board.at(m.fx, m.fy)
        board = board.moved(m)
        if (victim != null) {
            if (side == Side.CHO) {
                choCaptured = choCaptured + victim.kind
            } else {
                hanCaptured = hanCaptured + victim.kind
            }
        }
        moves.add(m)
        moveCount = moves.size
        lastMove = m
        passStreak = 0
        selected = null
        legalTargets = emptyList()
        hint = null
        notice = ""
        turn = side.other
        repetition.record(board, turn, side)
        resetByoyomi(side)
        // 알이 미끄러져 도착한 뒤에 소리가 나도록 살짝 늦춥니다.
        animSeq += 1
        anim = ActiveAnimation(animSeq, m, mover ?: Piece(side, Kind.CHARIOT), victim)
        val sound = soundOn
        val hit = victim != null
        val soundStyle = pieceSound
        // 차(車)가 잡히면 잡힌 자리에서 묵직한 충격파 임팩트를 울립니다.
        val chariotFell = victim?.kind == Kind.CHARIOT
        if (chariotFell) {
            impactPos = Rules.index(m.tx, m.ty)
            impactSeq += 1
        }
        // 사람이 이 수를 두기까지 걸린 시간을 재 두었다가, AI 응수 템포를 맞추는 데 씁니다.
        if (side == mySide) {
            val spent = System.currentTimeMillis() - userTurnStartedAt
            if (userTurnStartedAt > 0L && spent in MIN_USER_PACE_MS..MAX_USER_PACE_MS) noteUserPace(spent)
        }
        if (side.other == mySide) userTurnStartedAt = System.currentTimeMillis()
        scope.launch {
            // 알이 미끄러져 도착한 뒤에 소리와 진동이 나도록 맞춥니다.
            delay(ANIM_MS)
            // 차가 잡히면 일반 잡기 소리 대신 묵직한 타격음이 울립니다.
            if (chariotFell) SoundFx.impact(sound) else SoundFx.move(sound, hit, soundStyle)
            haptic(
                when {
                    chariotFell -> Haptics.Kind.IMPACT
                    hit -> Haptics.Kind.CAPTURE
                    else -> Haptics.Kind.MOVE
                }
            )
        }
        // 외통수로 끝나는 마지막 수에는 '장군!' 연출을 울리지 않습니다.
        // 대국이 끝났는지 먼저 판단하고, 아직 이어지는 판에서만 장군을 알립니다.
        if (finishIfOver()) {
            clearSaved()
        } else {
            updateCheck()
            persistGame()
            aiTurn()
        }
    }

    private fun doPass(side: Side) {
        val king = board.kingSquare(side)
        val kx = if (king >= 0) Rules.xOf(king) else 4
        val ky = if (king >= 0) Rules.yOf(king) else 1
        val mv = Move.pass(kx, ky)
        moves.add(mv)
        moveCount = moves.size
        lastMove = mv
        passStreak += 1
        selected = null
        legalTargets = emptyList()
        hint = null
        turn = side.other
        repetition.record(board, turn, side)
        resetByoyomi(side)
        if (side == mySide) {
            val spent = System.currentTimeMillis() - userTurnStartedAt
            if (userTurnStartedAt > 0L && spent in MIN_USER_PACE_MS..MAX_USER_PACE_MS) noteUserPace(spent)
        }
        if (side.other == mySide) userTurnStartedAt = System.currentTimeMillis()
        SoundFx.pick(soundOn, pieceSound)
        haptic(Haptics.Kind.MOVE)
        notice = "${side.korean} 한수쉼"
        // 양쪽이 잇달아 쉬면 점수로 승부를 냅니다. 끝난 판에서는 장군 연출을 울리지 않습니다.
        if (passStreak >= 2) {
            scoreResult()
            return
        }
        if (finishIfOver()) {
            clearSaved()
        } else {
            updateCheck()
            persistGame()
            aiTurn()
        }
    }

    /**
     * 남은 기물 점수가 [MATERIAL_END_LIMIT] 이하가 된 진영이 있으면, 기존 점수 계산·차이 판정으로
     * 대국을 끝냅니다(관리 규칙: 차13·포7·마5·상3·사3·졸병2, 궁은 0점).
     *
     * 예) 한(漢)이 차·포를 모두 잃고 마·상·사·졸만 남아 10점 이하가 되면, 더 두지 않고
     * 초·한의 기물 점수 차이로 승패를 냅니다.
     */
    internal fun materialLimitReached(): Boolean {
        val cho = Rules.material(board, Side.CHO)
        val han = Rules.material(board, Side.HAN)
        return cho <= MATERIAL_END_LIMIT || han <= MATERIAL_END_LIMIT
    }

    private fun scoreResult(lead: String = "") {
        val cho = Rules.score(board, Side.CHO)
        val han = Rules.score(board, Side.HAN)
        val diff = han - cho
        val scores = "초 %.1f점 · 한 %.1f점 (한 덤 1.5 포함)".format(cho, han)
        val detail = if (lead.isEmpty()) scores else "$lead · $scores"
        val st = when {
            diff > 0.0 -> GameStatus(EndKind.SCORE, Side.HAN, "한 승", detail)
            diff < 0.0 -> GameStatus(EndKind.SCORE, Side.CHO, "초 승", detail)
            else -> GameStatus(EndKind.SCORE, null, "무승부", detail)
        }
        endGame(st)
    }

    private fun finishIfOver(): Boolean {
        if (Rules.isBikjang(board)) {
            endGame(GameStatus(EndKind.BIKJANG, null, "빅장 무승부", "두 궁이 마주 보고 있어 무승부입니다."))
            return true
        }
        val inCheck = Rules.inCheck(board, turn)
        if (inCheck && !Rules.hasLegalMove(board, turn)) {
            endGame(
                GameStatus(
                    EndKind.CHECKMATE,
                    turn.other,
                    "${turn.other.korean} 승",
                    "외통수입니다."
                )
            )
            return true
        }
        // 남은 기물 점수가 10점 이하가 된 진영이 있으면 더 두지 않고 점수로 승부를 냅니다.
        if (materialLimitReached()) {
            val left = minOf(Rules.material(board, Side.CHO), Rules.material(board, Side.HAN))
            scoreResult("남은 기물 ${left}점(기준 ${MATERIAL_END_LIMIT}점 이하)")
            return true
        }
        // 정해 둔 수([MOVE_LIMIT])를 다 채웠으면 외통수가 아닌 한 기물 점수로 승패를 냅니다.
        if (moves.size >= MOVE_LIMIT) {
            scoreResult("${MOVE_LIMIT}수 제한") 
            return true
        }
        // 장군이 아닌 3회 동수 반복 — 빅장과 같이 무승부로 대국을 마칩니다.
        if (repetition.isThirdRepetition(board, turn)) {
            val checking = Rules.inCheck(board, turn)
            endGame(
                GameStatus.draw(
                    EndKind.REPETITION,
                    "무승부",
                    if (checking) "같은 판면이 3회 반복되고 장군이 이어져 무승부입니다."
                    else "같은 판면(기물 배치·차례)이 3회 반복되어 무승부입니다."
                )
            )
            return true
        }
        return false
    }

    private fun updateCheck(silent: Boolean = false) {
        val checking = !status.over && Rules.inCheck(board, turn)
        val previous = checkSide
        checkSide = if (checking) turn else null
        if (checking && previous == null) {
            checkSeq += 1
            if (!silent) {
                // 장군 임팩트가 끝날 때까지는 AI 가 다음 수를 두지 않습니다(aiTurn 의 대기 문턱).
                checkImpactUntil = System.currentTimeMillis() + CHECK_IMPACT_TOTAL_MS
                // 알이 다 착지할 즈음(약 0.5초 뒤)에 장군 임팩트가 터집니다.
                scope.launch {
                    delay(CHECK_IMPACT_DELAY_MS)
                    SoundFx.check(soundOn)
                    haptic(Haptics.Kind.CHECK)
                }
            }
        }
    }

    /* ---------- 대국 종료 ---------- */

    /** 대국을 끝내고 결과를 한 곳에서 처리합니다(기록 저장·시계 정지·저장 삭제). */
    private fun endGame(st: GameStatus) {
        if (status.over) return
        status = st
        thinking = false
        checkSide = null
        checkImpactUntil = 0L
        stopClock()
        // 저장된 대국을 먼저 지우고 기록을 남깁니다.
        // (기록 쪽에도 판 번호 자물쇠가 있어, 저장이 되살아나도 같은 판이 두 번 쌓이지 않습니다.)
        clearSaved()
        if (recordedGeneration == generation) {
            recordGame(st)
            recordedGeneration = -1
            applyResultRewards(st)
        }
        // 대국 종료 — 마지막 알이 멈춘 뒤에 승·패 소리와 진동이 울립니다.
        val outcome = st.outcome(mySide)
        scope.launch {
            delay(ANIM_MS)
            when (outcome) {
                Outcome.WIN -> {
                    SoundFx.win(soundOn)
                    haptic(Haptics.Kind.WIN)
                }
                Outcome.LOSE -> {
                    SoundFx.lose(soundOn)
                    haptic(Haptics.Kind.LOSE)
                }
                Outcome.DRAW -> haptic(Haptics.Kind.LOSE)
            }
        }
    }

    /**
     * 한 판이 끝나면 자동 급수와 5승 사진 보상을 반영합니다.
     * 대국이력 기록과 마찬가지로 한 판에 한 번만 실행됩니다.
     */
    private fun applyResultRewards(st: GameStatus) {
        val outcome = st.outcome(mySide)
        if (outcome == Outcome.WIN) {
            val before = reward
            reward = RewardRules.onWin(reward)
            // 이긴 직후 단독 연출에 보여 줄 모습(완성 순간은 방금 사진을 전부 공개).
            rewardShow = RewardRules.showcase(before, reward)
            rewardSeq += 1
            prefs.edit().putString(KEY_REWARD, RewardRules.encode(reward)).apply()
        }
        val previous = autoState
        if (!autoMode || previous == null || outcome == Outcome.DRAW) {
            // 무승부는 자동 급수의 승·패 어느 쪽에도 세지 않습니다.
            autoLevelNotice = ""
            return
        }
        val change = AutoLevelRules.apply(previous, outcome)
        autoState = change.state
        level = Level.byGrade(change.state.grade)
        autoLevelNotice = when {
            change.steps > 0 -> "자동 급수 승급! ${previous.grade} → ${change.state.grade}"
            change.steps < 0 -> "자동 급수 강등 · ${previous.grade} → ${change.state.grade}"
            else -> ""
        }
        prefs.edit()
            .putString("autoState", AutoLevelRules.encode(change.state))
            .putString("level", level.grade)
            .apply()
    }

    private fun recordGame(st: GameStatus) {
        // 한 판은 복기 이력에 단 한 번만 — 이 컨트롤러에서 이미 남겼거나,
        // 이력에 같은 판 번호가 이미 있으면(앱이 다시 켜져 같은 판을 또 끝낸 경우) 건너뜁니다.
        if (gameId != 0L && (gameId == recordedGameId || HistoryStore.hasGame(records, gameId))) return
        val now = System.currentTimeMillis()
        val rec = GameRecord(
            id = now,
            timeMs = now,
            mySide = mySide,
            levelLabel = level.label,
            outcome = st.outcome(mySide),
            title = st.title,
            myCharim = myCharim,
            aiCharim = aiCharim,
            moves = moves.toList(),
            gameId = gameId
        )
        records = HistoryStore.prepend(rec, records)
        recordedGameId = gameId
        prefs.edit().putString(KEY_HISTORY, HistoryStore.encode(records)).apply()
    }

    /** 새 판에 붙일 고유 번호 — 지난 기록·방금 붙인 번호와 겹치지 않게 정합니다. */
    private fun nextGameId(): Long {
        val base = maxOf(records.maxOfOrNull { it.gameId } ?: 0L, lastGameId)
        val now = System.currentTimeMillis()
        val id = if (now > base) now else base + 1
        lastGameId = id
        return id
    }

    /* ---------- 시계 ---------- */

    private fun startClock() {
        stopClock()
        if (timeControl.unlimited) return
        clockJob = scope.launch {
            var last = System.currentTimeMillis()
            while (isActive) {
                delay(CLOCK_TICK_MS)
                val now = System.currentTimeMillis()
                val dt = (now - last).coerceIn(0L, 1_000L)
                last = now
                if (!inGame || status.over) break
                advanceClock(dt)
            }
        }
    }

    private fun stopClock() {
        clockJob?.cancel()
        clockJob = null
    }

    /** 앱이 뒤로 갈 때 시계를 멈추고, 돌아오면 이어 갑니다. */
    fun pauseClock() {
        stopClock()
        if (!inGame || status.over) return
        // 지금 시각과 지금 시계를 함께 저장해 둡니다.
        clockAnchorAt = System.currentTimeMillis()
        persistGame()
    }

    /**
     * 앱으로 돌아왔을 때 — 그동안 흐른 **실제 시간**만큼 시계를 깎고 다시 돌립니다.
     * 창을 내리거나 앱을 완전히 닫아 두었더라도 시간은 그대로 흐릅니다.
     */
    fun resumeClock() {
        if (!inGame || status.over) return
        val now = System.currentTimeMillis()
        val anchor = clockAnchorAt
        clockAnchorAt = now
        if (anchor in 1 until now) applyElapsed(turn, now - anchor)
        if (status.over) return
        startClock()
    }

    private fun advanceClock(dt: Long) {
        if (timeControl.unlimited) return
        val side = turn
        applyElapsed(side, dt)
        if (status.over) return
        val c = clockOf(side)
        if (c.inByoyomi) {
            // 10초~1초, 남은 정수 초가 바뀌는 순간에만 '딱' 한 번. 같은 초 안에서는 다시 울리지 않습니다.
            val sec = CountdownTicker.secondToRing(c.byoyomiMs, lastTickSecond[side] ?: -1)
            if (sec != null) {
                lastTickSecond = lastTickSecond + (side to sec)
                SoundFx.tick(soundOn)
            }
        }
    }

    /**
     * [side] 의 시계에서 [elapsed] ms 를 깎습니다.
     * 제한시간을 다 쓰면 초읽기로 넘어가고, 초읽기 횟수까지 다 쓰면 시간패로 대국을 끝냅니다.
     */
    private fun applyElapsed(side: Side, elapsed: Long) {
        if (timeControl.unlimited || elapsed <= 0L) return
        val next = ClockMath.consume(clockOf(side), timeControl, elapsed)
        if (next == null) {
            setClock(side, PlayerClock(0L, 0, 0L, true))
            onTimeOut(side)
            return
        }
        setClock(side, next)
        // 주의(v1.0.13): 여기서 초읽기 소리 기록을 지우면 안 됩니다. 100ms 마다 시계를 깎을
        // 때마다 기록이 지워져, 같은 초 안에서 '딱' 소리가 계속 다시 울립니다.
        // 기록은 새 수로 초읽기가 다시 채워질 때(resetByoyomi)만 지웁니다.
    }

    private fun setClock(side: Side, c: PlayerClock) {
        if (side == Side.CHO) choClock = c else hanClock = c
    }

    /** 한 수를 두면 그 진영의 초읽기가 새로 채워집니다. */
    private fun resetByoyomi(side: Side) {
        val c = clockOf(side)
        if (!c.inByoyomi) return
        setClock(side, c.copy(byoyomiMs = timeControl.byoyomiMs))
        lastTickSecond = lastTickSecond + (side to -1)
    }

    private fun onTimeOut(side: Side) {
        endGame(
            GameStatus(
                EndKind.TIMEOUT,
                side.other,
                "${side.other.korean} 승 (시간패)",
                "${side.korean} 진영이 초읽기를 다 써서 시간패했습니다."
            )
        )
    }

    /* ---------- AI ---------- */

    private fun aiTurn() {
        if (!inGame || status.over || turn == mySide) return
        val gen = generation
        val snapshot = board
        val side = turn
        val plyNumber = moves.size
        val started = System.currentTimeMillis()
        thinking = true
        notice = ""
        scope.launch {
            var move: Move? = null

            // 불필요하게 판면을 반복시키는 수는 AI 도 피합니다.
            val avoid: (Move) -> Boolean = { repetition.wouldRepeat(snapshot, side, it) }
            val legal = withContext(Dispatchers.Default) { Rules.legalMoves(snapshot, side) }

            // 앱에 들어 있는 Fairy-Stockfish 에 먼저 묻고, 엔진이 답하지 못하면 간이 AI 로 둡니다.
            var candidateCount = 0
            val e = getEngine()
            if (e != null) {
                val fen = Fen.of(snapshot, side)
                val lines = withContext(Dispatchers.IO) {
                    engineLock.withLock {
                        e.search(
                            fen = fen,
                            skill = level.skill,
                            multiPv = level.multiPv,
                            nodes = level.nodes,
                            movetimeMs = level.movetimeMs
                        )
                    }
                }
                val candidates = lines.mapNotNull { parseEngineMove(it.move) }
                    .filter { it.isPass || isLegal(snapshot, side, it) }
                    .distinctBy { it.uci() }
                val usable = candidates.filterNot { avoid(it) }
                move = level.pick(if (usable.isNotEmpty()) usable else candidates)
            }
            if (gen != generation) return@launch
            if (move == null) {
                candidateCount = legal.size
                move = withContext(Dispatchers.Default) {
                    FallbackAi.choose(snapshot, side, level, avoid = avoid)
                }
            }
            if (gen != generation) return@launch

            // 되돌릴 수 없이 불리해졌는지 봅니다(아주 불리한 자리일 때만 엔진에 짧게 물어봅니다).
            val resignNow = move != null && considerResignation(snapshot, side, plyNumber)
            if (gen != generation) return@launch

            // 사람이 생각하는 것처럼 잠깐 뜸을 들입니다.
            // 장군 임팩트 연출이 한창이면, 연출이 끝난 뒤에 두도록 그만큼 더 기다립니다.
            val target = humanThinkMs(snapshot, side, plyNumber, candidateCount)
            val elapsed = System.currentTimeMillis() - started
            val wait = aiWaitMs(target, elapsed, checkImpactUntil, System.currentTimeMillis())
            if (wait > 0L) delay(wait)
            if (gen != generation) return@launch

            thinking = false
            val mv = move
            if (resignNow) {
                // 형세를 되돌릴 수 없다고 보고 AI 가 기권합니다.
                aiHopelessStreak = 0
                endGame(
                    GameStatus(
                        EndKind.AI_RESIGN,
                        side.other,
                        "${side.other.korean} 승",
                        "AI가 형세를 되돌릴 수 없다고 보고 기권했습니다."
                    )
                )
                return@launch
            }
            if (mv == null) {
                notice = "상대가 둘 수를 찾지 못했습니다"
                return@launch
            }
            if (mv.isPass) doPass(side) else playMove(mv, side)
        }
    }

    /**
     * AI 기권 판단 — 엔진에 짧게 형세를 물어보고, 연속으로 희망이 없으면 기권합니다.
     * 비용을 아끼려고 [AiResign.shouldEvaluate] 로 1차 거름을 칩니다.
     */
    private suspend fun considerResignation(snapshot: Board, side: Side, ply: Int): Boolean {
        if (!AiResign.shouldEvaluate(snapshot, side, ply)) {
            aiHopelessStreak = 0
            return false
        }
        val e = getEngine() ?: return false
        val fen = Fen.of(snapshot, side)
        val eval = withContext(Dispatchers.IO) {
            runCatching { engineLock.withLock { e.evaluate(fen, AI_EVAL_MS) } }.getOrNull()
        } ?: return false
        val hopeless = AiResign.isHopeless(eval.scoreCp, eval.mateIn)
        aiHopelessStreak = if (hopeless) aiHopelessStreak + 1 else 0
        if (!AiResign.shouldResign(ply, aiHopelessStreak)) return false
        aiHopelessStreak = 0
        return true
    }

    /**
     * AI 가 한 수를 두기까지 뜸을 들이는 시간(ms).
     *
     * - **초반(8수 이전)**: 자리와 상관없이 짧게 응수합니다(약 0.3~0.5초 + 알 도착 시간).
     * - **중반 이후**: 사용자가 한 수에 쓴 시간([userPaceAvgMs])에 맞춰 템포를 조절합니다.
     *   사용자가 빨리 두면 AI 도 빠르게, 천천히 두면 조금 여유 있게 응수합니다.
     * - 장군을 당한 자리·기물이 얽힌 접전은 그보다 조금 더 고민합니다(최대 약 5초).
     *
     * 여기에 사용자의 알이 판에 닿는 시간([ANIM_MS])을 더해, 알이 멈춘 뒤에야 상대가 움직이게 합니다.
     */
    private fun humanThinkMs(board: Board, side: Side, ply: Int, candidateCount: Int): Long {
        val inCheck = Rules.inCheck(board, side)
        val diff = Rules.score(board, side) - Rules.score(board, side.other)
        val pieces = board.pieces(side).size + board.pieces(side.other).size
        val captures = runCatching {
            Rules.legalMoves(board, side).count { board.at(it.tx, it.ty) != null }
        }.getOrDefault(0)

        val hard = inCheck ||
            (ply >= 14 && diff in -6.0..6.0) ||
            (ply >= 20 && captures >= 2) ||
            (ply >= 24 && pieces >= 16)

        if (ply <= EARLY_PLY) {
            // 초반 — 포진 단계라 생각할 것이 적습니다. 곧바로(그래도 알이 떨어지고 나서) 응수합니다.
            return ANIM_MS + EARLY_THINK_MIN_MS + Random.nextLong(0L, EARLY_THINK_JITTER_MS)
        }

        // 사용자가 둔 시간의 평균에 맞춘다. 아직 잰 적이 없으면 2.6초를 기준으로 둡니다.
        val pace = if (userPaceSamples > 0) userPaceAvgMs else DEFAULT_USER_PACE_MS
        val scaled = (pace * USER_PACE_FACTOR).coerceIn(MIN_THINK_MS, MAX_THINK_MS)
        val hardBonus = if (hard) HARD_THINK_BONUS_MS else 0L
        return ANIM_MS + scaled.toLong() + hardBonus + Random.nextLong(0L, THINK_JITTER_MS)
    }

    /** 사용자가 한 수에 쓴 시간을 평균에 반영합니다(최근 몇 수에 더 무게를 둔 이동 평균). */
    private fun noteUserPace(spentMs: Long) {
        userPaceAvgMs = if (userPaceSamples <= 0) spentMs.toDouble()
        else userPaceAvgMs * (1 - USER_PACE_WEIGHT) + spentMs * USER_PACE_WEIGHT
        if (userPaceSamples < 100) userPaceSamples += 1
    }

    private suspend fun getEngine(): UciEngine? {
        engine?.let { return it }
        return engineLock.withLock {
            engine?.let { return@withLock it }
            if (engineAttempted) return@withLock null
            engineAttempted = true
            val bin = File(app.applicationInfo.nativeLibraryDir, "libjanggi.so")
            if (!bin.isFile) {
                engineFallback = true
                return@withLock null
            }
            withContext(Dispatchers.IO) {
                val e = UciEngine(bin)
                if (e.start()) {
                    engine = e
                    engineName = e.engineName
                    engineFallback = false
                    e
                } else {
                    engineFallback = true
                    null
                }
            }
        }
    }

    /* ---------- 시험용 자리 ---------- */

    /**
     * 시험에서 특정 판면을 바로 세울 때만 씁니다(앱 화면에서는 부르지 않습니다).
     * 대국이 진행 중인 상태로 맞추고 장군 표시·카운터를 초기화합니다.
     */
    internal fun placeForTest(position: Board, toMove: Side, user: Side = Side.CHO) {
        generation++
        recordedGeneration = generation
        gameId = nextGameId()
        recordedGameId = 0L
        mySide = user
        turn = toMove
        board = position
        moves.clear()
        selected = null
        legalTargets = emptyList()
        lastMove = null
        hint = null
        notice = ""
        status = GameStatus.PLAYING
        passStreak = 0
        thinking = false
        inGame = true
        checkSide = null
        checkSeq = 0
        choCaptured = emptyList()
        hanCaptured = emptyList()
        anim = null
        // 시험용 판도 새 판이므로 임팩트 신호를 처음으로 돌립니다.
        impactSeq = 0
        impactPos = -1
        checkImpactUntil = 0L
        userTurnStartedAt = System.currentTimeMillis()
        moveCount = 0
        repetition.reset(position, toMove)
        choClock = PlayerClock.fresh(timeControl)
        hanClock = PlayerClock.fresh(timeControl)
    }

    /**
     * 시험에서 수를 세는 값만 200수 한계 근처로 옮길 때 씁니다.
     * (앱 화면에서는 부르지 않습니다.)
     */
    internal fun setMoveCountForTest(count: Int) {
        while (moves.size < count) moves.add(Move.pass(4, 1))
        moveCount = count.coerceAtLeast(0)
    }

    /**
     * 시험에서 시계를 흘려보낼 때만 씁니다(앱 화면에서는 부르지 않습니다).
     * 지금 두어야 하는 쪽의 시계를 [ms] 만큼 깎고, 다 쓰면 시간패로 대국을 끝냅니다.
     */
    internal fun elapseForTest(ms: Long) {
        applyElapsed(turn, ms)
    }

    /** 시험이 지금 판 번호를 확인할 때 씁니다. */
    internal fun gameIdForTest(): Long = gameId

    /** 시험에서 사용자 착수 시간 표본을 직접 넣을 때 씁니다. */
    internal fun noteUserPaceForTest(spentMs: Long) = noteUserPace(spentMs)

    /** 시험에서 지금 설정으로 AI 가 뜸들이는 목표 시간을 확인할 때 씁니다. */
    internal fun aiThinkTargetForTest(ply: Int, candidateCount: Int = 2): Long =
        humanThinkMs(board, turn, ply, candidateCount)

    /** 시험이 기억한 사용자 착수 평균을 확인할 때 씁니다. */
    internal val userPaceMsForTest: Double get() = userPaceAvgMs

    /** 시험이 장군 임팩트 종료 시각을 확인할 때 씁니다. */
    internal val checkImpactUntilForTest: Long get() = checkImpactUntil

    /* ---------- 전체 초기화 ---------- */

    /**
     * 설정의 **전체 초기화**.
     *
     * 자동 급수 잠금·상태, 대국 기록(기보 이력), 진행 중인 저장 대국, 5승 보상 진행도,
     * 고른 테마·소리·배경음악 같은 저장값까지 **모든 기록과 메모를 통째로** 지웁니다.
     * 지운 뒤에는 앱을 처음 켠 상태와 같아집니다(진행 중인 대국도 끝냅니다).
     */
    fun resetAll() {
        // 돌고 있는 AI·시계·연출을 먼저 멈춥니다.
        generation++
        stopClock()
        inGame = false
        thinking = false
        anim = null
        selected = null
        legalTargets = emptyList()
        hint = null

        // 저장된 모든 기록·메모를 지웁니다.
        prefs.edit().clear().commit()

        // 메모리에 들고 있던 값도 처음 상태로.
        mySide = Side.CHO
        myCharim = Charim.MA_SANG_SANG_MA
        aiCharim = Charim.MA_SANG_SANG_MA
        level = Level.DEFAULT
        soundOn = true
        timeControl = TimeControl.DEFAULT
        theme = AppThemeMode.DEFAULT
        boardStyle = BoardStyle.PRESSED_WOOD
        pieceStyle = PieceStyle.IVORY_3D
        pieceSound = PieceSound.STONE
        bgm = MusicPlayer.Track.NONE
        christmasCarol = true
        weatherChoice = WeatherChoice.AUTO
        autoMode = false
        autoStartGrade = null
        autoState = null
        autoLevelNotice = ""
        reward = RewardRules.INITIAL
        rewardShow = null
        records = emptyList()
        recordedGameId = 0L
        lastGameId = 0L
        board = Board.initial(myCharim, aiCharim)
        turn = Side.CHO
        lastMove = null
        status = GameStatus.PLAYING
        notice = ""
        passStreak = 0
        checkSide = null
        checkSeq = 0
        impactSeq = 0
        impactPos = -1
        checkImpactUntil = 0L
        userTurnStartedAt = 0L
        userPaceSamples = 0
        userPaceAvgMs = 0.0
        choCaptured = emptyList()
        hanCaptured = emptyList()
        moves.clear()
        moveCount = 0
        choClock = PlayerClock.fresh(timeControl)
        hanClock = PlayerClock.fresh(timeControl)
        repetition.reset(board, turn)
        hasSaved = false

        // 소리도 처음 상태로 (캐럴 스위치 기본값 켜짐).
        MusicPlayer.setCarolEnabled(true)
        MusicPlayer.select(MusicPlayer.Track.NONE)
        // '외부 인터넷 연결 허용' 도 처음(켜짐)으로 — 저장값은 위에서 통째로 지웠습니다.
        NetworkPolicy.resetInMemory()
    }

    /* ---------- 도우미 ---------- */

    private fun isLegal(board: Board, side: Side, m: Move): Boolean {
        if (m.isPass) return !Rules.inCheck(board, side)
        return Rules.legalMoves(board, side).any {
            it.fx == m.fx && it.fy == m.fy && it.tx == m.tx && it.ty == m.ty
        }
    }

    private fun parseEngineMove(text: String): Move? = parseUciMove(text)

    /** "차 a1→a3" 처럼 읽기 좋게. */
    fun describe(m: Move, on: Board): String {
        if (m.isPass) return "한수쉼"
        val piece = on.at(m.fx, m.fy)
        val name = piece?.kind?.korean ?: "기물"
        val from = "" + ('a' + m.fx) + (m.fy + 1)
        val to = "" + ('a' + m.tx) + (m.ty + 1)
        return "$name $from→$to"
    }

    /** 복기 화면에서 쓰는 한 수 설명(그 수를 두기 전 판 기준). */
    fun describeAt(record: GameRecord, index: Int): String {
        if (index < 0 || index >= record.moves.size) return ""
        val frames = HistoryStore.frames(record)
        val frame = frames.getOrNull(index) ?: return ""
        return describe(record.moves[index], frame.board)
    }

    fun close() {
        generation++
        engine?.close()
        engine = null
        inGame = false
        stopClock()
        scope.cancel()
    }

    /* ---------- 저장 ---------- */

    /**
     * 한 수 둘 때마다 지금 판을 저장합니다.
     * 앱을 껐다 켜도 홈 화면의 '이어하기'로 그 자리에서 이어 둘 수 있습니다.
     */
    private fun persistGame() {
        if (!inGame || status.over) return
        val text = GameStore.encode(
            board = board,
            turn = turn,
            mySide = mySide,
            myCharim = myCharim,
            aiCharim = aiCharim,
            levelGrade = level.grade,
            lastMove = lastMove,
            passStreak = passStreak,
            choCaptured = choCaptured,
            hanCaptured = hanCaptured,
            moves = moves,
            timeControlId = timeControl.id,
            choClock = choClock,
            hanClock = hanClock,
            // 지금 시각을 함께 적어 두어야, 앱을 닫아 둔 시간을 나중에 셈할 수 있습니다.
            clockAnchorAt = System.currentTimeMillis().also { clockAnchorAt = it },
            gameId = gameId
        )
        prefs.edit().putString(KEY_SAVED, text).apply()
        hasSaved = true
    }

    private fun clearSaved() {
        // 지운 사실을 바로 디스크에 확정합니다(apply 로 두면 곧바로 앱이 죽을 때 지워지지 않고 남아,
        // 다음에 켰을 때 같은 판이 또 끝나며 복기 이력에 또 쌓일 수 있습니다).
        if (prefs.contains(KEY_SAVED)) prefs.edit().remove(KEY_SAVED).commit()
        hasSaved = false
    }

    private fun save() {
        prefs.edit()
            .putString("mySide", mySide.name)
            .putString("myCharim", myCharim.name)
            .putString("aiCharim", aiCharim.name)
            .putString("level", level.grade)
            .putBoolean("sound", soundOn)
            .putString("timeControl", timeControl.id)
            .putString("boardStyle", boardStyle.name)
            .putString("pieceStyle", pieceStyle.name)
            .putString("pieceSound", pieceSound.name)
            .putString("theme", theme.name)
            .putString("bgm", bgm.name)
            .putBoolean("christmasCarol", christmasCarol)
            .putString("weatherChoice", weatherChoice.name)
            .putBoolean("autoMode", autoMode)
            .putString("autoStartGrade", autoStartGrade)
            .putString("autoState", autoState?.let { AutoLevelRules.encode(it) })
            .apply()
    }

    private fun load() {
        mySide = runCatching { Side.valueOf(prefs.getString("mySide", Side.CHO.name)!!) }
            .getOrDefault(Side.CHO)
        myCharim = runCatching { Charim.valueOf(prefs.getString("myCharim", Charim.MA_SANG_SANG_MA.name)!!) }
            .getOrDefault(Charim.MA_SANG_SANG_MA)
        aiCharim = runCatching { Charim.valueOf(prefs.getString("aiCharim", Charim.MA_SANG_SANG_MA.name)!!) }
            .getOrDefault(Charim.MA_SANG_SANG_MA)
        level = Level.byGrade(prefs.getString("level", Level.DEFAULT.grade)!!)
        soundOn = prefs.getBoolean("sound", true)
        timeControl = TimeControl.byId(prefs.getString("timeControl", TimeControl.DEFAULT.id))
        boardStyle = runCatching {
            BoardStyle.valueOf(prefs.getString("boardStyle", BoardStyle.PRESSED_WOOD.name)!!)
        }.getOrDefault(BoardStyle.PRESSED_WOOD)
        pieceStyle = runCatching {
            PieceStyle.valueOf(prefs.getString("pieceStyle", PieceStyle.IVORY_3D.name)!!)
        }.getOrDefault(PieceStyle.IVORY_3D)
        pieceSound = PieceSound.byName(prefs.getString("pieceSound", PieceSound.STONE.name))
        theme = AppThemeMode.byName(prefs.getString("theme", AppThemeMode.DEFAULT.name))
        bgm = MusicPlayer.Track.byName(prefs.getString("bgm", MusicPlayer.Track.NONE.name))
        christmasCarol = prefs.getBoolean("christmasCarol", true)
        weatherChoice = WeatherChoice.byName(prefs.getString("weatherChoice", WeatherChoice.AUTO.name))
        // 상대 AI 는 Fairy-Stockfish 하나뿐입니다. 예전 버전이 저장해 둔 "aiEngine"(Gemma·Gemini) 값은
        // 더 이상 읽지 않으므로, 그 값을 가진 사용자도 그대로 기본 엔진으로 둡니다. 남은 값은 지웁니다.
        if (prefs.contains("aiEngine")) prefs.edit().remove("aiEngine").apply()
        // 자동 급수 — 시작 급수는 한 번 정하면 그대로 잠깁니다.
        autoStartGrade = prefs.getString("autoStartGrade", null)
        autoState = AutoLevelRules.decode(prefs.getString("autoState", null))
            ?: autoStartGrade?.let { AutoLevelRules.initial(it) }
        autoMode = prefs.getBoolean("autoMode", false)
        if (autoMode) autoState?.let { level = Level.byGrade(it.grade) }
        reward = RewardRules.decode(prefs.getString(KEY_REWARD, null))
    }

    companion object {
        /** 연속 장군으로 판면을 3회 반복시키려 할 때 보여 주는 안내. */
        const val FORBID_REPEAT_NOTICE = "연속 장군 반복은 둘 수 없습니다"

        /** 한 판의 최대 수. 이 수를 채우면 외통수가 아닌 한 기물 점수로 승패를 냅니다. */
        const val MOVE_LIMIT = 200

        /**
         * 남은 기물 점수가 이 값(10점) 이하인 진영이 생기면, 더 두지 않고 점수 계산으로 대국을 끝냅니다.
         * (궁은 0점이라, 차·포 같은 큰 기물을 모두 잃고 잔여 기물만 남은 상태입니다.)
         */
        const val MATERIAL_END_LIMIT = 10

        private const val KEY_SAVED = "savedGame"
        private const val KEY_HISTORY = "gameHistory"
        private const val KEY_REWARD = "rewardProgress"
        private const val CLOCK_TICK_MS = 100L

        /** AI 기권을 판단할 때 엔진에 주는 평가 시간(ms). */
        private const val AI_EVAL_MS = 500

        /** 장군이 났을 때 임팩트(화면 흔들림·배너·진동)까지의 시간(ms) — 알이 착지할 즈음. */
        const val CHECK_IMPACT_DELAY_MS = 500L

        /** 장군 배너가 화면에 떠 있는 시간(ms) — GameScreen 의 CheckBanner 연출 길이. */
        const val CHECK_BANNER_MS = 1_860L

        /** 장군 임팩트가 시작해서 완전히 끝나는 때까지(ms). 이 동안 AI 는 다음 수를 두지 않습니다. */
        const val CHECK_IMPACT_TOTAL_MS = CHECK_IMPACT_DELAY_MS + CHECK_BANNER_MS

        /** 알이 출발 칸에서 도착 칸으로 미끄러지는 시간(ms). */
        const val ANIM_MS = 300L

        /* ---------- AI 응수 템포 ---------- */

        /** 이 수까지는 초반으로 보고, 자리와 상관없이 짧게 응수합니다. */
        const val EARLY_PLY = 8

        /** 초반 응수의 기본 대기(ms)와 흔들림. */
        const val EARLY_THINK_MIN_MS = 280L
        const val EARLY_THINK_JITTER_MS = 220L

        /** 사용자 착수 시간을 아직 재지 못했을 때의 기본값(ms). */
        const val DEFAULT_USER_PACE_MS = 2_600.0

        /** 사용자 착수 시간에 곱하는 비율 — 사용자보다 조금 빠르게 응수합니다. */
        const val USER_PACE_FACTOR = 0.65

        /** 응수 대기 하한·상한(ms). 너무 빨라 튀지 않고, 너무 길어 멈춘 것처럼 보이지 않게. */
        const val MIN_THINK_MS = 500.0
        const val MAX_THINK_MS = 4_200.0

        /** 접전·장군을 당한 자리에 더하는 고민 시간(ms). */
        const val HARD_THINK_BONUS_MS = 380L

        /** 응수 대기에 섞는 흔들림(ms). */
        const val THINK_JITTER_MS = 260L

        /** 사용자 착수 시간 평균에서 새 표본에 주는 무게. */
        const val USER_PACE_WEIGHT = 0.4

        /** 사용자 착수 시간으로 인정하는 범위(ms) — 너무 짧거나 긴 값은 버립니다. */
        const val MIN_USER_PACE_MS = 150L
        const val MAX_USER_PACE_MS = 180_000L
    }
}

/**
 * AI 가 다음 수를 두기 전에 기다려야 하는 시간(ms).
 *
 * 두 가지 중 **더 오래 기다려야 하는 쪽**을 따릅니다.
 *  1. 사람처럼 뜸을 들이는 시간에서 엔진이 이미 쓴 시간을 뺀 나머지
 *  2. 장군 임팩트 연출이 끝날 때까지 남은 시간 — 연출 중에는 AI 가 두지 않습니다
 *
 * 둘 다 이미 지났으면 0(바로 둘 수 있음)입니다.
 */
internal fun aiWaitMs(targetMs: Long, elapsedMs: Long, checkUntilMs: Long, nowMs: Long): Long =
    maxOf(targetMs - elapsedMs, checkUntilMs - nowMs).coerceAtLeast(0L)
