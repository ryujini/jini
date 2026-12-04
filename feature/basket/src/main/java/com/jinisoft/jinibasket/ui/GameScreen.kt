package com.jinisoft.jinibasket.ui

import android.graphics.Paint
import android.graphics.Typeface
import android.media.AudioManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jinisoft.jinibasket.data.BestScore
import com.jinisoft.jinibasket.data.InternetPolicy
import com.jinisoft.jinibasket.data.ScoreBoard
import com.jinisoft.jinibasket.data.ScoreEntry
import com.jinisoft.jinibasket.fx.BgmPlayer
import com.jinisoft.jinibasket.fx.BgmSynth
import com.jinisoft.jinibasket.fx.Haptics
import com.jinisoft.jinibasket.fx.RingerModeWatcher
import com.jinisoft.jinibasket.fx.Sfx
import com.jinisoft.jinibasket.fx.currentRingerMode
import com.jinisoft.jinibasket.game.BasketSize
import com.jinisoft.jinibasket.game.CropKind
import com.jinisoft.jinibasket.game.FallingCrop
import com.jinisoft.jinibasket.game.GameEngine
import com.jinisoft.jinibasket.game.GameEvent
import com.jinisoft.jinibasket.game.Lane
import com.jinisoft.jinibasket.game.Levels
import com.jinisoft.jinibasket.game.MissReason
import com.jinisoft.jinibasket.game.Side
import com.jinisoft.jinibasket.update.UpdateAutoCheck
import com.jinisoft.jinibasket.update.UpdateBus
import com.jinisoft.jinibasket.update.UpdateService
import com.jinisoft.jinibasket.update.UpdateState
import kotlin.math.roundToInt

private val Night = Color(0xFF080D24)
private val Accent = Color(0xFF4CF0D4)
private val Amber = Color(0xFFFFC94D)
private val NeonPink = Color(0xFFFF3FD0)
private val SoftText = Color(0xFFC7D0F0)
private val LeftTint = Color(0xFF4CF0D4)
private val RightTint = Color(0xFFFFB84D)

private enum class Phase { START, PLAYING, OVER }

private fun Side.tint(): Color = if (this == Side.LEFT) LeftTint else RightTint

private data class Hud(
    val level: Int = 1,
    val levelScore: Int = 0,
    val target: Int = Levels.targetOf(1),
    val score: Int = 0,
    val hearts: Int = GameEngine.START_HEARTS,
    val combo: Int = 0,
    val neon: Int = 0,
    val fever: Float = 0f,
    val best: Int = 0,
    val bestLevel: Int = 0,
    val leftSize: BasketSize = BasketSize.MEDIUM,
    val rightSize: BasketSize = BasketSize.MEDIUM
) {
    fun sizeOf(side: Side): BasketSize = if (side == Side.LEFT) leftSize else rightSize
}

private data class RunSummary(
    val score: Int,
    val best: Int,
    val caught: Int,
    val maxCombo: Int,
    val reachedLevel: Int,
    val bestLevel: Int,
    val newRecord: Boolean,
    val victory: Boolean,
    val clearedLevels: Int,
    /** 이번 판이 1~5위에 들면 그 순위, 아니면 null. */
    val rank: Int? = null,
    /** 이번 판이 끝난 뒤의 1~5위 목록. */
    val board: List<ScoreEntry> = emptyList(),
    /** 이번 판 기록(순위표에서 강조할 줄). */
    val entry: ScoreEntry? = null
)

@Composable
fun JiniBasketApp() {
    val context = LocalContext.current
    // 폰의 벨소리 모드(일반·진동·무음)를 그때그때 읽어 소리·진동을 내도 되는지 판단합니다.
    val ringerModeOf: () -> Int = remember(context) { { currentRingerMode(context) } }
    val haptics = remember { Haptics(context, ringerModeOf) }
    val sfx = remember { Sfx(ringerModeOf) }
    val bgm = remember { BgmPlayer() }
    val store = remember { BestScore(context) }
    val scoreBoard = remember { ScoreBoard(context) }
    val engine = remember { GameEngine() }
    val fx = remember { FxState() }

    var phase by remember { mutableStateOf(Phase.START) }
    var hud by remember { mutableStateOf(Hud(best = store.best, bestLevel = store.bestLevel)) }
    var summary by remember { mutableStateOf<RunSummary?>(null) }
    var topScores by remember { mutableStateOf(scoreBoard.top) }
    var hapticOn by remember { mutableStateOf(true) }
    var soundOn by remember { mutableStateOf(true) }
    var paused by remember { mutableStateOf(false) }
    var showUpdate by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showRanking by remember { mutableStateOf(false) }
    var internetAllowed by remember { mutableStateOf(InternetPolicy.isAllowed(context)) }
    val appVersion = remember { UpdateAutoCheck.appVersion(context) }
    var countdown by remember { mutableStateOf(0f) }
    var ringerMode by remember { mutableIntStateOf(currentRingerMode(context)) }
    val frame = remember { mutableIntStateOf(0) }

    // 앱이 켜져 있는 동안 폰의 무음·진동 ↔ 일반 모드 전환을 즉시 따라갑니다.
    val ringerWatcher = remember(context) {
        RingerModeWatcher(context) { mode -> ringerMode = mode }
    }
    DisposableEffect(Unit) {
        ringerWatcher.start()
        onDispose { ringerWatcher.stop() }
    }

    LaunchedEffect(Unit) {
        bgm.prepare()
        // 폰에 저장된 '외부 인터넷 연결 허용' 값을 다시 읽어 화면과 맞춥니다.
        InternetPolicy.reload(context)
        internetAllowed = InternetPolicy.isAllowed(context)
    }
    LaunchedEffect(hapticOn) { haptics.enabled = hapticOn }
    LaunchedEffect(soundOn, ringerMode) {
        // 앱 소리 토글이 켜져 있고 폰이 일반 모드일 때만 소리가 납니다.
        bgm.setRingerNormal(ringerMode == AudioManager.RINGER_MODE_NORMAL)
        bgm.setEnabled(soundOn)
        sfx.enabled = soundOn
    }
    DisposableEffect(Unit) {
        onDispose {
            bgm.release()
            sfx.dispose()
            haptics.release()
        }
    }

    fun refreshHud() {
        val next = Hud(
            level = engine.level,
            levelScore = engine.levelScore,
            target = engine.levelTarget,
            score = engine.score,
            hearts = engine.hearts,
            combo = engine.combo,
            neon = engine.neonCollected,
            fever = (engine.feverRemaining * 10f).roundToInt() / 10f,
            best = maxOf(store.best, engine.score),
            bestLevel = maxOf(store.bestLevel, engine.level),
            leftSize = engine.basketSize(Side.LEFT),
            rightSize = engine.basketSize(Side.RIGHT)
        )
        if (next != hud) hud = next
    }

    /** 설정에서 '외부 인터넷 연결 허용'을 바꿉니다. 끄면 진행 중인 내려받기도 바로 멈춥니다. */
    fun setInternetAllowed(allowed: Boolean) {
        InternetPolicy.setAllowed(context, allowed)
        internetAllowed = allowed
        if (!allowed) {
            UpdateService.cancel(context)
            UpdateBus.set(UpdateState())
        }
    }

    fun handle(event: GameEvent) {
        when (event) {
            is GameEvent.BasketMoved -> {
                haptics.basketMove()
                sfx.move()
                fx.flashBasket()
                val p = Arena.catchPoint(event.lane)
                fx.burst(p.x, p.y, event.side.tint(), 7, 0.5f)
            }

            is GameEvent.SizeChanged -> {
                haptics.sizeSwitch()
                sfx.sizeSwitch()
            }

            is GameEvent.Caught -> {
                if (event.neon) {
                    haptics.catchNeon()
                    sfx.catchNeon()
                } else {
                    when (event.kind.size) {
                        BasketSize.LARGE -> { haptics.catchLarge(); sfx.catchLarge() }
                        BasketSize.MEDIUM -> { haptics.catchMedium(); sfx.catchMedium() }
                        BasketSize.SMALL -> { haptics.catchSmall(); sfx.catchSmall() }
                    }
                }
                val p = Arena.catchPoint(event.lane)
                val color = when {
                    event.neon -> Color(event.kind.neonColorArgb)
                    event.fever -> Amber
                    else -> Color.White
                }
                fx.burst(p.x, p.y - 0.02f, color, if (event.neon) 26 else 16, if (event.neon) 1.4f else 1f)
                fx.popup(
                    x = p.x,
                    y = p.y - 0.06f,
                    text = "+${event.points}",
                    color = color,
                    ttl = 0.95f,
                    scale = if (event.fever) 1.25f else 1f
                )
                if (event.combo >= 3) {
                    fx.popup(
                        x = p.x,
                        y = p.y - 0.13f,
                        text = "${event.combo} COMBO",
                        color = Amber,
                        ttl = 0.8f,
                        scale = 0.8f
                    )
                }
            }

            is GameEvent.Missed -> {
                haptics.miss()
                sfx.miss()
                fx.shake(0.022f, 0.4f)
                val p = Arena.catchPoint(event.lane)
                fx.burst(p.x, p.y, Color(0xFFFF5C7A), 20, 1.2f)
                val label = when (event.reason) {
                    MissReason.NO_BASKET -> "놓쳤다!"
                    MissReason.WRONG_LANE -> "다른 자리!"
                    MissReason.WRONG_SIZE -> "크기 안 맞아!"
                }
                fx.popup(p.x, p.y - 0.05f, label, Color(0xFFFF8095), 0.9f, 0.9f)
            }

            is GameEvent.FeverStarted -> {
                haptics.fever()
                sfx.fever()
                bgm.setTheme(BgmSynth.Theme.FEVER)
                fx.flashFever()
                fx.shake(0.012f, 0.5f)
                repeat(3) { i ->
                    fx.burst(0.20f + i * 0.30f, 0.35f + i * 0.12f, NeonPink, 22, 1.5f)
                }
                fx.popup(0.5f, 0.38f, "FEVER ×2!", Color(0xFFFFEB3B), 1.5f, 1.9f)
            }

            GameEvent.FeverEnded -> {
                bgm.setTheme(BgmSynth.Theme.NORMAL)
                fx.popup(0.5f, 0.34f, "피버 끝", SoftText, 1.0f, 1.2f)
            }

            is GameEvent.LevelCleared -> {
                haptics.levelClear()
                sfx.levelClear()
                // 좌우에서 색종이가 터집니다.
                repeat(4) { i ->
                    val x = 0.15f + i * 0.23f
                    fx.burst(x, 0.30f + (i % 2) * 0.18f, if (i % 2 == 0) Accent else Amber, 20, 1.6f)
                }
                fx.burst(0.5f, 0.26f, Color(0xFFFFEB3B), 26, 1.9f)
            }

            is GameEvent.LevelStarted -> {
                // 새 레벨은 HUD 와 배너로만 알립니다.
            }

            is GameEvent.Victory -> {
                haptics.victory()
                sfx.victory()
                bgm.stop()
                fx.burst(0.5f, 0.35f, Amber, 40, 2.2f)
                fx.burst(0.3f, 0.45f, NeonPink, 30, 1.8f)
                fx.burst(0.7f, 0.45f, Accent, 30, 1.8f)
                val isRecord = store.record(engine.score, engine.maxCombo, Levels.MAX_LEVEL)
                val entry = ScoreEntry(
                    score = engine.score,
                    level = Levels.MAX_LEVEL,
                    maxCombo = engine.maxCombo,
                    clearedLevels = engine.clearedLevels,
                    victory = true,
                    playedAt = System.currentTimeMillis()
                )
                val rank = scoreBoard.record(entry)
                topScores = scoreBoard.top
                summary = RunSummary(
                    score = engine.score,
                    best = store.best,
                    caught = engine.caught,
                    maxCombo = engine.maxCombo,
                    reachedLevel = Levels.MAX_LEVEL,
                    bestLevel = store.bestLevel,
                    newRecord = isRecord,
                    victory = true,
                    clearedLevels = engine.clearedLevels,
                    rank = rank,
                    board = scoreBoard.top,
                    entry = entry
                )
                refreshHud()
                phase = Phase.OVER
            }

            GameEvent.GameOver -> {
                haptics.gameOver()
                sfx.gameOver()
                bgm.stop()
                fx.shake(0.035f, 0.6f)
                val isRecord = store.record(engine.score, engine.maxCombo, engine.level)
                val entry = ScoreEntry(
                    score = engine.score,
                    level = engine.level,
                    maxCombo = engine.maxCombo,
                    clearedLevels = engine.clearedLevels,
                    victory = false,
                    playedAt = System.currentTimeMillis()
                )
                val rank = scoreBoard.record(entry)
                topScores = scoreBoard.top
                summary = RunSummary(
                    score = engine.score,
                    best = store.best,
                    caught = engine.caught,
                    maxCombo = engine.maxCombo,
                    reachedLevel = engine.level,
                    bestLevel = store.bestLevel,
                    newRecord = isRecord,
                    victory = false,
                    clearedLevels = engine.clearedLevels,
                    rank = rank,
                    board = scoreBoard.top,
                    entry = entry
                )
                refreshHud()
                phase = Phase.OVER
            }
        }
        refreshHud()
    }

    fun startGame() {
        engine.start()
        // 시작부터 두 바구니를 위쪽 레인에 세워 둡니다(처음 보는 사람도 위치를 알 수 있게).
        engine.moveBasket(Side.LEFT, Lane.TOP_LEFT)
        engine.moveBasket(Side.RIGHT, Lane.TOP_RIGHT)
        engine.drainEvents()
        fx.clear()
        summary = null
        paused = false
        countdown = 3f
        phase = Phase.PLAYING
        hud = Hud(
            level = 1,
            target = Levels.targetOf(1),
            best = store.best,
            bestLevel = store.bestLevel
        )
        bgm.start()
    }

    fun goHome() {
        phase = Phase.START
        fx.clear()
        engine.stop()
        bgm.stop()
        refreshHud()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        paused = true
        bgm.pause()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        // 가려진 사이 바뀐 벨소리 모드를 놓쳤을 수 있어 실제 모드를 한 번 더 읽습니다.
        ringerMode = currentRingerMode(context)
        bgm.setRingerNormal(ringerMode == AudioManager.RINGER_MODE_NORMAL)
        paused = false
        if (phase == Phase.PLAYING) bgm.resume()
    }

    // 하나의 프레임 루프: 배경 애니메이션은 항상, 게임 규칙은 놀이 중에만.
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
            last = now
            fx.update(dt)
            if (phase == Phase.PLAYING && !paused) {
                if (countdown > 0f) {
                    // 시작 전 3·2·1: 이 동안에는 작물이 떨어지지 않습니다.
                    countdown = (countdown - dt).coerceAtLeast(0f)
                } else {
                    engine.update(dt)
                    val events = engine.drainEvents()
                    for (e in events) handle(e)
                    refreshHud()
                }
            }
            frame.intValue++
        }
    }

    val frameTick: () -> Int = { frame.intValue }

    Box(Modifier.fillMaxSize().background(Night)) {
        Canvas(Modifier.fillMaxSize()) {
            frameTick()
            val feverLevel =
                ((if (engine.isFeverActive) 0.9f else 0f) + fx.feverFlash * 0.7f).coerceIn(0f, 1f)
            drawBackdrop(fx.time, feverLevel)
        }

        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            if (phase != Phase.START) {
                HudBar(
                    hud = hud,
                    hapticOn = hapticOn,
                    soundOn = soundOn,
                    ringerMode = ringerMode,
                    onToggleHaptic = { hapticOn = !hapticOn; haptics.button() },
                    onToggleSound = { soundOn = !soundOn; if (!soundOn) sfx.button() }
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (phase == Phase.PLAYING || phase == Phase.OVER) {
                    Playfield(
                        engine = engine,
                        fx = fx,
                        frameTick = frameTick,
                        onTouch = { x, y -> engine.touch(x, y) }
                    )
                    if (paused && phase == Phase.PLAYING) {
                        PausedOverlay(onResume = { paused = false; bgm.resume() })
                    } else if (countdown > 0f) {
                        CountdownOverlay(countdown)
                    }
                }
            }
            if (phase == Phase.PLAYING) {
                BasketBar(
                    hud = hud,
                    onPick = { side, size ->
                        engine.selectSize(side, size)
                        haptics.button()
                        sfx.button()
                        refreshHud()
                    }
                )
            } else {
                Spacer(Modifier.height(16.dp))
            }
        }

        if (phase == Phase.START) {
            StartOverlay(
                best = store.best,
                bestLevel = store.bestLevel,
                topScores = topScores,
                hapticOn = hapticOn,
                soundOn = soundOn,
                ringerMode = ringerMode,
                onToggleHaptic = { hapticOn = !hapticOn; haptics.button() },
                onToggleSound = { soundOn = !soundOn; if (!soundOn) sfx.button() },
                version = appVersion,
                onOpenUpdate = { haptics.button(); sfx.button(); showUpdate = true },
                onOpenRanking = { haptics.button(); sfx.button(); showRanking = true },
                onOpenSettings = { haptics.button(); sfx.button(); showSettings = true },
                onStart = { haptics.button(); sfx.button(); startGame() }
            )
        }
        if (phase == Phase.OVER) {
            summary?.let { s ->
                GameOverOverlay(
                    summary = s,
                    onRetry = { haptics.button(); sfx.button(); startGame() },
                    onHome = { haptics.button(); sfx.button(); goHome() }
                )
            }
        }
        if (showUpdate) {
            UpdatePanel(onClose = { showUpdate = false })
        }
        if (showRanking) {
            RankingPanel(entries = topScores, onClose = { showRanking = false })
        }
        if (showSettings) {
            SettingsPanel(
                version = appVersion,
                internetAllowed = internetAllowed,
                onToggleInternet = { enabled ->
                    haptics.button()
                    sfx.button()
                    setInternetAllowed(enabled)
                },
                hapticOn = hapticOn,
                soundOn = soundOn,
                ringerMode = ringerMode,
                onToggleHaptic = { hapticOn = !hapticOn; haptics.button() },
                onToggleSound = { soundOn = !soundOn; if (!soundOn) sfx.button() },
                onOpenUpdate = { showSettings = false; showUpdate = true },
                onClose = { showSettings = false }
            )
        }
        // 앱을 켤 때 조용히 미리 받아 둔 새 버전이 있으면 '지금 바로 업데이트할까요?' 를 물어봅니다.
        // 창이 게임 위에 뜨면 잠시 멈춰서 작물을 놓치지 않게 합니다.
        UpdateReadyDialog(
            enabled = !showUpdate && !showSettings && !showRanking,
            onVisibilityChange = { shown ->
                if (phase == Phase.PLAYING) {
                    paused = shown
                    if (shown) bgm.pause() else bgm.resume()
                }
            }
        )
    }
}

// ------------------------------------------------------------------ 놀이 화면

@Composable
private fun Playfield(
    engine: GameEngine,
    fx: FxState,
    frameTick: () -> Int,
    onTouch: (Float, Float) -> Unit
) {
    val touch by rememberUpdatedState(onTouch)
    val textPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val w = size.width.toFloat().coerceAtLeast(1f)
                val h = size.height.toFloat().coerceAtLeast(1f)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    touch(down.position.x / w, down.position.y / h)
                    down.consume()
                    // 손가락 두 개(양손)로 각각 다른 쪽 바구니를 동시에 움직일 수 있게
                    // 눌린 손가락 모두의 움직임을 처리합니다.
                    while (true) {
                        val event = awaitPointerEvent()
                        var anyPressed = false
                        for (change in event.changes) {
                            if (!change.pressed) {
                                change.consume()
                                continue
                            }
                            anyPressed = true
                            if (change.positionChanged()) {
                                touch(change.position.x / w, change.position.y / h)
                                change.consume()
                            }
                        }
                        if (!anyPressed) break
                    }
                }
            }
    ) {
        frameTick() // 매 프레임 다시 그리기
        val w = size.width
        val h = size.height
        val (sx, sy) = fx.shakeOffset()

        withTransform({
            translate(sx * w, sy * h)
        }) {
            // 왼쪽·오른쪽 구역을 옅게 나눠 보여 줍니다.
            drawRect(Color(0x104CF0D4), topLeft = Offset(0f, 0f), size = Size(w * 0.5f, h))
            drawRect(Color(0x10FFB84D), topLeft = Offset(w * 0.5f, 0f), size = Size(w * 0.5f, h))
            drawLine(
                color = Color(0x44AFC4FF),
                start = Offset(w * 0.5f, h * 0.02f),
                end = Offset(w * 0.5f, h * 0.98f),
                strokeWidth = w * 0.004f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 0.022f, w * 0.022f))
            )

            // 받침대 + 경사로
            for (lane in Lane.entries) {
                val shape = Arena.shape(lane)
                val catchPoint = Offset(shape.catchX * w, shape.catchY * h)
                val rampEnd = Offset(shape.rampToX * w, shape.rampToY * h)
                val active = engine.basketLane(lane.side) == lane
                drawPad(
                    center = catchPoint,
                    halfWidth = w * 0.115f,
                    active = active,
                    time = fx.time,
                    dropFrom = rampEnd
                )
                drawRamp(
                    from = Offset(shape.rampFromX * w, shape.rampFromY * h),
                    to = rampEnd,
                    highlight = if (active) 0.7f else 0f
                )
            }

            // 바구니 두 개 (각자 자기 쪽 레인만 지킵니다)
            for (side in Side.entries) {
                val lane = engine.basketLane(side) ?: continue
                val shape = Arena.shape(lane)
                drawBasket(
                    rimCenter = Offset(shape.catchX * w, shape.catchY * h),
                    widthPx = engine.basketSize(side).widthFactor * w,
                    flash = fx.basketFlash,
                    time = fx.time
                )
            }

            // 떨어지는 작물
            for (crop in engine.crops) {
                val shape = Arena.shape(crop.lane)
                val rampFrom = Offset(shape.rampFromX * w, shape.rampFromY * h)
                val rampEnd = Offset(shape.rampToX * w, shape.rampToY * h)
                val catchPoint = Offset(shape.catchX * w, shape.catchY * h)
                val radius = crop.kind.radius * w
                val p = crop.progress
                val pos: Offset
                val rotation: Float
                if (p < FallingCrop.ROLL_END) {
                    val u = (p / FallingCrop.ROLL_END).coerceIn(0f, 1f)
                    pos = Offset(
                        rampFrom.x + (rampEnd.x - rampFrom.x) * u,
                        rampFrom.y + (rampEnd.y - rampFrom.y) * u - radius * 0.35f
                    )
                    rotation = u * 520f
                } else {
                    val u = ((p - FallingCrop.ROLL_END) /
                        (1f - FallingCrop.ROLL_END)).coerceIn(0f, 1f)
                    pos = Offset(catchPoint.x, rampEnd.y + (catchPoint.y - rampEnd.y) * u * u)
                    rotation = 520f + u * 90f
                }
                // 그림자
                drawOval(
                    color = Color(0x55000000),
                    topLeft = Offset(catchPoint.x - radius * 0.9f, catchPoint.y + radius * 0.55f),
                    size = Size(radius * 1.8f, radius * 0.45f)
                )
                drawCrop(
                    kind = crop.kind,
                    center = pos,
                    radius = radius,
                    rotation = rotation,
                    neon = crop.neon,
                    time = fx.time
                )
            }

            // 파티클
            for (p in fx.particles) {
                val a = (p.life / p.ttl).coerceIn(0f, 1f)
                drawCircle(
                    color = p.color.copy(alpha = p.color.alpha * a),
                    radius = p.size * w,
                    center = Offset(p.x * w, p.y * h)
                )
            }

            // 점수 팝업
            for (pop in fx.popups) {
                val a = (pop.life / pop.ttl).coerceIn(0f, 1f)
                val grow = 1f + (1f - a) * 0.25f
                textPaint.textSize = w * 0.066f * pop.scale * grow
                textPaint.style = Paint.Style.STROKE
                textPaint.strokeWidth = w * 0.008f
                textPaint.color = android.graphics.Color.argb((a * 220).toInt(), 6, 4, 20)
                drawContext.canvas.nativeCanvas.drawText(pop.text, pop.x * w, pop.y * h, textPaint)
                textPaint.style = Paint.Style.FILL
                textPaint.color = pop.color.copy(alpha = a).toArgb()
                drawContext.canvas.nativeCanvas.drawText(pop.text, pop.x * w, pop.y * h, textPaint)
            }

            // LEVEL CLEAR! 배너 (레벨 클리어 동안 판이 멈춰 있는 1.5초)
            if (engine.isLevelClearing) {
                val left = engine.clearPauseRemaining / GameEngine.LEVEL_CLEAR_PAUSE
                val appear = (1f - left).coerceIn(0f, 1f)
                val fade = (left / 0.35f).coerceIn(0f, 1f)
                val alpha = (appear / 0.18f).coerceIn(0f, 1f) * fade
                val centerY = h * 0.36f
                drawRect(
                    color = Color(0xCC0A1030).copy(alpha = 0.78f * alpha),
                    topLeft = Offset(0f, centerY - h * 0.11f),
                    size = Size(w, h * 0.22f)
                )
                drawLine(
                    color = Amber.copy(alpha = alpha),
                    start = Offset(w * 0.08f, centerY - h * 0.11f),
                    end = Offset(w * 0.92f, centerY - h * 0.11f),
                    strokeWidth = w * 0.006f
                )
                drawLine(
                    color = Amber.copy(alpha = alpha),
                    start = Offset(w * 0.08f, centerY + h * 0.11f),
                    end = Offset(w * 0.92f, centerY + h * 0.11f),
                    strokeWidth = w * 0.006f
                )
                textPaint.style = Paint.Style.FILL
                textPaint.textSize = w * 0.115f * (1f + 0.08f * (1f - appear))
                textPaint.color = Color(0xFFFFE066).copy(alpha = alpha).toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    "LEVEL CLEAR!", w / 2f, centerY + h * 0.005f, textPaint
                )
                textPaint.textSize = w * 0.048f
                textPaint.color = Color.White.copy(alpha = alpha).toArgb()
                val next = if (engine.level < Levels.MAX_LEVEL) "다음 LV.${engine.level}" else "전체 클리어!"
                drawContext.canvas.nativeCanvas.drawText(
                    "LV.${engine.level}  ·  총점 ${engine.score}  ·  $next",
                    w / 2f, centerY + h * 0.055f, textPaint
                )
            }
        }
    }
}

// ------------------------------------------------------------------ HUD

@Composable
private fun HudBar(
    hud: Hud,
    hapticOn: Boolean,
    soundOn: Boolean,
    ringerMode: Int,
    onToggleHaptic: () -> Unit,
    onToggleSound: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0x33101942))
            .border(1.dp, Color(0x334CF0D4), RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // 현재 레벨
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "LEVEL",
                    color = Amber,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.5.sp
                )
                Text(
                    text = "${hud.level}",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    style = TextStyle(shadow = Shadow(Color(0xAAFFC94D), Offset(0f, 0f), 12f))
                )
            }
            Spacer(Modifier.width(10.dp))
            // 이번 레벨 목표 진행도
            Column(Modifier.weight(1f)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "목표 ${hud.levelScore} / ${hud.target}",
                        color = Accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text("LV.${hud.level}", color = SoftText, fontSize = 10.sp)
                }
                Spacer(Modifier.height(3.dp))
                LevelGauge(fraction = (hud.levelScore.toFloat() / hud.target.toFloat()).coerceIn(0f, 1f))
            }
            Spacer(Modifier.width(10.dp))
            // 누적 총점
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "총점",
                    color = SoftText,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${hud.score}",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    style = TextStyle(shadow = Shadow(Color(0xAA4CF0D4), Offset(0f, 0f), 12f))
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                repeat(GameEngine.START_HEARTS) { i ->
                    Text(
                        text = if (i < hud.hearts) "❤\uFE0F" else "\uD83E\uDD0D",
                        fontSize = 16.sp
                    )
                    Spacer(Modifier.width(1.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            NeonDots(hud.neon)
            if (hud.combo >= 2) {
                Spacer(Modifier.width(8.dp))
                Text(
                    "${hud.combo} COMBO",
                    color = Amber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.weight(1f))
            if (ringerMode != AudioManager.RINGER_MODE_NORMAL) {
                // 토글은 켜져 있지만 폰 설정 때문에 소리가 나지 않는 상태를 알려 줍니다.
                Text(
                    text = if (ringerMode == AudioManager.RINGER_MODE_SILENT) "폰 무음" else "폰 진동",
                    color = Amber,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(6.dp))
            }
            ToggleChip(if (hapticOn) "📳" else "📴", hapticOn, onToggleHaptic)
            Spacer(Modifier.width(6.dp))
            ToggleChip(if (soundOn) "🔊" else "🔇", soundOn, onToggleSound)
        }
        if (hud.fever > 0f) {
            Spacer(Modifier.height(6.dp))
            FeverGauge(hud.fever)
        }
    }
}

@Composable
private fun LevelGauge(fraction: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(9.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0x33FFFFFF))
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .background(Brush.horizontalGradient(listOf(Color(0xFF2BE2C4), Color(0xFFFFE066))))
        )
    }
}

@Composable
private fun NeonDots(collected: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(GameEngine.NEON_REQUIRED) { i ->
            val filled = i < collected
            Box(
                Modifier
                    .size(if (filled) 9.dp else 7.dp)
                    .clip(CircleShape)
                    .background(if (filled) NeonPink else Color(0x33FFFFFF))
                    .border(1.dp, if (filled) Color(0xFFFFA8EE) else Color(0x33FFFFFF), CircleShape)
            )
            Spacer(Modifier.width(3.dp))
        }
    }
}

@Composable
private fun FeverGauge(remaining: Float) {
    val fraction = (remaining / GameEngine.FEVER_SECONDS).coerceIn(0f, 1f)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "FEVER ×2",
            color = Color(0xFFFFEB3B),
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            style = TextStyle(shadow = Shadow(Color(0xCCFF3FD0), Offset(0f, 0f), 14f))
        )
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .weight(1f)
                .height(9.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0x33FFFFFF))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF39E6FF), Color(0xFFFFEB3B), Color(0xFFFF3FD0))
                        )
                    )
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "${remaining.roundToInt()}초",
            color = Color(0xFFFFEB3B),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ToggleChip(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(if (on) Color(0x334CF0D4) else Color(0x22FFFFFF))
            .border(1.dp, if (on) Accent.copy(alpha = 0.7f) else Color(0x33FFFFFF), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 13.sp)
    }
}

// ------------------------------------------------------------------ 바구니 선택 (왼쪽·오른쪽 따로)

@Composable
private fun BasketBar(hud: Hud, onPick: (Side, BasketSize) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (side in Side.entries) {
            BasketPanel(
                side = side,
                selected = hud.sizeOf(side),
                modifier = Modifier.weight(1f),
                onPick = { onPick(side, it) }
            )
        }
    }
}

@Composable
private fun BasketPanel(
    side: Side,
    selected: BasketSize,
    modifier: Modifier,
    onPick: (BasketSize) -> Unit
) {
    val tint = side.tint()
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    listOf(tint.copy(alpha = 0.16f), Color(0x14FFFFFF))
                )
            )
            .border(1.dp, tint.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "🧺 ${side.label}",
                color = tint,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black
            )
            Spacer(Modifier.weight(1f))
            Text("${selected.label}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (basketSize in BasketSize.entries) {
                SizeButton(
                    basketSize = basketSize,
                    selected = basketSize == selected,
                    tint = tint,
                    modifier = Modifier.weight(1f),
                    onClick = { onPick(basketSize) }
                )
            }
        }
    }
}

@Composable
private fun SizeButton(
    basketSize: BasketSize,
    selected: Boolean,
    tint: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val point = CropKind.bySize[basketSize]?.firstOrNull()?.points ?: 0
    Column(
        modifier
            .scale(if (selected) 1.02f else 0.96f)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) tint.copy(alpha = 0.30f) else Color(0x1AFFFFFF)
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) tint else Color(0x2EFFFFFF),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(Modifier.size(34.dp, 22.dp)) {
            drawBasket(
                rimCenter = Offset(size.width / 2f, size.height * 0.14f),
                widthPx = size.width * 0.82f,
                flash = 0f,
                time = 0f
            )
        }
        Text(
            text = basketSize.label,
            color = if (selected) tint else Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Black
        )
        Text(
            text = "${point}점",
            color = SoftText,
            fontSize = 8.sp
        )
    }
}

// ------------------------------------------------------------------ 오버레이

@Composable
private fun StartOverlay(
    best: Int,
    bestLevel: Int,
    topScores: List<ScoreEntry>,
    hapticOn: Boolean,
    soundOn: Boolean,
    ringerMode: Int,
    onToggleHaptic: () -> Unit,
    onToggleSound: () -> Unit,
    version: String,
    onOpenUpdate: () -> Unit,
    onOpenRanking: () -> Unit,
    onOpenSettings: () -> Unit,
    onStart: () -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xE60A1024)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("🧺", fontSize = 46.sp)
            Text(
                text = "지니바구니",
                color = Color.White,
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                style = TextStyle(
                    shadow = Shadow(Color(0xCC4CF0D4), Offset(0f, 2f), 26f)
                )
            )
            Text(
                text = "바구니 두 개로 양쪽에서 굴러오는 작물을 받아라!",
                color = Accent,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            // 1~5위 순위 (게임이 끝날 때마다 자동으로 저장됩니다)
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0x33222C55))
                    .border(1.dp, Color(0x33FFC94D), RoundedCornerShape(18.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "🏆 순위 Top 5",
                        color = Amber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "전체 보기 ›",
                        color = Accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenRanking() }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                TopScoreList(entries = topScores)
                Spacer(Modifier.height(6.dp))
                Text(
                    "최고 기록 ${best}점  ·  최고 레벨 " + if (bestLevel > 0) "LV.$bestLevel" else "-",
                    color = SoftText,
                    fontSize = 10.sp
                )
            }
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0x33222C55))
                    .border(1.dp, Color(0x334CF0D4), RoundedCornerShape(20.dp))
                    .padding(14.dp)
            ) {
                RuleLine(
                    "👈👉",
                    "화면 왼쪽을 터치하면 왼쪽 바구니, 오른쪽을 터치하면 오른쪽 바구니가 그 쪽 위/아래로 움직여요. 손가락 두 개로 동시에!"
                )
                Spacer(Modifier.height(9.dp))
                RuleLine(
                    "🧺",
                    "아래 왼쪽·오른쪽 버튼으로 두 바구니 크기를 따로 바꿔요."
                )
                Spacer(Modifier.height(5.dp))
                FruitRuleLine(BasketSize.LARGE)
                Spacer(Modifier.height(3.dp))
                FruitRuleLine(BasketSize.MEDIUM)
                Spacer(Modifier.height(3.dp))
                FruitRuleLine(BasketSize.SMALL)
                Spacer(Modifier.height(9.dp))
                RuleLine(
                    "🏁",
                    "레벨 1부터 20까지! 목표 점수를 채우면 LEVEL CLEAR, 레벨이 오를수록 빨라져요."
                )
                Spacer(Modifier.height(9.dp))
                RuleLine(
                    "⭐",
                    "형광 작물 3개 → 30초 피버 ×2. 하트 3개, 레벨을 깰 때마다 하트 +1"
                )
            }
            Spacer(Modifier.height(12.dp))
            BigButton("시작하기", onStart)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SmallPill("🏆 순위", onOpenRanking)
                Spacer(Modifier.width(8.dp))
                SmallPill("⚙ 설정", onOpenSettings)
                Spacer(Modifier.width(8.dp))
                SmallPill("🔄 업데이트", onOpenUpdate)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ToggleChip(if (hapticOn) "📳" else "📴", hapticOn, onToggleHaptic)
                Spacer(Modifier.width(6.dp))
                Text("진동", color = SoftText, fontSize = 11.sp)
                Spacer(Modifier.width(14.dp))
                ToggleChip(if (soundOn) "🔊" else "🔇", soundOn, onToggleSound)
                Spacer(Modifier.width(6.dp))
                Text("효과음·BGM", color = SoftText, fontSize = 11.sp)
            }
            if (ringerMode != AudioManager.RINGER_MODE_NORMAL) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (ringerMode == AudioManager.RINGER_MODE_SILENT) {
                        "폰이 무음 모드예요. 소리도 진동도 나지 않아요."
                    } else {
                        "폰이 진동 모드예요. 진동만 울리고 소리는 나지 않아요."
                    },
                    color = SoftText,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(6.dp))
            UpdateEntry(version = version, onOpen = onOpenUpdate)
        }
    }
}

@Composable
private fun RuleLine(icon: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(icon, fontSize = 13.sp)
        Spacer(Modifier.width(8.dp))
        Text(text, color = Color(0xFFDCE4FF), fontSize = 11.sp, lineHeight = 16.sp)
    }
}

/** 바구니 크기별 과일 이름을 한 줄로. (예: `소 바구니 · 밤·포도·체리… = 5점`) */
@Composable
private fun FruitRuleLine(size: BasketSize) {
    val point = CropKind.bySize[size]?.firstOrNull()?.points ?: 0
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "${size.label} ${point}점",
            color = if (size == BasketSize.LARGE) Amber else Accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.width(44.dp)
        )
        Text(
            CropKind.namesFor(size),
            color = Color(0xFFDCE4FF),
            fontSize = 10.sp,
            lineHeight = 15.sp
        )
    }
}

/** 시작 화면의 작은 버튼(순위·설정·업데이트). */
@Composable
private fun SmallPill(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = SoftText,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x22FFFFFF))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 6.dp)
    )
}

@Composable
private fun GameOverOverlay(summary: RunSummary, onRetry: () -> Unit, onHome: () -> Unit) {
    val victory = summary.victory
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xE60A1024)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.verticalGradient(
                        if (victory) listOf(Color(0xFF3A2C0E), Color(0xFF141A3C))
                        else listOf(Color(0xFF1B2450), Color(0xFF0E1433))
                    )
                )
                .border(
                    2.dp,
                    when {
                        victory -> Amber
                        summary.newRecord -> Amber
                        else -> Accent.copy(alpha = 0.6f)
                    },
                    RoundedCornerShape(26.dp)
                )
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = when {
                    victory -> "🏆 전체 클리어!"
                    summary.newRecord -> "🎉 신기록!"
                    else -> "게임 오버"
                },
                color = if (victory || summary.newRecord) Amber else Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black
            )
            if (victory) {
                Text(
                    "레벨 20까지 모두 통과했어요. 최고예요!",
                    color = Accent,
                    fontSize = 12.sp
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "${summary.score}",
                color = Color.White,
                fontSize = 54.sp,
                fontWeight = FontWeight.Black,
                style = TextStyle(shadow = Shadow(Color(0xAA4CF0D4), Offset(0f, 0f), 30f))
            )
            Text("최종 점수", color = SoftText, fontSize = 11.sp)
            Spacer(Modifier.height(14.dp))
            StatRow("도달 레벨", "LV.${summary.reachedLevel} / ${Levels.MAX_LEVEL}")
            StatRow("깬 레벨", "${summary.clearedLevels}개")
            StatRow("최고 레벨", if (summary.bestLevel > 0) "LV.${summary.bestLevel}" else "-")
            StatRow("받은 작물", "${summary.caught}개")
            StatRow("최대 콤보", "${summary.maxCombo} 콤보")
            StatRow("최고 점수", "${summary.best} 점")
            Spacer(Modifier.height(12.dp))
            // 이번 판이 몇 위에 들었는지 + 1~5위 목록
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x2EFFC94D))
                    .border(1.dp, Color(0x55FFC94D), RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp, vertical = 9.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "🏆 순위 Top 5",
                        color = Amber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        when {
                            summary.rank == 1 -> "이번 판 1위!"
                            summary.rank != null -> "이번 판 ${summary.rank}위!"
                            summary.board.isEmpty() -> "기록 없음"
                            else -> "5위 밖"
                        },
                        color = if (summary.rank != null) Amber else SoftText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(4.dp))
                TopScoreList(entries = summary.board, highlight = summary.entry)
            }
            Spacer(Modifier.height(16.dp))
            BigButton(if (victory) "한 번 더" else "다시 하기", onRetry)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "홈으로",
                color = SoftText,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onHome() }
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = SoftText, fontSize = 13.sp)
        Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CountdownOverlay(countdown: Float) {
    val number = kotlin.math.ceil(countdown).toInt().coerceIn(1, 3)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x73051028)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "LV.1 준비!",
                color = Amber,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "$number",
                color = Color.White,
                fontSize = 92.sp,
                fontWeight = FontWeight.Black,
                style = TextStyle(shadow = Shadow(Color(0xCC4CF0D4), Offset(0f, 0f), 32f))
            )
            Text(
                text = "양쪽 바구니를 옮기고 크기를 골라 두세요",
                color = SoftText,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun PausedOverlay(onResume: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xCC0A1024)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("일시정지", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(12.dp))
            BigButton("계속하기", onResume)
        }
    }
}

@Composable
private fun BigButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF2BE2C4), Color(0xFF37A8FF))
                )
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color(0xFF06203A),
            fontSize = 19.sp,
            fontWeight = FontWeight.Black
        )
    }
}
