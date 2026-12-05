package com.jinisoft.jini.jolraman.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinisoft.jini.jolraman.engine.CombatPower
import com.jinisoft.jini.jolraman.engine.GameState
import com.jinisoft.jini.jolraman.engine.ItemCatalog
import com.jinisoft.jini.jolraman.engine.Items
import com.jinisoft.jini.jolraman.engine.LogTone
import com.jinisoft.jini.jolraman.engine.Progression
import com.jinisoft.jini.jolraman.engine.Tendency
import com.jinisoft.jini.jolraman.engine.Zones
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 리니지풍 어두운 패널 색. */
object HudColors {
    val Panel = Color(0xD9100E0B)
    val PanelLine = Color(0x66E8C97A)
    val Text = Color(0xFFEDE4D2)
    val Muted = Color(0xFFA79C88)
    val Gold = GameColors.Gold
    val Danger = Color(0xFFE0604F)
    val Blue = Color(0xFF6EA8FF)
}

@Composable
fun GameButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = HudColors.Gold,
    filled: Boolean = false
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (filled) accent.copy(alpha = 0.22f) else Color(0x99120F0B))
            .border(1.dp, accent.copy(alpha = if (enabled) 0.55f else 0.18f), RoundedCornerShape(9.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (enabled) HudColors.Text else HudColors.Muted.copy(alpha = 0.5f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * 위쪽 상태 막대(시안의 MMORPG HUD).
 *
 * 왼쪽: 블랙 펄 초상화 + 레벨 / 가운데: 이름·성향·HP·MP / 오른쪽: 아데나·전투력.
 * 그 아래에 경험치와 사운드·진동 토글, 상점·가방·강화·상태·설정·나가기 버튼.
 */
@Composable
fun TopHud(
    state: GameState,
    soundOn: Boolean,
    hapticsOn: Boolean,
    onToggleSound: () -> Unit,
    onToggleHaptic: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenEnhance: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenHelp: () -> Unit,
    onExit: () -> Unit
) {
    val player = state.player
    Column(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(Color(0xCC07070A), Color(0x5507070A), Color.Transparent))
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 초상화 + 레벨
            Box(contentAlignment = Alignment.BottomCenter) {
                Portrait(player.job)
                Text(
                    "Lv.${player.level}",
                    color = HudColors.Gold,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(Color(0xCC0B0B09), RoundedCornerShape(6.dp))
                        .padding(horizontal = 4.dp, vertical = 0.dp)
                )
            }
            Spacer(Modifier.width(7.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        player.name,
                        color = GameColors.tendency(state.tendency()),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(player.job.korean, color = HudColors.Muted, fontSize = 10.sp)
                    Spacer(Modifier.width(4.dp))
                    Text(state.tendency().korean, color = GameColors.tendency(state.tendency()).copy(alpha = 0.9f), fontSize = 9.sp)
                }
                Spacer(Modifier.height(2.dp))
                HudBar(player.hpRatio(), "${player.hp}/${player.maxHp()}", GameColors.HpGreen, 0.34f)
                Spacer(Modifier.height(2.dp))
                HudBar(player.mpRatio(), "${player.mp}/${player.maxMp()}", GameColors.MpBlue, 0.26f)
            }
            Spacer(Modifier.width(6.dp))
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 금화 아이콘
                    Canvas(Modifier.size(11.dp)) {
                        drawCircle(Color(0xFFE8B93A), radius = size.minDimension * 0.48f)
                        drawCircle(Color(0xFFFFE07A), radius = size.minDimension * 0.32f)
                    }
                    Spacer(Modifier.width(3.dp))
                    Text("${player.adena}", color = HudColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Text("전투력 ${CombatPower.of(player, state.equipment)}", color = Color(0xFFFFB86B), fontSize = 9.sp)
                Text(state.zone.name, color = HudColors.Muted, fontSize = 8.sp, maxLines = 1)
            }
        }
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val need = Progression.expToNext(player.level)
            Text(
                "EXP ${(player.exp * 100 / need.coerceAtLeast(1)).coerceIn(0, 100)}%",
                color = HudColors.Muted, fontSize = 9.sp
            )
            Spacer(Modifier.width(5.dp))
            Box(Modifier.weight(1f)) {
                HudBar((player.exp.toFloat() / need).coerceIn(0f, 1f), "", GameColors.ExpYellow, 0.12f)
            }
            Spacer(Modifier.width(5.dp))
            ToggleChip(if (soundOn) "♪ 소리" else "♪ 끔", soundOn, onToggleSound)
            Spacer(Modifier.width(4.dp))
            ToggleChip(if (hapticsOn) "진동" else "진동 끔", hapticsOn, onToggleHaptic)
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            GameButton("상점", onOpenShop, Modifier.weight(1f))
            GameButton("가방", onOpenInventory, Modifier.weight(1f))
            GameButton("강화", onOpenEnhance, Modifier.weight(1f))
            GameButton("상태", onOpenStats, Modifier.weight(1f))
            GameButton("설정", onOpenHelp, Modifier.weight(1f))
            GameButton("나가기", onExit, Modifier.weight(1f), accent = HudColors.Muted)
        }
    }
}

/**
 * 좌측 상단(가로 모드): 블랙 펄 초상화 + 레벨/HP/MP + 전투력.
 */
@Composable
fun PlayerCard(state: GameState) {
    val player = state.player
    val need = Progression.expToNext(player.level)
    Column(
        Modifier
            .width(238.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(listOf(Color(0xD9100E0B), Color(0x88100E0B), Color(0x33000000)))
            )
            .border(1.dp, HudColors.PanelLine, RoundedCornerShape(12.dp))
            .padding(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.BottomCenter) {
                Portrait(player.job, 44.dp)
                Text(
                    "Lv.${player.level}",
                    color = HudColors.Gold,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(Color(0xCC0B0B09), RoundedCornerShape(6.dp))
                        .padding(horizontal = 4.dp)
                )
            }
            Spacer(Modifier.width(7.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        player.name,
                        color = GameColors.tendency(state.tendency()),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(player.job.korean, color = HudColors.Muted, fontSize = 9.sp)
                    Spacer(Modifier.width(4.dp))
                    Text(state.tendency().korean, color = GameColors.tendency(state.tendency()).copy(alpha = 0.9f), fontSize = 9.sp)
                }
                Spacer(Modifier.height(2.dp))
                HudBar(player.hpRatio(), "${player.hp}/${player.maxHp()}", GameColors.HpGreen, 0.40f)
                Spacer(Modifier.height(2.dp))
                HudBar(player.mpRatio(), "${player.mp}/${player.maxMp()}", GameColors.MpBlue, 0.30f)
            }
        }
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("EXP", color = HudColors.Muted, fontSize = 8.sp)
            Spacer(Modifier.width(3.dp))
            Box(Modifier.weight(1f)) {
                HudBar((player.exp.toFloat() / need).coerceIn(0f, 1f), "", GameColors.ExpYellow, 0.10f)
            }
            Spacer(Modifier.width(6.dp))
            Text("전투력 ${CombatPower.of(player, state.equipment)}", color = Color(0xFFFFB86B), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * 우측 상단(가로 모드): 아데나 + 상점·가방·강화·상태·설정·나가기 + 소리·진동 + 미니맵.
 */
@Composable
fun MenuPanel(
    state: GameState,
    soundOn: Boolean,
    hapticsOn: Boolean,
    onToggleSound: () -> Unit,
    onToggleHaptic: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenEnhance: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenHelp: () -> Unit,
    onExit: () -> Unit
) {
    Column(horizontalAlignment = Alignment.End) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xCC100E0B))
                    .border(1.dp, HudColors.PanelLine, RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Canvas(Modifier.size(11.dp)) {
                    drawCircle(Color(0xFFE8B93A), radius = size.minDimension * 0.48f)
                    drawCircle(Color(0xFFFFE07A), radius = size.minDimension * 0.30f)
                }
                Spacer(Modifier.width(4.dp))
                Text("${state.player.adena}", color = HudColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(5.dp))
            ToggleChip(if (soundOn) "♪" else "♪×", soundOn, onToggleSound)
            Spacer(Modifier.width(3.dp))
            ToggleChip("진동", hapticsOn, onToggleHaptic)
            Spacer(Modifier.width(5.dp))
            GameButton("나가기", onExit, accent = HudColors.Muted)
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            GameButton("상점", onOpenShop)
            GameButton("가방", onOpenInventory)
            GameButton("강화", onOpenEnhance)
            GameButton("상태", onOpenStats)
            GameButton("설정", onOpenHelp)
        }
        Spacer(Modifier.height(5.dp))
        MiniMap(state)
    }
}

/** 블랙 펄 졸라맨 초상화(붉은 망토 + 금테). */
@Composable
private fun Portrait(job: com.jinisoft.jini.jolraman.engine.Job, box: Dp = 46.dp) {
    Canvas(
        Modifier
            .size(box)
            .clip(RoundedCornerShape(10.dp))
    ) {
        // 배경
        drawRect(
            Brush.verticalGradient(
                listOf(GameColors.job(job).copy(alpha = 0.35f), Color(0xFF0B0B12))
            )
        )
        val cx = size.width / 2f
        val cy = size.height * 0.42f
        val r = size.minDimension * 0.27f
        // 어깨·망토
        val cape = Path().apply {
            moveTo(cx - size.width * 0.34f, size.height)
            lineTo(cx - size.width * 0.16f, cy + r * 1.15f)
            lineTo(cx + size.width * 0.16f, cy + r * 1.15f)
            lineTo(cx + size.width * 0.34f, size.height)
            close()
        }
        drawPath(cape, GameColors.cape(job))
        drawPath(cape, Color(0x44FFFFFF), style = Stroke(size.width * 0.015f))
        // 목·어깨선
        drawLine(Color(0xFFE9E4DA), Offset(cx - r * 0.5f, cy + r * 1.25f), Offset(cx + r * 0.5f, cy + r * 1.25f), size.width * 0.05f, StrokeCap.Round)
        // 머리(블랙 펄)
        drawPearlHead(Offset(cx, cy), r)
        // 직업 표시(작은 보석)
        drawCircle(GameColors.job(job), size.width * 0.045f, Offset(size.width * 0.85f, size.height * 0.15f))
        // 금테
        drawRoundRect(
            color = HudColors.Gold.copy(alpha = 0.85f),
            topLeft = Offset(1f, 1f),
            size = Size(size.width - 2f, size.height - 2f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width * 0.18f),
            style = Stroke(size.width * 0.035f)
        )
    }
}

@Composable
private fun ToggleChip(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (on) Color(0x333FA8FF) else Color(0x660B0B09))
            .border(1.dp, if (on) Color(0xAA6EA8FF) else Color(0x44A79C88), RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(label, color = if (on) Color(0xFFBFE2FF) else HudColors.Muted, fontSize = 8.sp)
    }
}

@Composable
private fun HudBar(ratio: Float, label: String, color: Color, heightRatio: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .height((14 * heightRatio + 5).dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xCC1A1712))
            .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(4.dp))
    ) {
        Box(
            Modifier
                .fillMaxWidth(ratio.coerceIn(0f, 1f))
                .height((14 * heightRatio + 5).dp)
                .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.98f), color.copy(alpha = 0.60f))))
        )
        // 위쪽 광택
        Box(
            Modifier
                .fillMaxWidth(ratio.coerceIn(0f, 1f))
                .height(((14 * heightRatio + 5) * 0.4f).dp)
                .background(Color(0x33FFFFFF))
        )
        if (label.isNotEmpty()) {
            Text(
                label,
                color = Color(0xFFF7F2E6),
                fontSize = 9.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

/** 미니맵: 구역 이름 + 플레이어·몬스터·NPC·포탈 점. */
@Composable
fun MiniMap(state: GameState, modifier: Modifier = Modifier) {
    val zone = state.zone
    val measurer = rememberTextMeasurer()
    Canvas(
        modifier
            .size(104.dp, 82.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xCC07070C))
            .border(1.dp, HudColors.PanelLine, RoundedCornerShape(10.dp))
    ) {
        val padX = size.width * 0.08f
        val padTop = size.height * 0.24f
        val padBottom = size.height * 0.08f
        fun mapX(wx: Double): Float = padX + (wx / zone.width).toFloat() * (size.width - padX * 2)
        fun mapY(wy: Double): Float = padTop + (wy / zone.height).toFloat() * (size.height - padTop - padBottom)

        // 바닥
        drawRect(
            if (zone.dark) Color(0xFF14141C) else Color(0xFF1B2E1A),
            topLeft = Offset(padX, padTop),
            size = Size(size.width - padX * 2, size.height - padTop - padBottom)
        )
        // 길
        for (y in 0 until zone.height step 2) {
            for (x in 0 until zone.width step 2) {
                when (zone.terrain(x, y)) {
                    com.jinisoft.jini.jolraman.engine.Terrain.PATH -> drawRect(
                        Color(0x558B7C64),
                        Offset(mapX(x.toDouble()), mapY(y.toDouble())),
                        Size((size.width - padX * 2) / zone.width * 2, (size.height - padTop - padBottom) / zone.height * 2)
                    )
                    com.jinisoft.jini.jolraman.engine.Terrain.WATER -> drawRect(
                        Color(0x663FA8FF),
                        Offset(mapX(x.toDouble()), mapY(y.toDouble())),
                        Size((size.width - padX * 2) / zone.width * 2, (size.height - padTop - padBottom) / zone.height * 2)
                    )
                    else -> Unit
                }
            }
        }
        // 포탈(파랑)
        for (portal in zone.portals) {
            drawCircle(Color(0xFF5FC8FF), 2.6f, Offset(mapX(portal.x), mapY(portal.y)))
        }
        // NPC(흰 점)
        for (npc in zone.npcs) {
            drawCircle(Color(0xFFEDE4D2), 2.2f, Offset(mapX(npc.x), mapY(npc.y)))
        }
        // 몬스터(빨강)
        for (monster in state.monsters) {
            if (!monster.alive) continue
            drawCircle(
                if (monster.def.boss) Color(0xFFFF5A3C) else Color(0xCCD24B3E),
                if (monster.def.boss) 3.2f else 1.8f,
                Offset(mapX(monster.x), mapY(monster.y))
            )
        }
        // 바닥 아이템(노랑)
        for (item in state.ground) {
            drawCircle(Color(0xFFFFE07A), 1.4f, Offset(mapX(item.x), mapY(item.y)))
        }
        // 플레이어(금색 화살)
        val px = mapX(state.px)
        val py = mapY(state.py)
        val dir = if (state.facingX < -0.05) -1f else 1f
        val arrow = Path().apply {
            moveTo(px + dir * 4.5f, py)
            lineTo(px - dir * 3.0f, py - 3.0f)
            lineTo(px - dir * 3.0f, py + 3.0f)
            close()
        }
        drawPath(arrow, Color(0xFFFFD75E))
        drawCircle(Color(0x66FFD75E), 7f, Offset(px, py), style = Stroke(1.2f))
        // 제목
        val title = measurer.measure(
            AnnotatedString(zone.name),
            TextStyle(color = Color(0xFFFFE9B0), fontSize = 8.sp, fontWeight = FontWeight.Bold)
        )
        drawText(title, topLeft = Offset(padX, size.height * 0.045f))
    }
}

/** 최근 로그 4줄. */
@Composable
fun LogStrip(state: GameState, modifier: Modifier = Modifier) {
    val entries = state.log.takeLast(4)
    Column(modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
        for (entry in entries) {
            val color = when (entry.tone) {
                LogTone.GOOD -> Color(0xFF9BE08A)
                LogTone.BAD -> Color(0xFFFF9A8A)
                LogTone.LOOT -> Color(0xFFFFE29A)
                LogTone.LEVEL -> Color(0xFFFFD75E)
                LogTone.NORMAL -> Color(0xFFD8D0C0)
            }
            Text(
                entry.text,
                color = color.copy(alpha = 0.9f),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 가상 조이스틱. */
@Composable
fun Joystick(
    onMove: (Float, Float) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 124.dp
) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val radiusPx = with(density) { (size / 2).toPx() }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color(0x44FFFFFF), Color(0x33000000))))
            .border(1.5.dp, Color(0x88E8C97A), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { knob = Offset.Zero },
                    onDrag = { change, drag ->
                        change.consume()
                        val next = knob + drag
                        val len = kotlin.math.hypot(next.x, next.y)
                        knob = if (len > radiusPx * 0.55f) {
                            Offset(next.x / len * radiusPx * 0.55f, next.y / len * radiusPx * 0.55f)
                        } else next
                        val nx = knob.x / (radiusPx * 0.55f)
                        val ny = knob.y / (radiusPx * 0.55f)
                        if (kotlin.math.hypot(nx, ny) > 0.18f) onMove(nx, ny) else onStop()
                    },
                    onDragEnd = {
                        knob = Offset.Zero
                        onStop()
                    },
                    onDragCancel = {
                        knob = Offset.Zero
                        onStop()
                    }
                )
            }
    ) {
        Canvas(Modifier.matchParentSize()) {
            val cx = this.size.width / 2
            val cy = this.size.height / 2
            drawCircle(Color(0x33FFFFFF), radius = this.size.width * 0.30f, center = Offset(cx, cy), style = Stroke(2f))
            drawCircle(Color(0x99E8C97A).copy(alpha = 0.75f), radius = this.size.width * 0.20f, center = Offset(cx + knob.x, cy + knob.y))
            drawCircle(Color(0xCCFFFFFF), radius = this.size.width * 0.075f, center = Offset(cx + knob.x, cy + knob.y))
            // 방향 표시
            if (knob != Offset.Zero) {
                val len = kotlin.math.hypot(knob.x, knob.y).coerceAtLeast(0.001f)
                drawLine(
                    Color(0x88E8C97A),
                    Offset(cx, cy),
                    Offset(cx + knob.x / len * this.size.width * 0.28f, cy + knob.y / len * this.size.width * 0.28f),
                    2f,
                    StrokeCap.Round
                )
            }
        }
    }
}

/**
 * 오른쪽 아래: 시안처럼 큰 검 공격 버튼 + 주변 부채꼴 스킬 버튼.
 */
@Composable
fun ActionCluster(
    onAttackPress: () -> Unit,
    onAttackRelease: () -> Unit,
    onFireball: () -> Unit,
    onHeal: () -> Unit,
    onPotion: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier.size(212.dp)) {
        // 큰 공격 버튼(검)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(104.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFFD8AE4A), Color(0xCC8A5A1A), Color(0xCC120F0B))
                    )
                )
                .border(2.5.dp, Color(0xFFE8C97A), CircleShape)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            onAttackPress()
                            tryAwaitRelease()
                            onAttackRelease()
                        }
                    )
                }
        ) {
            Canvas(Modifier.matchParentSize().padding(10.dp)) {
                // 검
                val cx = size.width / 2
                val cy = size.height / 2
                val len = size.minDimension * 0.40f
                val blade = Path().apply {
                    moveTo(cx + len * 0.42f, cy - len * 0.42f)
                    lineTo(cx + len * 0.62f, cy - len * 0.62f)
                    lineTo(cx - len * 0.42f, cy + len * 0.42f)
                    lineTo(cx - len * 0.58f, cy + len * 0.40f)
                    close()
                }
                drawPath(blade, Color(0xFF9AE8FF).copy(alpha = 0.35f))
                drawPath(blade, Color(0xFFE8FBFF))
                drawLine(Color(0xFFFFFFFF), Offset(cx + len * 0.10f, cy - len * 0.10f), Offset(cx + len * 0.55f, cy - len * 0.55f), size.minDimension * 0.03f)
                // 가드
                drawLine(Color(0xFFE8C97A), Offset(cx - len * 0.58f, cy + len * 0.14f), Offset(cx - len * 0.14f, cy + len * 0.58f), size.minDimension * 0.055f, StrokeCap.Round)
                // 손잡이
                drawLine(Color(0xFF5A3A1E), Offset(cx - len * 0.44f, cy + len * 0.44f), Offset(cx - len * 0.60f, cy + len * 0.60f), size.minDimension * 0.075f, StrokeCap.Round)
                drawCircle(Color(0xFFE8C97A), size.minDimension * 0.045f, Offset(cx - len * 0.62f, cy + len * 0.62f))
            }
            Text(
                "공격",
                color = HudColors.Text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)
            )
        }
        // 부채꼴 스킬 버튼
        CircleButton("🔥\n파볼", Modifier.align(Alignment.TopEnd).offset(x = (-2).dp, y = 6.dp), Color(0xFFE07A3A), onFireball)
        CircleButton("✚\n힐", Modifier.align(Alignment.CenterEnd).offset(x = (-56).dp, y = (-34).dp), Color(0xFF4C9A6A), onHeal)
        CircleButton("🧪\n물약", Modifier.align(Alignment.BottomStart).offset(x = (-4).dp, y = (-6).dp), Color(0xFFB23A32), onPotion)
    }
}

@Composable
private fun CircleButton(label: String, modifier: Modifier, color: Color, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .size(58.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(listOf(color.copy(alpha = 0.55f), Color(0xCC120F0B)))
            )
            .border(1.5.dp, color, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = HudColors.Text, fontSize = 10.sp, textAlign = TextAlign.Center, lineHeight = 12.sp)
    }
}

/** 아래 퀵슬롯 6칸. */
@Composable
fun QuickSlots(state: GameState, autoHunt: Boolean, onUse: (Int) -> Unit, onToggleAuto: () -> Unit) {
    val slots = listOf(
        Triple(Items.RED_POTION, "빨간\n물약", Color(0xFFD24B3E)),
        Triple(Items.GREEN_POTION, "초록\n물약", Color(0xFF6FBF5A)),
        Triple(Items.RETURN_SCROLL, "귀환\n주문서", Color(0xFF7FB4FF)),
        Triple(Items.TELEPORT_SCROLL, "순간\n이동", Color(0xFF9C8CE8)),
        Triple("", "파이어볼", Color(0xFFE07A3A)),
        Triple("", "힐", Color(0xFF6ED08A))
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GameButton(
            label = if (autoHunt) "자동 ON" else "자동 OFF",
            onClick = onToggleAuto,
            accent = if (autoHunt) Color(0xFF6ED08A) else HudColors.Muted,
            filled = autoHunt,
            modifier = Modifier.width(66.dp)
        )
        for ((index, slot) in slots.withIndex()) {
            val (itemId, label, color) = slot
            val count = if (itemId.isBlank()) -1 else state.inventory.countOf(itemId)
            val enabled = itemId.isBlank() || count > 0
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xAA120F0B))
                    .border(1.dp, color.copy(alpha = if (enabled) 0.7f else 0.2f), RoundedCornerShape(8.dp))
                    .clickable(enabled = enabled) { onUse(index) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = if (enabled) HudColors.Text else HudColors.Muted.copy(alpha = 0.4f),
                    fontSize = 8.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 9.sp
                )
                if (count > 0) {
                    Text(
                        "$count",
                        color = HudColors.Gold,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.TopEnd).padding(end = 3.dp, top = 1.dp)
                    )
                }
            }
        }
    }
}

/** 가까이 있는 NPC 와 이야기하는 버튼. */
@Composable
fun NpcPrompt(state: GameState, onClick: (NpcAction) -> Unit, modifier: Modifier = Modifier) {
    val npc = state.npcNear() ?: return
    val action = when (npc.role) {
        com.jinisoft.jini.jolraman.engine.NpcRole.SHOP -> NpcAction.Shop
        com.jinisoft.jini.jolraman.engine.NpcRole.WAREHOUSE -> NpcAction.Warehouse
        com.jinisoft.jini.jolraman.engine.NpcRole.BLACKSMITH -> NpcAction.Enhance
    }
    GameButton(
        label = "${npc.name} · ${npc.role.korean} 열기",
        onClick = { onClick(action) },
        modifier = modifier,
        filled = true
    )
}

enum class NpcAction { Shop, Warehouse, Enhance }

/** 상점 품목 이름·값을 짧게. */
fun itemPriceLabel(itemId: String): String {
    val def = ItemCatalog.def(itemId)
    return "${def.name} · ${def.buyPrice}"
}

fun tendencyLabel(value: Int): String = Tendency.of(value).korean

/**
 * 강화 성공·실패 연출.
 *
 * 화면 전체가 등급 색(성공) 또는 붉은빛(증발)으로 번쩍이고, 퍼지는 빛고리·광선·큰 글자가 뜹니다.
 */
@Composable
fun EnhanceFlash(state: GameState, frame: androidx.compose.runtime.State<Int>, modifier: Modifier = Modifier) {
    @Suppress("UNUSED_VARIABLE")
    val tick = frame.value
    val remain = state.enhanceFlashMs.coerceAtLeast(0)
    val good = state.enhanceFlashGood
    val base = if (good) Color(state.enhanceFlashArgb) else Color(0xFFFF4A3A)
    val progress = (remain / if (good) 1500f else 1800f).coerceIn(0f, 1f)
    val measurer = rememberTextMeasurer()
    Canvas(modifier) {
        val center = Offset(size.width / 2f, size.height * 0.36f)
        val fade = progress * progress

        drawRect(
            Brush.radialGradient(
                colors = listOf(
                    base.copy(alpha = 0.34f * fade),
                    base.copy(alpha = 0.10f * fade),
                    Color.Transparent
                ),
                center = center,
                radius = size.maxDimension * 0.85f
            )
        )
        val spread = 1f - progress
        drawCircle(
            color = base.copy(alpha = 0.55f * fade),
            radius = size.minDimension * (0.18f + spread * 0.75f),
            center = center,
            style = Stroke(width = 2f + 10f * fade)
        )
        drawCircle(
            color = Color(0xFFFFFFFF).copy(alpha = 0.30f * fade),
            radius = size.minDimension * (0.10f + spread * 0.45f),
            center = center,
            style = Stroke(width = 1.5f + 4f * fade)
        )
        val rays = if (good) 10 else 6
        for (i in 0 until rays) {
            val angle = i * (PI * 2 / rays) + state.elapsedMs / 300.0
            val inner = size.minDimension * (0.22f + spread * 0.30f)
            val outer = inner + size.minDimension * (0.18f + 0.12f * fade)
            drawLine(
                color = base.copy(alpha = 0.34f * fade),
                start = Offset(center.x + cos(angle).toFloat() * inner, center.y + sin(angle).toFloat() * inner),
                end = Offset(center.x + cos(angle).toFloat() * outer, center.y + sin(angle).toFloat() * outer),
                strokeWidth = 2.5f + 3f * fade
            )
        }
        if (state.enhanceFlashText.isNotEmpty()) {
            val style = TextStyle(
                color = if (good) Color(0xFFFFF3C4) else Color(0xFFFFD0C6),
                fontSize = (if (good) 24f else 20f).sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            val layout = measurer.measure(AnnotatedString(state.enhanceFlashText), style)
            val topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f)
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(topLeft.x + 2f, topLeft.y + 2f),
                color = Color(0xCC000000).copy(alpha = 0.6f * fade)
            )
            drawText(textLayoutResult = layout, topLeft = topLeft, color = style.color.copy(alpha = fade))
        }
    }
}
