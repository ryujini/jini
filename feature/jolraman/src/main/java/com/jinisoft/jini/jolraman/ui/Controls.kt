package com.jinisoft.jini.jolraman.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jinisoft.jini.jolraman.engine.BuffKind
import com.jinisoft.jini.jolraman.engine.Carry
import com.jinisoft.jini.jolraman.engine.CombatPower
import com.jinisoft.jini.jolraman.engine.GameState
import com.jinisoft.jini.jolraman.engine.ItemCatalog
import com.jinisoft.jini.jolraman.engine.Items
import com.jinisoft.jini.jolraman.engine.LoadLevel
import com.jinisoft.jini.jolraman.engine.LogTone
import com.jinisoft.jini.jolraman.engine.Polymorph
import com.jinisoft.jini.jolraman.engine.Progression
import com.jinisoft.jini.jolraman.engine.SkillKind
import com.jinisoft.jini.jolraman.engine.Skills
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
 * 좌측 상단(가로 모드): 블랙 펄 초상화 + 레벨/HP/MP/EXP + 전투력.
 * 그 아래 [QuestBanner] 가 메인 퀘스트를 따라다닙니다.
 */
@Composable
fun PlayerCard(state: GameState, assets: GameAssets) {
    assets.version.intValue
    val player = state.player
    val need = Progression.expToNext(player.level)
    val compact = LocalConfiguration.current.screenWidthDp < 720
    val portrait = if (compact) 44.dp else 50.dp
    Column(
        Modifier
            .width(if (compact) 212.dp else 236.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(listOf(Color(0xD9100E0B), Color(0x88100E0B), Color(0x33000000)))
            )
            .border(1.dp, HudColors.PanelLine, RoundedCornerShape(12.dp))
            .padding(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.BottomCenter) {
                Portrait(player.job, assets, portrait)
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
        // 무게·포만감: 50% 부터 회복이 멈추고 82% 부터는 싸울 수 없습니다.
        val load = state.loadLevel()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "무게 ${Carry.percent(state.loadRatio())}%",
                color = when (load) {
                    LoadLevel.OVERLOADED -> Color(0xFFFF9A8A)
                    LoadLevel.HEAVY -> Color(0xFFFFD75E)
                    else -> HudColors.Muted
                },
                fontSize = 8.sp
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "포만감 ${player.satiety}%",
                color = if (player.satiety <= 0) Color(0xFFFF9A8A) else HudColors.Muted,
                fontSize = 8.sp
            )
            if (load == LoadLevel.OVERLOADED) {
                Spacer(Modifier.width(4.dp))
                Text("과적!", color = Color(0xFFFF5A3C), fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * 걸린 버프·변신·마법인형 줄.
 * 아이콘 대신 색점과 남은 시간(분:초)을 적어, 공간을 적게 쓰면서도 한눈에 보이게 합니다.
 */
@Composable
fun BuffStrip(state: GameState, modifier: Modifier = Modifier) {
    val buffs = state.buffs.snapshot(state.elapsedMs)
    val poly = state.activePoly()
    val doll = state.doll
    if (buffs.isEmpty() && poly == null && doll == null) return
    val compact = LocalConfiguration.current.screenWidthDp < 720
    Row(
        modifier
            .padding(top = 4.dp)
            .width(if (compact) 212.dp else 236.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for ((kind, left) in buffs) {
            BuffChip(kind.korean, left, Color(kind.colorArgb))
        }
        if (poly != null && buffs.none { it.first == BuffKind.POLYMORPH }) {
            BuffChip(Polymorph.label(poly), 0, Color(Polymorph.auraArgb(poly)))
        }
        if (doll != null) {
            BuffChip(doll.korean, -1, Color(0xFF9FE0FF))
        }
    }
}

@Composable
private fun BuffChip(label: String, remainingMs: Long, color: Color) {
    val text = when {
        remainingMs < 0 -> label
        remainingMs == 0L -> label
        remainingMs >= 60_000 -> "${label} ${remainingMs / 60_000}분"
        else -> "${label} ${(remainingMs + 999) / 1000}초"
    }
    Row(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.18f))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(4.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(3.dp))
        Text(text, color = color, fontSize = 7.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/**
 * 메인 퀘스트 추적 배너(시안 2·3번 왼쪽의 `! 메인 퀘스트`).
 * 목표를 채우면 `보상 받기` 가 금빛으로 켜집니다.
 *
 * v1.0.17 (이슈 #11-b): 화면 아래 로그 창과 겹치지 않도록 받은 [modifier] 의 높이 안에만 그리고,
 * 높이가 모자라면 카드 안에서 잘립니다(글자가 다른 칸 위로 올라가지 않음).
 */
@Composable
fun QuestBanner(
    state: GameState,
    onClaim: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val quest = state.questLog.current
    val narrow = LocalConfiguration.current.screenWidthDp < 720
    Column(
        modifier
            .padding(top = if (compact) 3.dp else 5.dp)
            .width(if (narrow) 212.dp else 236.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xB3120F0B))
            .border(1.dp, Color(0x55E8C97A), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = if (compact) 4.dp else 5.dp)
            // 높이가 모자라면 카드 안에서만 스크롤됩니다(아래 로그 창과 글자가 겹치지 않음).
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            if (quest == null) "✦ 메인 퀘스트" else "! 메인 퀘스트",
            color = Color(0xFFFFD75E), fontSize = 10.sp, fontWeight = FontWeight.Bold
        )
        if (quest == null) {
            Text("모든 메인 퀘스트를 마쳤습니다", color = HudColors.Text, fontSize = 10.sp)
            return@Column
        }
        Text(quest.title, color = HudColors.Text, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(
            "- ${quest.summary} (${quest.progressText(state.questLog.progress)})",
            color = if (state.questLog.claimable) Color(0xFF9BE08A) else HudColors.Muted,
            fontSize = 9.sp,
            maxLines = 1
        )
        Spacer(Modifier.height(3.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xCC1A1712))
        ) {
            Box(
                Modifier
                    .fillMaxWidth((state.questLog.progress.toFloat() / quest.goal.coerceAtLeast(1)).coerceIn(0f, 1f))
                    .height(5.dp)
                    .background(Brush.horizontalGradient(listOf(Color(0xFF7FCB6A), Color(0xFFD6F08A))))
            )
        }
        if (state.questLog.claimable) {
            Spacer(Modifier.height(4.dp))
            GameButton(
                label = "보상 받기 · ${quest.rewardText()}",
                onClick = onClaim,
                accent = Color(0xFFFFD75E),
                filled = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * 우측 상단: 아데나 + 소리·진동 + 상점·가방·강화·퀘스트·설정 아이콘 줄 + 미니맵.
 */
@Composable
fun MenuBar(
    state: GameState,
    assets: GameAssets,
    soundOn: Boolean,
    hapticsOn: Boolean,
    onToggleSound: () -> Unit,
    onToggleHaptic: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenEnhance: () -> Unit,
    onOpenQuest: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenSkills: () -> Unit,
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
            Spacer(Modifier.width(4.dp))
            ToggleChip(if (soundOn) "♪" else "♪×", soundOn, onToggleSound)
            Spacer(Modifier.width(3.dp))
            ToggleChip("진동", hapticsOn, onToggleHaptic)
            Spacer(Modifier.width(4.dp))
            GameButton("나가기", onExit, accent = HudColors.Muted)
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            HudIconButton(assets, AssetMap.SHOP, "상점", onOpenShop)
            HudIconButton(assets, AssetMap.BAG, "가방", onOpenInventory)
            HudIconButton(assets, AssetMap.ENHANCE, "강화", onOpenEnhance)
            HudIconButton(assets, AssetMap.QUEST, "퀘스트", onOpenQuest)
            HudIconButton(assets, AssetMap.SKILL, "마법서", onOpenSkills)
            HudIconButton(assets, AssetMap.SETTINGS, "설정", onOpenHelp)
        }
        Spacer(Modifier.height(5.dp))
        MiniMap(state)
    }
}

/** 아이콘 그림 + 아래 이름표로 된 작은 HUD 버튼. */
@Composable
fun HudIconButton(assets: GameAssets, path: String, label: String, onClick: () -> Unit) {
    assets.version.intValue
    val compact = LocalConfiguration.current.screenWidthDp < 720
    val box = if (compact) 34.dp else 40.dp
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(box)
                .clip(RoundedCornerShape(9.dp))
                .background(Color(0xC4120F0B))
                .border(1.dp, HudColors.PanelLine, RoundedCornerShape(9.dp))
                .clickable { onClick() }
                .padding(3.dp),
            contentAlignment = Alignment.Center
        ) {
            AssetPicture(assets, path, Modifier.fillMaxWidth(), label)
        }
        Text(label, color = HudColors.Muted, fontSize = 7.sp, maxLines = 1)
    }
}

/** 에셋 그림 한 장(아직 풀리지 않았으면 빈 자리). */
@Composable
fun AssetPicture(assets: GameAssets, path: String, modifier: Modifier = Modifier, label: String = "") {
    assets.version.intValue
    val image = assets.get(path)
    if (image != null) {
        Image(
            bitmap = image,
            contentDescription = label,
            modifier = modifier,
            contentScale = ContentScale.Fit
        )
    } else {
        Box(modifier)
    }
}

/** 블랙 펄 졸라맨 초상화(직업별 스프라이트 + 금테). */
@Composable
private fun Portrait(job: com.jinisoft.jini.jolraman.engine.Job, assets: GameAssets, box: Dp = 46.dp) {
    assets.version.intValue
    val image = assets.get(AssetMap.hero(job))
    Box(
        Modifier
            .size(box)
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.verticalGradient(
                    listOf(GameColors.job(job).copy(alpha = 0.38f), Color(0xFF0B0B12))
                )
            )
            .border(2.dp, HudColors.Gold.copy(alpha = 0.85f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(2.dp),
                contentScale = ContentScale.Fit
            )
        } else {
            Canvas(Modifier.fillMaxSize()) {
                drawPearlHead(Offset(size.width / 2f, size.height * 0.42f), size.minDimension * 0.30f)
            }
        }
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
    // v1.0.17: `93/133` 같은 숫자가 바 아래로 밀려 잘리지 않도록(이슈 #11-c)
    // 숫자를 넣는 바는 높이를 최소 14dp 로 잡고, 글자는 여백 없는 8sp 로 가운데에 놓습니다.
    val labelled = label.isNotEmpty()
    val barHeight = (if (labelled) maxOf(14f * heightRatio + 5f, 14f) else 14f * heightRatio + 5f).dp
    val labelStyle = TextStyle(
        fontSize = 8.sp,
        lineHeight = 8.sp,
        fontWeight = FontWeight.SemiBold,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )
    Box(
        Modifier
            .fillMaxWidth()
            .height(barHeight)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xCC1A1712))
            .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxWidth(ratio.coerceIn(0f, 1f))
                .height(barHeight)
                .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.98f), color.copy(alpha = 0.60f))))
        )
        // 위쪽 광택
        Box(
            Modifier
                .fillMaxWidth(ratio.coerceIn(0f, 1f))
                .height(barHeight * 0.4f)
                .background(Color(0x33FFFFFF))
        )
        if (labelled) {
            Text(
                text = label,
                color = Color(0xFFF7F2E6),
                style = labelStyle,
                maxLines = 1,
                softWrap = false,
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
        // 제목 + 좌표(시안처럼 미니맵 아래에 현재 위치를 적습니다)
        val title = measurer.measure(
            AnnotatedString(zone.name),
            TextStyle(color = Color(0xFFFFE9B0), fontSize = 8.sp, fontWeight = FontWeight.Bold)
        )
        drawText(title, topLeft = Offset(padX, size.height * 0.045f))
        val coords = measurer.measure(
            AnnotatedString("(${state.px.toInt()}, ${state.py.toInt()})"),
            TextStyle(color = Color(0xFFB8D8FF), fontSize = 7.sp)
        )
        drawText(
            coords,
            topLeft = Offset(size.width - padX - coords.size.width, size.height - coords.size.height - size.height * 0.02f)
        )
    }
}

/** 최근 전투·획득 로그(기본 4줄, 좁은 화면은 2줄). */
@Composable
fun LogStrip(state: GameState, modifier: Modifier = Modifier, lines: Int = 4) {
    val entries = state.log.takeLast(lines)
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
 * 오른쪽 아래: 시안 2·3번의 전투 조작부.
 *
 * 큰 검 공격 버튼(누르고 있는 동안 계속 공격) + 부채꼴 스킬 3개(쿨타임·MP 표시)
 * + 물약 2개(수량 배지) + 자동전투 토글.
 */
@Composable
fun BattleCommand(
    state: GameState,
    assets: GameAssets,
    onAttackPress: () -> Unit,
    onAttackRelease: () -> Unit,
    onSkill: (SkillKind) -> Unit,
    onPotion: (String) -> Unit,
    onToggleAuto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val compact = LocalConfiguration.current.screenWidthDp < 720
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AutoToggle(state.autoHunt, onToggleAuto)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PotionButton(
                    assets = assets,
                    icon = AssetMap.POTION_RED,
                    label = "빨간 물약",
                    count = state.inventory.countOf(Items.RED_POTION),
                    onClick = { onPotion(Items.RED_POTION) }
                )
                PotionButton(
                    assets = assets,
                    icon = AssetMap.POTION_BLUE,
                    label = "파란 물약",
                    count = state.inventory.countOf(Items.GREEN_POTION),
                    onClick = { onPotion(Items.GREEN_POTION) }
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Box(Modifier.size(if (compact) 178.dp else 200.dp)) {
            SkillButton(
                state = state,
                assets = assets,
                kind = SkillKind.POWER_SLASH,
                size = if (compact) 50.dp else 54.dp,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = 4.dp),
                onClick = { onSkill(SkillKind.POWER_SLASH) }
            )
            SkillButton(
                state = state,
                assets = assets,
                kind = SkillKind.ICE_SPEAR,
                size = if (compact) 50.dp else 54.dp,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = (-54).dp, y = 40.dp),
                onClick = { onSkill(SkillKind.ICE_SPEAR) }
            )
            SkillButton(
                state = state,
                assets = assets,
                kind = SkillKind.HEALING,
                size = if (compact) 50.dp else 54.dp,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = (-102).dp, y = 88.dp),
                onClick = { onSkill(SkillKind.HEALING) }
            )
            // 큰 검 공격 버튼
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(if (compact) 88.dp else 98.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFFE8C97A), Color(0xCC8A5A1A), Color(0xCC120F0B))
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
                    },
                contentAlignment = Alignment.Center
            ) {
                AssetPicture(assets, AssetMap.ATTACK, Modifier.fillMaxSize().padding(10.dp), "공격")
                Text(
                    "공격",
                    color = HudColors.Text,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp)
                )
            }
        }
    }
}

/** 스킬 버튼: 아이콘 + 쿨타임 어두운 부채꼴 + 남은 초 + MP 소모량. */
@Composable
private fun SkillButton(
    state: GameState,
    assets: GameAssets,
    kind: SkillKind,
    size: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val remaining = state.skillRemaining(kind)
    val ratio = state.skillRatio(kind)
    val unlocked = Skills.unlocked(kind, state.player.level, state.learned)
    val enoughMp = state.player.mp >= kind.mpCost
    val ready = remaining <= 0L && enoughMp && unlocked
    Box(modifier.size(size)) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xCC2A1B3E), Color(0xDD0B0B12))))
                .border(
                    1.5.dp,
                    when {
                        !unlocked -> Color(0x556A6A8A)
                        ready -> Color(0xFFB48CFF)
                        else -> Color(0x666A6A8A)
                    },
                    CircleShape
                )
                .clickable { onClick() }
                .padding(5.dp)
        ) {
            AssetPicture(assets, kind.icon, Modifier.fillMaxSize(), kind.korean)
        }
        if (ratio > 0f) {
            Canvas(Modifier.fillMaxSize()) {
                drawArc(
                    color = Color(0xB3000000),
                    startAngle = -90f,
                    sweepAngle = 360f * ratio,
                    useCenter = true
                )
            }
            Text(
                "${((remaining + 999) / 1000)}",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        if (!unlocked) {
            Text(
                if (kind.bookOnly) "책" else "Lv.${kind.minLevel}",
                color = HudColors.Muted,
                fontSize = 9.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Text(
            "MP${kind.mpCost}",
            color = if (enoughMp) Color(0xFF9FC4FF) else Color(0xFFFF9A8A),
            fontSize = 7.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = 3.dp)
                .background(Color(0xCC0B0B12), RoundedCornerShape(4.dp))
                .padding(horizontal = 3.dp)
        )
    }
}

/** 물약 버튼(빨강 HP / 초록 버프) — 남은 수량 배지. */
@Composable
private fun PotionButton(
    assets: GameAssets,
    icon: String,
    label: String,
    count: Int,
    onClick: () -> Unit
) {
    Box(Modifier.size(46.dp)) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Color(0xC4120F0B))
                .border(1.5.dp, if (count > 0) Color(0xFFE8C97A) else Color(0x556A6A8A), CircleShape)
                .clickable(enabled = count > 0) { onClick() }
                .padding(5.dp)
        ) {
            AssetPicture(assets, icon, Modifier.fillMaxSize(), label)
        }
        Text(
            "$count",
            color = HudColors.Gold,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .background(Color(0xDD0B0B09), RoundedCornerShape(6.dp))
                .padding(horizontal = 3.dp)
        )
    }
}

/** 자동전투 토글(오른쪽 아래 `자동 전투`). */
@Composable
private fun AutoToggle(on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (on) Color(0xCC1B3A1B) else Color(0xCC120F0B))
            .border(1.dp, if (on) Color(0xFF7FCB6A) else Color(0x556A6A8A), RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            if (on) "자동 ON" else "자동 OFF",
            color = if (on) Color(0xFFB8F0A8) else HudColors.Muted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** 가까이 있는 NPC 와 이야기하는 버튼. */
@Composable
fun NpcPrompt(state: GameState, onClick: (NpcAction) -> Unit, modifier: Modifier = Modifier) {
    val npc = state.npcNear() ?: return
    val action = when (npc.role) {
        com.jinisoft.jini.jolraman.engine.NpcRole.TELEPORTER -> NpcAction.Teleport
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

enum class NpcAction { Shop, Warehouse, Enhance, Teleport }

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
