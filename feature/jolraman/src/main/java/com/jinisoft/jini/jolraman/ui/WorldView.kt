package com.jinisoft.jini.jolraman.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import com.jinisoft.jini.jolraman.engine.EffectKind
import com.jinisoft.jini.jolraman.engine.EnhanceLook
import com.jinisoft.jini.jolraman.engine.GameState
import com.jinisoft.jini.jolraman.engine.MonsterKind
import com.jinisoft.jini.jolraman.engine.MonsterMode
import com.jinisoft.jini.jolraman.engine.Terrain
import com.jinisoft.jini.jolraman.engine.Zone
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val VIEW_TILES_X = 15f
private const val Y_SQUASH = 0.78f

@Composable
fun WorldView(state: GameState, frame: androidx.compose.runtime.State<Int>, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier) {
        // frame 값은 그리기 단계에서만 읽습니다(구성 전체를 다시 만들지 않게).
        val revision = frame.value
        drawWorld(state, revision, textMeasurer)
    }
}

private fun DrawScope.drawWorld(state: GameState, revision: Int, textMeasurer: TextMeasurer) {
    val zone = state.zone
    val tile = size.width / VIEW_TILES_X
    val centerX = size.width / 2f
    val centerY = size.height * 0.48f

    val camX = state.px
    val camY = state.py

    fun sx(wx: Double): Float = centerX + ((wx - camX).toFloat()) * tile
    fun sy(wy: Double): Float = centerY + ((wy - camY).toFloat()) * tile * Y_SQUASH

    // 화면에 걸치는 타일 범위
    val halfW = VIEW_TILES_X / 2f + 2f
    val halfH = size.height / (tile * Y_SQUASH) / 2f + 2f
    val startX = floor(camX - halfW).toInt()
    val endX = floor(camX + halfW).toInt()
    val startY = floor(camY - halfH).toInt()
    val endY = floor(camY + halfH).toInt()

    // 바탕(존 바깥)
    drawRect(if (zone.dark) Color(0xFF07070A) else Color(0xFF1E2A1C))

    for (ty in startY..endY) {
        for (tx in startX..endX) {
            drawTile(zone, tx, ty, sx(tx + 0.5), sy(ty + 0.5), tile, state.elapsedMs)
        }
    }

    // 포탈
    for (portal in zone.portals) {
        val px = sx(portal.x)
        val py = sy(portal.y)
        val pulse = (sin(state.elapsedMs / 380.0 + portal.x).toFloat() * 0.5f + 0.5f)
        drawOval(
            color = Color(0xFF7FB4FF).copy(alpha = 0.25f + pulse * 0.25f),
            topLeft = Offset(px - tile * 0.6f, py - tile * 0.28f),
            size = Size(tile * 1.2f, tile * 0.55f)
        )
        drawOval(
            color = Color(0xFFBBD8FF).copy(alpha = 0.7f),
            topLeft = Offset(px - tile * 0.45f, py - tile * 0.2f),
            size = Size(tile * 0.9f, tile * 0.4f),
            style = Stroke(tile * 0.045f)
        )
        drawTextLabel(
            textMeasurer, portal.label, px, py - tile * 0.45f, tile * 0.15f,
            Color(0xFFCFE2FF), center = true
        )
    }

    // 그리는 순서: 월드 y 값이 큰(아래) 것부터 위로 그려 겹침을 맞춥니다.
    data class Sprite(val y: Double, val paint: DrawScope.() -> Unit)

    val sprites = ArrayList<Sprite>()

    for (npc in zone.npcs) {
        sprites.add(Sprite(npc.y) {
            val x = sx(npc.x)
            val y = sy(npc.y)
            drawNpc(npc.role, x, y, tile * 0.9f, state.elapsedMs / 420f)
            drawTextLabel(textMeasurer, npc.name, x, y - tile * 1.35f, tile * 0.15f, Color(0xFFFFE9B0), center = true)
            drawTextLabel(textMeasurer, npc.role.korean, x, y - tile * 1.13f, tile * 0.13f, Color(0xFFCDBEA0), center = true)
        })
    }

    for (monster in state.monsters) {
        if (!monster.alive && monster.dyingMs <= 0) continue
        sprites.add(Sprite(monster.y) {
            val x = sx(monster.x)
            val y = sy(monster.y)
            val sizePx = tile * monster.def.size
            val phase = (state.elapsedMs / 260.0 + monster.uid).toFloat()
            val attacking = monster.mode == MonsterMode.ATTACK &&
                    monster.attackCooldownMs > monster.def.attackIntervalMs * 0.6
            if (monster.alive) {
                drawMonster(monster.def.kind, x, y, sizePx, phase, monster.hitFlashMs > 0, attacking)
                // 머리 위 이름·HP
                val headY = y - sizePx * 1.15f
                drawTextLabel(
                    textMeasurer, monster.name, x, headY - tile * 0.26f, tile * 0.135f,
                    if (monster.def.boss) Color(0xFFFFB0A0) else Color(0xFFE9E2D4), center = true
                )
                val barW = if (monster.def.boss) tile * 1.5f else tile * 0.72f
                drawBar(x - barW / 2, headY - tile * 0.16f, barW, tile * 0.09f,
                    monster.hp.toFloat() / monster.def.maxHp, Color(0xFFD24B3E), Color(0xFF2A1410))
            } else {
                // 죽는 동안 쓰러지는 모습
                drawMonster(monster.def.kind, x, y + tile * 0.1f, sizePx * 0.9f, phase, false, false)
                drawCircle(Color(0x66FFFFFF), sizePx * 0.25f, Offset(x, y - sizePx * 0.2f))
            }
        })
    }

    for (item in state.ground) {
        sprites.add(Sprite(item.y) {
            val x = sx(item.x)
            val y = sy(item.y)
            val pulse = (sin(state.elapsedMs / 300.0 + item.x).toFloat() * 0.5f + 0.5f)
            drawCircle(Color(0xFFFFFFAA).copy(alpha = 0.18f + pulse * 0.18f), tile * 0.22f, Offset(x, y - tile * 0.1f))
            drawRect(Color(0xFFE7C44A), Offset(x - tile * 0.06f, y - tile * 0.22f), Size(tile * 0.12f, tile * 0.16f))
            drawTextLabel(textMeasurer, item.def.name, x, y - tile * 0.42f, tile * 0.12f, Color(0xFFFFE9A8), center = true)
        })
    }

    val player = state.player
    sprites.add(Sprite(state.py) {
        val x = sx(state.px)
        val y = sy(state.py)
        val job = player.job
        val height = tile * 1.32f
        val interval = job.attackIntervalMs.toFloat()
        val attack = (1f - state.attackCooldownMs / interval).coerceIn(0f, 1f)
        val swingActive = state.attackCooldownMs > interval * 0.55f
        val phase = if (state.moving) (state.elapsedMs / 120.0).toFloat() else (state.elapsedMs / 700.0).toFloat()
        if (state.dead) {
            drawOval(Color(0x88000000), Offset(x - tile * 0.4f, y - tile * 0.12f), Size(tile * 0.8f, tile * 0.2f))
            drawTextLabel(textMeasurer, "쓰러짐", x, y - tile * 0.5f, tile * 0.18f, Color(0xFFFF9A8A), center = true)
        } else {
            if (state.hasteActive()) {
                drawCircle(Color(0xFF7FE07F).copy(alpha = 0.14f), tile * 0.55f, Offset(x, y - tile * 0.5f))
            }
            drawStickman(
                job = job,
                cx = x,
                groundY = y,
                height = height,
                phase = phase,
                moving = state.moving,
                attack = if (swingActive) attack else 0f,
                hitFlash = state.hitFlashMs > 0,
                facingLeft = state.facingX < -0.05,
                weaponLevel = state.weaponEnchantLevel(),
                armorLevel = state.armorEnchantLevel(),
                timeMs = state.elapsedMs
            )
            if (swingActive) {
                val look = EnhanceLook.weapon(state.weaponEnchantLevel())
                val slashColor = if (look.rainbow) {
                    Color.hsv(((state.elapsedMs / 18) % 360).toFloat(), 0.62f, 1f)
                } else if (look.level > 0) {
                    Color(look.edgeArgb)
                } else {
                    GameColors.job(job)
                }
                drawSlash(
                    x + if (state.facingX < 0) -tile * 0.25f else tile * 0.25f,
                    y - height * 0.55f,
                    tile * (0.40f + 0.012f * look.level),
                    if (state.facingX < 0) 160f else -20f,
                    slashColor.copy(alpha = 0.55f),
                    widthScale = look.slashWidthScale,
                    arcs = look.slashArcs,
                    edge = if (look.level >= 5) Color(look.bladeArgb).copy(alpha = 0.9f) else null
                )
            }
            // 닉네임 + 성향 점
            val nameY = y - height - tile * 0.30f
            val nameColor = GameColors.tendency(state.tendency())
            val label = "${player.name} (${player.level})"
            drawTextLabel(textMeasurer, label, x, nameY, tile * 0.155f, nameColor, center = true, bold = true)
            drawTendencyDot(x - tile * 0.62f, nameY + tile * 0.06f, tile * 0.045f, nameColor)
            drawBar(x - tile * 0.45f, nameY + tile * 0.14f, tile * 0.9f, tile * 0.075f,
                player.hpRatio(), GameColors.HpGreen, Color(0xFF1B1B14))
        }
    })

    for (sprite in sprites.sortedBy { it.y }) {
        sprite.paint(this)
    }

    // 피해 숫자·획득 문구
    for (effect in state.effects) {
        val x = sx(effect.x)
        val y = sy(effect.y) - tile * 0.2f
        val ageRatio = effect.ageMs.toFloat() / effect.lifeMs
        val alpha = (1f - ageRatio).coerceIn(0f, 1f)
        val (color, fontSize) = when (effect.kind) {
            EffectKind.DAMAGE -> Color(0xFFFFD2C8) to 0.16f
            EffectKind.CRIT -> Color(0xFFFF7B5A) to 0.21f
            EffectKind.MISS -> Color(0xFFC9C9C9) to 0.14f
            EffectKind.HEAL -> GameColors.Heal to 0.16f
            EffectKind.MANA -> GameColors.MpBlue to 0.16f
            EffectKind.LOOT -> Color(0xFFFFE9A8) to 0.13f
            EffectKind.LEVEL -> Color(0xFFFFD75E) to 0.22f
            EffectKind.SKILL -> Color(0xFFFFB066) to 0.20f
        }
        drawTextLabel(textMeasurer, effect.text, x, y, tile * fontSize, color.copy(alpha = alpha), center = true, bold = true)
    }

    // 던전·밤의 어둠
    if (zone.dark) {
        drawRect(
            Brush.radialGradient(
                colors = listOf(Color(0x00000000), Color(0xCC05050A)),
                center = Offset(centerX, centerY),
                radius = tile * 6.5f
            )
        )
    }

    // 존 이름
    drawTextLabel(textMeasurer, zone.name, centerX, tile * 0.55f, tile * 0.17f, Color(0xCCFFFFFF), center = true)
    if (revision < 0) drawRect(Color.Transparent)
}

private fun DrawScope.drawTile(zone: Zone, tx: Int, ty: Int, cx: Float, cy: Float, tile: Float, timeMs: Long) {
    val terrain = zone.terrain(tx, ty)
    val w = tile + 1f
    val h = tile * Y_SQUASH + 1f
    val left = cx - w / 2
    val top = cy - h / 2
    val hash = ((tx * 73856093) xor (ty * 19349663)) and 0xFF
    val noise = (hash % 100) / 100f

    when (terrain) {
        Terrain.GRASS -> {
            val color = if (noise < 0.5f) GameColors.Grass else GameColors.GrassDark
            drawRect(color, Offset(left, top), Size(w, h))
            if (noise > 0.86f) {
                drawLine(GameColors.GrassLight, Offset(cx - w * 0.14f, cy), Offset(cx - w * 0.06f, cy - h * 0.22f), tile * 0.03f, StrokeCap.Round)
                drawLine(GameColors.GrassLight, Offset(cx + w * 0.02f, cy), Offset(cx + w * 0.08f, cy - h * 0.2f), tile * 0.03f, StrokeCap.Round)
            }
        }
        Terrain.DIRT -> drawRect(Color(0xFF5E4B34), Offset(left, top), Size(w, h))
        Terrain.PATH -> {
            drawRect(GameColors.Path, Offset(left, top), Size(w, h))
            if (noise > 0.8f) drawCircle(Color(0xFF8D7A56), tile * 0.04f, Offset(cx, cy))
        }
        Terrain.SAND -> drawRect(GameColors.Sand, Offset(left, top), Size(w, h))
        Terrain.BRIDGE -> drawRect(Color(0xFF7A5A3A), Offset(left, top), Size(w, h))
        Terrain.STONE -> drawRect(GameColors.Stone, Offset(left, top), Size(w, h))
        Terrain.DARK_STONE -> {
            drawRect(if (noise < 0.5f) GameColors.DarkStone else Color(0xFF23232C), Offset(left, top), Size(w, h))
            if (noise > 0.9f) drawLine(Color(0xFF3A3A46), Offset(left, cy), Offset(left + w, cy), tile * 0.02f)
        }
        Terrain.WATER -> {
            drawRect(GameColors.Water, Offset(left, top), Size(w, h))
            val shimmer = sin((timeMs / 500.0) + tx * 0.7 + ty * 0.4).toFloat()
            drawLine(
                GameColors.WaterLight.copy(alpha = 0.45f),
                Offset(left + w * 0.15f, cy + shimmer * h * 0.15f),
                Offset(left + w * 0.6f, cy + shimmer * h * 0.15f),
                tile * 0.025f
            )
        }
        Terrain.TREE -> {
            drawRect(GameColors.GrassDark, Offset(left, top), Size(w, h))
            drawTree(cx, cy + h * 0.35f, tile * 1.05f, hash)
        }
        Terrain.ROCK -> {
            drawRect(GameColors.GrassDark, Offset(left, top), Size(w, h))
            drawRock(cx, cy + h * 0.3f, tile * 0.9f)
        }
        Terrain.WALL -> {
            // 벽: 윗면 + 앞면
            drawRect(Color(0xFF15151B), Offset(left, top - h * 0.35f), Size(w, h * 0.75f))
            drawRect(Color(0xFF2E2E38), Offset(left, top - h * 0.45f), Size(w, h * 0.45f))
            drawLine(Color(0xFF3C3C48), Offset(left, top - h * 0.2f), Offset(left + w, top - h * 0.2f), tile * 0.012f)
            if (noise > 0.85f) drawFlame(cx, top - h * 0.1f, tile * 0.6f, timeMs + tx * 500L)
        }
        Terrain.HOUSE -> {
            drawRect(GameColors.HouseWall, Offset(left, top), Size(w, h))
            if (zone.terrain(tx, ty - 1) != Terrain.HOUSE) {
                drawRect(GameColors.HouseRoof, Offset(left, top - h * 0.55f), Size(w, h * 0.6f))
                drawLine(Color(0xFF3A211D), Offset(left, top - h * 0.55f), Offset(left + w, top - h * 0.55f), tile * 0.03f)
            } else {
                drawLine(Color(0xFF6B5843), Offset(left, top), Offset(left + w, top), tile * 0.015f)
            }
            if (noise > 0.82f) {
                drawRect(Color(0xFF2B1D14), Offset(left + w * 0.3f, top + h * 0.15f), Size(w * 0.35f, h * 0.6f))
            }
        }
        Terrain.FOUNTAIN -> {
            drawRect(GameColors.Stone, Offset(left, top), Size(w, h))
            if (zone.terrain(tx - 1, ty - 1) != Terrain.FOUNTAIN) {
                drawFountain(cx + tile * 0.5f, cy + tile * 0.55f, tile * 2.6f, timeMs)
            }
        }
    }
}

private fun DrawScope.drawBar(left: Float, top: Float, width: Float, height: Float, ratio: Float, color: Color, back: Color) {
    drawRect(back.copy(alpha = 0.85f), Offset(left - 1f, top - 1f), Size(width + 2f, height + 2f))
    drawRect(color, Offset(left, top), Size(width * ratio.coerceIn(0f, 1f), height))
}

private fun DrawScope.drawTextLabel(
    measurer: TextMeasurer,
    text: String,
    x: Float,
    y: Float,
    fontSizePx: Float,
    color: Color,
    center: Boolean = false,
    bold: Boolean = false
) {
    val style = TextStyle(
        color = color,
        fontSize = fontSizePx.coerceIn(7f, 60f).toSp(),
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        textAlign = TextAlign.Center
    )
    val layout = measurer.measure(AnnotatedString(text), style, maxLines = 1)
    val left = if (center) x - layout.size.width / 2f else x
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(left, y - layout.size.height / 2f),
        color = color
    )
}

/** 로그 패널에서 쓰는 작은 아이콘 색. */
fun terrainLabel(terrain: Terrain): String = when (terrain) {
    Terrain.GRASS -> "풀"
    Terrain.DIRT -> "흙"
    Terrain.PATH -> "길"
    Terrain.SAND -> "모래"
    Terrain.BRIDGE -> "다리"
    Terrain.STONE -> "돌"
    Terrain.DARK_STONE -> "던전"
    Terrain.WATER -> "물"
    Terrain.TREE -> "나무"
    Terrain.ROCK -> "바위"
    Terrain.WALL -> "벽"
    Terrain.HOUSE -> "집"
    Terrain.FOUNTAIN -> "분수"
}

/** 몬스터 그림 크기 보정(테스트·디버그용). */
fun monsterScale(kind: MonsterKind): Float = when (kind) {
    MonsterKind.DEATH_KNIGHT -> 1.7f
    MonsterKind.WEREWOLF -> 1.15f
    MonsterKind.ORC -> 1.05f
    else -> 1f
}
