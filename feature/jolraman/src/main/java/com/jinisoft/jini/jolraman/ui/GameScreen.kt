package com.jinisoft.jini.jolraman.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinisoft.jini.jolraman.JolramanSaveStore
import com.jinisoft.jini.jolraman.engine.GameCommand
import com.jinisoft.jini.jolraman.engine.Items
import com.jinisoft.jini.jolraman.engine.Job
import com.jinisoft.jini.jolraman.engine.OfflineWorldEngine
import com.jinisoft.jini.jolraman.engine.SaveCodec
import com.jinisoft.jini.jolraman.engine.Zones
import com.jinisoft.jini.jolraman.engine.restoreEngine
import com.jinisoft.jini.jolraman.fx.GameAudio

/** 화면과 엔진을 잇는 상태 보관자. 화면이 다시 그려지는 시점만 조절합니다. */
class JolramanGameUi(context: Context) {

    private val store = JolramanSaveStore(context.applicationContext)

    /** 소리·진동(합성 효과음·구역별 오케스트라 BGM·햅틱). */
    val audio = GameAudio(context.applicationContext)

    /** 고해상도 2D 그림 저장소(지도·스프라이트·아이콘). 나갈 때 풀어 둡니다. */
    val assets = GameAssets(context.applicationContext)

    var engine: OfflineWorldEngine? by mutableStateOf(null)
        private set
    var needCreate: Boolean by mutableStateOf(false)
        private set
    var panel: GamePanel? by mutableStateOf(null)
    var toast: String? by mutableStateOf(null)

    /** 게임 설정(세이브에도 저장). */
    var soundOn: Boolean by mutableStateOf(true)
        private set
    var hapticsOn: Boolean by mutableStateOf(true)
        private set

    /** 매 프레임(그리기용) */
    val frame = mutableIntStateOf(0)

    /** 0.2초마다(글자·수치 갱신용) */
    val ui = mutableIntStateOf(0)

    init {
        val json = store.load()
        if (json != null) {
            engine = runCatching { restoreEngine(json) }.getOrElse {
                restoreEngine(SaveCodec.encode(com.jinisoft.jini.jolraman.engine.GameState()))
            }
        } else {
            needCreate = true
        }
        readSettings()
        engine?.let { assets.preloadZone(it.state.zoneId) }
    }

    fun start(name: String, job: Job) {
        val fresh = OfflineWorldEngine()
        fresh.post(GameCommand.CreateCharacter(name, job))
        fresh.tick(16)
        engine = fresh
        needCreate = false
        readSettings()
        assets.preloadZone(fresh.state.zoneId)
        save()
    }

    private fun readSettings() {
        val settings = engine?.state?.settings ?: return
        soundOn = settings.sound
        hapticsOn = settings.haptics
        audio.soundEnabled = soundOn
        audio.hapticsEnabled = hapticsOn
    }

    fun setSound(on: Boolean) {
        soundOn = on
        audio.soundEnabled = on
        engine?.state?.settings?.sound = on
        save()
    }

    fun setHaptics(on: Boolean) {
        hapticsOn = on
        engine?.state?.settings?.haptics = on
        save()
    }

    fun save() {
        val current = engine ?: return
        runCatching { store.save(SaveCodec.encode(current.state)) }
    }

    fun reset() {
        store.clear()
        engine = null
        needCreate = true
    }

    fun post(command: GameCommand) {
        engine?.post(command)
    }

    /** 엔진이 알린 소리·진동 신호를 재생합니다(매 프레임). */
    fun playCues() {
        val current = engine ?: return
        audio.playAll(current.state.drainCues())
    }

    fun startAudio() {
        val current = engine ?: return
        audio.soundEnabled = soundOn
        audio.hapticsEnabled = hapticsOn
        audio.start(current.state.zoneId)
    }

    fun onPause() {
        save()
        audio.pause()
    }

    fun onResume() {
        audio.resume()
    }

    fun onDestroy() {
        audio.release()
        assets.release()
    }
}

@Composable
fun JolramanScreen(game: JolramanGameUi, onExit: () -> Unit) {
    // 0.2초마다 한 번씩 글자를 새로 읽습니다.
    @Suppress("UNUSED_VARIABLE")
    val uiTick = game.ui.intValue
    val engine = game.engine

    if (engine == null || game.needCreate) {
        BackHandler { onExit() }
        CreateCharacterPanel(onCreate = { name, job -> game.start(name, job) })
        return
    }

    val state = engine.state
    BackHandler {
        if (game.panel != null) {
            game.panel = null
        } else {
            game.save()
            onExit()
        }
    }

    LaunchedEffect(engine) {
        game.startAudio()
        var last = withFrameNanos { it }
        var frameAcc = 0L
        var uiAcc = 0L
        var saveAcc = 0L
        var zone = state.zoneId
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1_000_000L).coerceIn(1L, 50L)
                last = now
                engine.tick(dt)
                // 엔진이 알린 타격음·진동·화면 흔들림을 그때그때 냅니다.
                game.playCues()
                if (state.zoneId != zone) {
                    zone = state.zoneId
                    game.audio.setZone(zone)
                    game.assets.preloadZone(zone)
                }
                frameAcc += dt
                uiAcc += dt
                saveAcc += dt
                if (frameAcc >= 16) {
                    game.frame.intValue++
                    frameAcc = 0
                }
                if (uiAcc >= 200) {
                    game.ui.intValue++
                    uiAcc = 0
                }
                if (saveAcc >= 20_000) {
                    game.save()
                    saveAcc = 0
                }
            }
        }
    }

    val config = LocalConfiguration.current
    val compact = config.screenWidthDp < 720
    val edge = if (compact) 8.dp else 12.dp
    // v1.0.17 (이슈 #11-b): 좌측 위(퀘스트 배너)와 좌측 아래(로그·조이스틱)가 겹치지 않게
    // 화면 높이에 따라 줄 수·크기를 줄이고, 위쪽 칸에 아래쪽이 쓸 높이를 빼 둡니다.
    val logLines = when {
        config.screenHeightDp < 400 -> 2
        config.screenHeightDp < 560 -> 3
        else -> 4
    }
    val joystickSize = if (compact) 92.dp else 112.dp
    val logStripHeight = (12 * logLines + 10).dp
    // 아래쪽(줍기·로그·조이스틱)이 쓰는 높이 + 여유
    val leftBottomReserve = joystickSize + logStripHeight + 54.dp

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B09))) {
        WorldView(state, game.frame, game.assets, Modifier.fillMaxSize())

        // ── 좌측 상단: 초상화 + Lv/HP/MP/EXP/전투력 + 메인 퀘스트 배너
        // 퀘스트 배너는 남는 높이까지만 쓰고, 남는 높이가 모자라면 그 안에서 잘립니다(로그 창과 겹치지 않음).
        Column(
            Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = edge, top = 6.dp)
                .fillMaxHeight()
                .padding(bottom = leftBottomReserve)
        ) {
            PlayerCard(state, game.assets)
            BuffStrip(state)
            QuestBanner(
                state = state,
                onClaim = { game.post(GameCommand.ClaimQuest) },
                modifier = Modifier.weight(1f, fill = false),
                compact = config.screenHeightDp < 480
            )
        }

        // ── 우측 상단: 아데나 + 아이콘 바 + 미니맵
        Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end = edge, top = 6.dp)) {
            MenuBar(
                state = state,
                assets = game.assets,
                soundOn = game.soundOn,
                hapticsOn = game.hapticsOn,
                onToggleSound = { game.setSound(!game.soundOn) },
                onToggleHaptic = { game.setHaptics(!game.hapticsOn) },
                onOpenShop = { game.panel = GamePanel.SHOP },
                onOpenInventory = { game.panel = GamePanel.INVENTORY },
                onOpenEnhance = { game.panel = GamePanel.ENHANCE },
                onOpenQuest = { game.panel = GamePanel.QUEST },
                onOpenSkills = { game.panel = GamePanel.SKILLS },
                onOpenHelp = { game.panel = GamePanel.HELP },
                onExit = {
                    game.save()
                    onExit()
                }
            )
        }

        // ── 좌측 하단: NPC 대화·줍기 + 전투·획득 로그 + 가상 조이스틱
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = edge, bottom = 8.dp),
            horizontalAlignment = Alignment.Start
        ) {
            NpcPrompt(
                state = state,
                onClick = { action ->
                    game.panel = when (action) {
                        NpcAction.Shop -> GamePanel.SHOP
                        NpcAction.Warehouse -> GamePanel.WAREHOUSE
                        NpcAction.Enhance -> GamePanel.ENHANCE
                        NpcAction.Teleport -> GamePanel.TELEPORT
                    }
                }
            )
            val near = state.nearestGround()
            if (near != null) {
                Spacer(Modifier.height(3.dp))
                GameButton(
                    label = "줍기 · ${if (near.itemId == Items.ADENA) "${near.count} 아데나" else near.def.name}",
                    onClick = { game.post(GameCommand.PickUpAll) },
                    accent = Color(0xFFFFE07A),
                    filled = true
                )
            }
            Spacer(Modifier.height(4.dp))
            Box(
                Modifier
                    .width(if (compact) 196.dp else 236.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x77000000))
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                LogStrip(state, lines = logLines)
            }
            Spacer(Modifier.height(6.dp))
            Joystick(
                onMove = { dx, dy -> game.post(GameCommand.Move(dx.toDouble(), dy.toDouble())) },
                onStop = { game.post(GameCommand.Stop) },
                size = joystickSize
            )
        }

        // ── 우측 하단: 큰 검 공격 + 스킬 3개 + 물약 2개 + 자동전투
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = if (compact) 4.dp else 8.dp, bottom = 4.dp)
        ) {
            BattleCommand(
                state = state,
                assets = game.assets,
                onAttackPress = { game.post(GameCommand.AttackHold) },
                onAttackRelease = { game.post(GameCommand.AttackRelease) },
                onSkill = { kind -> game.post(GameCommand.CastSkill(kind)) },
                onPotion = { itemId ->
                    game.post(
                        GameCommand.UseQuickSlot(if (itemId == Items.RED_POTION) 0 else 1)
                    )
                },
                onToggleAuto = { game.post(GameCommand.SetAutoHunt(!state.autoHunt)) }
            )
        }

        // 레벨업 표시
        if (state.levelFlashMs > 0) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 10.dp)
            ) {
                Text(
                    "LEVEL UP!  Lv.${state.player.level}",
                    color = Color(0xFFFFD75E),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0x88000000), Color.Transparent)))
                        .padding(horizontal = 24.dp, vertical = 4.dp)
                )
            }
        }

        val panel = game.panel
        if (panel != null) {
            PanelOverlay(
                panel = panel,
                state = state,
                assets = game.assets,
                soundOn = game.soundOn,
                hapticsOn = game.hapticsOn,
                onToggleSound = { game.setSound(!game.soundOn) },
                onToggleHaptic = { game.setHaptics(!game.hapticsOn) },
                onClose = {
                    game.panel = null
                    game.save()
                },
                onCommand = { command -> game.post(command); game.ui.intValue++ },
                onOpenPanel = { next -> game.panel = next }
            )
        }

        // 강화 성공·실패: 화면 전체가 금빛(또는 붉은빛)으로 번쩍이고 큰 글자가 뜹니다.
        if (state.enhanceFlashMs > 0) {
            EnhanceFlash(state, game.frame, Modifier.fillMaxSize())
        }

        if (state.dead) {
            Box(
                Modifier.fillMaxSize().background(Color(0xAA2A0505)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("쓰러졌습니다", color = Color(0xFFFF9A8A), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "잠시 뒤 마을에서 다시 시작합니다",
                        color = HudColors.Text, fontSize = 12.sp, textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(12.dp))
                    GameButton("지금 부활", { game.post(GameCommand.Respawn) }, filled = true)
                }
            }
        }
    }
}
