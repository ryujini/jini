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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinisoft.jini.jolraman.engine.CombatPower
import com.jinisoft.jini.jolraman.engine.EnhanceLook
import com.jinisoft.jini.jolraman.engine.EnhanceTier
import com.jinisoft.jini.jolraman.engine.Enhancement
import com.jinisoft.jini.jolraman.engine.GameCommand
import com.jinisoft.jini.jolraman.engine.GameState
import com.jinisoft.jini.jolraman.engine.ItemCatalog
import com.jinisoft.jini.jolraman.engine.ItemCategory
import com.jinisoft.jini.jolraman.engine.ItemStack
import com.jinisoft.jini.jolraman.engine.Items
import com.jinisoft.jini.jolraman.engine.Job
import com.jinisoft.jini.jolraman.engine.Shop
import com.jinisoft.jini.jolraman.engine.StatKind
import kotlinx.coroutines.delay

enum class GamePanel { INVENTORY, SHOP, ENHANCE, STATS, WAREHOUSE, HELP }

@Composable
fun PanelOverlay(
    panel: GamePanel,
    state: GameState,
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
                    GamePanel.WAREHOUSE -> "창고지기 도로시"
                    GamePanel.HELP -> "안내 · 설정"
                },
                onClose = onClose
            ) {
                when (panel) {
                    GamePanel.INVENTORY -> InventoryPanel(state, onCommand, onOpenPanel)
                    GamePanel.SHOP -> ShopPanel(state, onCommand, onOpenPanel)
                    GamePanel.ENHANCE -> EnhancePanel(state, onCommand, onOpenPanel)
                    GamePanel.STATS -> StatsPanel(state, onCommand)
                    GamePanel.WAREHOUSE -> WarehousePanel(state, onCommand)
                    GamePanel.HELP -> HelpPanel(soundOn, hapticsOn, onToggleSound, onToggleHaptic)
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
            val detail = when {
                stack.def.category == ItemCategory.WEAPON ->
                    "공격 ${stack.def.atkMin + stack.enhance}~${stack.def.atkMax + stack.enhance}" +
                            if (stack.def.magic > 0) " · 마법 ${stack.def.magic + stack.enhance}" else ""
                stack.def.category == ItemCategory.ARMOR || stack.def.category == ItemCategory.HELMET ||
                        stack.def.category == ItemCategory.SHIELD || stack.def.category == ItemCategory.CLOAK ->
                    "방어 ${stack.def.ac + stack.enhance}"
                stack.def.heal > 0 -> "HP +${stack.def.heal}"
                stack.def.hasteMs > 0 -> "이동·공격 속도 +"
                else -> stack.def.category.name.lowercase()
            }
            Text(detail, color = HudColors.Muted, fontSize = 10.sp)
        }
        actions()
    }
}

/** ItemRow 의 오른쪽 버튼 자리. */
typealias RowScopeContent = @Composable () -> Unit

@Composable
private fun InventoryPanel(state: GameState, onCommand: (GameCommand) -> Unit, onOpenPanel: (GamePanel) -> Unit) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // 왼쪽: 장착 중인 캐릭터 + 장비 슬롯(시안의 다크 판타지 프레임)
        Column(Modifier.width(210.dp).fillMaxHeight()) {
            EquipmentPreview(state)
            SectionLabel("착용 중")
            val equipment = state.equipment
            val equipped = listOfNotNull(
                "무기" to equipment.weapon,
                "갑옷" to equipment.armor,
                "투구" to equipment.helmet,
                "방패" to equipment.shield,
                "망토" to equipment.cloak
            )
            if (equipped.isEmpty()) {
                Text("아무것도 착용하지 않았습니다.", color = HudColors.Muted, fontSize = 10.sp)
            }
            for ((slotName, stack) in equipped) {
                if (stack == null) continue
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 1.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0x22000000))
                        .padding(horizontal = 5.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "$slotName · ${stack.name}",
                        color = if (stack.enhance > 0) Color(EnhanceLook.weapon(stack.enhance).edgeArgb) else HudColors.Text,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (Enhancement.canEnhance(stack)) {
                        GameButton("강화", { onOpenPanel(GamePanel.ENHANCE) }, accent = Color(0xFFE07A3A))
                        Spacer(Modifier.width(3.dp))
                    }
                    GameButton("벗기", { onCommand(GameCommand.Unequip(stack.def.category)) })
                }
            }
        }
        // 오른쪽: 인벤토리 목록
        Column(Modifier.weight(1f).fillMaxHeight()) {
            SectionLabel("가방 (${state.inventory.used()}/${state.inventory.capacity})")
            if (state.inventory.slots.isEmpty()) {
                Text("가방이 비어 있습니다.", color = HudColors.Muted, fontSize = 11.sp)
            }
            LazyColumn(Modifier.weight(1f)) {
                items(state.inventory.slots.toList(), key = { it.uid }) { stack ->
                    ItemRow(stack) {
                        if (Enhancement.canEnhance(stack)) {
                            GameButton("강화", { onOpenPanel(GamePanel.ENHANCE) }, accent = Color(0xFFE07A3A))
                            Spacer(Modifier.width(4.dp))
                        }
                        if (stack.def.equippable) {
                            GameButton("장착", { onCommand(GameCommand.Equip(stack.uid)) })
                            Spacer(Modifier.width(4.dp))
                        }
                        GameButton("팔기 ${Shop.sellPrice(stack)}", { onCommand(GameCommand.Sell(stack.uid)) })
                    }
                }
            }
            Text(
                "아데나 ${state.player.adena} · 물건을 팔면 기본가의 35%를 받습니다.",
                color = HudColors.Muted, fontSize = 9.sp
            )
        }
    }
}

/** 가방 왼쪽의 캐릭터 미리보기(지금 장비·강화 수치 그대로). */
@Composable
private fun EquipmentPreview(state: GameState) {
    val player = state.player
    Box(
        Modifier
            .fillMaxWidth()
            .height(142.dp)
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
                    listOf(Color(0x553FA8FF), Color.Transparent),
                    center = Offset(size.width / 2, size.height * 0.9f),
                    radius = size.width * 0.42f
                ),
                topLeft = Offset(size.width * 0.10f, size.height * 0.76f),
                size = Size(size.width * 0.8f, size.height * 0.24f)
            )
            drawStickman(
                job = player.job,
                cx = size.width / 2f,
                groundY = size.height * 0.92f,
                height = size.height * 0.82f,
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
        Text(
            "${player.job.korean} · 전투력 ${CombatPower.of(player, state.equipment)}",
            color = Color(0xFFFFB86B),
            fontSize = 9.sp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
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
                    when (stat) {
                        StatKind.STR -> "${player.str}"
                        StatKind.DEX -> "${player.dex}"
                        StatKind.CON -> "${player.con}"
                        StatKind.INT -> "${player.intel}"
                    },
                    color = HudColors.Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(48.dp)
                )
                Text(
                    when (stat) {
                        StatKind.STR -> "공격력"
                        StatKind.DEX -> "명중·회피"
                        StatKind.CON -> "최대 HP"
                        StatKind.INT -> "마법·최대 MP"
                    },
                    color = HudColors.Muted, fontSize = 10.sp, modifier = Modifier.weight(1f)
                )
                GameButton("+", { onCommand(GameCommand.AllocateStat(stat)) }, enabled = player.statPoints > 0)
            }
        }
        Spacer(Modifier.height(10.dp))
        SectionLabel("전투 능력")
        StatLine("최대 HP", "${player.maxHp()}")
        StatLine("최대 MP", "${player.maxMp()}")
        StatLine("방어(AC)", "$ac")
        StatLine("공격 거리", String.format("%.1f 칸", player.job.attackRange))
        StatLine("공격 속도", "${player.job.attackIntervalMs} ms")
        StatLine("명중률(기준)", "${(com.jinisoft.jini.jolraman.engine.Combat.hitChance(player.dex, player.level, 0) * 100).toInt()}%")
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
            "레벨이 오르면 스탯 포인트 3 을 받습니다. [상태]에서 나눠 주세요.",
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
