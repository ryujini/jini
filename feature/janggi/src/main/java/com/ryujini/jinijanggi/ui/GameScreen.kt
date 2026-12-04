package com.ryujini.jinijanggi.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Outcome
import com.ryujini.jinijanggi.game.PlayerClock
import com.ryujini.jinijanggi.game.RewardRules
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.TimeControl
import com.ryujini.jinijanggi.game.WeatherKind
import com.ryujini.jinijanggi.game.WeatherRules
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun GameScreen(game: GameController, ads: InterstitialHelper?, onLeave: () -> Unit) {
    SideEffect {
        // 진동 — 알 선택·착수·기물 잡기·판 쪼개짐·장군·대국 종료마다 손맛을 달리합니다.
        game.haptics = { kind -> Haptics.fire(kind) }
    }
    var showInfo by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var askResign by remember { mutableStateOf(false) }
    var showResult by remember { mutableStateOf(false) }
    var showRewardGallery by remember { mutableStateOf(false) }
    // 이겼을 때 보상 사진만 단독으로 크게 보여 주는 연출
    var showcase by remember { mutableStateOf(false) }
    var skipShowcase by remember { mutableStateOf(false) }
    val showcaseAlpha = remember { Animatable(0f) }

    // 대국 중 찾아오는 눈·비·벚꽃·낙엽
    var weatherKind by remember { mutableStateOf(WeatherKind.NONE) }
    var weatherSeed by remember { mutableStateOf(0) }
    var weatherDuration by remember { mutableStateOf(1L) }
    val weatherProgress = remember { Animatable(0f) }

    // 대국을 시작할 때부터 전면 광고를 미리 불러 둡니다(끝난 뒤에 부르면 늦습니다).
    LaunchedEffect(Unit) { ads?.preload() }
    LaunchedEffect(game.inGame) {
        if (game.inGame) ads?.preload()
    }

    // 진 판에서 전면 광고를 **실제로 봤는지** — 못 봤다면 '새 대국' 을 누를 때 다시 띄웁니다.
    var loseAdShown by remember { mutableStateOf(false) }

    // **이겼을 때는 광고가 나오지 않고, 졌을 때만** 전면 광고가 한 번 나옵니다.
    LaunchedEffect(game.status.kind) {
        if (!game.status.over) {
            loseAdShown = false
            return@LaunchedEffect
        }
        if (!AdPolicy.showsAfterGame(game.status.outcome(game.mySide))) return@LaunchedEffect
        delay(LOSE_AD_DELAY_MS)
        ads?.showThen(onShown = { loseAdShown = true }) { }
    }

    // 결과 연출 — 이겼을 때는 보상 사진을 단독으로 크게 보여 주고(약 2초), 스르르 사라진 뒤 결과창을 띄웁니다.
    LaunchedEffect(game.status.kind) {
        if (!game.status.over) {
            showResult = false
            showcase = false
            return@LaunchedEffect
        }
        skipShowcase = false
        val outcome = game.status.outcome(game.mySide)
        val photo = game.rewardShow
        if (outcome == Outcome.WIN && photo != null) {
            showcase = true
            showcaseAlpha.snapTo(0f)
            showcaseAlpha.animateTo(1f, tween(REWARD_FADE_IN_MS))
            // 약 2초 머금되, 화면을 누르면 바로 넘어갑니다.
            var waited = 0L
            while (waited < REWARD_HOLD_MS && !skipShowcase) {
                delay(50)
                waited += 50
            }
            showcaseAlpha.animateTo(0f, tween(REWARD_FADE_OUT_MS, easing = LinearEasing))
            showcase = false
            showResult = true
        } else {
            delay(2400)
            showResult = true
        }
    }

    // 대국 중 날씨
    //  - 자동(기본): 예전처럼 가끔(45~95초) 눈·비·벚꽃·낙엽이 찾아옵니다(15~25초).
    //  - 설정에서 효과를 고르면: 그 효과가 **바로** 시작되어 대국 내내 이어집니다.
    //    그래서 보고 싶은 효과를 골라 바로 확인할 수 있습니다.
    LaunchedEffect(game.inGame, game.weatherChoice) {
        weatherKind = WeatherKind.NONE
        weatherProgress.snapTo(0f)
        if (!game.inGame) return@LaunchedEffect
        when (val fixed = game.weatherChoice.kind) {
            WeatherKind.NONE -> Unit
            null -> {
                // 자동(랜덤)
                while (isActive) {
                    delay(WeatherRules.gapMs())
                    if (!game.inGame || game.status.over) continue
                    val kind = WeatherRules.pick()
                    val duration = WeatherRules.durationMs()
                    weatherSeed = Random.nextInt(1, 1_000_000)
                    weatherDuration = duration
                    weatherKind = kind
                    weatherProgress.snapTo(0f)
                    weatherProgress.animateTo(1f, tween(duration.toInt(), easing = LinearEasing))
                    weatherKind = WeatherKind.NONE
                }
            }
            else -> {
                // 고른 효과 — 랜덤을 기다리지 않고 바로 나옵니다.
                // (그리는 일은 LoopingWeatherOverlay 가 스스로 이어서 맡습니다.)
                weatherKind = fixed
            }
        }
    }

    // 알이 미끄러지는 애니메이션(사용자 수·AI 수 모두).
    val progress = remember { Animatable(1f) }
    LaunchedEffect(game.animSeq) {
        if (game.anim == null) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(
            1f,
            animationSpec = tween(GameController.ANIM_MS.toInt(), easing = FastOutSlowInEasing)
        )
    }
    val animUi = game.anim?.let {
        MoveAnimationUi(it.move, it.piece, it.captured, progress.value)
    }

    // 장군! — 약 0.5초 뒤에 보드가 흔들립니다(알이 착지할 즈음).
    val shake = remember { Animatable(0f) }
    LaunchedEffect(game.checkSeq) {
        if (game.checkSeq <= 0) return@LaunchedEffect
        delay(GameController.CHECK_IMPACT_DELAY_MS)
        shake.snapTo(0f)
        repeat(3) { i ->
            shake.animateTo(if (i % 2 == 0) 1f else -1f, tween(56, easing = LinearEasing))
        }
        shake.animateTo(0f, tween(90))
    }

    // 차가 잡히면 잡힌 자리에서 충격파가 퍼지고, 판이 짧게 묵직하게 흔들립니다.
    // 신호가 올라오면 잡힌 자리가 있을 때만 한 번 터지고, 끝나면 반드시 0 으로 돌아옵니다.
    val impact = remember { Animatable(0f) }
    val chariotShake = remember { Animatable(0f) }
    LaunchedEffect(game.impactSeq) {
        if (game.impactSeq <= 0 || game.impactPos < 0) return@LaunchedEffect
        ChariotImpact.run(impact)
    }
    LaunchedEffect(game.impactSeq) {
        if (game.impactSeq <= 0 || game.impactPos < 0) return@LaunchedEffect
        chariotShake.snapTo(0f)
        try {
            chariotShake.animateTo(1f, tween(ChariotImpact.SHAKE_MS.toInt(), easing = LinearEasing))
        } finally {
            chariotShake.snapTo(0f)
        }
    }

    // 마지막 수가 떨어진 직후의 짧은 강조 맥박 — 새 수마다 0 에서 1 로 잦아듭니다.
    val landPulse = remember { Animatable(1f) }
    LaunchedEffect(game.animSeq) {
        if (game.anim == null) return@LaunchedEffect
        landPulse.snapTo(0f)
        landPulse.animateTo(1f, tween(LAND_PULSE_MS, easing = FastOutSlowInEasing))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(Ink.bg)
            )
    ) {
        Column(Modifier.fillMaxSize()) {
            TopBar(onLeave = onLeave, onSettings = { showSettings = true })
            ScoreBar(game)
            ClockBar(game)

            // 상대가 잡아 간 내 알 (보드 위쪽 = 상대 진영)
            CapturedStrip(
                kinds = game.aiCaptured,
                side = game.mySide,
                pieceStyle = game.pieceStyle,
                label = "잡힌 내 알",
                alignEnd = false
            )

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 2.dp, vertical = 0.dp)
            ) {
                // 판 비율(9:10)을 지키면서 주어진 영역을 넘지 않게 계산합니다.
                val boardH = minOf(maxHeight, maxWidth / 0.9f)
                val boardW = boardH * 0.9f
                // 테마에 맞는 은은한 빛이 판 뒤에 번집니다(다크·일반·클래식).
                Box(
                    modifier = Modifier
                        .size(boardW, boardH)
                        .align(Alignment.Center)
                        .background(
                            Brush.radialGradient(
                                listOf(Ink.boardHalo, Color(0x00000000))
                            )
                        )
                )
                JanggiBoardView(
                    board = game.board,
                    selected = game.selected,
                    targets = game.legalTargets,
                    lastMove = game.lastMove,
                    hint = game.hint,
                    checkSide = game.checkSide,
                    userSide = game.mySide,
                    boardStyle = game.boardStyle,
                    pieceStyle = game.pieceStyle,
                    anim = animUi,
                    impact = impact.value,
                    impactEvent = game.impactSeq,
                    impactPos = game.impactPos,
                    landPulse = landPulse.value,
                    weather = if (game.weatherChoice.isFixed) {
                        game.weatherChoice.kind ?: WeatherKind.NONE
                    } else {
                        weatherKind
                    },
                    wet = if (game.weatherChoice.isFixed) {
                        1f
                    } else {
                        WeatherRules.wetness(
                            (weatherProgress.value * weatherDuration).toLong(),
                            weatherDuration
                        )
                    },
                    weatherSeed = weatherSeed,
                    onTap = { game.onSquare(it) },
                    modifier = Modifier
                        .size(boardW, boardH)
                        .align(Alignment.Center)
                        .graphicsLayer {
                            val c = chariotShake.value
                            // 잦아드는 진동 — 충격 뒤 판이 두어 번 크게 흔들리며 멈춥니다.
                            translationX = shake.value * 7f + sin(c * (6f * PI).toFloat()) * 9f * (1f - c)
                            translationY = cos(c * (7f * PI).toFloat()) * 7f * (1f - c)
                        }
                )
                // 눈송이·빗줄기·꽃잎·낙엽은 판 위에 그립니다(알과 격자선을 가리지 않게 가늘게).
                val overlayModifier = Modifier
                    .size(boardW, boardH)
                    .align(Alignment.Center)
                    .testTag("weatherOverlay")
                if (game.weatherChoice.isFixed) {
                    // 고른 효과 — 스스로 계속 흐르며 대국 내내 이어집니다.
                    LoopingWeatherOverlay(
                        kind = game.weatherChoice.kind ?: WeatherKind.NONE,
                        seed = 7000 + (game.weatherChoice.kind?.ordinal ?: 0),
                        modifier = overlayModifier
                    )
                } else {
                    WeatherOverlay(
                        kind = weatherKind,
                        phase = weatherProgress.value,
                        alpha = WeatherRules.envelope(weatherProgress.value),
                        seed = weatherSeed,
                        modifier = overlayModifier
                    )
                }
            }

            // 내가 잡은 상대 알 (보드 아래쪽 = 내 진영)
            CapturedStrip(
                kinds = game.myCaptured,
                side = game.mySide.other,
                pieceStyle = game.pieceStyle,
                label = "잡은 알",
                alignEnd = true
            )

            StatusBar(game)
            ActionBar(
                game = game,
                onResign = { askResign = true }
            )
            Spacer(Modifier.height(8.dp))
        }

        // 장군! 배너 + 금빛·적빛 섬광
        CheckBanner(seq = game.checkSeq)

        // 승리/패배 연출
        if (game.status.over) {
            ResultEffect(
                outcome = game.status.outcome(game.mySide),
                title = game.status.title,
                detail = game.status.detail,
                onTap = { if (!showcase) showResult = true }
            )
        }

        // 이겼을 때 — 보상 사진만 단독으로 크게, 약 2초 뒤 스르르 닫히고 결과창이 뜹니다.
        if (showcase) {
            game.rewardShow?.let { photo ->
                RewardShowcase(
                    progress = photo,
                    alpha = showcaseAlpha.value,
                    onTap = { skipShowcase = true }
                )
            }
        }
    }

    if (showResult && game.status.over) {
        AlertDialog(
            onDismissRequest = { },
            containerColor = Ink.card,
            titleContentColor = Ink.cream,
            textContentColor = Ink.muted,
            title = {
                Text(
                    game.status.title,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp
                )
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(game.status.detail, color = Ink.muted, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "초 %.1f점 · 한 %.1f점".format(
                            Rules.score(game.board, Side.CHO),
                            Rules.score(game.board, Side.HAN)
                        ),
                        color = Ink.muted,
                        fontSize = 13.sp
                    )
                    Text(
                        "총 ${if (game.records.isEmpty()) 0 else game.records.first().moveCount}수 · 대국이력에 저장됨",
                        color = Ink.muted.copy(alpha = 0.8f),
                        fontSize = 12.sp
                    )
                    val outcome = game.status.outcome(game.mySide)
                    if (game.autoMode) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "자동 급수 " + (game.autoState?.gradeWithScore ?: ""),
                            color = Ink.gold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        // 이번 판을 반영한 점수를 0 기준 양방향 게이지로도 보여 줍니다.
                        val autoScore = game.autoScore
                        if (autoScore != null) {
                            Spacer(Modifier.height(4.dp))
                            AutoLevelGauge(score = autoScore, barWidth = 108.dp, barHeight = 6.dp)
                        }
                        if (game.autoLevelNotice.isNotEmpty()) {
                            Text(game.autoLevelNotice, color = Ink.gold, fontSize = 12.sp)
                        }
                    }
                    if (outcome == Outcome.WIN) {
                        Spacer(Modifier.height(6.dp))
                        // 사진 개수·칸 수 같은 숫자 대신 '보상 보기' 만 둘니다.
                        TextButton(
                            onClick = { showRewardGallery = true },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("보상 보기", color = Ink.gold, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = {
                // 진 판에서 아직 전면 광고를 못 봤다면, '새 대국' 을 누를 때 확실히 한 번 띄웁니다.
                TextButton(
                    onClick = {
                        val outcome = game.status.outcome(game.mySide)
                        if (AdPolicy.showBeforeNextGame(outcome, loseAdShown)) {
                            ads?.showThen(onShown = { loseAdShown = true }) { onLeave() }
                        } else {
                            onLeave()
                        }
                    }
                ) {
                    Text("새 대국", color = Ink.gold)
                }
            }
        )
    }

    if (showRewardGallery) {
        RewardGalleryDialog(progress = game.reward, onClose = { showRewardGallery = false })
    }

    if (askResign) {
        AlertDialog(
            onDismissRequest = { askResign = false },
            containerColor = Ink.card,
            titleContentColor = Ink.cream,
            title = { Text("기권할까요?") },
            text = { Text("${game.mySide.korean} 진영이 기권하면 ${game.mySide.other.korean} 승이 됩니다.", color = Ink.muted) },
            confirmButton = {
                TextButton(onClick = {
                    askResign = false
                    game.resign()
                }) { Text("기권", color = Color(0xFFE38C8A)) }
            },
            dismissButton = {
                TextButton(onClick = { askResign = false }) { Text("더 두기", color = Ink.muted) }
            }
        )
    }

    if (showSettings) {
        SettingsDialog(
            game = game,
            onClose = { showSettings = false },
            onOpenInfo = {
                showSettings = false
                showInfo = true
            },
            // 전체 초기화를 하면 대국 화면을 떠나 홈으로 돌아갑니다(진행 중인 대국도 지워집니다).
            onReset = {
                showSettings = false
                onLeave()
            }
        )
    }

    if (showInfo) {
        InfoDialog(onClose = { showInfo = false }, game = game)
    }
}

/* ------------------------------------------------------------ 장군! 배너 */

/** 진 판이 끝나고 전면 광고가 뜨기까지의 여유(결과 연출을 먼저 보여 줍니다). */
private const val LOSE_AD_DELAY_MS = 1600L

/** 이긴 판의 보상 사진 단독 연출 — 나타나는 시간, 머무는 시간, 스르르 사라지는 시간(ms). */
private const val REWARD_FADE_IN_MS = 320
private const val REWARD_HOLD_MS = 2_000L
private const val REWARD_FADE_OUT_MS = 620

/** 마지막 수가 떨어진 직후 강조 테가 한 번 퍼지며 잦아드는 시간(ms). */
private const val LAND_PULSE_MS = 700

@Composable
private fun CheckBanner(seq: Int) {
    var visible by remember { mutableStateOf(false) }
    var key by remember { mutableStateOf(0) }
    val scale = remember { Animatable(0.6f) }
    val flash = remember { Animatable(0f) }

    LaunchedEffect(seq) {
        if (seq <= 0) return@LaunchedEffect
        // 알이 착지할 즈음(약 0.5초 뒤)에 배너와 섬광이 터집니다.
        delay(GameController.CHECK_IMPACT_DELAY_MS)
        key += 1
        visible = true
        scale.snapTo(0.55f)
        flash.snapTo(1f)
        scale.animateTo(1f, tween(180, easing = FastOutSlowInEasing))
        flash.animateTo(0f, tween(520))
        delay(900)
        scale.animateTo(1.06f, tween(260))
        visible = false
    }

    if (!visible) return

    Box(Modifier.fillMaxSize()) {
        // 금빛·적빛 섬광
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(
                            Color(0xFFFFC95E).copy(alpha = 0.34f * flash.value),
                            Color(0xFFE24A45).copy(alpha = 0.18f * flash.value),
                            Color(0x00000000)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    alpha = if (visible) 1f else 0f
                }
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xF2A8201C), Color(0xF2C8451F), Color(0xF2A8201C))
                    )
                )
                .border(
                    2.5.dp,
                    Brush.horizontalGradient(listOf(Color(0xFFFFD98A), Color(0xFFFFF3CF), Color(0xFFFFD98A))),
                    RoundedCornerShape(18.dp)
                )
                .padding(horizontal = 30.dp, vertical = 14.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "將軍!",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 40.sp,
                    color = Color(0xFFFFF6DC),
                    letterSpacing = 6.sp
                )
                Text(
                    "(장군!)",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFFE0A8),
                    letterSpacing = 2.sp
                )
            }
        }
    }
}

/* ------------------------------------------------------------ 승리·패배 연출 */

@Composable
private fun ResultEffect(outcome: Outcome, title: String, detail: String, onTap: () -> Unit) {
    val t = remember { Animatable(0f) }
    val banner = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        banner.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        t.animateTo(1f, tween(3400, easing = LinearEasing))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onTap() }
    ) {
        when (outcome) {
            Outcome.WIN -> {
                // 밝은 금빛 섬광
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    Color(0xFFFFD98A).copy(alpha = 0.30f * (1f - t.value * 0.75f)),
                                    Color(0x00000000)
                                )
                            )
                        )
                )
                Confetti(t.value)
            }
            Outcome.LOSE -> {
                // 어두운 비네팅 — 화면 가장자리가 무겁게 가라앉습니다.
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0x00000000),
                                    Color(0x66000000),
                                    Color(0xCC05080A)
                                ),
                                center = Offset.Unspecified,
                                radius = 1400f
                            )
                        )
                )
            }
            Outcome.DRAW -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0x33000000))
                )
            }
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = when (outcome) {
                    Outcome.WIN -> "승리!"
                    Outcome.LOSE -> "패배"
                    Outcome.DRAW -> "무승부"
                },
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 62.sp,
                letterSpacing = 4.sp,
                color = when (outcome) {
                    Outcome.WIN -> Color(0xFFFFE7A8)
                    Outcome.LOSE -> Color(0xFFB9C6C0)
                    Outcome.DRAW -> Ink.cream
                },
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = 0.7f + 0.3f * banner.value
                        scaleY = 0.7f + 0.3f * banner.value
                        alpha = banner.value
                    }
            )
            Spacer(Modifier.height(6.dp))
            Text(
                title,
                color = Ink.cream,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.graphicsLayer { alpha = banner.value }
            )
            if (detail.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    detail,
                    color = Ink.muted,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .padding(horizontal = 32.dp)
                        .graphicsLayer { alpha = banner.value },
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** 승리 꽃가루 — 위에서 쏟아져 내리며 회전합니다. */
@Composable
private fun Confetti(progress: Float) {
    val pieces = remember {
        val rnd = Random(20261130)
        val colors = listOf(
            Color(0xFFFFD166), Color(0xFFEF476F), Color(0xFF06D6A0),
            Color(0xFF118AB2), Color(0xFFFFF3C4), Color(0xFFE76F51)
        )
        List(150) {
            ConfettiPiece(
                x = rnd.nextFloat(),
                y0 = rnd.nextFloat() * 1.2f - 0.2f,
                speed = 0.75f + rnd.nextFloat() * 1.1f,
                size = 7f + rnd.nextFloat() * 8f,
                color = colors[rnd.nextInt(colors.size)],
                rot = rnd.nextFloat() * 360f,
                sway = rnd.nextFloat() * 6f
            )
        }
    }
    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        pieces.forEach { p ->
            val y = ((p.y0 + progress * p.speed) % 1.25f) * h - h * 0.1f
            val x = p.x * w + sin((progress * 7f + p.sway).toDouble() * PI).toFloat() * 18f
            rotate(degrees = p.rot + progress * 620f, pivot = Offset(x, y)) {
                drawRoundRect(
                    color = p.color.copy(alpha = 0.92f),
                    topLeft = Offset(x, y),
                    size = Size(p.size, p.size * 0.55f),
                    cornerRadius = CornerRadius(1.6f)
                )
            }
        }
    }
}

private data class ConfettiPiece(
    val x: Float,
    val y0: Float,
    val speed: Float,
    val size: Float,
    val color: Color,
    val rot: Float,
    val sway: Float
)

/* ------------------------------------------------------------ 위쪽 바 */

@Composable
private fun TopBar(onLeave: () -> Unit, onSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 6.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onLeave, contentPadding = PaddingValues(horizontal = 8.dp)) {
            Text("‹ 그만", color = Ink.muted, fontSize = 14.sp)
        }
        Text(
            "지니장기",
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            color = Ink.cream
        )
        TextButton(onClick = onSettings, contentPadding = PaddingValues(horizontal = 8.dp)) {
            Text("설정", color = Ink.muted, fontSize = 14.sp)
        }
    }
}

@Composable
private fun ScoreBar(game: GameController) {
    val choScore = Rules.score(game.board, Side.CHO)
    val hanScore = Rules.score(game.board, Side.HAN)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ScorePill("초", choScore, Ink.choAccent, game.mySide == Side.CHO)
        Spacer(Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // 전광판 — 지금까지 둔 수 / 한 판의 최대 수.
            val left = GameController.MOVE_LIMIT - game.moveCount
            Text(
                "${game.moveCount} / ${GameController.MOVE_LIMIT}수",
                color = when {
                    game.moveCount >= GameController.MOVE_LIMIT -> Color(0xFFE24A45)
                    left <= 20 -> Ink.gold
                    else -> Ink.cream.copy(alpha = 0.92f)
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                if (game.autoMode) game.autoSummary else "AI ${game.level.label}",
                color = if (game.autoMode) Ink.gold.copy(alpha = 0.92f) else Ink.muted.copy(alpha = 0.9f),
                fontSize = 9.sp,
                maxLines = 1
            )
            // 자동 급수 점수 — 0 을 가운데 둔 짧은 양방향 게이지(+는 오른쪽, -는 왼쪽).
            val autoScore = game.autoScore
            if (game.autoMode && autoScore != null) {
                Spacer(Modifier.height(2.dp))
                AutoLevelGauge(score = autoScore, barWidth = 74.dp, barHeight = 4.dp)
            }
            if (game.passStreak > 0) {
                Text(
                    "한수쉼 ${game.passStreak}회",
                    color = Ink.gold.copy(alpha = 0.9f),
                    fontSize = 9.sp
                )
            }
        }
        Spacer(Modifier.weight(1f))
        ScorePill("한", hanScore, Ink.hanAccent, game.mySide == Side.HAN)
    }
}

/** 대국 시간 — 나와 AI 각각의 남은 시간과 남은 초읽기 횟수. */
@Composable
private fun ClockBar(game: GameController) {
    val tc = game.timeControl
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ClockPill(
            side = Side.CHO,
            clock = game.choClock,
            tc = tc,
            active = !game.status.over && game.turn == Side.CHO,
            isMine = game.mySide == Side.CHO
        )
        Spacer(Modifier.weight(1f))
        Text(
            if (tc.unlimited) "무제한" else "제한 ${tc.label} · ${tc.byoyomiMs / 1000}초×${tc.byoyomiCount}",
            color = Ink.muted.copy(alpha = 0.85f),
            fontSize = 9.sp
        )
        Spacer(Modifier.weight(1f))
        ClockPill(
            side = Side.HAN,
            clock = game.hanClock,
            tc = tc,
            active = !game.status.over && game.turn == Side.HAN,
            isMine = game.mySide == Side.HAN
        )
    }
}

@Composable
private fun ClockPill(
    side: Side,
    clock: PlayerClock,
    tc: TimeControl,
    active: Boolean,
    isMine: Boolean
) {
    val color = if (side == Side.CHO) Ink.choAccent else Ink.hanAccent
    val low = !tc.unlimited && clock.displayMs <= 10_000L
    val shape = RoundedCornerShape(9.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (active) color.copy(alpha = 0.16f) else Ink.chipFill)
            .border(
                if (active) 1.4.dp else 1.dp,
                if (active) color.copy(alpha = 0.85f) else Ink.cardLine,
                shape
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            side.korean,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = color
        )
        if (isMine) {
            Spacer(Modifier.width(3.dp))
            Text("나", color = Ink.gold, fontSize = 8.sp)
        }
        Spacer(Modifier.width(6.dp))
        Text(
            if (tc.unlimited) "∞" else PlayerClock.format(clock.displayMs),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = when {
                tc.unlimited -> Ink.muted
                low -> Color(0xFFFF6B5E)
                else -> Ink.cream
            }
        )
        if (!tc.unlimited && clock.inByoyomi) {
            Spacer(Modifier.width(5.dp))
            Text(
                "초읽기 ${clock.byoyomiLeft}회",
                color = if (clock.byoyomiLeft <= 1) Color(0xFFFF9A8F) else Ink.muted,
                fontSize = 8.sp
            )
        }
    }
}

@Composable
private fun ScorePill(label: String, score: Double, color: Color, isMine: Boolean) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            label,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = color
        )
        Spacer(Modifier.width(5.dp))
        Text(
            "%.1f".format(score),
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = Ink.cream
        )
        if (isMine) {
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Ink.gold)
            )
        }
    }
}

/** 잡은 알을 차례대로 쌓아 보여 주는 줄. 알을 크게 그리고 줄바꿈을 받칩니다. */
@Composable
private fun CapturedStrip(
    kinds: List<Kind>,
    side: Side,
    pieceStyle: PieceStyle,
    label: String,
    alignEnd: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start
    ) {
        if (alignEnd) {
            CapturedRow(kinds = kinds, side = side, pieceStyle = pieceStyle, modifier = Modifier.weight(1f, fill = false))
            if (kinds.isNotEmpty()) Spacer(Modifier.width(6.dp))
            Text(
                label,
                color = if (Ink.light) Ink.muted else Ink.muted.copy(alpha = 0.7f),
                fontSize = 10.sp,
                maxLines = 1
            )
        } else {
            Text(
                label,
                color = if (Ink.light) Ink.muted else Ink.muted.copy(alpha = 0.7f),
                fontSize = 10.sp,
                maxLines = 1
            )
            if (kinds.isNotEmpty()) Spacer(Modifier.width(6.dp))
            CapturedRow(kinds = kinds, side = side, pieceStyle = pieceStyle, modifier = Modifier.weight(1f, fill = false))
        }
    }
}

@Composable
private fun StatusBar(game: GameController) {
    val main = when {
        game.status.over -> game.status.title
        game.thinking -> "상대가 생각 중…"
        game.turn == game.mySide -> "${game.turn.korean} 차례 — 두세요"
        else -> "${game.turn.korean} 차례"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                main,
                color = Ink.cream,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (game.checkSide != null) {
                Spacer(Modifier.width(8.dp))
                Text("장군!", color = Color(0xFFE24A45), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
        if (game.notice.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                game.notice,
                color = if (game.hintShowing) Color(0xFF6FE0C0) else Ink.muted,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun ActionBar(game: GameController, onResign: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        ActionButton("한수쉼", game.canPass) { game.pass() }
        ActionButton(
            label = if (game.hintShowing) "힌트 끄기" else "힌트",
            enabled = game.canHint,
            active = game.hintShowing
        ) { game.toggleHint() }
        ActionButton("기권", game.inGame && !game.status.over, danger = true, onClick = onResign)
    }
}

@Composable
private fun RowScope.ActionButton(
    label: String,
    enabled: Boolean,
    danger: Boolean = false,
    active: Boolean = false,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .weight(1f)
            .height(40.dp),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(0.dp),
        border = androidx.compose.foundation.BorderStroke(
            width = if (active) 1.4.dp else 1.dp,
            color = if (active) Color(0xFF4FD1AE) else Ink.cardLine
        )
    ) {
        Text(
            label,
            fontSize = 12.sp,
            color = when {
                !enabled -> Ink.muted.copy(alpha = 0.4f)
                active -> Color(0xFF7FE8C8)
                danger -> Color(0xFFE38C8A)
                else -> Ink.cream
            }
        )
    }
}

@Composable
fun InfoDialog(onClose: () -> Unit, game: GameController? = null) {
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Ink.card,
        titleContentColor = Ink.cream,
        textContentColor = Ink.muted,
        title = {
            Text(
                "지니장기",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("한국 장기 9×10, 초(楚)가 먼저 둡니다.", color = Ink.muted, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                Text("규칙", color = Ink.gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "· 포는 기물 하나를 넘어야 하고, 포끼리는 넘거나 잡을 수 없습니다.\n" +
                        "· 마는 발목, 상은 길목이 막히면 못 갑니다.\n" +
                        "· 사·궁은 궁성 안에서 사선으로도 움직입니다.\n" +
                        "· 졸·병은 앞과 옆으로, 상대 궁성 사선에서는 대각선으로 잡습니다.\n" +
                        "· 한수쉼이 있고, 양쪽이 잇달아 쉬면 점수로 승부를 냅니다.\n" +
                        "· 빅장(두 궁이 마주 봄)은 무승부입니다.\n" +
                        "· 같은 판면이 3회 반복되게 만드는 연속 장군은 둘 수 없고,\n" +
                        "  장군이 아닌 3회 동수 반복은 무승부입니다.\n" +
                        "· 점수: 차13 · 포7 · 마5 · 상3 · 사3 · 졸병2, 한(漢)은 덤 1.5점.",
                    color = Ink.muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(10.dp))
                Text("대국 시간", color = Ink.gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "· 기본은 제한시간 3분 + 초읽기 30초 3회입니다(홈에서 5분·10분·무제한 선택).\n" +
                        "· 제한시간을 다 쓰면 초읽기 30초 안에 두어야 하고, 10초 이하에서 초침 소리가 납니다.\n" +
                        "· 초읽기 3회를 다 쓰면 시간패입니다.",
                    color = Ink.muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(10.dp))
                Text("AI 엔진", color = Ink.gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                val engineText = when {
                    game == null -> "Fairy-Stockfish (GPL v3)"
                    game.engineName.isNotEmpty() -> game.engineName
                    game.engineFallback -> "기본 엔진(간이) — Fairy-Stockfish 를 띄우지 못했습니다"
                    else -> "Fairy-Stockfish (GPL v3) · 시작 중"
                }
                Text(engineText, color = Ink.muted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    "이 앱은 Fairy-Stockfish(GPL v3, https://github.com/fairy-stockfish/Fairy-Stockfish)를 앱 안에서 실행합니다. " +
                        "앱 전체 소스와 빌드 방법은 https://github.com/ryujini/jini-janggi 에서 받을 수 있습니다.",
                    color = Ink.muted.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                Spacer(Modifier.height(10.dp))
                Text("배경음악", color = Ink.gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "저작권이 없는(퍼블릭 도메인·CC0) 실제 클래식 연주 녹음 세 곡입니다.\n" +
                        "· 에릭 사티 — 짐노페디 1번\n" +
                        "· 클로드 드뷔시 — 달빛\n" +
                        "· 요한 제바스티안 바흐 — G선상의 아리아\n" +
                        "출처와 라이선스는 저장소의 NOTICE 파일에 적어 두었습니다.",
                    color = Ink.muted.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "폰이 진동·무음 모드이면 착수음·효과음·배경음악이 모두 조용해집니다.",
                    color = Ink.muted.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("닫기", color = Ink.gold) }
        }
    )
}
