package com.jinisoft.jini.jolraman.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.jinisoft.jini.jolraman.engine.DollKind
import com.jinisoft.jini.jolraman.engine.Drops
import com.jinisoft.jini.jolraman.engine.EffectKind
import com.jinisoft.jini.jolraman.engine.EnhanceLook
import com.jinisoft.jini.jolraman.engine.Floating
import com.jinisoft.jini.jolraman.engine.GameState
import com.jinisoft.jini.jolraman.engine.GroundItem
import com.jinisoft.jini.jolraman.engine.ItemCategory
import com.jinisoft.jini.jolraman.engine.Items
import com.jinisoft.jini.jolraman.engine.Job
import com.jinisoft.jini.jolraman.engine.MonsterKind
import com.jinisoft.jini.jolraman.engine.MonsterMode
import com.jinisoft.jini.jolraman.engine.Polymorph
import com.jinisoft.jini.jolraman.engine.Shake
import com.jinisoft.jini.jolraman.engine.Terrain
import com.jinisoft.jini.jolraman.engine.Zone
import com.jinisoft.jini.jolraman.engine.Zones
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

private const val VIEW_TILES_X = 22f
private const val Y_SQUASH = 0.78f

@Composable
fun WorldView(
    state: GameState,
    frame: androidx.compose.runtime.State<Int>,
    assets: GameAssets,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    // 구역에 들어오면 지도 그림을 미리 풀어 둡니다(그 사이에는 도형 바닥이 보입니다).
    LaunchedEffect(state.zoneId) { assets.preloadZone(state.zoneId) }
    Canvas(modifier) {
        // frame 값은 그리기 단계에서만 읽습니다(구성 전체를 다시 만들지 않게).
        frame.value
        drawWorld(state, textMeasurer, assets)
    }
}

private fun DrawScope.drawWorld(state: GameState, textMeasurer: TextMeasurer, assets: GameAssets) {
    val zone = state.zone
    val tile = size.width / VIEW_TILES_X
    // 화면 흔들림: 치명타·강한 피격·강화 순간 카메라가 살짝 떨립니다.
    val shakeX = Shake.offsetX(state.elapsedMs, state.shakeMs, state.shakeTotalMs, state.shakePower)
    val shakeY = Shake.offsetY(state.elapsedMs, state.shakeMs, state.shakeTotalMs, state.shakePower)
    val centerX = size.width / 2f + shakeX * tile * 0.30f
    val centerY = size.height * 0.48f + shakeY * tile * 0.30f

    val camX = state.px
    val camY = state.py
    val timeMs = state.elapsedMs

    fun sx(wx: Double): Float = centerX + ((wx - camX).toFloat()) * tile
    fun sy(wy: Double): Float = centerY + ((wy - camY).toFloat()) * tile * Y_SQUASH

    // 화면에 걸치는 타일 범위(그림이 아직 없을 때 도형으로 그리는 범위)
    val halfW = VIEW_TILES_X / 2f + 2f
    val halfH = size.height / (tile * Y_SQUASH) / 2f + 2f
    val startX = floor(camX - halfW).toInt()
    val endX = floor(camX + halfW).toInt()
    val startY = floor(camY - halfH).toInt()
    val endY = floor(camY + halfH).toInt()

    // 바탕(존 바깥)
    drawRect(if (zone.dark) Color(0xFF07070A) else Color(0xFF1B2A1A))

    // ── 바닥: 고해상도 지도 그림(시안 2·3번 마을/필드/던전)
    val mapImage = AssetMap.map(zone.id)?.let { assets.get(it) }
    if (mapImage != null) {
        val left = sx(0.0)
        val top = sy(0.0)
        val width = zone.width * tile
        val height = zone.height * tile * Y_SQUASH
        drawImage(
            image = mapImage,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(mapImage.width, mapImage.height),
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(width.roundToInt().coerceAtLeast(1), height.roundToInt().coerceAtLeast(1)),
            filterQuality = FilterQuality.Medium
        )
        // 물결은 그림 위에 옅게 흐르게 해 정지 화면처럼 보이지 않게 합니다.
        for (ty in startY..endY) {
            for (tx in startX..endX) {
                if (zone.terrain(tx, ty) != Terrain.WATER) continue
                drawWaterGlint(sx(tx + 0.5), sy(ty + 0.5), tile, timeMs, tx, ty)
            }
        }
        // 지나갈 수 없는 곳(나무·바위·집)은 아주 옅게 눌러 표시합니다.
        for (ty in startY..endY) {
            for (tx in startX..endX) {
                if (zone.terrain(tx, ty).walkable) continue
                drawRect(
                    Color(0x14000000),
                    Offset(sx(tx.toDouble()), sy(ty.toDouble())),
                    Size(tile + 1f, tile * Y_SQUASH + 1f)
                )
            }
        }
    } else {
        for (ty in startY..endY) {
            for (tx in startX..endX) {
                drawTile(zone, tx, ty, sx(tx + 0.5), sy(ty + 0.5), tile, timeMs)
            }
        }
        if (zone.id == Zones.VILLAGE) drawVillageProps({ sx(it) }, { sy(it) }, tile, timeMs)
        if (zone.dark) drawDungeonProps({ sx(it) }, { sy(it) }, tile, timeMs)
    }

    // 포털: 파란 마법 포탈(던전은 보랏빛)
    for (portal in zone.portals) {
        val px = sx(portal.x)
        val py = sy(portal.y)
        drawPortal(px, py, tile, timeMs, zone.dark)
        drawTextLabel(textMeasurer, portal.label, px, py - tile * 0.72f, tile * 0.145f, Color(0xFFCFE2FF), center = true, bold = true)
    }

    // 그리는 순서: 월드 y 값이 큰(아래) 것부터 위로 그려 겹침을 맞춥니다.
    data class Sprite(val y: Double, val paint: DrawScope.() -> Unit)

    val sprites = ArrayList<Sprite>()

    for (npc in zone.npcs) {
        sprites.add(Sprite(npc.y) {
            val x = sx(npc.x)
            val y = sy(npc.y)
            val bob = sin((timeMs / 620.0) + npc.x).toFloat() * tile * 0.018f
            drawOval(
                Brush.radialGradient(
                    listOf(Color(0x55FFE9B0), Color.Transparent),
                    center = Offset(x, y),
                    radius = tile * 0.6f
                ),
                topLeft = Offset(x - tile * 0.6f, y - tile * 0.22f),
                size = Size(tile * 1.2f, tile * 0.44f)
            )
            val image = assets.get(AssetMap.npc(npc.role))
            val drawn = drawAsset(image, x, y - bob, tile * 1.72f)
            if (!drawn) drawNpc(npc.role, x, y, tile * 0.92f, timeMs / 420f)
            drawTextLabel(textMeasurer, npc.name, x, y - tile * 1.86f, tile * 0.14f, Color(0xFFFFE9B0), center = true, bold = true)
            drawTextLabel(textMeasurer, npc.role.korean, x, y - tile * 1.68f, tile * 0.12f, Color(0xFFCDBEA0), center = true)
            // 머리 위 느낌표(퀘스트·상점 표시)
            drawTextLabel(textMeasurer, "!", x, y - tile * 2.12f, tile * 0.24f, Color(0xFFFFD75E), center = true, bold = true)
        })
    }

    for (monster in state.monsters) {
        if (!monster.alive && monster.dyingMs <= 0) continue
        sprites.add(Sprite(monster.y) {
            val x = sx(monster.x + monster.knockX)
            val y = sy(monster.y + monster.knockY * 0.3)
            val bodySize = tile * monster.def.size
            val attacking = monster.mode == MonsterMode.ATTACK &&
                    monster.attackCooldownMs > monster.def.attackIntervalMs * 0.6
            val lunge = if (attacking) 0.1f else 0f
            val drawX = x + if (monster.x > state.px) lunge * tile else -lunge * tile
            if (monster.alive) {
                if (monster.def.boss) {
                    drawRect(
                        Brush.verticalGradient(
                            listOf(Color(0x44A040FF), Color(0x22FF2A2A), Color.Transparent),
                            startY = y - bodySize * 2.6f,
                            endY = y
                        ),
                        topLeft = Offset(x - bodySize * 0.95f, y - bodySize * 2.6f),
                        size = Size(bodySize * 1.9f, bodySize * 2.6f)
                    )
                    drawGroundAoe(x, y, bodySize * 1.15f, ((timeMs % 2400) / 2400f), timeMs)
                }
                drawOval(Color(0x66000000), Offset(x - bodySize * 0.42f, y - tile * 0.06f), Size(bodySize * 0.84f, tile * 0.16f))
                val image = assets.get(AssetMap.mob(monster.def.kind))
                val tint = if (monster.hitFlashMs > 0) Color(0xCCFFFFFF) else null
                val drawn = drawAsset(
                    image = image,
                    cx = drawX,
                    groundY = y,
                    height = bodySize * 1.62f,
                    flipX = monster.x > state.px,
                    alpha = 1f,
                    tint = tint
                )
                if (!drawn) {
                    val phase = (timeMs / 260.0 + monster.uid).toFloat()
                    drawMonster(monster.def.kind, drawX, y, bodySize, phase, monster.hitFlashMs > 0, attacking, timeMs)
                }
                val headY = y - bodySize * 1.62f
                drawTextLabel(
                    textMeasurer, monster.name, x, headY - tile * 0.22f, tile * 0.135f,
                    if (monster.def.boss) Color(0xFFFFB0A0) else Color(0xFFE9E2D4), center = true, bold = true
                )
                val barW = if (monster.def.boss) tile * 1.7f else tile * 0.78f
                drawBar(
                    x - barW / 2, headY - tile * 0.10f, barW, tile * 0.085f,
                    monster.hp.toFloat() / monster.def.maxHp, Color(0xFFD24B3E), Color(0xFF2A1410)
                )
            } else {
                val fade = (monster.dyingMs / 380f).coerceIn(0f, 1f)
                drawAsset(
                    image = assets.get(AssetMap.mob(monster.def.kind)),
                    cx = x,
                    groundY = y + tile * 0.12f,
                    height = bodySize * 1.62f * (0.9f + (1 - fade) * 0.1f),
                    alpha = fade * 0.85f,
                    tint = Color(0x99FFB0A0)
                )
                drawCircle(Color(0x66FFFFFF).copy(alpha = fade), bodySize * 0.22f, Offset(x, y - bodySize * 0.3f))
            }
        })
    }

    for (item in state.ground) {
        sprites.add(Sprite(item.y) {
            drawGroundItem(item, sx(item.x), sy(item.y), tile, timeMs, state.distanceTo(item.x, item.y), textMeasurer)
        })
    }

    // ── 마법인형: 플레이어 뒤를 따라다니는 미니 스프라이트
    val doll = state.doll
    if (doll != null && !state.dead) {
        sprites.add(Sprite(state.dollY) {
            val x = sx(state.dollX)
            val y = sy(state.dollY)
            val size = tile * (if (doll == DollKind.DEATH_KNIGHT) 1.0f else 0.72f)
            val bob = sin((timeMs / 480.0) + 1.3).toFloat() * tile * 0.03f
            // 인형을 감싸는 보랏빛/푸른 기운
            drawOval(
                Brush.radialGradient(
                    listOf(Color(0x668FE8FF), Color.Transparent),
                    center = Offset(x, y),
                    radius = size * 0.9f
                ),
                topLeft = Offset(x - size * 0.9f, y - size * 0.3f),
                size = Size(size * 1.8f, size * 0.6f)
            )
            drawOval(Color(0x55000000), Offset(x - size * 0.3f, y - tile * 0.04f), Size(size * 0.6f, tile * 0.10f))
            val shown = drawAsset(
                image = assets.get(AssetMap.mob(doll.monster)),
                cx = x,
                groundY = y - bob,
                height = size * 1.25f,
                flipX = state.facingX < -0.05,
                alpha = 0.95f
            )
            if (!shown) {
                drawMonster(doll.monster, x, y - bob, size, (timeMs / 320.0).toFloat(), false, false, timeMs)
            }
            drawTextLabel(textMeasurer, doll.korean, x, y - size * 1.45f, tile * 0.11f, Color(0xFF9FE0FF), center = true, bold = true)
        })
    }

    val player = state.player
    sprites.add(Sprite(state.py) {
        val x = sx(state.px)
        val y = sy(state.py)
        val job = player.job
        val height = tile * 1.95f
        val poly = state.activePoly()
        val interval = job.attackIntervalMs.toFloat()
        val attack = (1f - state.attackCooldownMs / interval).coerceIn(0f, 1f)
        val swingActive = state.attackCooldownMs > interval * 0.55f
        val facingLeft = state.facingX < -0.05
        val phase = if (state.moving) (timeMs / 120.0).toFloat() else (timeMs / 700.0).toFloat()
        val bob = if (state.moving) abs(sin(timeMs / 115.0)).toFloat() * tile * 0.055f else sin(timeMs / 700.0).toFloat() * tile * 0.012f
        if (state.dead) {
            drawOval(Color(0x88000000), Offset(x - tile * 0.4f, y - tile * 0.12f), Size(tile * 0.8f, tile * 0.2f))
            drawAsset(assets.get(AssetMap.hero(job)), x, y, height * 0.7f, flipX = false, alpha = 0.5f, tint = Color(0x88FF8A7A))
            drawTextLabel(textMeasurer, "쓰러짐", x, y - tile * 0.5f, tile * 0.18f, Color(0xFFFF9A8A), center = true, bold = true)
        } else {
            if (poly != null) {
                // 변신: 몬스터 몸에서 뿜어지는 황금·홍색 오라
                drawPolyAura(x, y, tile, timeMs, Polymorph.auraArgb(poly))
            } else if (state.hasteActive()) {
                for (i in 1..3) {
                    val trailX = x - state.facingX.toFloat() * tile * 0.24f * i
                    drawAsset(assets.get(AssetMap.hero(job)), trailX, y - bob, height, flipX = facingLeft, alpha = 0.18f)
                }
            }
            // 발밑 회전 마법진(시안의 캐릭터 발밑 빛)
            val enhanceTier = maxOf(state.weaponEnchantLevel(), state.armorEnchantLevel())
            drawMagicCircle(
                cx = x,
                groundY = y,
                radius = tile * 0.72f,
                color = when {
                    enhanceTier >= 9 -> Color(0xFFFF7A2A)
                    enhanceTier >= 7 -> Color(0xFFFFD75E)
                    enhanceTier >= 5 -> Color(0xFFBFE9FF)
                    else -> Color(0x99BFE9FF)
                },
                timeMs = timeMs,
                tier = (enhanceTier / 3).coerceIn(0, 4)
            )
            drawOval(Color(0x66000000), Offset(x - tile * 0.34f, y - tile * 0.07f), Size(tile * 0.68f, tile * 0.16f))
            // 강화 날개(+5 은빛 / +7 금빛 / +9 불꽃) — 변신 중에는 날개 대신 오라가 납니다.
            if (poly == null) AssetMap.wings(enhanceTier)?.let { path ->
                val wingImage = assets.get(path)
                val pulse = 1f + sin(timeMs / 420.0).toFloat() * 0.02f
                drawAsset(
                    image = wingImage,
                    cx = x,
                    groundY = y - height * 0.52f,
                    height = height * 0.72f * pulse,
                    flipX = facingLeft,
                    alpha = 0.95f
                )
            }
            val lunge = if (swingActive) state.facingX.toFloat() * tile * 0.08f else 0f
            val heroImage = if (poly != null) assets.get(AssetMap.mob(poly)) else assets.get(AssetMap.hero(job))
            val drawn = drawAsset(
                image = heroImage,
                cx = x + lunge,
                groundY = y - bob,
                height = if (poly != null) height * 0.86f else height,
                flipX = facingLeft,
                tint = if (state.hitFlashMs > 0) Color(0xBBFFFFFF) else null
            )
            if (!drawn) {
                if (poly != null) {
                    drawMonster(
                        kind = poly,
                        cx = x + lunge,
                        groundY = y - bob,
                        size = tile * 1.35f,
                        phase = (timeMs / 240.0).toFloat(),
                        hitFlash = state.hitFlashMs > 0,
                        attacking = swingActive,
                        timeMs = timeMs
                    )
                } else {
                    drawStickman(
                        job = job, cx = x + lunge, groundY = y - bob, height = tile * 1.34f,
                        phase = phase, moving = state.moving, attack = if (swingActive) attack else 0f,
                        hitFlash = state.hitFlashMs > 0, facingLeft = facingLeft,
                        weaponLevel = state.weaponEnchantLevel(), armorLevel = state.armorEnchantLevel(), timeMs = timeMs
                    )
                }
            }
            if (swingActive) {
                val look = EnhanceLook.weapon(state.weaponEnchantLevel())
                val slashColor = if (look.rainbow) {
                    Color.hsv(((timeMs / 18) % 360).toFloat(), 0.62f, 1f)
                } else if (look.level > 0) {
                    Color(look.edgeArgb)
                } else {
                    when (job) {
                        Job.ELF -> Color(0xFF8FE8FF)
                        Job.WIZARD -> Color(0xFFB48CFF)
                        else -> Color(0xFFFF8A5A)
                    }
                }
                drawSlash(
                    x + if (facingLeft) -tile * 0.25f else tile * 0.25f,
                    y - height * 0.55f,
                    tile * (0.46f + 0.014f * look.level),
                    if (facingLeft) 160f else -20f,
                    slashColor.copy(alpha = 0.85f),
                    widthScale = look.slashWidthScale,
                    arcs = look.slashArcs,
                    edge = if (look.level >= 5) Color(look.bladeArgb).copy(alpha = 0.95f) else null
                )
            }
            // 닉네임 + 성향 점
            val nameY = y - height - tile * 0.16f
            val nameColor = GameColors.tendency(state.tendency())
            val label = "${player.name} Lv.${player.level}"
            drawTextLabel(textMeasurer, label, x, nameY, tile * 0.155f, nameColor, center = true, bold = true)
            drawTendencyDot(x - tile * 0.70f, nameY + tile * 0.06f, tile * 0.045f, nameColor)
            drawBar(x - tile * 0.45f, nameY + tile * 0.12f, tile * 0.9f, tile * 0.075f,
                player.hpRatio(), GameColors.HpGreen, Color(0xFF1B1B14))
        }
    })

    for (sprite in sprites.sortedBy { it.y }) {
        sprite.paint(this)
    }

    // 레벨업: 캐릭터 위로 솟는 푸른 빛기둥 + 상승 파티클
    if (state.levelFlashMs > 0 && !state.dead) {
        val px = sx(state.px)
        val py = sy(state.py)
        val ratio = (state.levelFlashMs / 1600f).coerceIn(0f, 1f)
        drawLevelUpPillar(px, py, tile, ratio, timeMs)
    }

    // 타격 스파크·방어막·광역 마법진 (글자보다 먼저)
    for (effect in state.effects) {
        val x = sx(effect.x)
        val y = sy(effect.y)
        when (effect.kind) {
            EffectKind.SPARK -> drawSparkBurst(x, y, tile * 0.55f, effect.ageMs.toFloat() / effect.lifeMs, timeMs)
            EffectKind.SHIELD -> drawHexShield(x, y, tile * 0.72f, Floating.alpha(effect), timeMs)
            EffectKind.AOE -> drawGroundAoe(x, y, tile * 1.35f, effect.ageMs.toFloat() / effect.lifeMs, timeMs)
            EffectKind.HEAL_CIRCLE -> drawHealCircle(x, y, tile * 1.1f, effect.ageMs.toFloat() / effect.lifeMs, timeMs)
            EffectKind.ICE -> drawIceBurst(x, y, tile * 0.6f, effect.ageMs.toFloat() / effect.lifeMs, effect.x.toFloat())
            EffectKind.LIGHTNING -> drawLightningBolt(x, y, tile, effect.ageMs.toFloat() / effect.lifeMs, effect.x.toFloat())
            EffectKind.SKILL -> drawCircle(
                Color(0xFFFFB066).copy(alpha = Floating.alpha(effect) * 0.7f),
                tile * 0.12f,
                Offset(x, y)
            )
            EffectKind.CRESCENT -> drawCrescent(x, y, tile * 1.05f, effect.ageMs.toFloat() / effect.lifeMs)
            EffectKind.ICE_LANCE -> drawIceLance(x, y, tile * 0.9f, effect.ageMs.toFloat() / effect.lifeMs)
            else -> Unit
        }
    }

    // 피해 숫자·획득 문구
    for (effect in state.effects) {
        if (effect.kind == EffectKind.SPARK || effect.kind == EffectKind.SHIELD || effect.kind == EffectKind.AOE ||
            effect.kind == EffectKind.HEAL_CIRCLE || effect.kind == EffectKind.ICE || effect.kind == EffectKind.LIGHTNING ||
            effect.kind == EffectKind.CRESCENT || effect.kind == EffectKind.ICE_LANCE
        ) continue
        val x = sx(effect.x)
        val y = sy(effect.y) - tile * 0.2f
        val alpha = Floating.alpha(effect)
        val scale = Floating.popScale(effect)
        val (color, fontSize) = when (effect.kind) {
            EffectKind.DAMAGE -> Color(0xFFFFD2C8) to 0.17f
            EffectKind.CRIT -> Color(0xFFFF7B5A) to 0.24f
            EffectKind.MISS -> Color(0xFFC9C9C9) to 0.14f
            EffectKind.HEAL -> GameColors.Heal to 0.18f
            EffectKind.MANA -> GameColors.MpBlue to 0.16f
            EffectKind.LOOT -> Color(0xFFFFE9A8) to 0.13f
            EffectKind.LEVEL -> Color(0xFFFFD75E) to 0.24f
            EffectKind.SKILL -> Color(0xFFFFB066) to 0.20f
            EffectKind.SPARK, EffectKind.SHIELD, EffectKind.AOE, EffectKind.HEAL_CIRCLE,
            EffectKind.ICE, EffectKind.LIGHTNING, EffectKind.CRESCENT, EffectKind.ICE_LANCE, EffectKind.SUMMON -> Color.Transparent to 0.1f
        }
        val text = effect.text
        if (text.isNotEmpty()) {
            if (effect.kind == EffectKind.CRIT) {
                for (dx in intArrayOf(-2, 2)) {
                    for (dy in intArrayOf(-2, 2)) {
                        drawTextLabel(
                            textMeasurer, text, x + dx, y + dy, tile * fontSize * scale,
                            Color(0xAA4A0E06).copy(alpha = alpha), center = true, bold = true
                        )
                    }
                }
            } else if (effect.kind == EffectKind.LEVEL) {
                drawTextLabel(textMeasurer, text, x, y, tile * fontSize * scale, color.copy(alpha = alpha * 0.4f), center = true, bold = true)
            }
            drawTextLabel(textMeasurer, text, x, y, tile * fontSize * scale, color.copy(alpha = alpha), center = true, bold = true)
        }
    }

    // 던전: 플레이어 주변 횃불 빛 + 가장자리 어둠
    if (zone.dark) {
        val px = sx(state.px)
        val py = sy(state.py)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x33FFB86B), Color(0x12FF8A3C), Color.Transparent),
                center = Offset(px, py - tile * 0.4f),
                radius = tile * 4.2f
            ),
            radius = tile * 4.2f,
            center = Offset(px, py - tile * 0.4f)
        )
        drawRect(
            Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.50f to Color(0x22000000),
                    1.0f to Color(0xE605050A)
                ),
                center = Offset(px, py),
                radius = size.maxDimension * 0.72f
            )
        )
    }

    // 존 이름
    drawTextLabel(textMeasurer, zone.name, centerX, tile * 0.55f, tile * 0.17f, Color(0xCCFFFFFF), center = true, bold = true)
}

/** 파워 슬래시의 붉은 초승달 검기. */
private fun DrawScope.drawCrescent(x: Float, y: Float, radius: Float, progress: Float) {
    val fade = (1f - progress).coerceIn(0f, 1f)
    if (fade <= 0f) return
    val grow = 0.85f + progress * 0.55f
    drawSlash(
        x, y, radius * grow, -28f,
        Color(0xFFFF5A2A).copy(alpha = fade * 0.9f),
        widthScale = 1.15f,
        arcs = 2,
        edge = Color(0xFFFFE0A0).copy(alpha = fade)
    )
    drawCircle(Color(0x88FFB066).copy(alpha = fade * 0.5f), radius * 0.25f * grow, Offset(x, y))
}

/** 변신 중인 캐릭터를 감싸는 오라(황금·홍색)와 떠오르는 입자. */
private fun DrawScope.drawPolyAura(x: Float, y: Float, tile: Float, timeMs: Long, argb: Long) {
    val base = Color(argb)
    val pulse = sin(timeMs / 260.0).toFloat() * 0.5f + 0.5f
    drawOval(
        Brush.radialGradient(
            listOf(base.copy(alpha = 0.42f * (0.6f + pulse * 0.4f)), Color.Transparent),
            center = Offset(x, y - tile * 0.25f),
            radius = tile * 1.2f
        ),
        topLeft = Offset(x - tile * 1.2f, y - tile * 1.2f),
        size = Size(tile * 2.4f, tile * 1.5f)
    )
    drawOval(
        base.copy(alpha = 0.65f),
        topLeft = Offset(x - tile * 0.62f, y - tile * 0.24f),
        size = Size(tile * 1.24f, tile * 0.48f),
        style = Stroke(tile * 0.035f)
    )
    // 위로 솟는 불티
    for (i in 0 until 7) {
        val t = (((timeMs / 900.0) + i * 0.17) % 1.0).toFloat()
        drawCircle(
            base.copy(alpha = (1f - t) * 0.8f),
            tile * (0.022f + 0.015f * (i % 3)),
            Offset(
                x + sin(i * 2.1 + timeMs / 500.0).toFloat() * tile * 0.45f,
                y - tile * (0.2f + t * 1.9f)
            )
        )
    }
}

/** 아이스 스피어: 푸른 얼음 창이 박히는 모양. */
private fun DrawScope.drawIceLance(x: Float, y: Float, radius: Float, progress: Float) {
    val fade = (1f - progress).coerceIn(0f, 1f)
    if (fade <= 0f) return
    val len = radius * (0.6f + progress * 0.8f)
    for (i in -1..1) {
        val angle = (-0.35f + i * 0.35f).toDouble()
        val tip = Offset(x + cos(angle).toFloat() * len, y + sin(angle).toFloat() * len * 0.7f)
        val left = Offset(x + cos(angle + 0.22).toFloat() * len * 0.25f, y + sin(angle + 0.22).toFloat() * len * 0.25f)
        val right = Offset(x + cos(angle - 0.22).toFloat() * len * 0.25f, y + sin(angle - 0.22).toFloat() * len * 0.25f)
        val shard = Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(left.x, left.y)
            lineTo(right.x, right.y)
            close()
        }
        drawPath(shard, Color(0xCCBFF6FF).copy(alpha = fade))
        drawPath(shard, Color(0x99FFFFFF).copy(alpha = fade), style = Stroke(radius * 0.02f))
    }
    drawCircle(Color(0x66CFEFFF).copy(alpha = fade * 0.7f), len * 0.35f, Offset(x, y), style = Stroke(radius * 0.03f))
}

/** 지도 그림 위에 흐르는 물결(정지 화면처럼 보이지 않게). */
private fun DrawScope.drawWaterGlint(cx: Float, cy: Float, tile: Float, timeMs: Long, tx: Int, ty: Int) {
    val t = timeMs / 900.0 + tx * 0.8 + ty * 0.5
    val shimmer = sin(t).toFloat()
    drawLine(
        Color(0x66CFEFFF).copy(alpha = 0.18f + 0.12f * (shimmer * 0.5f + 0.5f)),
        Offset(cx - tile * 0.28f, cy + shimmer * tile * 0.05f),
        Offset(cx + tile * 0.28f, cy + shimmer * tile * 0.05f),
        tile * 0.03f,
        StrokeCap.Round
    )
}

// ------------------------------------------------------------------ 타일

private fun DrawScope.drawTile(zone: Zone, tx: Int, ty: Int, cx: Float, cy: Float, tile: Float, timeMs: Long) {
    val terrain = zone.terrain(tx, ty)
    val w = tile + 1f
    val h = tile * Y_SQUASH + 1f
    val left = cx - w / 2
    val top = cy - h / 2
    val hash = ((tx * 73856093) xor (ty * 19349663)) and 0xFF
    val noise = (hash % 100) / 100f
    val hash2 = (((tx + 7) * 26947217) xor ((ty + 3) * 18837161)) and 0xFF
    val noise2 = (hash2 % 100) / 100f

    when (terrain) {
        Terrain.GRASS -> {
            // 잔디 결: 두 톤 바탕 + 방향이 다른 잔디 줄기 + 꽃
            drawRect(if (noise < 0.45f) GameColors.Grass else GameColors.GrassDark, Offset(left, top), Size(w, h))
            if (noise > 0.30f) {
                drawRect(Color(0x184A7A38), Offset(left, top + h * 0.55f), Size(w, h * 0.45f))
            }
            val bladeColor = GameColors.GrassLight.copy(alpha = 0.55f)
            val bx = left + w * (0.16f + noise * 0.5f)
            val by = top + h * (0.45f + noise2 * 0.35f)
            drawLine(bladeColor, Offset(bx, by), Offset(bx - w * 0.05f, by - h * 0.16f), tile * 0.022f, StrokeCap.Round)
            drawLine(bladeColor, Offset(bx, by), Offset(bx + w * 0.06f, by - h * 0.13f), tile * 0.022f, StrokeCap.Round)
            if (noise2 > 0.72f) {
                drawLine(GameColors.GrassLight.copy(alpha = 0.35f), Offset(bx + w * 0.2f, by + h * 0.1f), Offset(bx + w * 0.22f, by - h * 0.06f), tile * 0.018f, StrokeCap.Round)
            }
            // 꽃(시안의 마을 화단)
            if (noise in 0.86f..0.92f) {
                val flowerX = left + w * (0.3f + noise2 * 0.4f)
                val flowerY = top + h * (0.35f + noise * 0.3f)
                val petal = if (noise2 > 0.5f) Color(0xFFFFE28A) else Color(0xFFF2F0F4)
                for (i in 0 until 4) {
                    val a = i * 1.57f
                    drawCircle(petal.copy(alpha = 0.9f), tile * 0.035f, Offset(flowerX + cos(a).toFloat() * tile * 0.035f, flowerY + sin(a).toFloat() * tile * 0.028f))
                }
                drawCircle(Color(0xFFFFB03A), tile * 0.022f, Offset(flowerX, flowerY))
            }
            if (noise in 0.42f..0.46f) {
                // 작은 돌
                drawOval(Color(0xFF7A7A72), Offset(left + w * 0.55f, top + h * 0.6f), Size(w * 0.14f, h * 0.09f))
            }
        }
        Terrain.DIRT -> {
            drawRect(Color(0xFF6B563E), Offset(left, top), Size(w, h))
            drawRect(Color(0x22604632), Offset(left, top + h * 0.5f), Size(w, h * 0.5f))
            for (i in 0 until 3) {
                val px = left + w * ((noise + i * 0.29f) % 1f)
                val py = top + h * ((noise2 + i * 0.37f) % 1f)
                drawCircle(Color(0x447A6248), tile * 0.022f, Offset(px, py))
            }
        }
        Terrain.PATH -> {
            // 마을 돌바닥: 둥근 조약돌을 촘촘히
            drawRect(Color(0xFF6E6455), Offset(left, top), Size(w, h))
            val rows = 3
            val cols = 3
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val jitterX = (((hash + r * 31 + c * 17) % 13) - 6) / 60f
                    val jitterY = (((hash2 + r * 19 + c * 23) % 11) - 5) / 70f
                    val stoneW = w * (0.28f + ((hash + r + c) % 5) * 0.012f)
                    val stoneH = h * (0.28f + ((hash2 + r + c) % 5) * 0.012f)
                    val stoneX = left + w * (0.17f + c * 0.33f) + jitterX * w
                    val stoneY = top + h * (0.18f + r * 0.32f) + jitterY * h
                    val shade = when ((hash + r * 3 + c * 5) % 3) {
                        0 -> Color(0xFF948875)
                        1 -> Color(0xFF857A68)
                        else -> Color(0xFF9C907C)
                    }
                    drawOval(shade, Offset(stoneX - stoneW / 2, stoneY - stoneH / 2), Size(stoneW, stoneH))
                    drawOval(Color(0x33FFFFFF), Offset(stoneX - stoneW * 0.32f, stoneY - stoneH * 0.42f), Size(stoneW * 0.4f, stoneH * 0.25f))
                }
            }
            drawRect(Color(0x22705F44), Offset(left, top), Size(w, h))
        }
        Terrain.SAND -> {
            drawRect(GameColors.Sand, Offset(left, top), Size(w, h))
            drawRect(Color(0x22A89870), Offset(left, top + h * 0.5f), Size(w, h * 0.5f))
            for (i in 0 until 4) {
                drawCircle(Color(0x55B8A87C), tile * 0.016f, Offset(left + w * ((noise + i * 0.23f) % 1f), top + h * ((noise2 + i * 0.31f) % 1f)))
            }
        }
        Terrain.BRIDGE -> {
            // 나무 다리: 널판 + 못 + 난간 그림자
            drawRect(Color(0xFF6B4A2C), Offset(left, top), Size(w, h))
            for (i in 0 until 4) {
                val plankY = top + h * (i * 0.26f)
                drawRect(Color(0xFF8A6440), Offset(left, plankY), Size(w, h * 0.22f))
                drawLine(Color(0x553A2412), Offset(left, plankY + h * 0.22f), Offset(left + w, plankY + h * 0.22f), tile * 0.015f)
                drawCircle(Color(0xFF3A2412), tile * 0.014f, Offset(left + w * 0.12f, plankY + h * 0.11f))
                drawCircle(Color(0xFF3A2412), tile * 0.014f, Offset(left + w * 0.88f, plankY + h * 0.11f))
            }
        }
        Terrain.STONE -> {
            drawRect(GameColors.Stone, Offset(left, top), Size(w, h))
            // 바닥 돌 이음새
            drawLine(Color(0x44000000), Offset(left, top + h * 0.5f), Offset(left + w, top + h * 0.5f), tile * 0.018f)
            drawLine(Color(0x33000000), Offset(left + w * 0.5f, top), Offset(left + w * 0.5f, top + h), tile * 0.018f)
            drawRect(Color(0x22FFFFFF), Offset(left, top), Size(w, h * 0.45f))
        }
        Terrain.DARK_STONE -> {
            // 던전 돌바닥: 벽돌 이음새 + 균열 + 이끼
            val offset = if (ty % 2 == 0) 0f else w * 0.5f
            drawRect(if (noise < 0.5f) GameColors.DarkStone else Color(0xFF23232C), Offset(left, top), Size(w, h))
            drawLine(Color(0x66000000), Offset(left, top + h * 0.5f), Offset(left + w, top + h * 0.5f), tile * 0.022f)
            drawLine(Color(0x55000000), Offset(left + offset, top), Offset(left + offset, top + h * 0.5f), tile * 0.02f)
            drawLine(Color(0x55000000), Offset(left + (offset + w * 0.5f) % w, top + h * 0.5f), Offset(left + (offset + w * 0.5f) % w, top + h), tile * 0.02f)
            drawLine(Color(0x1AFFFFFF), Offset(left, top + tile * 0.02f), Offset(left + w, top + tile * 0.02f), tile * 0.018f)
            if (noise > 0.72f) {
                // 균열
                val crack = Path().apply {
                    moveTo(left + w * 0.25f, top + h * 0.2f)
                    lineTo(left + w * (0.42f + noise2 * 0.1f), top + h * 0.48f)
                    lineTo(left + w * 0.33f, top + h * 0.72f)
                    lineTo(left + w * 0.5f, top + h * 0.95f)
                }
                drawPath(crack, Color(0xAA0A0A0E), style = Stroke(tile * 0.024f))
            }
            if (noise2 > 0.88f) {
                drawCircle(Color(0x333E5A3A), tile * 0.05f, Offset(left + w * 0.7f, top + h * 0.3f))
            }
        }
        Terrain.WATER -> {
            drawRect(GameColors.Water, Offset(left, top), Size(w, h))
            drawRect(
                Brush.verticalGradient(listOf(Color(0x333E7A9C), Color(0x22203F55))),
                topLeft = Offset(left, top),
                size = Size(w, h)
            )
            val t = timeMs / 900.0 + tx * 0.8 + ty * 0.5
            val shimmer = sin(t).toFloat()
            drawOval(
                Color(0x555FA8C8).copy(alpha = 0.25f + 0.15f * (shimmer * 0.5f + 0.5f)),
                Offset(left + w * 0.18f, cy + shimmer * h * 0.12f),
                Size(w * 0.5f, h * 0.16f),
                style = Stroke(tile * 0.02f)
            )
            drawLine(
                GameColors.WaterLight.copy(alpha = 0.45f),
                Offset(left + w * 0.2f, cy + shimmer * h * 0.16f),
                Offset(left + w * 0.6f, cy + shimmer * h * 0.16f),
                tile * 0.025f,
                StrokeCap.Round
            )
            if (noise > 0.8f) {
                drawCircle(Color(0x66BFE9FF), tile * 0.025f, Offset(left + w * 0.7f, cy - h * 0.15f))
            }
        }
        Terrain.TREE -> {
            drawRect(GameColors.GrassDark, Offset(left, top), Size(w, h))
            drawTree(cx, cy + h * 0.4f, tile * 1.12f, hash)
        }
        Terrain.ROCK -> {
            drawRect(GameColors.GrassDark, Offset(left, top), Size(w, h))
            drawRock(cx, cy + h * 0.32f, tile * 0.95f)
        }
        Terrain.WALL -> {
            // 던전 벽: 벽돌 + 명암 + 횃불
            drawRect(Color(0xFF111118), Offset(left, top - h * 0.32f), Size(w, h * 0.78f))
            val brickH = h * 0.30f
            for (row in 0 until 3) {
                val rowY = top - h * 0.30f + row * brickH
                val shift = if (row % 2 == 0) 0f else w * 0.5f
                drawRect(
                    if ((hash + row) % 2 == 0) Color(0xFF33333E) else Color(0xFF2B2B35),
                    Offset(left + shift % w, rowY),
                    Size(w * 0.48f, brickH * 0.86f)
                )
                drawLine(Color(0x55000000), Offset(left, rowY + brickH), Offset(left + w, rowY + brickH), tile * 0.02f)
            }
            drawRect(Color(0x1AFFFFFF), Offset(left, top - h * 0.30f), Size(w, tile * 0.02f))
            // 횃불: 일렁이는 불빛
            if (noise > 0.86f) {
                drawFlame(cx, top - h * 0.05f, tile * 0.72f, timeMs + tx * 500L)
            }
        }
        Terrain.HOUSE -> {
            drawRect(GameColors.HouseWall, Offset(left, top), Size(w, h))
            drawRect(Color(0x22000000), Offset(left, top + h * 0.6f), Size(w, h * 0.4f))
            if (zone.terrain(tx, ty - 1) != Terrain.HOUSE) {
                // 파란 지붕 + 기와 줄
                val roof = Path().apply {
                    moveTo(left - w * 0.06f, top)
                    lineTo(cx, top - h * 0.62f)
                    lineTo(left + w * 1.06f, top)
                    close()
                }
                drawPath(roof, GameColors.HouseRoof)
                drawPath(
                    Path().apply {
                        moveTo(left, top - h * 0.06f)
                        lineTo(cx, top - h * 0.56f)
                        lineTo(left + w * 0.55f, top - h * 0.06f)
                        close()
                    },
                    GameColors.HouseRoofLight.copy(alpha = 0.55f)
                )
                drawLine(Color(0x662A4F7A), Offset(left - w * 0.06f, top), Offset(left + w * 1.06f, top), tile * 0.035f)
                drawLine(Color(0xFF1E3F66), Offset(left - w * 0.06f, top), Offset(cx, top - h * 0.62f), tile * 0.02f)
            } else {
                drawLine(Color(0x448A7358), Offset(left, top), Offset(left + w, top), tile * 0.015f)
            }
            if (noise > 0.84f) {
                drawRect(Color(0xFF2B1D14), Offset(left + w * 0.3f, top + h * 0.2f), Size(w * 0.36f, h * 0.55f))
                drawRect(Color(0x99FFC46A), Offset(left + w * 0.34f, top + h * 0.24f), Size(w * 0.10f, h * 0.1f))
            }
        }
        Terrain.FOUNTAIN -> {
            drawRect(GameColors.Stone, Offset(left, top), Size(w, h))
            if (zone.terrain(tx - 1, ty - 1) != Terrain.FOUNTAIN) {
                drawFountain(cx + tile * 0.5f, cy + tile * 0.58f, tile * 2.7f, timeMs)
            }
        }
    }
}

// ------------------------------------------------------------------ 마을 소품

/** 마을 곳곳의 가로등·천막·모루·상자. 시안의 마을 분위기를 냅니다. */
private fun DrawScope.drawVillageProps(sx: (Double) -> Float, sy: (Double) -> Float, tile: Float, timeMs: Long) {
    // 가로등(광장 네 모서리)
    val lamps = listOf(16.6 to 12.6, 25.6 to 12.6, 16.6 to 25.4, 25.6 to 25.4)
    for ((lx, ly) in lamps) drawLamp(sx(lx), sy(ly), tile, timeMs)

    // 잡화상인 천막(줄무늬)
    val shopX = sx(15.5)
    val shopY = sy(15.5)
    drawMarketStall(shopX + tile * 0.55f, shopY - tile * 0.55f, tile)

    // 대장장이 모루 + 화덕 불
    val smithX = sx(17.5)
    val smithY = sy(21.5)
    drawAnvil(smithX - tile * 0.55f, smithY - tile * 0.1f, tile)
    drawFlame(smithX - tile * 0.95f, smithY + tile * 0.05f, tile * 0.9f, timeMs + 700L)

    // 창고지기 앞 상자·통
    val whX = sx(24.5)
    val whY = sy(15.5)
    drawCrate(whX + tile * 0.55f, whY - tile * 0.05f, tile * 0.55f)
    drawCrate(whX + tile * 0.85f, whY + tile * 0.15f, tile * 0.42f)
}

private fun DrawScope.drawLamp(x: Float, y: Float, tile: Float, timeMs: Long) {
    // 그림자
    drawOval(Color(0x44000000), Offset(x - tile * 0.10f, y - tile * 0.03f), Size(tile * 0.20f, tile * 0.06f))
    // 기둥
    drawLine(Color(0xFF2C2A26), Offset(x, y), Offset(x, y - tile * 1.05f), tile * 0.045f, StrokeCap.Round)
    drawLine(Color(0xFF4A463E), Offset(x - tile * 0.01f, y - tile * 0.1f), Offset(x - tile * 0.01f, y - tile * 1.0f), tile * 0.018f, StrokeCap.Round)
    // 등
    val glow = 0.75f + 0.25f * sin(timeMs / 380.0 + x * 0.1).toFloat()
    drawCircle(
        Brush.radialGradient(listOf(Color(0x66FFC46A).copy(alpha = 0.45f * glow), Color.Transparent), center = Offset(x, y - tile * 1.1f), radius = tile * 0.45f),
        tile * 0.45f,
        Offset(x, y - tile * 1.1f)
    )
    drawRect(Color(0xFF3A3226), Offset(x - tile * 0.075f, y - tile * 1.26f), Size(tile * 0.15f, tile * 0.18f))
    drawRect(Color(0xFFFFD98A).copy(alpha = 0.9f * glow), Offset(x - tile * 0.055f, y - tile * 1.24f), Size(tile * 0.11f, tile * 0.14f))
    // 지붕
    val cap = Path().apply {
        moveTo(x - tile * 0.11f, y - tile * 1.26f)
        lineTo(x, y - tile * 1.38f)
        lineTo(x + tile * 0.11f, y - tile * 1.26f)
        close()
    }
    drawPath(cap, Color(0xFF26354A))
}

private fun DrawScope.drawMarketStall(x: Float, y: Float, tile: Float) {
    // 천막 기둥
    drawLine(Color(0xFF5A4632), Offset(x - tile * 0.42f, y), Offset(x - tile * 0.42f, y - tile * 0.62f), tile * 0.035f)
    drawLine(Color(0xFF5A4632), Offset(x + tile * 0.42f, y), Offset(x + tile * 0.42f, y - tile * 0.62f), tile * 0.035f)
    // 줄무늬 천막(빨강·크림)
    val awning = Path().apply {
        moveTo(x - tile * 0.52f, y - tile * 0.52f)
        lineTo(x + tile * 0.52f, y - tile * 0.52f)
        lineTo(x + tile * 0.46f, y - tile * 0.78f)
        lineTo(x - tile * 0.46f, y - tile * 0.78f)
        close()
    }
    drawPath(awning, Color(0xFFE8E0CE))
    for (i in 0 until 4) {
        val stripe = Path().apply {
            val x0 = x - tile * 0.50f + tile * 0.25f * i
            moveTo(x0, y - tile * 0.52f)
            lineTo(x0 + tile * 0.11f, y - tile * 0.52f)
            lineTo(x0 + tile * 0.09f, y - tile * 0.78f)
            lineTo(x0 - tile * 0.02f, y - tile * 0.78f)
            close()
        }
        drawPath(stripe, Color(0xFFB23A32))
    }
    // 천막 물결
    drawLine(Color(0x66000000), Offset(x - tile * 0.52f, y - tile * 0.52f), Offset(x + tile * 0.52f, y - tile * 0.52f), tile * 0.02f)
    // 좌판 + 물건
    drawRect(Color(0xFF6B4A2C), Offset(x - tile * 0.42f, y - tile * 0.35f), Size(tile * 0.84f, tile * 0.14f))
    drawCircle(Color(0xFFD24B3E), tile * 0.06f, Offset(x - tile * 0.22f, y - tile * 0.40f))
    drawCircle(Color(0xFF4C8FE0), tile * 0.055f, Offset(x, y - tile * 0.40f))
    drawRect(Color(0xFFE8C97A), Offset(x + tile * 0.14f, y - tile * 0.44f), Size(tile * 0.11f, tile * 0.09f))
}

private fun DrawScope.drawAnvil(x: Float, y: Float, tile: Float) {
    drawOval(Color(0x44000000), Offset(x - tile * 0.18f, y - tile * 0.02f), Size(tile * 0.36f, tile * 0.08f))
    // 받침
    drawRect(Color(0xFF4A443C), Offset(x - tile * 0.10f, y - tile * 0.18f), Size(tile * 0.20f, tile * 0.18f))
    // 모루 몸통
    val anvil = Path().apply {
        moveTo(x - tile * 0.22f, y - tile * 0.24f)
        lineTo(x + tile * 0.20f, y - tile * 0.24f)
        lineTo(x + tile * 0.12f, y - tile * 0.34f)
        lineTo(x - tile * 0.18f, y - tile * 0.34f)
        close()
    }
    drawPath(anvil, Color(0xFF3A3A42))
    drawPath(anvil, Color(0xFF6A6A74), style = Stroke(tile * 0.012f))
    drawRect(Color(0xFF5A5A64), Offset(x - tile * 0.20f, y - tile * 0.38f), Size(tile * 0.40f, tile * 0.05f))
    // 달군 쇠
    drawLine(Color(0xCCFF7A2A), Offset(x - tile * 0.06f, y - tile * 0.40f), Offset(x + tile * 0.14f, y - tile * 0.42f), tile * 0.035f, StrokeCap.Round)
    drawCircle(Color(0x55FFB44A), tile * 0.06f, Offset(x + tile * 0.14f, y - tile * 0.42f))
}

private fun DrawScope.drawCrate(x: Float, y: Float, tile: Float) {
    drawOval(Color(0x44000000), Offset(x - tile * 0.26f, y - tile * 0.03f), Size(tile * 0.52f, tile * 0.10f))
    drawRect(Color(0xFF6B4A2C), Offset(x - tile * 0.25f, y - tile * 0.5f), Size(tile * 0.5f, tile * 0.5f))
    drawRect(Color(0xFF8A6440), Offset(x - tile * 0.25f, y - tile * 0.5f), Size(tile * 0.5f, tile * 0.12f))
    drawLine(Color(0x663A2412), Offset(x - tile * 0.25f, y - tile * 0.25f), Offset(x + tile * 0.25f, y - tile * 0.25f), tile * 0.018f)
    drawLine(Color(0x663A2412), Offset(x, y - tile * 0.5f), Offset(x, y), tile * 0.018f)
    drawRect(Color(0xFF2A1A0E), Offset(x - tile * 0.25f, y - tile * 0.5f), Size(tile * 0.5f, tile * 0.5f), style = Stroke(tile * 0.02f))
}

/** 파란 마법 포탈(던전 입구는 보랏빛). */
private fun DrawScope.drawPortal(cx: Float, cy: Float, tile: Float, timeMs: Long, dark: Boolean) {
    val base = if (dark) Color(0xFF8A4CFF) else Color(0xFF3FA8FF)
    val light = if (dark) Color(0xFFD9B8FF) else Color(0xFFBDE8FF)
    val pulse = sin(timeMs / 320.0).toFloat() * 0.5f + 0.5f
    // 바닥 마법진
    drawOval(
        Brush.radialGradient(
            listOf(base.copy(alpha = 0.30f + 0.18f * pulse), Color.Transparent),
            center = Offset(cx, cy),
            radius = tile * 0.95f
        ),
        topLeft = Offset(cx - tile * 0.95f, cy - tile * 0.38f),
        size = Size(tile * 1.9f, tile * 0.76f)
    )
    drawOval(
        base.copy(alpha = 0.75f),
        topLeft = Offset(cx - tile * 0.62f, cy - tile * 0.27f),
        size = Size(tile * 1.24f, tile * 0.54f),
        style = Stroke(tile * 0.035f)
    )
    // 세로로 선 문
    val gateH = tile * 1.35f
    val gateW = tile * 0.55f
    drawOval(
        brush = Brush.verticalGradient(
            listOf(light.copy(alpha = 0.85f * (0.7f + 0.3f * pulse)), base.copy(alpha = 0.75f), Color(0xFF0B1A2E).copy(alpha = 0.9f)),
            startY = cy - gateH,
            endY = cy
        ),
        topLeft = Offset(cx - gateW, cy - gateH),
        size = Size(gateW * 2f, gateH)
    )
    // 소용돌이
    for (i in 0 until 3) {
        val spin = timeMs / 700.0 + i * 2.1
        val rx = gateW * (0.30f + i * 0.16f)
        val ry = gateH * (0.22f + i * 0.12f)
        drawOval(
            light.copy(alpha = 0.55f - i * 0.12f),
            topLeft = Offset(cx + cos(spin).toFloat() * gateW * 0.1f - rx, cy - gateH * 0.55f + sin(spin).toFloat() * gateH * 0.08f - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(tile * 0.022f)
        )
    }
    // 테두리
    drawOval(
        base.copy(alpha = 0.95f),
        topLeft = Offset(cx - gateW, cy - gateH),
        size = Size(gateW * 2f, gateH),
        style = Stroke(tile * 0.045f)
    )
    // 떠오르는 빛 입자
    for (i in 0 until 5) {
        val t = ((timeMs / 1100.0 + i * 0.23) % 1.0).toFloat()
        drawCircle(
            light.copy(alpha = (1 - t) * 0.8f),
            tile * 0.02f,
            Offset(cx + sin(i * 2.3 + timeMs / 600.0).toFloat() * gateW * 0.7f, cy - t * gateH * 1.05f)
        )
    }
}

// ------------------------------------------------------------------ 드랍 아이템

/** 바닥에 떨어진 아이템: 반짝이는 아이콘 + 이름. 가까이 오면 자석처럼 빨려 옵니다. */
private fun DrawScope.drawGroundItem(
    item: GroundItem,
    x: Float,
    y: Float,
    tile: Float,
    timeMs: Long,
    distance: Double,
    measurer: TextMeasurer
) {
    val lift = Drops.tossLift(item.ageMs) * tile * 0.30f
    val bob = Drops.bob(item.ageMs + (item.uid % 7) * 130) * tile * 0.025f
    val drawY = y - tile * 0.12f - lift - bob
    val pulse = sin(timeMs / 280.0 + item.uid).toFloat() * 0.5f + 0.5f
    val iconSize = tile * 0.26f
    // 그림자(아이템이 떠 있으면 작아짐)
    val shadowScale = 1f - (lift / (tile * 0.3f)) * 0.4f
    drawOval(
        Color(0x55000000),
        Offset(x - iconSize * 0.6f * shadowScale, y - tile * 0.05f),
        Size(iconSize * 1.2f * shadowScale, tile * 0.09f * shadowScale)
    )
    // 빛무리
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0x55FFE9A8).copy(alpha = 0.28f + pulse * 0.22f), Color.Transparent),
            center = Offset(x, drawY),
            radius = iconSize * 1.5f
        ),
        iconSize * 1.5f,
        Offset(x, drawY)
    )
    drawGroundIcon(item, x, drawY, iconSize, pulse, timeMs)
    // 반짝임(별)
    val twinkle = sin(timeMs / 190.0 + item.uid).toFloat()
    if (twinkle > 0.4f) {
        val starR = iconSize * (0.22f + twinkle * 0.18f)
        drawLine(Color(0xFFFFF6D0).copy(alpha = twinkle), Offset(x + iconSize * 0.55f, drawY - iconSize * 0.5f - starR), Offset(x + iconSize * 0.55f, drawY - iconSize * 0.5f + starR), tile * 0.018f)
        drawLine(Color(0xFFFFF6D0).copy(alpha = twinkle), Offset(x + iconSize * 0.55f - starR, drawY - iconSize * 0.5f), Offset(x + iconSize * 0.55f + starR, drawY - iconSize * 0.5f), tile * 0.018f)
    }
    if (distance <= 3.5) {
        val label = if (item.itemId == Items.ADENA) "${item.count} 아데나" else item.def.name
        drawTextLabel(measurer, label, x, drawY - iconSize * 1.25f, tile * 0.115f, Color(0xFFFFE9A8), center = true)
    }
}

private fun DrawScope.drawGroundIcon(item: GroundItem, x: Float, y: Float, size: Float, pulse: Float, timeMs: Long) {
    val def = item.def
    when {
        item.itemId == Items.ADENA -> {
            // 금화 더미
            drawOval(Color(0xFFE8B93A), Offset(x - size * 0.55f, y - size * 0.05f), Size(size * 1.1f, size * 0.55f))
            drawOval(Color(0xFFFFE07A), Offset(x - size * 0.45f, y - size * 0.18f), Size(size * 0.9f, size * 0.45f))
            drawOval(Color(0xFFFFF0B0), Offset(x - size * 0.28f, y - size * 0.30f), Size(size * 0.56f, size * 0.30f))
            drawCircle(Color(0xFFFFF6D0), size * 0.10f, Offset(x - size * 0.08f, y - size * 0.20f))
        }
        def.category == ItemCategory.POTION -> {
            // 물약병
            drawRect(Color(0xFF2A2A32), Offset(x - size * 0.10f, y - size * 0.62f), Size(size * 0.20f, size * 0.16f))
            val liquid = when (item.itemId) {
                Items.RED_POTION -> Color(0xFFD23A32)
                Items.GREEN_POTION -> Color(0xFF4FBF5A)
                else -> Color(0xFF4C8FE0)
            }
            drawRoundRect(liquid, Offset(x - size * 0.28f, y - size * 0.52f), Size(size * 0.56f, size * 0.52f), androidx.compose.ui.geometry.CornerRadius(size * 0.16f))
            drawRoundRect(Color(0x66FFFFFF), Offset(x - size * 0.20f, y - size * 0.46f), Size(size * 0.14f, size * 0.26f), androidx.compose.ui.geometry.CornerRadius(size * 0.08f))
            drawRoundRect(Color(0x88FFFFFF), Offset(x - size * 0.28f, y - size * 0.52f), Size(size * 0.56f, size * 0.52f), androidx.compose.ui.geometry.CornerRadius(size * 0.16f), style = Stroke(size * 0.035f))
        }
        def.category == ItemCategory.SCROLL -> {
            // 두루마리
            drawRoundRect(Color(0xFFE8D9B0), Offset(x - size * 0.30f, y - size * 0.46f), Size(size * 0.60f, size * 0.44f), androidx.compose.ui.geometry.CornerRadius(size * 0.06f))
            drawLine(Color(0xFF8A6A3A), Offset(x - size * 0.20f, y - size * 0.36f), Offset(x + size * 0.18f, y - size * 0.36f), size * 0.03f)
            drawLine(Color(0xFF8A6A3A), Offset(x - size * 0.20f, y - size * 0.26f), Offset(x + size * 0.12f, y - size * 0.26f), size * 0.03f)
            drawLine(Color(0xFF8A6A3A), Offset(x - size * 0.20f, y - size * 0.16f), Offset(x + size * 0.16f, y - size * 0.16f), size * 0.03f)
        }
        def.category == ItemCategory.WEAPON -> {
            // 작은 검
            drawLine(Color(0xFF4A3624), Offset(x - size * 0.26f, y + size * 0.28f), Offset(x - size * 0.08f, y + size * 0.10f), size * 0.10f, StrokeCap.Round)
            drawLine(GameColors.Gold, Offset(x - size * 0.14f, y + size * 0.20f), Offset(x + size * 0.02f, y + size * 0.04f), size * 0.07f)
            drawLine(Color(0xFFD8E4F0), Offset(x - size * 0.06f, y + size * 0.12f), Offset(x + size * 0.30f, y - size * 0.36f), size * 0.09f, StrokeCap.Round)
            drawLine(Color(0xBBFFFFFF), Offset(x + size * 0.04f, y - size * 0.02f), Offset(x + size * 0.28f, y - size * 0.34f), size * 0.03f, StrokeCap.Round)
        }
        def.category == ItemCategory.ARMOR || def.category == ItemCategory.HELMET ||
                def.category == ItemCategory.SHIELD || def.category == ItemCategory.CLOAK -> {
            val shield = Path().apply {
                moveTo(x, y - size * 0.48f)
                lineTo(x + size * 0.34f, y - size * 0.28f)
                lineTo(x + size * 0.26f, y + size * 0.24f)
                lineTo(x, y + size * 0.48f)
                lineTo(x - size * 0.26f, y + size * 0.24f)
                lineTo(x - size * 0.34f, y - size * 0.28f)
                close()
            }
            drawPath(shield, Color(0xFF7A8CA0))
            drawPath(shield, Color(0xFFC8D8E8), style = Stroke(size * 0.05f))
            drawCircle(GameColors.Gold, size * 0.10f, Offset(x, y))
        }
        else -> {
            // 기타: 보석/뼈/광석
            when (item.itemId) {
                Items.BONE -> {
                    drawLine(Color(0xFFE4E0D2), Offset(x - size * 0.24f, y + size * 0.22f), Offset(x + size * 0.24f, y - size * 0.22f), size * 0.14f, StrokeCap.Round)
                    drawCircle(Color(0xFFE4E0D2), size * 0.10f, Offset(x - size * 0.24f, y + size * 0.22f))
                    drawCircle(Color(0xFFE4E0D2), size * 0.10f, Offset(x + size * 0.24f, y - size * 0.22f))
                }
                Items.ORE -> {
                    val gem = Path().apply {
                        moveTo(x, y - size * 0.40f)
                        lineTo(x + size * 0.34f, y - size * 0.02f)
                        lineTo(x, y + size * 0.38f)
                        lineTo(x - size * 0.34f, y - size * 0.02f)
                        close()
                    }
                    drawPath(gem, Color(0xFF8A8A94))
                    drawPath(
                        Path().apply {
                            moveTo(x, y - size * 0.40f)
                            lineTo(x + size * 0.14f, y - size * 0.02f)
                            lineTo(x, y + size * 0.38f)
                            close()
                        },
                        Color(0xFFB8B8C4)
                    )
                }
                Items.SOUL -> {
                    drawCircle(Color(0xCC8A4CFF), size * 0.30f, Offset(x, y))
                    drawCircle(Color(0xFFD9B8FF), size * 0.14f, Offset(x - size * 0.04f, y - size * 0.06f))
                    drawCircle(Color(0x88FFFFFF), size * 0.05f, Offset(x - size * 0.08f, y - size * 0.12f))
                }
                else -> {
                    drawCircle(Color(0xFFC9A050), size * 0.30f, Offset(x, y))
                    drawCircle(Color(0xFFFFE9A8), size * 0.12f, Offset(x - size * 0.06f, y - size * 0.08f))
                }
            }
        }
    }
    // 강화된 장비는 아이콘에 빛 테두리
    if (item.enhance > 0) {
        drawCircle(
            Color(0x88FFD466).copy(alpha = 0.4f + pulse * 0.3f),
            size * 0.5f,
            Offset(x, y),
            style = Stroke(size * 0.04f)
        )
    }
}

// ------------------------------------------------------------------ 효과·글자

/** 타격 지점에서 튀는 스파크(방사형 선 + 작은 불티). */
private fun DrawScope.drawSparkBurst(x: Float, y: Float, radius: Float, progress: Float, timeMs: Long) {
    val fade = (1f - progress).coerceIn(0f, 1f)
    if (fade <= 0f) return
    val spread = radius * (0.35f + progress * 0.9f)
    val rays = 8
    for (i in 0 until rays) {
        val angle = i * (2 * Math.PI / rays) + timeMs / 900.0
        val inner = spread * 0.25f
        val outer = spread * (0.65f + 0.35f * ((i * 37) % 10) / 10f)
        drawLine(
            Color(0xFFFFE8A0).copy(alpha = fade * 0.95f),
            Offset(x + cos(angle).toFloat() * inner, y + sin(angle).toFloat() * inner * 0.8f),
            Offset(x + cos(angle).toFloat() * outer, y + sin(angle).toFloat() * outer * 0.8f),
            radius * 0.05f * fade.coerceAtLeast(0.3f),
            StrokeCap.Round
        )
    }
    drawCircle(Color(0xFFFFF6D0).copy(alpha = fade * 0.85f), spread * 0.28f, Offset(x, y))
    drawCircle(Color(0x88FFB44A).copy(alpha = fade * 0.6f), spread * 0.55f, Offset(x, y), style = Stroke(radius * 0.045f))
    // 불티
    for (i in 0 until 5) {
        val a = i * 1.7 + timeMs / 300.0
        drawCircle(
            Color(0xFFFFC46A).copy(alpha = fade * 0.7f),
            radius * 0.035f,
            Offset(x + cos(a).toFloat() * spread * 0.9f, y + sin(a).toFloat() * spread * 0.6f - progress * radius * 0.4f)
        )
    }
}

/** 레벨업: 캐릭터 위로 솟는 푸른 빛기둥과 상승 파티클. */
private fun DrawScope.drawLevelUpPillar(px: Float, py: Float, tile: Float, ratio: Float, timeMs: Long) {
    val height = tile * 4.6f
    val width = tile * 1.5f
    val fade = ratio.coerceIn(0f, 1f)
    // 바닥에서 솟는 빛기둥
    drawRect(
        Brush.verticalGradient(
            listOf(
                Color(0xCCBFE9FF).copy(alpha = 0.55f * fade),
                Color(0x886EA8FF).copy(alpha = 0.30f * fade),
                Color.Transparent
            ),
            startY = py - height,
            endY = py
        ),
        topLeft = Offset(px - width / 2f, py - height),
        size = Size(width, height)
    )
    // 가운데 밝은 기둥
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFFE8F6FF).copy(alpha = 0.75f * fade), Color(0x668FD0FF).copy(alpha = 0.4f * fade), Color.Transparent),
            startY = py - height,
            endY = py
        ),
        topLeft = Offset(px - width * 0.16f, py - height * 0.95f),
        size = Size(width * 0.32f, height * 0.95f)
    )
    // 발밑에서 퍼지는 빛고리
    for (i in 0..1) {
        val spread = ((1f - ratio) * 1.6f + i * 0.5f).coerceIn(0f, 2f)
        drawOval(
            Color(0xCC9FDBFF).copy(alpha = (1f - ratio) * 0.8f),
            topLeft = Offset(px - tile * (0.6f + spread), py - tile * (0.26f + spread * 0.3f)),
            size = Size(tile * (1.2f + spread * 2f), tile * (0.5f + spread * 0.5f)),
            style = Stroke(tile * 0.045f)
        )
    }
    // 상승 파티클
    for (i in 0 until 10) {
        val t = (((timeMs / 900.0) + i * 0.13) % 1.0).toFloat()
        val angle = i * 0.63f
        drawCircle(
            Color(0xFFCFEFFF).copy(alpha = (1f - t) * 0.85f * fade),
            tile * (0.025f + 0.02f * (i % 3)),
            Offset(
                px + cos(angle).toFloat() * tile * (0.25f + t * 0.45f),
                py - tile * (0.2f + t * 4.0f)
            )
        )
    }
}

/** 푸른 얼음 창/검기(요정 원거리 공격). */
private fun DrawScope.drawIceBurst(x: Float, y: Float, radius: Float, progress: Float, seed: Float) {
    val fade = (1f - progress).coerceIn(0f, 1f)
    if (fade <= 0f) return
    val spread = radius * (0.4f + progress * 1.1f)
    // 퍼지는 냉기 고리
    drawCircle(Color(0x668FE8FF).copy(alpha = fade * 0.6f), spread, Offset(x, y), style = Stroke(radius * 0.06f))
    // 얼음 조각(방사형 쐐기)
    for (i in 0 until 7) {
        val angle = i * (2 * Math.PI / 7) + seed * 0.7
        val len = spread * (0.55f + 0.45f * ((i * 29) % 10) / 10f)
        val tip = Offset(x + cos(angle).toFloat() * len, y + sin(angle).toFloat() * len * 0.8f)
        val baseA = Offset(x + cos(angle + 0.18).toFloat() * spread * 0.18f, y + sin(angle + 0.18).toFloat() * spread * 0.14f)
        val baseB = Offset(x + cos(angle - 0.18).toFloat() * spread * 0.18f, y + sin(angle - 0.18).toFloat() * spread * 0.14f)
        val shard = Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(baseA.x, baseA.y)
            lineTo(baseB.x, baseB.y)
            close()
        }
        drawPath(shard, Color(0xCCBFF6FF).copy(alpha = fade * 0.9f))
        drawPath(shard, Color(0x88FFFFFF).copy(alpha = fade), style = Stroke(radius * 0.02f))
    }
    // 가운데 얼음 결정
    drawCircle(Color(0xFFE8FBFF).copy(alpha = fade), radius * 0.22f, Offset(x, y))
    drawCircle(Color(0xFF6FC8FF).copy(alpha = fade * 0.5f), radius * 0.42f, Offset(x, y))
}

/** 보랏빛 번개(마법사 원거리 공격): 위에서 내리꽂히는 지그재그 번개. */
private fun DrawScope.drawLightningBolt(x: Float, y: Float, tile: Float, progress: Float, seed: Float) {
    val fade = (1f - progress).coerceIn(0f, 1f)
    if (fade <= 0f) return
    val top = y - tile * 1.9f
    val steps = 5
    val path = Path()
    path.moveTo(x + sin(seed) * tile * 0.1f, top)
    for (i in 1..steps) {
        val t = i / steps.toFloat()
        val px = x + sin(seed + i * 2.3f).toFloat() * tile * 0.18f * (1f - t)
        path.lineTo(px, top + (y - top) * t)
    }
    // 굵은 보랏빛 광채 → 밝은 심
    drawPath(path, Color(0x88B48CFF).copy(alpha = fade * 0.8f), style = Stroke(tile * 0.12f, cap = StrokeCap.Round))
    drawPath(path, Color(0xFFE8DCFF).copy(alpha = fade), style = Stroke(tile * 0.04f, cap = StrokeCap.Round))
    // 내려온 자리의 불꽃
    drawCircle(Color(0x99B48CFF).copy(alpha = fade * 0.6f), tile * 0.35f, Offset(x, y), style = Stroke(tile * 0.05f))
    for (i in 0 until 6) {
        val a = i * 1.05f + seed
        drawCircle(
            Color(0xFFD9C8FF).copy(alpha = fade),
            tile * 0.025f,
            Offset(x + cos(a).toFloat() * tile * 0.4f * (0.5f + progress), y + sin(a).toFloat() * tile * 0.3f)
        )
    }
}

/** 초록 힐링 마법진(힐·버프 순간 발밑에서 돌아갑니다). */
private fun DrawScope.drawHealCircle(cx: Float, groundY: Float, radius: Float, progress: Float, timeMs: Long) {
    val fade = (1f - progress).coerceIn(0f, 1f)
    if (fade <= 0f) return
    rotate(degrees = timeMs / 25.0f, pivot = Offset(cx, groundY)) {
        drawOval(
            Color(0xFF6FE08A).copy(alpha = 0.85f * fade),
            topLeft = Offset(cx - radius, groundY - radius * 0.46f),
            size = Size(radius * 2f, radius * 0.92f),
            style = Stroke(radius * 0.06f)
        )
        drawOval(
            Color(0xFFBFFFD0).copy(alpha = 0.55f * fade),
            topLeft = Offset(cx - radius * 0.66f, groundY - radius * 0.30f),
            size = Size(radius * 1.32f, radius * 0.60f),
            style = Stroke(radius * 0.035f)
        )
        for (i in 0 until 6) {
            val angle = i * (Math.PI / 3)
            val x = cx + cos(angle).toFloat() * radius * 0.82f
            val y = groundY + sin(angle).toFloat() * radius * 0.38f
            drawLine(
                Color(0xFFBFFFD0).copy(alpha = 0.8f * fade),
                Offset(x, y - radius * 0.06f),
                Offset(x, y + radius * 0.06f),
                radius * 0.03f,
                StrokeCap.Round
            )
        }
        // 가운데 십자 문양
        drawLine(Color(0xFF8FE8A0).copy(alpha = 0.9f * fade), Offset(cx - radius * 0.2f, groundY), Offset(cx + radius * 0.2f, groundY), radius * 0.05f)
        drawLine(Color(0xFF8FE8A0).copy(alpha = 0.9f * fade), Offset(cx, groundY - radius * 0.09f), Offset(cx, groundY + radius * 0.09f), radius * 0.05f)
    }
    // 떠오르는 치유 입자
    for (i in 0 until 6) {
        val t = (((timeMs / 700.0) + i * 0.17) % 1.0).toFloat()
        drawCircle(
            Color(0xFFBFFFD0).copy(alpha = (1f - t) * fade),
            radius * 0.04f,
            Offset(cx + sin(i * 2.1).toFloat() * radius * 0.6f, groundY - t * radius * 1.5f)
        )
    }
}

/** 던전 석조 기둥·아치 문(글루디오 던전 분위기). */
private fun DrawScope.drawDungeonProps(sx: (Double) -> Float, sy: (Double) -> Float, tile: Float, timeMs: Long) {
    // 방 모서리의 석조 기둥
    val pillars = listOf(
        15.5 to 3.5, 24.5 to 3.5, 15.5 to 8.5, 24.5 to 8.5,
        5.5 to 11.5, 14.5 to 11.5, 5.5 to 17.5, 14.5 to 17.5,
        25.5 to 11.5, 34.5 to 11.5, 25.5 to 17.5, 34.5 to 17.5,
        10.5 to 32.5, 29.5 to 32.5, 10.5 to 40.5, 29.5 to 40.5
    )
    for ((x, y) in pillars) {
        drawDungeonPillar(sx(x), sy(y), tile, timeMs, x.toLong())
    }
    // 입구 아치 문
    drawDungeonArch(sx(19.5), sy(4.2), tile)
    drawDungeonArch(sx(19.5), sy(31.5), tile)
}

private fun DrawScope.drawDungeonPillar(x: Float, y: Float, tile: Float, timeMs: Long, seed: Long) {
    val h = tile * 1.9f
    drawOval(Color(0x66000000), Offset(x - tile * 0.28f, y - tile * 0.06f), Size(tile * 0.56f, tile * 0.14f))
    // 받침돌·기둥·머리돌
    drawRect(Color(0xFF3C3C46), Offset(x - tile * 0.24f, y - tile * 0.16f), Size(tile * 0.48f, tile * 0.16f))
    drawRect(
        Brush.horizontalGradient(listOf(Color(0xFF2A2A33), Color(0xFF55555F), Color(0xFF2A2A33))),
        topLeft = Offset(x - tile * 0.16f, y - h),
        size = Size(tile * 0.32f, h)
    )
    for (i in 1..4) {
        val dy = y - h + h * (i / 5f)
        drawLine(Color(0x66000000), Offset(x - tile * 0.16f, dy), Offset(x + tile * 0.16f, dy), tile * 0.025f)
        drawLine(Color(0x33FFFFFF), Offset(x - tile * 0.16f, dy + tile * 0.02f), Offset(x + tile * 0.16f, dy + tile * 0.02f), tile * 0.012f)
    }
    drawRect(Color(0xFF46464F), Offset(x - tile * 0.26f, y - h - tile * 0.14f), Size(tile * 0.52f, tile * 0.16f))
    drawLine(Color(0x44FFFFFF), Offset(x - tile * 0.26f, y - h - tile * 0.14f), Offset(x + tile * 0.26f, y - h - tile * 0.14f), tile * 0.02f)
    // 기둥을 감싸는 횃불 빛(일부)
    if (seed % 2L == 0L) {
        val glow = 0.7f + 0.3f * sin(timeMs / 300.0 + seed).toFloat()
        drawCircle(
            Brush.radialGradient(listOf(Color(0x55FFB44A).copy(alpha = 0.45f * glow), Color.Transparent), center = Offset(x, y - h * 0.72f), radius = tile * 0.55f),
            tile * 0.55f,
            Offset(x, y - h * 0.72f)
        )
        drawFlame(x, y - h * 0.55f, tile * 0.8f, timeMs + seed * 300L)
    }
}

private fun DrawScope.drawDungeonArch(x: Float, y: Float, tile: Float) {
    val h = tile * 1.5f
    // 좌우 기둥
    for (side in intArrayOf(-1, 1)) {
        val px = x + side * tile * 0.62f
        drawRect(
            Brush.horizontalGradient(listOf(Color(0xFF2B2B34), Color(0xFF4A4A56), Color(0xFF2B2B34))),
            topLeft = Offset(px - tile * 0.11f, y - h),
            size = Size(tile * 0.22f, h)
        )
        drawRect(Color(0xFF3E3E48), Offset(px - tile * 0.15f, y - tile * 0.10f), Size(tile * 0.30f, tile * 0.10f))
    }
    // 위쪽 아치
    drawArc(
        color = Color(0xFF44444E),
        startAngle = 190f,
        sweepAngle = 160f,
        useCenter = false,
        topLeft = Offset(x - tile * 0.80f, y - h - tile * 0.42f),
        size = Size(tile * 1.6f, tile * 0.95f),
        style = Stroke(tile * 0.16f)
    )
    drawArc(
        color = Color(0x33FFFFFF),
        startAngle = 205f,
        sweepAngle = 130f,
        useCenter = false,
        topLeft = Offset(x - tile * 0.74f, y - h - tile * 0.36f),
        size = Size(tile * 1.48f, tile * 0.85f),
        style = Stroke(tile * 0.035f)
    )
    // 아치 안쪽 어둠
    drawArc(
        color = Color(0x77000000),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(x - tile * 0.62f, y - h - tile * 0.30f),
        size = Size(tile * 1.24f, tile * 0.72f)
    )
}

private fun DrawScope.drawBar(left: Float, top: Float, width: Float, height: Float, ratio: Float, color: Color, back: Color) {
    drawRect(back.copy(alpha = 0.85f), Offset(left - 1f, top - 1f), Size(width + 2f, height + 2f))
    drawRect(color, Offset(left, top), Size(width * ratio.coerceIn(0f, 1f), height))
    // 위쪽 하이라이트
    drawRect(Color(0x33FFFFFF), Offset(left, top), Size(width * ratio.coerceIn(0f, 1f), height * 0.4f))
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
