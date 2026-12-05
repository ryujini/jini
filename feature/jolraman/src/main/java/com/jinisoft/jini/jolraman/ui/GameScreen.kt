package com.jinisoft.jini.jolraman.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinisoft.jini.jolraman.JolramanSaveStore
import com.jinisoft.jini.jolraman.engine.GameCommand
import com.jinisoft.jini.jolraman.engine.Job
import com.jinisoft.jini.jolraman.engine.OfflineWorldEngine
import com.jinisoft.jini.jolraman.engine.SaveCodec
import com.jinisoft.jini.jolraman.engine.restoreEngine

/** 화면과 엔진을 잇는 상태 보관자. 화면이 다시 그려지는 시점만 조절합니다. */
class JolramanGameUi(context: Context) {

    private val store = JolramanSaveStore(context.applicationContext)

    var engine: OfflineWorldEngine? by mutableStateOf(null)
        private set
    var needCreate: Boolean by mutableStateOf(false)
        private set
    var panel: GamePanel? by mutableStateOf(null)
    var toast: String? by mutableStateOf(null)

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
    }

    fun start(name: String, job: Job) {
        val fresh = OfflineWorldEngine()
        fresh.post(GameCommand.CreateCharacter(name, job))
        fresh.tick(16)
        engine = fresh
        needCreate = false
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
        var last = withFrameNanos { it }
        var frameAcc = 0L
        var uiAcc = 0L
        var saveAcc = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1_000_000L).coerceIn(1L, 50L)
                last = now
                engine.tick(dt)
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

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B09))) {
        WorldView(state, game.frame, Modifier.fillMaxSize())

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            TopHud(
                state = state,
                onOpenInventory = { game.panel = GamePanel.INVENTORY },
                onOpenStats = { game.panel = GamePanel.STATS },
                onOpenHelp = { game.panel = GamePanel.HELP },
                onExit = {
                    game.save()
                    onExit()
                }
            )
            LogStrip(state)
            Spacer(Modifier.weight(1f))
            NpcPrompt(
                state = state,
                onClick = { action ->
                    game.panel = when (action) {
                        NpcAction.Shop -> GamePanel.SHOP
                        NpcAction.Warehouse -> GamePanel.WAREHOUSE
                        NpcAction.Enhance -> GamePanel.ENHANCE
                    }
                },
                modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Joystick(
                    onMove = { dx, dy -> game.post(GameCommand.Move(dx.toDouble(), dy.toDouble())) },
                    onStop = { game.post(GameCommand.Stop) }
                )
                ActionCluster(
                    onAttackPress = { game.post(GameCommand.AttackHold) },
                    onAttackRelease = { game.post(GameCommand.AttackRelease) },
                    onFireball = { game.post(GameCommand.UseQuickSlot(4)) },
                    onHeal = { game.post(GameCommand.UseQuickSlot(5)) }
                )
            }
            Spacer(Modifier.height(6.dp))
            QuickSlots(
                state = state,
                autoHunt = state.autoHunt,
                onUse = { index -> game.post(GameCommand.UseQuickSlot(index)) },
                onToggleAuto = { game.post(GameCommand.SetAutoHunt(!state.autoHunt)) }
            )
            Spacer(Modifier.height(4.dp))
        }

        // 레벨업 표시
        if (state.levelFlashMs > 0) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 84.dp)
            ) {
                Text(
                    "LEVEL UP!  Lv.${state.player.level}",
                    color = Color(0xFFFFD75E),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0x88000000), Color.Transparent)))
                        .padding(horizontal = 24.dp, vertical = 6.dp)
                )
            }
        }

        if (state.autoHunt) {
            Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 108.dp, end = 12.dp)) {
                Text(
                    "자동 사냥 중",
                    color = Color(0xFF9BE08A),
                    fontSize = 10.sp,
                    modifier = Modifier
                        .background(Color(0xAA0B1A0B))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        val panel = game.panel
        if (panel != null) {
            PanelOverlay(
                panel = panel,
                state = state,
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
