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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.jinisoft.jini.jolraman.engine.GameState
import com.jinisoft.jini.jolraman.engine.ItemCatalog
import com.jinisoft.jini.jolraman.engine.Items
import com.jinisoft.jini.jolraman.engine.LogTone
import com.jinisoft.jini.jolraman.engine.Tendency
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
            .clip(RoundedCornerShape(10.dp))
            .background(if (filled) accent.copy(alpha = 0.22f) else Color(0x99120F0B))
            .border(1.dp, accent.copy(alpha = if (enabled) 0.55f else 0.18f), RoundedCornerShape(10.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (enabled) HudColors.Text else HudColors.Muted.copy(alpha = 0.5f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

/** 위쪽 상태 막대: 레벨·이름·HP·MP·경험치·아데나. */
@Composable
fun TopHud(
    state: GameState,
    onOpenInventory: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenHelp: () -> Unit,
    onExit: () -> Unit
) {
    val player = state.player
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(GameColors.job(player.job).copy(alpha = 0.25f))
                    .border(1.dp, GameColors.job(player.job), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("${player.level}", color = HudColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        player.name,
                        color = GameColors.tendency(state.tendency()),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(5.dp))
                    Text("${player.job.korean}", color = HudColors.Muted, fontSize = 11.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        state.tendency().korean,
                        color = GameColors.tendency(state.tendency()).copy(alpha = 0.9f),
                        fontSize = 10.sp
                    )
                }
                Spacer(Modifier.height(3.dp))
                HudBar(player.hpRatio(), "${player.hp}/${player.maxHp()}", GameColors.HpGreen, 0.30f)
                Spacer(Modifier.height(2.dp))
                HudBar(player.mpRatio(), "${player.mp}/${player.maxMp()}", GameColors.MpBlue, 0.24f)
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text("${player.adena} 아데나", color = HudColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(state.zone.name, color = HudColors.Muted, fontSize = 10.sp)
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val need = com.jinisoft.jini.jolraman.engine.Progression.expToNext(player.level)
            Text(
                "EXP ${(player.exp * 100 / need.coerceAtLeast(1)).coerceIn(0, 100)}%",
                color = HudColors.Muted, fontSize = 10.sp
            )
            Spacer(Modifier.width(6.dp))
            Box(Modifier.weight(1f)) {
                HudBar((player.exp.toFloat() / need).coerceIn(0f, 1f), "", GameColors.ExpYellow, 0.14f)
            }
            Spacer(Modifier.width(8.dp))
            GameButton("가방", onOpenInventory)
            Spacer(Modifier.width(4.dp))
            GameButton("상태", onOpenStats)
            Spacer(Modifier.width(4.dp))
            GameButton("?", onOpenHelp)
            Spacer(Modifier.width(4.dp))
            GameButton("나가기", onExit)
        }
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
                .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.95f), color.copy(alpha = 0.65f))))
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
    size: Dp = 128.dp
) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val radiusPx = with(density) { (size / 2).toPx() }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color(0x66FFFFFF), Color(0x33000000))))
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
            drawCircle(Color(0x44FFFFFF), radius = this.size.width * 0.30f, center = Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
            drawCircle(Color(0xAAE8C97A), radius = this.size.width * 0.20f, center = Offset(cx + knob.x, cy + knob.y))
            drawCircle(Color(0x66FFFFFF), radius = this.size.width * 0.085f, center = Offset(cx + knob.x, cy + knob.y))
        }
    }
}

/** 오른쪽 아래 공격·스킬 버튼. */
@Composable
fun ActionCluster(
    onAttackPress: () -> Unit,
    onAttackRelease: () -> Unit,
    onFireball: () -> Unit,
    onHeal: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier.size(190.dp)) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(96.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xCCB03A2A), Color(0x99120F0B))
                    )
                )
                .border(2.dp, Color(0xCCE8C97A), CircleShape)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            onAttackPress()
                            tryAwaitRelease()
                            onAttackRelease()
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Text("공격", color = HudColors.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        CircleButton(
            label = "🔥\n파볼",
            modifier = Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = 0.dp),
            color = Color(0xFFE07A3A),
            onClick = onFireball
        )
        CircleButton(
            label = "✚\n힐",
            modifier = Modifier.align(Alignment.CenterEnd).offset(x = (-70).dp, y = (-10).dp),
            color = Color(0xFF4C9A6A),
            onClick = onHeal
        )
    }
}

@Composable
private fun CircleButton(label: String, modifier: Modifier, color: Color, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.25f))
            .border(1.5.dp, color, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = HudColors.Text, fontSize = 11.sp, textAlign = TextAlign.Center, lineHeight = 13.sp)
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GameButton(
            label = if (autoHunt) "자동 ON" else "자동 OFF",
            onClick = onToggleAuto,
            accent = if (autoHunt) Color(0xFF6ED08A) else HudColors.Muted,
            filled = autoHunt,
            modifier = Modifier.width(72.dp)
        )
        for ((index, slot) in slots.withIndex()) {
            val (itemId, label, color) = slot
            val count = if (itemId.isBlank()) -1 else state.inventory.countOf(itemId)
            val enabled = itemId.isBlank() || count > 0
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xAA120F0B))
                    .border(1.dp, color.copy(alpha = if (enabled) 0.7f else 0.2f), RoundedCornerShape(9.dp))
                    .clickable(enabled = enabled) { onUse(index) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = if (enabled) HudColors.Text else HudColors.Muted.copy(alpha = 0.4f),
                    fontSize = 9.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 10.sp
                )
                if (count > 0) {
                    Text(
                        "$count",
                        color = HudColors.Gold,
                        fontSize = 9.sp,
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
 * Canvas 가 매 프레임 그려 부드럽게 사라집니다.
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

        // 1) 화면 전체를 물들이는 빛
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

        // 2) 퍼지는 이중 빛고리
        val spread = 1f - progress
        drawCircle(
            color = base.copy(alpha = 0.55f * fade),
            radius = size.minDimension * (0.18f + spread * 0.75f),
            center = center,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f + 10f * fade)
        )
        drawCircle(
            color = Color(0xFFFFFFFF).copy(alpha = 0.30f * fade),
            radius = size.minDimension * (0.10f + spread * 0.45f),
            center = center,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f + 4f * fade)
        )

        // 3) 회전하는 빛줄기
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

        // 4) 큰 글자
        if (state.enhanceFlashText.isNotEmpty()) {
            val style = TextStyle(
                color = if (good) Color(0xFFFFF3C4) else Color(0xFFFFD0C6),
                fontSize = (if (good) 24f else 20f).sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            val layout = measurer.measure(AnnotatedString(state.enhanceFlashText), style)
            val topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f)
            // 그림자 → 본문
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(topLeft.x + 2f, topLeft.y + 2f),
                color = Color(0xCC000000).copy(alpha = 0.6f * fade)
            )
            drawText(textLayoutResult = layout, topLeft = topLeft, color = style.color.copy(alpha = fade))
        }
    }
}
