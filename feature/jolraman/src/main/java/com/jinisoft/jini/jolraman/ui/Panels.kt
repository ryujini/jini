package com.jinisoft.jini.jolraman.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinisoft.jini.jolraman.engine.CombatPower
import com.jinisoft.jini.jolraman.engine.Carry
import com.jinisoft.jini.jolraman.engine.EnhanceLook
import com.jinisoft.jini.jolraman.engine.EnhanceTier
import com.jinisoft.jini.jolraman.engine.Enhancement
import com.jinisoft.jini.jolraman.engine.EquipSlot
import com.jinisoft.jini.jolraman.engine.GameCommand
import com.jinisoft.jini.jolraman.engine.GameState
import com.jinisoft.jini.jolraman.engine.ItemCatalog
import com.jinisoft.jini.jolraman.engine.ItemCategory
import com.jinisoft.jini.jolraman.engine.ItemStack
import com.jinisoft.jini.jolraman.engine.Items
import com.jinisoft.jini.jolraman.engine.Job
import com.jinisoft.jini.jolraman.engine.LoadLevel
import com.jinisoft.jini.jolraman.engine.PlayerState
import com.jinisoft.jini.jolraman.engine.Polymorph
import com.jinisoft.jini.jolraman.engine.Quests
import com.jinisoft.jini.jolraman.engine.Shop
import com.jinisoft.jini.jolraman.engine.SkillKind
import com.jinisoft.jini.jolraman.engine.Skills
import com.jinisoft.jini.jolraman.engine.StatKind
import com.jinisoft.jini.jolraman.engine.Zones
import kotlinx.coroutines.delay

enum class GamePanel { INVENTORY, SHOP, ENHANCE, STATS, SKILLS, WAREHOUSE, HELP, QUEST, TELEPORT }

@Composable
fun PanelOverlay(
    panel: GamePanel,
    state: GameState,
    assets: GameAssets,
    soundOn: Boolean = true,
    hapticsOn: Boolean = true,
    onToggleSound: () -> Unit = {},
    onToggleHaptic: () -> Unit = {},
    onClose: () -> Unit,
    onCommand: (GameCommand) -> Unit,
    onOpenPanel: (GamePanel) -> Unit = {}
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xB3000000))
            .clickable(onClick = onClose)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .clickable(enabled = false) {},
            contentAlignment = Alignment.Center
        ) {
            PanelFrame(
                title = when (panel) {
                    GamePanel.INVENTORY -> "가방 · 장비"
                    GamePanel.SHOP -> "잡화상인 세리나"
                    GamePanel.ENHANCE -> "대장장이 로한 · 강화"
                    GamePanel.STATS -> "상태창"
                    GamePanel.SKILLS -> "마법서 · 스킬"
                    GamePanel.WAREHOUSE -> "창고지기 도로시"
                    GamePanel.HELP -> "안내 · 설정"
                    GamePanel.QUEST -> "메인 퀘스트"
                    GamePanel.TELEPORT -> "마을지기 리엔 · 구역 이동"
                },
                onClose = onClose
            ) {
                when (panel) {
                    GamePanel.INVENTORY -> InventoryPanel(state, assets, onCommand, onOpenPanel)
                    GamePanel.SHOP -> ShopPanel(state, onCommand, onOpenPanel)
                    GamePanel.ENHANCE -> EnhancePanel(state, onCommand, onOpenPanel)
                    GamePanel.STATS -> StatsPanel(state, onCommand)
                    GamePanel.SKILLS -> SkillsPanel(state, onCommand)
                    GamePanel.WAREHOUSE -> WarehousePanel(state, onCommand)
                    GamePanel.HELP -> HelpPanel(soundOn, hapticsOn, onToggleSound, onToggleHaptic)
                    GamePanel.QUEST -> QuestPanel(state, onCommand)
                    GamePanel.TELEPORT -> TeleportPanel(state, onCommand)
                }
            }
        }
    }
}

@Composable
fun PanelFrame(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxHeight()
            .widthIn(max = 760.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xF2120F0B))
            .border(1.dp, HudColors.PanelLine, RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = HudColors.Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            GameButton("닫기", onClose)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        color = HudColors.Muted,
        fontSize = 11.sp,
        modifier = Modifier.padding(top = 6.dp, bottom = 3.dp)
    )
}

@Composable
private fun ItemRow(
    stack: ItemStack,
    actions: RowScopeContent
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x1AFFFFFF))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (stack.count > 1) "${stack.name} ×${stack.count}" else stack.name,
                color = HudColors.Text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val detail = itemDetail(stack)
            Text(detail, color = HudColors.Muted, fontSize = 10.sp)
        }
        actions()
    }
}

/** ItemRow 의 오른쪽 버튼 자리. */
typealias RowScopeContent = @Composable () -> Unit

@Composable
private fun InventoryPanel(
    state: GameState,
    assets: GameAssets,
    onCommand: (GameCommand) -> Unit,
    onOpenPanel: (GamePanel) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var sorted by remember { mutableStateOf(false) }
    var selectedUid by remember { mutableLongStateOf(0L) }

    val all = state.inventory.slots.toList()
    val filtered = all.filter {
        when (tab) {
            0 -> it.def.equippable
            1 -> it.def.category == ItemCategory.POTION || it.def.category == ItemCategory.SCROLL ||
                    it.def.category == ItemCategory.ARROW || it.def.category == ItemCategory.DOLL
            else -> !it.def.equippable && it.def.category != ItemCategory.POTION &&
                    it.def.category != ItemCategory.SCROLL && it.def.category != ItemCategory.ARROW &&
                    it.def.category != ItemCategory.DOLL
        }
    }.let { list ->
        if (sorted) list.sortedWith(compareBy({ it.def.category.ordinal }, { it.def.name })) else list
    }
    val selected = all.firstOrNull { it.uid == selectedUid }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // ── 왼쪽: 장착 캐릭터 + 장비 슬롯
        Column(Modifier.width(212.dp).fillMaxHeight().verticalScroll(rememberScrollState())) {
            EquipmentPreview(state, assets)
            Spacer(Modifier.height(5.dp))
            EquipmentSlots(state, onCommand)
        }
        // ── 오른쪽: 탭 + 인벤토리 그리드 + 선택 아이템 정보
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                GameButton("장비", { tab = 0 }, filled = tab == 0)
                GameButton("소모품", { tab = 1 }, filled = tab == 1)
                GameButton("기타", { tab = 2 }, filled = tab == 2)
                Spacer(Modifier.weight(1f))
                GameButton(if (sorted) "정렬 ✓" else "정렬", { sorted = !sorted })
            }
            Spacer(Modifier.height(5.dp))
            Text(
                "가방 ${state.inventory.used()}/${state.inventory.capacity} · 아데나 ${state.player.adena}",
                color = HudColors.Muted,
                fontSize = 9.sp
            )
            Spacer(Modifier.height(4.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                gridItems(filtered, key = { it.uid }) { stack ->
                    InventoryCell(
                        stack = stack,
                        selected = stack.uid == selectedUid,
                        onClick = { selectedUid = if (selectedUid == stack.uid) 0L else stack.uid }
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            // 선택한 아이템 정보 + 행동
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x33000000))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                if (selected == null) {
                    Text("아이템을 누르면 자세히 볼 수 있습니다.", color = HudColors.Muted, fontSize = 10.sp)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (selected.count > 1) "${selected.name} ×${selected.count}" else selected.name,
                                color = if (selected.enhance > 0) Color(EnhanceLook.weapon(selected.enhance).edgeArgb) else HudColors.Text,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(itemDetail(selected), color = HudColors.Muted, fontSize = 9.sp, maxLines = 1)
                        }
                        if (selected.def.equippable) {
                            GameButton("장착", { onCommand(GameCommand.Equip(selected.uid)) }, filled = true)
                            Spacer(Modifier.width(4.dp))
                        }
                        if (ItemCatalog.usable(selected.def)) {
                            GameButton("사용", { onCommand(GameCommand.UseItem(selected.uid)) }, accent = Color(0xFF9BE08A), filled = true)
                            Spacer(Modifier.width(4.dp))
                        }
                        if (Enhancement.canEnhance(selected)) {
                            GameButton("강화", {
                                selectedUid = 0L
                                onOpenPanel(GamePanel.ENHANCE)
                            }, accent = Color(0xFFE07A3A))
                            Spacer(Modifier.width(4.dp))
                        }
                        GameButton("팔기 ${Shop.sellPrice(selected)}", { onCommand(GameCommand.Sell(selected.uid)) })
                    }
                }
            }
        }
    }
}

/** 아이템 한 칸. 아이콘 그림이 없으므로 종류별 도형으로 그립니다. */
@Composable
private fun InventoryCell(stack: ItemStack, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .height(60.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) Color(0x553FA8FF) else Color(0x2AFFFFFF))
            .border(
                1.dp,
                when {
                    selected -> Color(0xFF6EC8FF)
                    stack.enhance >= 7 -> Color(0xFFE8C97A)
                    stack.enhance > 0 -> Color(0x99B48CFF)
                    else -> Color(0x33FFFFFF)
                },
                RoundedCornerShape(7.dp)
            )
            .clickable { onClick() }
            .padding(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(Modifier.weight(1f).fillMaxWidth()) {
            drawItemShape(stack, size.minDimension)
        }
        Text(
            if (stack.count > 1) "${stack.name.take(6)}×${stack.count}" else stack.name.take(7),
            color = HudColors.Text,
            fontSize = 7.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 아이템 종류를 알아보는 작은 도형(가방 그리드용). */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawItemShape(stack: ItemStack, box: Float) {
    val def = stack.def
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = box * 0.32f
    val tint = when (stack.enhance) {
        0 -> Color.White
        in 1..4 -> Color(0xFF9FE0FF)
        in 5..6 -> Color(0xFFB48CFF)
        in 7..8 -> Color(0xFFFFD75E)
        else -> Color(0xFFFF7A2A)
    }
    when (def.category) {
        ItemCategory.WEAPON -> {
            drawLine(tint.copy(alpha = 0.95f), Offset(cx - r * 0.55f, cy + r * 0.6f), Offset(cx + r * 0.55f, cy - r * 0.6f), r * 0.22f, StrokeCap.Round)
            drawLine(Color(0xFFE8C97A), Offset(cx - r * 0.5f, cy + r * 0.2f), Offset(cx - r * 0.2f, cy + r * 0.5f), r * 0.18f, StrokeCap.Round)
            drawCircle(Color(0xFFE8C97A), r * 0.12f, Offset(cx - r * 0.6f, cy + r * 0.65f))
        }
        ItemCategory.ARMOR, ItemCategory.HELMET, ItemCategory.SHIELD, ItemCategory.CLOAK -> {
            val shield = Path().apply {
                moveTo(cx, cy - r * 0.62f)
                lineTo(cx + r * 0.48f, cy - r * 0.34f)
                lineTo(cx + r * 0.36f, cy + r * 0.34f)
                lineTo(cx, cy + r * 0.66f)
                lineTo(cx - r * 0.36f, cy + r * 0.34f)
                lineTo(cx - r * 0.48f, cy - r * 0.34f)
                close()
            }
            drawPath(shield, Color(0xFF6E7C90))
            drawPath(shield, tint, style = Stroke(r * 0.10f))
        }
        ItemCategory.GLOVES, ItemCategory.BOOTS, ItemCategory.TSHIRT -> {
            drawRoundRect(Color(0xFF7A6A58), Offset(cx - r * 0.42f, cy - r * 0.42f), Size(r * 0.84f, r * 0.84f), androidx.compose.ui.geometry.CornerRadius(r * 0.18f))
            drawRoundRect(tint, Offset(cx - r * 0.42f, cy - r * 0.42f), Size(r * 0.84f, r * 0.84f), androidx.compose.ui.geometry.CornerRadius(r * 0.18f), style = Stroke(r * 0.10f))
            drawLine(Color(0x88FFFFFF), Offset(cx - r * 0.2f, cy + r * 0.1f), Offset(cx + r * 0.2f, cy + r * 0.1f), r * 0.06f)
        }
        ItemCategory.NECKLACE, ItemCategory.EARRING -> {
            drawCircle(tint.copy(alpha = 0.9f), r * 0.22f, Offset(cx, cy + r * 0.22f))
            drawArc(
                color = Color(0xFFB8B8C4),
                startAngle = 200f, sweepAngle = 140f, useCenter = false,
                topLeft = Offset(cx - r * 0.42f, cy - r * 0.52f),
                size = Size(r * 0.84f, r * 0.84f),
                style = Stroke(r * 0.07f)
            )
            drawCircle(Color(0xCCFFFFFF), r * 0.06f, Offset(cx - r * 0.10f, cy + r * 0.14f))
        }
        ItemCategory.RING -> {
            drawCircle(tint, r * 0.30f, Offset(cx, cy + r * 0.10f), style = Stroke(r * 0.11f))
            drawCircle(Color(0xFFE8C97A), r * 0.08f, Offset(cx, cy - r * 0.28f))
        }
        ItemCategory.BELT -> {
            drawRoundRect(Color(0xFF5A4632), Offset(cx - r * 0.55f, cy - r * 0.12f), Size(r * 1.1f, r * 0.26f), androidx.compose.ui.geometry.CornerRadius(r * 0.06f))
            drawRect(tint, Offset(cx - r * 0.16f, cy - r * 0.18f), Size(r * 0.32f, r * 0.38f))
        }
        ItemCategory.ARROW -> {
            drawLine(Color(0xFF8A6440), Offset(cx - r * 0.4f, cy + r * 0.4f), Offset(cx + r * 0.35f, cy - r * 0.35f), r * 0.09f, StrokeCap.Round)
            val tip = Path().apply {
                moveTo(cx + r * 0.5f, cy - r * 0.5f)
                lineTo(cx + r * 0.1f, cy - r * 0.32f)
                lineTo(cx + r * 0.32f, cy - r * 0.1f)
                close()
            }
            drawPath(tip, tint)
        }
        ItemCategory.DOLL -> {
            drawCircle(Color(0xFF9FE0FF).copy(alpha = 0.35f), r * 0.55f, Offset(cx, cy))
            drawCircle(tint, r * 0.26f, Offset(cx, cy - r * 0.22f))
            drawRoundRect(tint.copy(alpha = 0.8f), Offset(cx - r * 0.2f, cy), Size(r * 0.4f, r * 0.42f), androidx.compose.ui.geometry.CornerRadius(r * 0.12f))
        }
        ItemCategory.POTION -> {
            drawRoundRect(
                if (def.heal > 0) Color(0xFFD23A32) else Color(0xFF4C8FE0),
                Offset(cx - r * 0.36f, cy - r * 0.42f),
                Size(r * 0.72f, r * 1.0f),
                androidx.compose.ui.geometry.CornerRadius(r * 0.24f)
            )
            drawRoundRect(Color(0xFF2A2A32), Offset(cx - r * 0.16f, cy - r * 0.64f), Size(r * 0.32f, r * 0.22f), androidx.compose.ui.geometry.CornerRadius(r * 0.06f))
        }
        ItemCategory.SCROLL -> {
            drawRoundRect(Color(0xFFE8D9B0), Offset(cx - r * 0.5f, cy - r * 0.52f), Size(r * 1.0f, r * 0.92f), androidx.compose.ui.geometry.CornerRadius(r * 0.08f))
            for (i in 0 until 3) {
                drawLine(Color(0xFF8A6A3A), Offset(cx - r * 0.34f, cy - r * 0.22f + i * r * 0.22f), Offset(cx + r * 0.3f, cy - r * 0.22f + i * r * 0.22f), r * 0.06f)
            }
        }
        else -> {
            when (stack.itemId) {
                Items.ADENA -> {
                    drawCircle(Color(0xFFE8B93A), r * 0.46f, Offset(cx, cy))
                    drawCircle(Color(0xFFFFE07A), r * 0.28f, Offset(cx, cy))
                }
                Items.SOUL -> {
                    drawCircle(Color(0xCC8A4CFF), r * 0.42f, Offset(cx, cy))
                    drawCircle(Color(0xFFD9B8FF), r * 0.18f, Offset(cx, cy))
                }
                Items.ORE -> {
                    val gem = Path().apply {
                        moveTo(cx, cy - r * 0.55f)
                        lineTo(cx + r * 0.5f, cy)
                        lineTo(cx, cy + r * 0.55f)
                        lineTo(cx - r * 0.5f, cy)
                        close()
                    }
                    drawPath(gem, Color(0xFF9AA0AC))
                }
                else -> {
                    drawLine(Color(0xFFE4E0D2), Offset(cx - r * 0.42f, cy + r * 0.4f), Offset(cx + r * 0.42f, cy - r * 0.4f), r * 0.22f, StrokeCap.Round)
                    drawCircle(Color(0xFFE4E0D2), r * 0.14f, Offset(cx - r * 0.44f, cy + r * 0.42f))
                    drawCircle(Color(0xFFE4E0D2), r * 0.14f, Offset(cx + r * 0.44f, cy - r * 0.42f))
                }
            }
        }
    }
}

private fun itemDetail(stack: ItemStack): String {
    val def = stack.def
    return when {
        def.category == ItemCategory.WEAPON ->
            "공격 ${def.atkMin + stack.enhance}~${def.atkMax + stack.enhance}" +
                    if (def.magic > 0) " · 마법 ${def.magic + stack.enhance}" else ""
        def.ac > 0 -> "방어 ${def.ac + if (def.enhanceable) stack.enhance else 0}" +
                (if (def.hpBonus > 0) " · HP +${def.hpBonus}" else "") +
                (if (def.mpBonus > 0) " · MP +${def.mpBonus}" else "") +
                (if (def.carryBonus > 0) " · 무게 +${def.carryBonus.toInt()}" else "")
        def.atkMax > 0 -> "공격 ${def.atkMin + stack.enhance}~${def.atkMax + stack.enhance}"
        def.hpBonus > 0 || def.mpBonus > 0 -> buildString {
            if (def.hpBonus > 0) append("HP +${def.hpBonus}")
            if (def.mpBonus > 0) {
                if (isNotEmpty()) append(" · ")
                append("MP +${def.mpBonus}")
            }
        }
        def.heal > 0 -> "HP +${def.heal}"
        def.satiety > 0 -> "포만감 +${def.satiety}"
        def.secondHasteMs > 0 -> "2단 가속 (${def.secondHasteMs / 1000}초)"
        def.hasteMs > 0 -> "1단 가속 (${def.hasteMs / 1000}초)"
        def.spBonus > 0 -> "마법 피해 +${def.spBonus} · MP 회복 +${def.mpRegenBonus}"
        def.polyKind != null -> "변신: ${Polymorph.label(def.polyKind)} (${def.polyMs / 1000}초)"
        def.dollKind != null -> "소환: ${def.dollKind.korean}"
        def.teaches != null -> "마법서: ${def.teaches.korean} 습득"
        def.arrow -> "화살 · 무게 ${def.weight}"
        else -> def.category.korean + " · 무게 ${def.weight}"
    }
}

/** 왼쪽 장비 슬롯 — 11부위(반지 2칸 포함 13칸). 누르면 벗깁니다. */
@Composable
private fun EquipmentSlots(state: GameState, onCommand: (GameCommand) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("장비 11부위 (반지 2칸)", color = HudColors.Muted, fontSize = 9.sp)
        for (row in EquipSlot.entries.chunked(3)) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                for (slot in row) {
                    val stack = state.equipment.slot(slot)
                    Column(
                        Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (stack != null) Color(0x2A3FA8FF) else Color(0x1AFFFFFF))
                            .border(
                                1.dp,
                                if (stack != null) Color(0x556EC8FF) else Color(0x22FFFFFF),
                                RoundedCornerShape(6.dp)
                            )
                            .clickable(enabled = stack != null) { onCommand(GameCommand.UnequipSlot(slot)) }
                            .padding(horizontal = 3.dp, vertical = 2.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(slot.korean, color = HudColors.Muted, fontSize = 7.sp, maxLines = 1)
                        Text(
                            stack?.name ?: "—",
                            color = if (stack == null) HudColors.Muted.copy(alpha = 0.5f) else HudColors.Text,
                            fontSize = 8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            "무게 ${Carry.percent(state.loadRatio())}% / ${state.maxWeight().toInt()} · 포만감 ${state.player.satiety}%",
            color = when {
                state.loadLevel() == LoadLevel.OVERLOADED -> Color(0xFFFF9A8A)
                state.loadLevel() == LoadLevel.HEAVY -> Color(0xFFFFD75E)
                else -> HudColors.Muted
            },
            fontSize = 8.sp
        )
    }
}

/** 가방 왼쪽의 캐릭터 미리보기(지금 장비·강화 수치 그대로 + 강화 날개). */
@Composable
private fun EquipmentPreview(state: GameState, assets: GameAssets) {
    assets.version.intValue
    val player = state.player
    val enhance = maxOf(state.weaponEnchantLevel(), state.armorEnchantLevel())
    Box(
        Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.verticalGradient(listOf(Color(0xFF151522), Color(0xFF0A0A10)))
            )
            .border(1.dp, HudColors.PanelLine, RoundedCornerShape(10.dp))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // 바닥 마법진
            drawOval(
                Brush.radialGradient(
                    listOf(Color(0x663FA8FF), Color.Transparent),
                    center = Offset(size.width / 2, size.height * 0.9f),
                    radius = size.width * 0.42f
                ),
                topLeft = Offset(size.width * 0.10f, size.height * 0.78f),
                size = Size(size.width * 0.8f, size.height * 0.22f)
            )
            val hero = assets.get(AssetMap.hero(player.job))
            val height = size.height * 0.80f
            AssetMap.wings(enhance)?.let { path ->
                drawAsset(
                    image = assets.get(path),
                    cx = size.width / 2f,
                    groundY = size.height * 0.90f - height * 0.52f,
                    height = height * 0.70f,
                    alpha = 0.95f
                )
            }
            val drawn = drawAsset(
                image = hero,
                cx = size.width / 2f,
                groundY = size.height * 0.93f,
                height = height
            )
            if (!drawn) {
                drawStickman(
                    job = player.job,
                    cx = size.width / 2f,
                    groundY = size.height * 0.92f,
                    height = size.height * 0.76f,
                    phase = 0f,
                    moving = false,
                    attack = 0f,
                    hitFlash = false,
                    facingLeft = false,
                    weaponLevel = state.weaponEnchantLevel(),
                    armorLevel = state.armorEnchantLevel(),
                    timeMs = 1_200L
                )
            }
        }
        Text(
            "${player.job.korean} · 전투력 ${CombatPower.of(player, state.equipment)}",
            color = Color(0xFFFFB86B),
            fontSize = 9.sp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
        )
        if (enhance >= 5) {
            Text(
                "강화 +$enhance",
                color = Color(0xFFFFD75E),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopStart).padding(4.dp)
            )
        }
    }
}

/** 메인 퀘스트 목록(현재 퀘스트 + 보상). */
@Composable
private fun QuestPanel(state: GameState, onCommand: (GameCommand) -> Unit) {
    val log = state.questLog
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        for ((index, quest) in Quests.chain.withIndex()) {
            val done = index < log.index
            val current = index == log.index
            val progress = when {
                done -> quest.goal
                current -> log.progress
                else -> 0
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (current) Color(0x33E8C97A) else Color(0x14FFFFFF))
                    .border(1.dp, if (current) Color(0x66E8C97A) else Color(0x22FFFFFF), RoundedCornerShape(8.dp))
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    when {
                        done -> "✓"
                        current -> "!"
                        else -> "·"
                    },
                    color = when {
                        done -> Color(0xFF9BE08A)
                        current -> Color(0xFFFFD75E)
                        else -> HudColors.Muted
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(18.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        quest.title,
                        color = if (current || done) HudColors.Text else HudColors.Muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "- ${quest.summary} (${quest.progressText(progress)})",
                        color = HudColors.Muted,
                        fontSize = 9.sp
                    )
                    Text("보상: ${quest.rewardText()}", color = Color(0xFFFFE9A8), fontSize = 9.sp)
                }
                if (current && log.claimable) {
                    GameButton("보상 받기", { onCommand(GameCommand.ClaimQuest) }, accent = Color(0xFFFFD75E), filled = true)
                } else if (current) {
                    Text("진행 중", color = HudColors.Blue, fontSize = 9.sp)
                } else if (done) {
                    Text("완료", color = Color(0xFF9BE08A), fontSize = 9.sp)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("퀘스트는 순서대로 이어집니다. 보상을 받으면 다음 퀘스트가 열립니다.", color = HudColors.Muted, fontSize = 9.sp)
    }
}

/** 마을지기의 구역 이동. 마을에서는 무료, 바깥에서는 500 아데나. */
@Composable
private fun TeleportPanel(state: GameState, onCommand: (GameCommand) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        for (zone in Zones.all()) {
            val here = zone.id == state.zoneId
            val cost = if (zone.id == Zones.VILLAGE) 0 else 500
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x1AFFFFFF))
                    .padding(horizontal = 9.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(zone.name, color = HudColors.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(zone.subtitle, color = HudColors.Muted, fontSize = 9.sp)
                }
                Text(
                    if (cost > 0) "$cost 아데나" else "무료",
                    color = HudColors.Gold,
                    fontSize = 10.sp
                )
                Spacer(Modifier.width(8.dp))
                GameButton(
                    label = if (here) "현재 위치" else "이동",
                    onClick = { onCommand(GameCommand.TeleportTo(zone.id)) },
                    enabled = !here,
                    filled = !here
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "마을 밖에서는 마을지기 곁에서만 이동할 수 있습니다.",
            color = HudColors.Muted,
            fontSize = 9.sp
        )
    }
}

@Composable
private fun ShopPanel(state: GameState, onCommand: (GameCommand) -> Unit, onOpenPanel: (GamePanel) -> Unit) {
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GameButton("사기", { tab = 0 }, filled = tab == 0)
            GameButton("팔기", { tab = 1 }, filled = tab == 1)
            Spacer(Modifier.weight(1f))
            Text("${state.player.adena} 아데나", color = HudColors.Gold, fontSize = 12.sp)
        }
        Spacer(Modifier.height(6.dp))
        // 강화 주문서는 여기서 한 번에 사고, 바로 강화 창으로 갈 수 있게 합니다.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("강화 주문서", color = HudColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(
                    "데이 ${state.inventory.countOf(Items.DAI_SCROLL)}장 · 젤 ${state.inventory.countOf(Items.ZEL_SCROLL)}장",
                    color = HudColors.Muted, fontSize = 9.sp
                )
            }
            GameButton("데이 +1", { onCommand(GameCommand.Buy(Items.DAI_SCROLL, 1)) }, accent = Color(0xFF6FC8FF))
            Spacer(Modifier.width(4.dp))
            GameButton("젤 +1", { onCommand(GameCommand.Buy(Items.ZEL_SCROLL, 1)) }, accent = Color(0xFF9BE08A))
            Spacer(Modifier.width(4.dp))
            GameButton("강화창", { onOpenPanel(GamePanel.ENHANCE) }, accent = Color(0xFFE07A3A), filled = true)
        }
        Spacer(Modifier.height(4.dp))
        if (tab == 0) {
            val stock = ItemCatalog.shopStock()
            LazyColumn(Modifier.weight(1f)) {
                items(stock, key = { it.id }) { def ->
                    val affordable = state.player.adena >= def.buyPrice && state.player.level >= def.minLevel &&
                            def.usableBy(state.player.job)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(def.name, color = if (affordable) HudColors.Text else HudColors.Muted, fontSize = 12.sp)
                            val note = buildString {
                                append("${def.buyPrice} 아데나")
                                if (def.minLevel > 1) append(" · Lv.${def.minLevel}")
                                if (!def.usableBy(state.player.job)) append(" · ${state.player.job.korean} 불가")
                                if (def.atkMax > 0) append(" · 공격 ${def.atkMin}~${def.atkMax}")
                                if (def.ac > 0) append(" · 방어 ${def.ac}")
                                if (def.heal > 0) append(" · HP +${def.heal}")
                                if (def.satiety > 0) append(" · 포만감 +${def.satiety}")
                                if (def.secondHasteMs > 0) append(" · 2단 가속")
                                if (def.polyKind != null) append(" · 변신")
                                if (def.dollKind != null) append(" · 인형")
                                if (def.teaches != null) append(" · 마법서")
                                if (def.arrow) append(" · 화살")
                                if (def.weight > 0) append(" · ${def.weight}kg")
                            }
                            Text(note, color = HudColors.Muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        GameButton("사기", { onCommand(GameCommand.Buy(def.id, 1)) }, enabled = affordable)
                    }
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(state.inventory.slots.toList(), key = { it.uid }) { stack ->
                    ItemRow(stack) {
                        GameButton("팔기 ${Shop.sellPrice(stack)}", { onCommand(GameCommand.Sell(stack.uid)) })
                    }
                }
            }
        }
    }
}

/**
 * 대장장이 강화창.
 *
 * 장착 중인 무기·갑옷을 위에 크게 보여 주고, 가방 속 장비까지 한 화면에서
 * 데이(무기)·젤(방어구) 주문서로 바로 강화할 수 있게 합니다.
 * 강화 수치가 오를수록 미리보기 무기의 크기·색·오라가 실제 필드와 같게 변합니다.
 */
@Composable
private fun EnhancePanel(state: GameState, onCommand: (GameCommand) -> Unit, onOpenPanel: (GamePanel) -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    val dai = state.inventory.countOf(Items.DAI_SCROLL)
    val zel = state.inventory.countOf(Items.ZEL_SCROLL)
    val weapon = state.equipment.weapon
    val armor = state.equipment.armor

    Column(Modifier.fillMaxSize()) {
        Text(
            "+6 까지는 실패 없이 올라갑니다. +7 부터는 확률이며, 실패하면 장비가 증발합니다.",
            color = HudColors.Muted, fontSize = 10.sp
        )
        Spacer(Modifier.height(6.dp))

        // 장착 장비 미리보기 — 지금 강화 수치의 무기 크기·색·오라가 그대로 보입니다.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EquippedPreview(
                title = "무기",
                stack = weapon,
                job = state.player.job,
                modifier = Modifier.weight(1f)
            )
            EquippedPreview(
                title = "갑옷",
                stack = armor,
                job = state.player.job,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(6.dp))

        // 주문서 — 없으면 이 자리에서 바로 살 수 있습니다.
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScrollBadge("데이", dai, Color(0xFF6FC8FF))
            Spacer(Modifier.width(4.dp))
            GameButton("사기", { onCommand(GameCommand.Buy(Items.DAI_SCROLL, 1)) }, accent = Color(0xFF6FC8FF))
            Spacer(Modifier.width(8.dp))
            ScrollBadge("젤", zel, Color(0xFF9BE08A))
            Spacer(Modifier.width(4.dp))
            GameButton("사기", { onCommand(GameCommand.Buy(Items.ZEL_SCROLL, 1)) }, accent = Color(0xFF9BE08A))
        }
        Spacer(Modifier.height(6.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GameButton("전체", { tab = 0 }, filled = tab == 0)
            GameButton("무기", { tab = 1 }, filled = tab == 1)
            GameButton("방어구", { tab = 2 }, filled = tab == 2)
            Spacer(Modifier.weight(1f))
            GameButton("상점", { onOpenPanel(GamePanel.SHOP) })
        }
        Spacer(Modifier.height(4.dp))

        val equippedStacks = listOfNotNull(weapon, armor)
        val bagStacks = state.inventory.slots.filter { it.def.equippable && Enhancement.canEnhance(it) }
        val candidates = (equippedStacks + bagStacks).distinctBy { it.uid }
            .filter { stack ->
                when (tab) {
                    1 -> stack.def.category == ItemCategory.WEAPON
                    2 -> stack.def.category == ItemCategory.ARMOR
                    else -> true
                }
            }
        if (candidates.isEmpty()) {
            Text(
                "강화할 장비가 없습니다. 상점에서 무기·갑옷을 사거나 몬스터를 잡아 보세요.",
                color = HudColors.Muted, fontSize = 11.sp
            )
        }
        LazyColumn(Modifier.weight(1f)) {
            items(candidates, key = { it.uid }) { stack ->
                EnhanceRow(state, stack, onCommand)
            }
        }
    }
}

/** 장착 장비 한 칸: 미리보기 + 이름/+N/등급. */
@Composable
private fun EquippedPreview(title: String, stack: ItemStack?, job: Job, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x22000000))
            .border(1.dp, HudColors.PanelLine, RoundedCornerShape(10.dp))
            .padding(6.dp)
    ) {
        Text(title, color = HudColors.Muted, fontSize = 9.sp)
        if (stack == null) {
            Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
                Text("없음", color = HudColors.Muted, fontSize = 10.sp)
            }
            return@Column
        }
        if (stack.def.category == ItemCategory.WEAPON) {
            AnimatedWeaponPreview(job, stack.enhance, Modifier.fillMaxWidth().height(64.dp))
        } else {
            val level = stack.enhance
            AnimatedArmorPreview(level, Modifier.fillMaxWidth().height(64.dp))
        }
        Text(
            "${stack.def.name} +${stack.enhance}",
            color = HudColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            EnhanceLook.tierOf(stack.enhance).korean,
            color = Color(EnhanceLook.weapon(stack.enhance).edgeArgb),
            fontSize = 9.sp
        )
    }
}

@Composable
private fun ScrollBadge(label: String, count: Int, color: Color) {
    Text(
        "$label $count",
        color = if (count > 0) color else HudColors.Muted,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold
    )
}

/** 강화 후보 한 줄: 등급·능력치 변화·성공 확률/위험·바로 강화. */
@Composable
private fun EnhanceRow(state: GameState, stack: ItemStack, onCommand: (GameCommand) -> Unit) {
    val scroll = Enhancement.scrollFor(stack)
    val scrollCount = if (scroll != null) state.inventory.countOf(scroll) else 0
    val level = stack.enhance
    val safe = Enhancement.isSafe(level)
    val maxed = !Enhancement.canEnhance(stack)
    val equipped = state.equipment.all().any { it.uid == stack.uid }

    Column(
        Modifier.fillMaxWidth().padding(vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp)).background(Color(0x1AFFFFFF))
            .padding(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${stack.def.name} +$level",
                color = if (level > 0) Color(EnhanceLook.weapon(level).edgeArgb) else HudColors.Text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Text(
                if (equipped) "착용 중" else "가방",
                color = HudColors.Muted, fontSize = 9.sp
            )
        }
        Text(
            "${EnhanceLook.tierOf(level).korean} · ${Enhancement.statsText(stack)}" +
                    if (!maxed) "  →  ${Enhancement.statsText(stack, level + 1)}" else "",
            color = HudColors.Muted, fontSize = 10.sp
        )
        Text(
            Enhancement.describe(stack),
            color = when {
                maxed -> HudColors.Gold
                safe -> Color(0xFF9BE08A)
                else -> Color(0xFFFFB08A)
            },
            fontSize = 10.sp
        )
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            GameButton(
                label = if (scroll == null) "강화 불가" else "${ItemCatalog.def(scroll).name} 사용 ($scrollCount)",
                onClick = { onCommand(GameCommand.EnhanceItem(stack.uid)) },
                enabled = scroll != null && scrollCount > 0 && !maxed,
                filled = true
            )
            if (scroll != null && scrollCount <= 0 && !maxed) {
                GameButton(
                    label = "${ItemCatalog.def(scroll).name} 사기",
                    onClick = { onCommand(GameCommand.Buy(scroll, 1)) },
                    accent = Color(0xFFE07A3A)
                )
            }
        }
        // 축복·저주 주문서: 축복은 +1~+3, 저주는 한 칸 내립니다.
        val blessed = Enhancement.blessedScrollFor(stack)
        val blessedCount = if (blessed != null) state.inventory.countOf(blessed) else 0
        val cursedCount = state.inventory.countOf(Items.CURSED_SCROLL)
        if ((blessed != null && blessedCount > 0) || (cursedCount > 0 && level > 0)) {
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (blessed != null && blessedCount > 0 && !maxed) {
                    GameButton(
                        label = "축복 ($blessedCount)",
                        onClick = { onCommand(GameCommand.EnhanceWith(stack.uid, blessed)) },
                        accent = Color(0xFFFFD75E),
                        filled = true
                    )
                }
                if (cursedCount > 0 && level > 0) {
                    GameButton(
                        label = "저주 ($cursedCount)",
                        onClick = { onCommand(GameCommand.EnhanceWith(stack.uid, Items.CURSED_SCROLL)) },
                        accent = Color(0xFFB48CFF)
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedWeaponPreview(job: Job, level: Int, modifier: Modifier = Modifier) {
    var time by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            time = System.currentTimeMillis()
            delay(70)
        }
    }
    Canvas(modifier) {
        drawWeaponShowcase(
            job = job,
            level = level,
            cx = size.width * 0.42f,
            groundY = size.height * 0.96f,
            height = size.height * 0.92f,
            timeMs = time
        )
    }
}

@Composable
private fun AnimatedArmorPreview(level: Int, modifier: Modifier = Modifier) {
    var time by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            time = System.currentTimeMillis()
            delay(70)
        }
    }
    Canvas(modifier) {
        drawArmorShowcase(
            level = level,
            cx = size.width * 0.5f,
            groundY = size.height * 0.94f,
            height = size.height * 0.86f,
            timeMs = time
        )
    }
}

@Composable
private fun StatsPanel(state: GameState, onCommand: (GameCommand) -> Unit) {
    val player = state.player
    val ac = state.equipment.totalAc() + player.dex / 5 + player.level / 3
    val load = state.loadLevel()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            "${player.name} · ${player.job.korean} · Lv.${player.level}",
            color = HudColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold
        )
        Text(
            "성향 ${state.tendency().korean} (${player.tendency}) · 처치 ${player.kills} · 사망 ${player.deaths}",
            color = GameColors.tendency(state.tendency()), fontSize = 11.sp
        )
        val weapon = state.equipment.weapon
        val armor = state.equipment.armor
        Text(
            "무기 ${weapon?.let { "${it.def.name} +${it.enhance}" } ?: "없음"}" +
                    "  ·  갑옷 ${armor?.let { "${it.def.name} +${it.enhance}" } ?: "없음"}",
            color = if ((weapon?.enhance ?: 0) + (armor?.enhance ?: 0) > 0) HudColors.Gold else HudColors.Muted,
            fontSize = 11.sp
        )
        Spacer(Modifier.height(8.dp))
        Text("남은 스탯 포인트 ${player.statPoints}", color = HudColors.Gold, fontSize = 12.sp)
        for (stat in StatKind.entries) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${stat.korean} (${stat.short})",
                    color = HudColors.Text, fontSize = 13.sp, modifier = Modifier.width(92.dp)
                )
                Text(
                    "${statValue(player, stat)}",
                    color = HudColors.Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(40.dp)
                )
                Text(
                    stat.effect,
                    color = HudColors.Muted, fontSize = 10.sp, modifier = Modifier.weight(1f)
                )
                GameButton("+", { onCommand(GameCommand.AllocateStat(stat)) }, enabled = player.statPoints > 0)
            }
        }
        Spacer(Modifier.height(10.dp))
        SectionLabel("무게 · 포만감")
        StatLine("소지 무게", "${state.carriedWeight().toInt()} / ${state.maxWeight().toInt()} kg (${Carry.percent(state.loadRatio())}%)")
        StatLine(
            "무게 상태",
            when (load) {
                LoadLevel.LIGHT -> "가벼움 — 자연 회복 정상"
                LoadLevel.HEAVY -> "무거움 — 자연 회복 멈춤"
                LoadLevel.OVERLOADED -> "과적 — 공격·스킬 불가"
            }
        )
        StatLine("포만감", "${player.satiety}% " + if (player.satiety <= 0) "(배고픔 · 회복 멈춤)" else "")
        SectionLabel("전투 능력")
        StatLine("최대 HP", "${player.maxHp()}")
        StatLine("최대 MP", "${player.maxMp()}")
        StatLine("방어(AC)", "$ac")
        StatLine("추가 공격력", "+${state.bonusAttack()} (반지·축복·인형)")
        StatLine("공격 거리", String.format("%.1f 칸", player.job.attackRange))
        StatLine("공격 속도", "${(player.job.attackIntervalMs * state.attackIntervalScale()).toInt()} ms")
        StatLine("이동 속도", String.format("%.2f 배", state.moveScale()))
        StatLine("명중률(기준)", "${(com.jinisoft.jini.jolraman.engine.Combat.hitChance(player.dex, player.level, 0) * 100).toInt()}%")
        if (player.satiety <= 0 || load != LoadLevel.LIGHT) {
            Spacer(Modifier.height(6.dp))
            Text(
                "고기·빵으로 포만감을 채우고, 짐을 줄이면 자연 회복이 돌아옵니다.",
                color = Color(0xFFFFD75E), fontSize = 10.sp
            )
        }
    }
}

private fun statValue(player: PlayerState, stat: StatKind): Int = when (stat) {
    StatKind.STR -> player.str
    StatKind.DEX -> player.dex
    StatKind.CON -> player.con
    StatKind.INT -> player.intel
    StatKind.WIS -> player.wis
    StatKind.CHA -> player.cha
}

/** 마법서로 배운 스킬까지 한 화면에서 쓰는 스킬 창. */
@Composable
private fun SkillsPanel(state: GameState, onCommand: (GameCommand) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            "검기·얼음·치유는 레벨로 열리고, 선버스트·이뮨 투 함·블레스 웨폰은 마법서를 읽어야 열립니다.",
            color = HudColors.Muted, fontSize = 10.sp
        )
        Spacer(Modifier.height(6.dp))
        for (kind in SkillKind.entries) {
            val unlocked = Skills.unlocked(kind, state.player.level, state.learned)
            val remaining = state.skillRemaining(kind)
            val ready = unlocked && remaining <= 0L && state.player.mp >= kind.mpCost
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (unlocked) Color(0x1AFFFFFF) else Color(0x0DFFFFFF))
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        kind.korean,
                        color = if (unlocked) HudColors.Text else HudColors.Muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        buildString {
                            append("MP ${kind.mpCost} · 재사용 ${kind.cooldownMs / 1000}초")
                            when {
                                !unlocked && kind.bookOnly -> append(" · 마법서 필요")
                                !unlocked -> append(" · Lv.${kind.minLevel}")
                                remaining > 0 -> append(" · 대기 ${(remaining + 999) / 1000}초")
                                else -> append(" · 사용 가능")
                            }
                        },
                        color = HudColors.Muted, fontSize = 9.sp
                    )
                }
                Text(
                    when {
                        !unlocked -> "잠김"
                        remaining > 0 -> "${(remaining + 999) / 1000}s"
                        else -> "READY"
                    },
                    color = when {
                        !unlocked -> HudColors.Muted
                        remaining > 0 -> Color(0xFFFFB08A)
                        else -> Color(0xFF9BE08A)
                    },
                    fontSize = 9.sp,
                    modifier = Modifier.width(40.dp)
                )
                GameButton(
                    "사용",
                    { onCommand(GameCommand.CastSkill(kind)) },
                    enabled = ready,
                    filled = ready
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("마법서는 몬스터가 떨어뜨립니다. 가방에서 [사용]을 누르면 배워집니다.", color = HudColors.Muted, fontSize = 9.sp)
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, color = HudColors.Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Text(value, color = HudColors.Text, fontSize = 11.sp)
    }
}

@Composable
private fun WarehousePanel(state: GameState, onCommand: (GameCommand) -> Unit) {
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GameButton("맡기기", { tab = 0 }, filled = tab == 0)
            GameButton("꺼내기", { tab = 1 }, filled = tab == 1)
            Spacer(Modifier.weight(1f))
            Text("창고 ${state.warehouse.used()}/${state.warehouse.capacity}", color = HudColors.Muted, fontSize = 11.sp)
        }
        Spacer(Modifier.height(6.dp))
        if (tab == 0) {
            LazyColumn(Modifier.weight(1f)) {
                items(state.inventory.slots.toList(), key = { it.uid }) { stack ->
                    ItemRow(stack) {
                        GameButton("맡기기", { onCommand(GameCommand.Deposit(stack.uid)) })
                    }
                }
            }
        } else {
            if (state.warehouse.slots.isEmpty()) {
                Text("창고가 비어 있습니다.", color = HudColors.Muted, fontSize = 11.sp)
            }
            LazyColumn(Modifier.weight(1f)) {
                items(state.warehouse.slots.toList(), key = { it.uid }) { stack ->
                    ItemRow(stack) {
                        GameButton("꺼내기", { onCommand(GameCommand.Withdraw(stack.uid)) })
                    }
                }
            }
        }
    }
}

@Composable
private fun HelpPanel(
    soundOn: Boolean,
    hapticsOn: Boolean,
    onToggleSound: () -> Unit,
    onToggleHaptic: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            GameButton(
                if (soundOn) "♪ 소리 켜짐" else "♪ 소리 꺼짐",
                onToggleSound,
                accent = if (soundOn) Color(0xFF6EA8FF) else HudColors.Muted,
                filled = soundOn
            )
            GameButton(
                if (hapticsOn) "진동 켜짐" else "진동 꺼짐",
                onToggleHaptic,
                accent = if (hapticsOn) Color(0xFFFFB86B) else HudColors.Muted,
                filled = hapticsOn
            )
            Text(
                "폰이 무음이면 소리·진동 모두 나지 않습니다.",
                color = HudColors.Muted, fontSize = 9.sp
            )
        }
        Spacer(Modifier.height(6.dp))
        val lines = listOf(
            "조이스틱으로 움직이고 [공격]을 누르면 가까운 몬스터를 때립니다.",
            "자동 ON 을 켜면 알아서 사냥하고, HP 가 낮으면 빨간 물약을 마십니다.",
            "아래 퀵슬롯: 빨간 물약 · 초록 물약 · 귀환 · 순간이동 · 파이어볼 · 힐.",
            "몬스터를 잡으면 아데나와 장비·주문서가 바닥에 떨어집니다. 가까이 가면 자동으로 빨려 오고, [줍기]로 한 번에 주울 수도 있습니다.",
            "떨어진 물건은 그 구역에 그대로 남습니다(죽거나 존을 옮겨도 사라지지 않음).",
            "레벨이 오르면 스탯 포인트 3 을 받습니다. [상태]에서 STR·DEX·CON·INT·WIS·CHA 를 나눠 주세요.",
            "무게가 50% 를 넘으면 회복이 멈추고, 82% 를 넘으면 공격·스킬을 쓸 수 없습니다.",
            "포만감이 0 이 되면 회복이 멈춥니다. 고기·빵을 먹여 두세요.",
            "초록 물약은 5분 1단 가속, 용기의 물약/엘븐 와퍼는 2단 가속입니다.",
            "변신 주문서를 쓰면 몬스터 모습이 되고 공격이 빨라집니다(데스나이트가 가장 빠름).",
            "마법인형을 소환하면 뒤를 따라다니며 아데나·경험치·공격력을 올려 줍니다.",
            "요정은 활을 쏠 때 화살을 한 발씩 씁니다. 화살이 없으면 약하게 때립니다.",
            "마법서(선버스트·이뮨 투 함·블레스 웨폰)를 읽으면 [마법서] 창에서 쓸 수 있습니다.",
            "장비는 무기·갑옷·투구·방패·망토·장갑·부츠·티셔츠·목걸이·귀걸이·반지2·벨트까지 11부위입니다.",
            "마을 남쪽 길로 필드, 필드 남쪽 길로 글루디오 던전에 갑니다.",
            "대장장이에게 데이(무기)·젤(방어구) 주문서로 강화합니다.",
            "+6 까지는 안전, +7 부터는 실패하면 장비가 증발합니다. (리니지1 방식)",
            "강화가 +5 를 넘으면 등 뒤에 날개가 돋고 발밑 마법진이 돌기 시작합니다. +9 부터는 불타는 천사 날개!",
            "들소 같은 착한 몬스터를 잡으면 성향이 나빠집니다. 이름 색이 성향입니다.",
            "잡은 물건은 [가방]에서 팔거나 창고에 맡길 수 있습니다.",
            "앱을 꺼도 캐릭터·가방·강화 수치·설정이 그대로 저장됩니다."
        )
        for (line in lines) {
            Text("· $line", color = HudColors.Text, fontSize = 11.sp, modifier = Modifier.padding(vertical = 2.dp))
        }
    }
}

/** 처음 시작할 때 캐릭터 만들기. */
@Composable
fun CreateCharacterPanel(onCreate: (String, Job) -> Unit) {
    var name by remember { mutableStateOf("지니") }
    var job by remember { mutableStateOf(Job.KNIGHT) }
    Box(
        Modifier.fillMaxSize().background(Color(0xF00A0A08)).padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .widthIn(max = 470.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Text("지니졸라맨", color = HudColors.Gold, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(
                "리니지1 스타일 2D RPG · 1단계 오프라인",
                color = HudColors.Muted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 10) name = it },
                label = { Text("캐릭터 이름", color = HudColors.Muted, fontSize = 11.sp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                colors = TextFieldDefaults.colors(
                    focusedTextColor = HudColors.Text,
                    unfocusedTextColor = HudColors.Text,
                    focusedContainerColor = Color(0x33000000),
                    unfocusedContainerColor = Color(0x22000000),
                    cursorColor = HudColors.Gold,
                    focusedIndicatorColor = HudColors.Gold,
                    unfocusedIndicatorColor = HudColors.PanelLine
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Text("직업을 고르세요", color = HudColors.Muted, fontSize = 11.sp)
            Spacer(Modifier.height(6.dp))
            for (option in Job.entries) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (job == option) GameColors.job(option).copy(alpha = 0.20f) else Color(0x22000000))
                        .border(1.dp, if (job == option) GameColors.job(option) else HudColors.PanelLine, RoundedCornerShape(10.dp))
                        .clickable { job = option }
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(10.dp).clip(CircleShape).background(GameColors.job(option))
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(option.korean, color = HudColors.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(
                            jobDescription(option),
                            color = HudColors.Muted, fontSize = 10.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            GameButton(
                "모험 시작",
                { onCreate(name.ifBlank { "지니" }, job) },
                modifier = Modifier.fillMaxWidth(),
                filled = true
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "저장된 캐릭터가 있으면 이어서 합니다.",
                color = HudColors.Muted, fontSize = 9.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun jobDescription(job: Job): String = when (job) {
    Job.MONARCH -> "왕관과 검 · 균형 잡힌 힘과 방어"
    Job.KNIGHT -> "투구와 방패 · 가장 단단한 근접 전사"
    Job.ELF -> "망토와 활 · 멀리서 빠르게 쏩니다"
    Job.WIZARD -> "모자와 지팡이 · 강한 마법 피해"
}
