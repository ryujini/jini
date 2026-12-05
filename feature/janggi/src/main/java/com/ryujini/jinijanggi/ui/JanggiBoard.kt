package com.ryujini.jinijanggi.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.BoardView
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Move
import com.ryujini.jinijanggi.game.Piece
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.game.WeatherKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** 대국 화면에서 지금 움직이고 있는 알. */
data class MoveAnimationUi(
    val move: Move,
    val piece: Piece,
    val captured: Piece?,
    val progress: Float
)

/**
 * 나무 장기판과 팔각 장기알을 직접 그립니다.
 * - 테마 3종(판·알)을 골라 그 자리에서 바꿀 수 있습니다.
 * - 사용자가 고른 진영은 항상 화면 아래쪽에 옵니다.
 * - 알은 옆면 두께·바닥 그림자·윗면 하이라이트로 도톰한 나무 알처럼 그립니다.
 */
@Composable
fun JanggiBoardView(
    board: Board,
    selected: Int?,
    targets: List<Move>,
    lastMove: Move?,
    hint: Move?,
    checkSide: Side?,
    userSide: Side,
    boardStyle: BoardStyle = BoardStyle.PRESSED_WOOD,
    pieceStyle: PieceStyle = PieceStyle.IVORY_3D,
    anim: MoveAnimationUi? = null,
    /** 차가 잡힐 때 퍼지는 충격파의 진행(0 = 없음, 1 = 다 퍼져 사라짐). */
    impact: Float = 0f,
    /** 임팩트가 시작될 때마다 늘어나는 신호(파편 모양을 새로 만드는 씨앗). */
    impactEvent: Int = 0,
    /** 차가 잡힌 자리(판 번호 0..89). 이 자리에서 충격파가 퍼집니다. -1 이면 그리지 않습니다. */
    impactPos: Int = -1,
    /** 마지막 수가 떨어진 직후의 짧은 강조 맥박(0 = 막 떨어짐, 1 = 잦아듦). */
    landPulse: Float = 1f,
    /** 대국 중 찾아오는 날씨 — 판 가장자리에 눈·물기가 살짝 묻습니다. */
    weather: WeatherKind = WeatherKind.NONE,
    /** 판에 묻은 정도(0~1). 스멀스멀 올라갔다가 서서히 녹습니다. */
    wet: Float = 0f,
    weatherSeed: Int = 0,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val pulse by rememberInfiniteTransition(label = "check").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(780), RepeatMode.Reverse),
        label = "pulse"
    )

    // 참고 사진과 같은 원목 텍스처와 팔각 알 스프라이트(없으면 예전처럼 직접 그립니다).
    val res = LocalContext.current.resources
    val sprites = remember(res) { PieceSprites.get(res) }
    val wood = remember(res) { WoodTexture.get(res) }

    val targetIndexes = targets.map { Rules.index(it.tx, it.ty) }.toSet()
    val checkIndex = checkSide?.let { board.kingSquare(it) } ?: -1
    val onDark = boardStyle.face[1].luminance() < 0.42f
    // 이동 가능한 빈 칸은 작은 주황-붉은 4모서리 브래킷, 잡을 수 있는 알은 얇은 링.
    val targetColor = if (onDark) Color(0xFFFF8F4D) else Color(0xFFE2551B)
    val pickColor = targetColor

    // 판을 누를 때 쓰는 콜백은 늘 **가장 최근 것**을 씁니다.
    // (pointerInput 은 key 가 그대로면 블록을 다시 시작하지 않아, 예전에는 처음 만든 콜백이 남아
    //  복기 화면의 '놓아보기'가 켜진 뒤에도 눌러도 아무 일이 없었습니다.)
    val currentOnTap by rememberUpdatedState(onTap)

    Canvas(
        modifier = modifier.pointerInput(userSide, board, boardStyle) {
            detectTapGestures { point ->
                val gw = size.width.toFloat()
                val gh = size.height.toFloat()
                val geo = Geo(gw, gh, boardDepth(boardStyle, gw, gh))
                val hit = geo.hit(point, userSide)
                if (hit >= 0) currentOnTap(hit)
            }
        }
    ) {
        val geo = Geo(size.width, size.height, boardDepth(boardStyle, size.width, size.height))

        // 판과 알을 그리는 한 벌의 그림 — 마지막 수 표시·충격파는 이 위에 따로 얹습니다.
        val scene: DrawScope.() -> Unit = {
            drawBoardWood(geo, boardStyle, wood)
            drawGrid(geo, boardStyle)
            drawPalaces(geo, boardStyle)
            drawFlowerDots(geo, boardStyle)
            // 날씨 — 판 나무 위에 눈·물기가 살짝 묻힙니다(알·격자선보다 아래에 그려 가리지 않습니다).
            drawBoardWeather(geo, weather, wet, weatherSeed)
            drawLastMoveUnder(geo, boardStyle, lastMove, userSide)
            if (hint != null && !hint.isPass) drawHint(geo, hint, userSide)

            // 선택한 알의 발광 — 사진처럼 알 둘레로 파란 빛이 번지게
            if (selected != null) {
                val c = geo.point(Rules.xOf(selected), Rules.yOf(selected), userSide)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF3D7BFF).copy(alpha = 0.50f),
                            Color(0xFF3D7BFF).copy(alpha = 0.22f),
                            Color(0x00000000)
                        ),
                        center = c,
                        radius = geo.cell * 1.02f
                    ),
                    radius = geo.cell * 1.02f,
                    center = c
                )
                if (!boardStyle.photo) {
                    drawCircle(Ink.gold.copy(alpha = 0.85f), geo.cell * 0.545f, c, style = Stroke(geo.cell * 0.05f))
                    drawCircle(Color(0xFF8FB6FF).copy(alpha = 0.55f), geo.cell * 0.60f, c, style = Stroke(geo.cell * 0.022f))
                }
            }

            val animTo = anim?.let { Rules.index(it.move.tx, it.move.ty) } ?: -1
            val animating = anim != null && anim.progress < 1f

            drawPieces(
                geo = geo,
                board = board,
                selected = selected,
                userSide = userSide,
                targets = targetIndexes,
                pieceStyle = pieceStyle,
                sprites = sprites,
                pickColor = pickColor,
                skipIndex = if (animating) animTo else -1,
                pulse = pulse
            )

            // 미끄러져 가는 알
            if (animating && anim != null) {
                val t = easeInOut(anim.progress)
                val from = geo.point(anim.move.fx, anim.move.fy, userSide)
                val to = geo.point(anim.move.tx, anim.move.ty, userSide)
                val pos = Offset(
                    from.x + (to.x - from.x) * t,
                    from.y + (to.y - from.y) * t - kotlin.math.sin(Math.PI * t).toFloat() * geo.cell * 0.09f
                )
                if (anim.captured != null) {
                    drawPiece(geo, anim.captured, to, geo.cell, pieceStyle, sprites, alpha = (1f - t) * 0.7f)
                }
                drawPiece(geo, anim.piece, pos, geo.cell, pieceStyle, sprites)
            }

            // 직전 수 표시는 알 위에 따로 얹습니다(drawLastMoveOver).

            // 장군 표시
            if (checkIndex >= 0) {
                val c = geo.point(Rules.xOf(checkIndex), Rules.yOf(checkIndex), userSide)
                val r = geo.cell * (0.52f + 0.06f * pulse)
                drawCircle(
                    Color(0xFFE24A45).copy(alpha = 0.22f + 0.45f * pulse),
                    r,
                    c,
                    style = Stroke(width = geo.cell * 0.055f)
                )
            }
        }

        scene()

        // 마지막 수 표시는 알 **위에** 얹어, 장기판·알과 어우러지면서도 한눈에 띄게 합니다.
        drawLastMoveOver(geo, board, boardStyle, lastMove, userSide, landPulse)

        // 차가 잡힌 순간 — 잡힌 자리에서 충격파·섬광·파편이 한 번 퍼지고 사라집니다.
        if (impact > 0.001f) drawChariotImpact(geo, impact, impactEvent, impactPos, userSide)
    }
}

/**
 * 3D 판이면 아래·오른쪽에 남겨 둘 옆면(두께) 크기(px). 다른 판은 0.
 * 판면이 그만큼 줄어들지만 칸은 다시 계산되므로 칸 간격·글자 크기는 그대로입니다.
 */
internal fun boardDepth(style: BoardStyle, w: Float, h: Float): Float =
    if (style.threeD) min(w, h) * 0.026f else 0f

private fun easeInOut(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/* ---------------- 차(車)가 잡힐 때의 충격파 임팩트 ---------------- */

/**
 * 차가 잡힌 자리에서 **한 번 크게 터지는 충격파**를 그립니다.
 *
 * 예전(v1.0.13 까지)의 '판 쪼개짐'은 판 그림을 찍어 조각내는 방식이라 화면이 지저분해지고
 * 조각 이음매가 눈에 띄었습니다. v1.0.14 부터는 판을 건드리지 않고, 잡힌 자리 위에
 * **짧은 섬광 → 두 겹 충격파 테 → 사방으로 튀는 불꽃·파편**만 얹어 묵직하고 깔끔하게 보여 줍니다.
 *
 * [progress] 는 0(터지기 직전) → 1(다 퍼져 사라짐) 이고, 1 이 되면 아무것도 남지 않습니다.
 */
private fun DrawScope.drawChariotImpact(
    geo: Geo,
    progress: Float,
    seed: Int,
    pos: Int,
    userSide: Side
) {
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0.001f || p >= 0.999f) return
    val safePos = if (pos >= 0) pos else Rules.index(Board.WIDTH / 2, Board.HEIGHT / 2)
    val c = geo.point(Rules.xOf(safePos), Rules.yOf(safePos), userSide)
    val cell = geo.cell
    val fade = 1f - p
    // 퍼져 나가는 정도 — 처음엔 빠르게, 끝에서 부드럽게 잦아듭니다.
    val e = 1f - (1f - p) * (1f - p)
    val rnd = Random(seed * 9173 + safePos * 53 + 7)

    // 0) 찰나의 섬광 — 잡힌 자리가 하얗게 번쩍입니다(아주 짧게).
    val flash = (1f - p / 0.30f).coerceIn(0f, 1f)
    if (flash > 0f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.90f * flash),
                    Color(0xFFFFE7A8).copy(alpha = 0.55f * flash),
                    Color(0x00FFE7A8)
                ),
                center = c,
                radius = cell * 1.05f
            ),
            radius = cell * 1.05f,
            center = c
        )
    }

    // 1) 충격파 테 두 겹 — 바깥은 묵직한 금빛, 안쪽은 밝은 흰빛.
    val outerR = cell * (0.30f + 2.55f * e)
    drawCircle(
        color = Color(0xFF241505).copy(alpha = 0.30f * fade),
        radius = outerR,
        center = c,
        style = Stroke(width = cell * 0.15f * fade + 1.2f)
    )
    drawCircle(
        color = Color(0xFFFFD06A).copy(alpha = 0.88f * fade),
        radius = outerR,
        center = c,
        style = Stroke(width = cell * 0.105f * fade + 1.2f)
    )
    drawCircle(
        color = Color(0xFFFFF3D0).copy(alpha = 0.60f * fade),
        radius = cell * (0.22f + 1.55f * e),
        center = c,
        style = Stroke(width = cell * 0.052f * fade + 1f)
    )

    // 2) 가운데에 남는 잔광 — 맞은 자리가 아직 뜨겁습니다.
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFD98A).copy(alpha = 0.34f * fade),
                Color(0x00FFD98A)
            ),
            center = c,
            radius = cell * 0.85f
        ),
        radius = cell * 0.85f,
        center = c
    )

    // 3) 사방으로 튀는 불꽃 — 잡힌 자리에서 바깥으로 뻗었다가 사라집니다.
    val rays = 14
    for (i in 0 until rays) {
        val ang = (i / rays.toFloat()) * 2f * PI.toFloat() + rnd.nextFloat() * 0.22f
        val start = cell * (0.28f + 0.80f * e)
        val len = cell * (0.12f + 0.60f * fade) * (0.55f + rnd.nextFloat() * 0.85f)
        val x0 = c.x + kotlin.math.cos(ang) * start
        val y0 = c.y + kotlin.math.sin(ang) * start
        val x1 = c.x + kotlin.math.cos(ang) * (start + len)
        val y1 = c.y + kotlin.math.sin(ang) * (start + len)
        drawLine(
            color = Color(0xFFFFE7A8).copy(alpha = 0.80f * fade),
            start = Offset(x0, y0),
            end = Offset(x1, y1),
            strokeWidth = cell * 0.048f * fade + 1f,
            cap = StrokeCap.Round
        )
    }

    // 4) 작은 파편 — 살짝 아래로 떨어지는 느낌으로 흩어집니다.
    repeat(8) {
        val ang = rnd.nextFloat() * 2f * PI.toFloat()
        val dist = cell * (0.35f + 1.30f * e) * (0.55f + rnd.nextFloat() * 0.7f)
        val drop = cell * 0.45f * p * p
        val x = c.x + kotlin.math.cos(ang) * dist
        val y = c.y + kotlin.math.sin(ang) * dist + drop
        val r = cell * (0.020f + rnd.nextFloat() * 0.022f) * (0.4f + fade)
        drawCircle(Color(0xFFFFD06A).copy(alpha = 0.70f * fade), r, Offset(x, y))
    }
}

/* ---------------- 판 그리기 ---------------- */

private class Geo(val w: Float, val h: Float, val depth: Float = 0f) {
    /** 판 바깥 원목 여백 — 알이 잘리지 않을 만큼만 아주 얇게 남깁니다. */
    val frame = min(w, h) * 0.010f
    /** 판면 — 3D 판은 아래·오른쪽에 옆면 두께([depth])만큼 자리를 비워 둡니다. */
    val face = Rect(frame, frame, w - frame - depth, h - frame - depth)

    /**
     * 한 칸 크기.
     * 가장자리 알은 교차점에서 반 칸(0.5) 바깥까지 차지하므로
     * 가로 8칸 + 양옆 반 칸 = 9칸, 세로 9칸 + 위아래 반 칸 = 10칸으로 계산해
     * 판과 알이 화면에 최대한 꽉 차면서도 잘리지 않게 합니다.
     */
    val cell = min(face.width / 9f, face.height / 10f)
    val ox = face.left + (face.width - 8f * cell) / 2f
    val oy = face.top + (face.height - 9f * cell) / 2f

    fun point(x: Int, y: Int, userSide: Side): Offset {
        val sx = BoardView.screenCol(x, userSide)
        val sy = BoardView.screenRow(y, userSide)
        return Offset(ox + sx * cell, oy + sy * cell)
    }

    /** 화면 좌표를 판 번호(0..89)로. 가까운 교차점에서 너무 멀면 -1. */
    fun hit(p: Offset, userSide: Side): Int {
        val col = ((p.x - ox) / cell).roundToInt()
        val row = ((p.y - oy) / cell).roundToInt()
        if (col !in 0..8 || row !in 0..9) return -1
        val cx = ox + col * cell
        val cy = oy + row * cell
        if (abs(p.x - cx) > cell * 0.62f || abs(p.y - cy) > cell * 0.62f) return -1
        val x = BoardView.boardCol(col, userSide)
        val y = BoardView.boardRow(row, userSide)
        return Rules.index(x, y)
    }
}

private fun DrawScope.drawBoardWood(geo: Geo, style: BoardStyle, wood: ImageBitmap?) {
    if (style.threeD) {
        drawBoardWood3d(geo, style, wood)
        return
    }
    if (style.photo && wood != null) {
        // 사진과 같은 원목 텍스처 한 장을 판 전체에 깝니다(격자는 그 위에 그립니다).
        val radius = CornerRadius(geo.frame * 1.6f)
        val outline = Path().apply {
            addRoundRect(RoundRect(0.6f, 0.6f, geo.w - 0.6f, geo.h - 0.6f, radius, radius))
        }
        clipPath(outline) {
            drawImage(
                image = wood,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(wood.width, wood.height),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(geo.w.roundToInt(), geo.h.roundToInt()),
                filterQuality = FilterQuality.High
            )
        }
        // 바깥 테두리는 **얇은 한 줄** — 안쪽에 은은한 빛 한 줄만 더해 정갈한 입체감을 냅니다.
        drawPath(
            outline,
            style.frameEdge.copy(alpha = 0.80f),
            style = Stroke(width = 2.0f)
        )
        drawPath(
            Path().apply {
                addRoundRect(RoundRect(2.2f, 2.2f, geo.w - 2.2f, geo.h - 2.2f, radius, radius))
            },
            Color.White.copy(alpha = 0.13f),
            style = Stroke(width = 1.0f)
        )
        return
    }

    // 바깥 원목 테
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = style.frame,
            start = Offset(0f, 0f),
            end = Offset(geo.w, geo.h)
        ),
        cornerRadius = CornerRadius(geo.frame * 0.9f)
    )
    drawRoundRect(
        color = style.frameEdge.copy(alpha = 0.6f),
        topLeft = Offset(1.2f, 1.2f),
        size = Size(geo.w - 2.4f, geo.h - 2.4f),
        cornerRadius = CornerRadius(geo.frame * 0.9f),
        style = Stroke(width = 1.4f)
    )
    // 판면
    drawRoundRect(
        brush = Brush.verticalGradient(colors = style.face),
        topLeft = geo.face.topLeft,
        size = geo.face.size,
        cornerRadius = CornerRadius(geo.frame * 0.35f)
    )
    // 나뭇결
    clipRect(geo.face.left, geo.face.top, geo.face.right, geo.face.bottom) {
        val rnd = Random(20261129)
        repeat(34) {
            val y0 = geo.face.top + rnd.nextFloat() * geo.face.height
            val amp = geo.cell * (0.05f + rnd.nextFloat() * 0.22f)
            val path = Path()
            path.moveTo(geo.face.left - 4f, y0)
            var x = geo.face.left - 4f
            var up = rnd.nextBoolean()
            while (x < geo.face.right + 4f) {
                val nx = x + geo.face.width / 5f
                val ny = y0 + (if (up) -amp else amp) * rnd.nextFloat()
                path.quadraticBezierTo((x + nx) / 2f, ny + amp * 0.6f, nx, ny)
                x = nx
                up = !up
            }
            val isLight = rnd.nextBoolean()
            drawPath(
                path,
                color = (if (isLight) style.grainLight else style.grainDark)
                    .copy(alpha = 0.03f + rnd.nextFloat() * 0.05f),
                style = Stroke(width = geo.cell * (0.02f + rnd.nextFloat() * 0.03f), cap = StrokeCap.Round)
            )
        }
        // 가장자리 어둡게(비네팅)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color(0x224A2C10)),
                center = Offset(geo.w / 2f, geo.h / 2f),
                radius = geo.w * 0.72f
            ),
            topLeft = geo.face.topLeft,
            size = geo.face.size
        )
    }
    // 판면 테두리
    drawRoundRect(
        color = style.border.copy(alpha = 0.55f),
        topLeft = geo.face.topLeft,
        size = geo.face.size,
        cornerRadius = CornerRadius(geo.frame * 0.35f),
        style = Stroke(width = 1.6f)
    )
}

/* ---------------- 3D 판 ---------------- */

/**
 * 3D 원목 판 — 위에서 내려다보는 정면 각도는 그대로 두고, 판만 두껍게 만듭니다.
 *
 *  1. 바닥 그림자 — 판이 살짝 떠서 놓인 느낌
 *  2. 옆면(두께) — 판면을 오른쪽·아래로 밀어 그린 어두운 나무 단면
 *  3. 판면 — 원목 텍스처 + 가장자리로 꺾이는 빛과 그늘
 *  4. 베벨 테두리 — 위·왼쪽은 밝게, 아래·오른쪽은 어둡게
 */
private fun DrawScope.drawBoardWood3d(geo: Geo, style: BoardStyle, wood: ImageBitmap?) {
    val d = geo.depth
    val f = geo.face
    val radius = CornerRadius(min(f.width, f.height) * 0.030f)

    fun outlineOf(r: Rect) = Path().apply {
        addRoundRect(RoundRect(r.left, r.top, r.right, r.bottom, radius, radius))
    }

    // 1) 바닥 그림자
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.38f),
        topLeft = Offset(f.left + d * 0.50f, f.top + d * 1.00f),
        size = Size(f.width + d * 0.45f, f.height + d * 0.35f),
        cornerRadius = radius
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.18f),
        topLeft = Offset(f.left + d * 1.05f, f.top + d * 1.55f),
        size = Size(f.width + d * 0.10f, f.height + d * 0.02f),
        cornerRadius = radius
    )

    // 2) 옆면(두께)
    val side = Rect(f.left + d, f.top + d, f.right + d, f.bottom + d)
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFA97A38), Color(0xFF7A5223), Color(0xFF3A2409)),
            start = Offset(side.left, side.top),
            end = Offset(side.right, side.bottom)
        ),
        topLeft = side.topLeft,
        size = side.size,
        cornerRadius = radius
    )
    clipRect(side.left, side.top, side.right, side.bottom) {
        // 옆면 나뭇결 — 가로로 길게 흐르는 결
        val rnd = Random(20261202)
        repeat(10) {
            val y = side.top + rnd.nextFloat() * side.height
            drawLine(
                color = Color(0xFF2C1A06).copy(alpha = 0.14f + rnd.nextFloat() * 0.16f),
                start = Offset(side.left + 2f, y),
                end = Offset(side.right - 2f, y + (rnd.nextFloat() - 0.5f) * 7f),
                strokeWidth = 1f + rnd.nextFloat() * 1.8f
            )
        }
        // 아래로 갈수록 그늘이 짙어집니다.
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0x00000000), Color.Black.copy(alpha = 0.40f)),
                startY = side.top + side.height * 0.30f,
                endY = side.bottom
            ),
            topLeft = side.topLeft,
            size = side.size
        )
    }
    // 옆면 바깥 모서리의 밝은 한 줄
    drawRoundRect(
        color = Color(0xFFFFE0A6).copy(alpha = 0.20f),
        topLeft = Offset(side.left + 0.8f, side.top + 0.8f),
        size = Size(side.width - 1.6f, side.height - 1.6f),
        cornerRadius = radius,
        style = Stroke(width = 1.2f)
    )

    // 3) 판면
    val facePath = outlineOf(f)
    clipPath(facePath) {
        if (style.photo && wood != null) {
            drawImage(
                image = wood,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(wood.width, wood.height),
                dstOffset = IntOffset(f.left.roundToInt(), f.top.roundToInt()),
                dstSize = IntSize(f.width.roundToInt(), f.height.roundToInt()),
                filterQuality = FilterQuality.High
            )
        } else {
            drawRect(Brush.verticalGradient(style.face, startY = f.top, endY = f.bottom))
        }
        // 나뭇결
        val rnd = Random(20261129)
        repeat(30) {
            val y0 = f.top + rnd.nextFloat() * f.height
            val amp = geo.cell * (0.05f + rnd.nextFloat() * 0.22f)
            val path = Path()
            path.moveTo(f.left - 4f, y0)
            var x = f.left - 4f
            var up = rnd.nextBoolean()
            while (x < f.right + 4f) {
                val nx = x + f.width / 5f
                val ny = y0 + (if (up) -amp else amp) * rnd.nextFloat()
                path.quadraticBezierTo((x + nx) / 2f, ny + amp * 0.6f, nx, ny)
                x = nx
                up = !up
            }
            val isLight = rnd.nextBoolean()
            drawPath(
                path,
                color = (if (isLight) style.grainLight else style.grainDark)
                    .copy(alpha = 0.03f + rnd.nextFloat() * 0.05f),
                style = Stroke(width = geo.cell * (0.02f + rnd.nextFloat() * 0.03f), cap = StrokeCap.Round)
            )
        }
        // 판 가장자리로 꺾이는 그늘(아래·오른쪽)과 왼쪽 위에서 드는 빛
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0x00000000), Color(0x332A1604)),
                startY = f.bottom - f.height * 0.28f,
                endY = f.bottom
            ),
            topLeft = f.topLeft,
            size = f.size
        )
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(Color(0x00000000), Color(0x2A2A1604)),
                startX = f.right - f.width * 0.20f,
                endX = f.right
            ),
            topLeft = f.topLeft,
            size = f.size
        )
        drawRect(
            brush = Brush.linearGradient(
                listOf(Color(0x1EFFFFFF), Color(0x00FFFFFF)),
                start = f.topLeft,
                end = Offset(f.right, f.bottom)
            ),
            topLeft = f.topLeft,
            size = f.size
        )
    }

    // 4) 베벨 테두리 — 위·왼쪽 밝게, 아래·오른쪽 어둡게
    drawPath(facePath, Color(0xFF2E1D07).copy(alpha = 0.85f), style = Stroke(width = 2.0f))
    drawLine(
        Color(0xFFFFEDC6).copy(alpha = 0.34f),
        Offset(f.left + 1.6f, f.bottom - 1.6f),
        Offset(f.left + 1.6f, f.top + 1.6f),
        2.2f
    )
    drawLine(
        Color(0xFFFFEDC6).copy(alpha = 0.30f),
        Offset(f.left + 1.6f, f.top + 1.6f),
        Offset(f.right - 1.6f, f.top + 1.6f),
        2.2f
    )
    drawLine(
        Color(0xFF1A0F03).copy(alpha = 0.48f),
        Offset(f.right - 1.6f, f.top + 1.6f),
        Offset(f.right - 1.6f, f.bottom - 1.6f),
        2.0f
    )
    drawLine(
        Color(0xFF1A0F03).copy(alpha = 0.48f),
        Offset(f.left + 1.6f, f.bottom - 1.6f),
        Offset(f.right - 1.6f, f.bottom - 1.6f),
        2.0f
    )
}

/* ---------------- 날씨 (눈·물기) ---------------- */

/**
 * 대국 중 날씨가 판 나무에 남기는 자국.
 *
 * - 눈: 판 가장자리에 **아주 얕게** 눈이 쌓이고, 나무 위에 잔 눈송이가 보입니다.
 * - 비: 가장자리와 판 위에 맑은 물방울·물기가 은은하게 맺힙니다.
 *
 * 격자선과 알을 가리지 않도록 **가장자리 띠** 안쪽으로만 그리고, 모두 옅게 깔립니다.
 * [wet] 이 1 에서 0 으로 줄면 서서히 녹아/말라 사라집니다.
 */
private fun DrawScope.drawBoardWeather(geo: Geo, kind: WeatherKind, wet: Float, seed: Int) {
    val w = wet.coerceIn(0f, 1f)
    if (kind == WeatherKind.NONE || w <= 0.01f) return
    val rnd = Random(seed * 71 + 13)
    val band = geo.cell * 0.46f
    val left = geo.face.left
    val top = geo.face.top
    val right = geo.face.right
    val bottom = geo.face.bottom
    val white = Color.White

    when (kind) {
        WeatherKind.SNOW -> {
            val peak = 0.44f * w
            // 위·아래 가장자리 — 안쪽으로 옅어지는 눈
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(white.copy(alpha = peak), Color(0x00FFFFFF)),
                    startY = top, endY = top + band * 1.7f
                ),
                topLeft = Offset(left, top),
                size = Size(right - left, band * 1.7f)
            )
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0x00FFFFFF), white.copy(alpha = peak * 0.92f)),
                    startY = bottom - band * 1.7f, endY = bottom
                ),
                topLeft = Offset(left, bottom - band * 1.7f),
                size = Size(right - left, band * 1.7f)
            )
            // 왼·오른 가장자리
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(white.copy(alpha = peak * 0.85f), Color(0x00FFFFFF)),
                    startX = left, endX = left + band * 1.5f
                ),
                topLeft = Offset(left, top),
                size = Size(band * 1.5f, bottom - top)
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0x00FFFFFF), white.copy(alpha = peak * 0.85f)),
                    startX = right - band * 1.5f, endX = right
                ),
                topLeft = Offset(right - band * 1.5f, top),
                size = Size(band * 1.5f, bottom - top)
            )
            // 가장자리 근처에 붙은 잔 눈송이 — 아주 작고 옅게
            repeat(46) {
                val nearTop = rnd.nextBoolean()
                val y = if (nearTop) top + rnd.nextFloat() * band * 1.4f
                else bottom - rnd.nextFloat() * band * 1.4f
                val x = left + rnd.nextFloat() * (right - left)
                val r = geo.cell * (0.018f + rnd.nextFloat() * 0.030f)
                drawCircle(white.copy(alpha = (0.30f + rnd.nextFloat() * 0.35f) * w), r, Offset(x, y))
            }
            repeat(18) {
                val nearLeft = rnd.nextBoolean()
                val x = if (nearLeft) left + rnd.nextFloat() * band
                else right - rnd.nextFloat() * band
                val y = top + rnd.nextFloat() * (bottom - top)
                val r = geo.cell * (0.016f + rnd.nextFloat() * 0.026f)
                drawCircle(white.copy(alpha = (0.26f + rnd.nextFloat() * 0.30f) * w), r, Offset(x, y))
            }
        }

        WeatherKind.RAIN -> {
            // 은은한 물기 — 가장자리 안쪽으로 살짝 젖은 광택
            val sheen = 0.16f * w
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFDCF0F7).copy(alpha = sheen), Color(0x00FFFFFF)),
                    startY = top, endY = top + band * 2.2f
                ),
                topLeft = Offset(left, top),
                size = Size(right - left, band * 2.2f)
            )
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0x00FFFFFF), Color(0xFFDCF0F7).copy(alpha = sheen)),
                    startY = bottom - band * 2.2f, endY = bottom
                ),
                topLeft = Offset(left, bottom - band * 2.2f),
                size = Size(right - left, band * 2.2f)
            )
            // 맑은 물방울 — 가장자리 근처에 은은하게
            repeat(40) {
                val nearTop = rnd.nextBoolean()
                val y = if (nearTop) top + rnd.nextFloat() * band * 1.8f
                else bottom - rnd.nextFloat() * band * 1.8f
                val x = left + rnd.nextFloat() * (right - left)
                val r = geo.cell * (0.020f + rnd.nextFloat() * 0.038f)
                val a = (0.28f + rnd.nextFloat() * 0.30f) * w
                drawCircle(Color(0xFFEAF6FB).copy(alpha = a * 0.75f), r, Offset(x, y))
                drawCircle(Color(0xFFFFFFFF).copy(alpha = a), r * 0.55f, Offset(x - r * 0.22f, y - r * 0.28f))
            }
            // 판 위쪽의 아주 옅은 물기 자국
            repeat(9) {
                val x = left + rnd.nextFloat() * (right - left)
                val y = top + rnd.nextFloat() * (bottom - top)
                val r = geo.cell * (0.10f + rnd.nextFloat() * 0.16f)
                drawCircle(Color(0xFFCFE9F2).copy(alpha = 0.07f * w), r, Offset(x, y))
            }
        }

        WeatherKind.CHERRY -> {
            // 분홍 빛이 가장자리에 은은하게 번집니다.
            val tint = 0.14f * w
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFFFC9D9).copy(alpha = tint), Color(0x00FFFFFF)),
                    startY = top, endY = top + band * 2.0f
                ),
                topLeft = Offset(left, top),
                size = Size(right - left, band * 2.0f)
            )
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0x00FFFFFF), Color(0xFFFFC9D9).copy(alpha = tint)),
                    startY = bottom - band * 2.0f, endY = bottom
                ),
                topLeft = Offset(left, bottom - band * 2.0f),
                size = Size(right - left, band * 2.0f)
            )
            // 가장자리에 내려앉은 꽃잎
            repeat(26) {
                val nearTop = rnd.nextBoolean()
                val y = if (nearTop) top + rnd.nextFloat() * band * 1.5f
                else bottom - rnd.nextFloat() * band * 1.5f
                val x = left + rnd.nextFloat() * (right - left)
                val r = geo.cell * (0.018f + rnd.nextFloat() * 0.030f)
                val tone = if (rnd.nextBoolean()) 0xFFFFC2D4.toInt() else 0xFFFFD9E4.toInt()
                val color = Color(tone).copy(alpha = (0.30f + rnd.nextFloat() * 0.30f) * w)
                rotate((rnd.nextFloat() - 0.5f) * 150f, pivot = Offset(x, y)) {
                    drawPath(petalPath(Offset(x, y), r), color)
                }
            }
            repeat(9) {
                val nearLeft = rnd.nextBoolean()
                val x = if (nearLeft) left + rnd.nextFloat() * band * 1.2f
                else right - rnd.nextFloat() * band * 1.2f
                val y = top + rnd.nextFloat() * (bottom - top)
                val r = geo.cell * (0.016f + rnd.nextFloat() * 0.026f)
                val color = Color(0xFFFFC2D4).copy(alpha = (0.26f + rnd.nextFloat() * 0.26f) * w)
                rotate((rnd.nextFloat() - 0.5f) * 150f, pivot = Offset(x, y)) {
                    drawPath(petalPath(Offset(x, y), r), color)
                }
            }
        }

        WeatherKind.LEAF -> {
            // 따뜻한 가을빛이 가장자리에 번집니다.
            val tint = 0.10f * w
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFE9B45E).copy(alpha = tint), Color(0x00FFFFFF)),
                    startY = top, endY = top + band * 2.2f
                ),
                topLeft = Offset(left, top),
                size = Size(right - left, band * 2.2f)
            )
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0x00FFFFFF), Color(0xFFE9B45E).copy(alpha = tint)),
                    startY = bottom - band * 2.2f, endY = bottom
                ),
                topLeft = Offset(left, bottom - band * 2.2f),
                size = Size(right - left, band * 2.2f)
            )
            // 가장자리에 떨어진 낙엽
            val tones = intArrayOf(
                0xFF8CBE62.toInt(), 0xFFE3A63F.toInt(), 0xFFCB6B33.toInt(), 0xFFA8442E.toInt()
            )
            repeat(16) {
                val nearTop = rnd.nextBoolean()
                val y = if (nearTop) top + rnd.nextFloat() * band * 1.6f
                else bottom - rnd.nextFloat() * band * 1.6f
                val x = left + rnd.nextFloat() * (right - left)
                val r = geo.cell * (0.024f + rnd.nextFloat() * 0.034f)
                val color = Color(tones[rnd.nextInt(tones.size)])
                    .copy(alpha = (0.34f + rnd.nextFloat() * 0.28f) * w)
                rotate((rnd.nextFloat() - 0.5f) * 170f, pivot = Offset(x, y)) {
                    drawPath(leafPath(Offset(x, y), r), color)
                }
            }
            repeat(7) {
                val nearLeft = rnd.nextBoolean()
                val x = if (nearLeft) left + rnd.nextFloat() * band * 1.2f
                else right - rnd.nextFloat() * band * 1.2f
                val y = top + rnd.nextFloat() * (bottom - top)
                val r = geo.cell * (0.020f + rnd.nextFloat() * 0.030f)
                val color = Color(tones[rnd.nextInt(tones.size)])
                    .copy(alpha = (0.28f + rnd.nextFloat() * 0.24f) * w)
                rotate((rnd.nextFloat() - 0.5f) * 170f, pivot = Offset(x, y)) {
                    drawPath(leafPath(Offset(x, y), r), color)
                }
            }
        }

        WeatherKind.NONE -> Unit
    }
}

private fun DrawScope.drawGrid(geo: Geo, style: BoardStyle) {
    val line = style.line
    val thin = geo.cell * (if (style.photo) 0.017f else 0.028f)
    val alpha = if (style.photo) 0.92f else 0.8f

    // 3D 판은 선을 음각으로 파인 것처럼 — 한쪽에 밝은 빛, 다른 쪽에 그늘을 남깁니다.
    val engraved = style.threeD
    fun groove(a: Offset, b: Offset, width: Float = thin, bright: Boolean = true) {
        if (engraved) {
            val hl = if (bright) Color(0xFFFFE7B8).copy(alpha = 0.30f) else Color(0xFF1A0F03).copy(alpha = 0.28f)
            drawLine(hl, Offset(a.x - 0.8f, a.y - 0.8f), Offset(b.x - 0.8f, b.y - 0.8f), width * 0.9f)
        }
        drawLine(line.copy(alpha = alpha), a, b, width)
    }

    for (i in 0..8) {
        val x = geo.ox + i * geo.cell
        groove(
            Offset(x, geo.oy),
            Offset(x, geo.oy + 9 * geo.cell)
        )
    }
    for (j in 0..9) {
        val y = geo.oy + j * geo.cell
        groove(
            Offset(geo.ox, y),
            Offset(geo.ox + 8 * geo.cell, y)
        )
    }
    // 굵은 외곽 — 사진 속 판은 격자선 굵기가 모두 같습니다.
    if (!style.photo) {
        drawRect(
            color = style.heavyLine.copy(alpha = 0.9f),
            topLeft = Offset(geo.ox, geo.oy),
            size = Size(8 * geo.cell, 9 * geo.cell),
            style = Stroke(width = geo.cell * 0.075f)
        )
    }
}

private fun DrawScope.drawPalaces(geo: Geo, style: BoardStyle) {
    val color = style.line.copy(alpha = if (style.photo) 0.92f else 0.8f)
    val width = geo.cell * (if (style.photo) 0.017f else 0.028f)
    for (cy in intArrayOf(1, 8)) {
        val top = geo.oy + (cy - 1) * geo.cell
        val bottom = geo.oy + (cy + 1) * geo.cell
        val left = geo.ox + 3 * geo.cell
        val right = geo.ox + 5 * geo.cell
        if (style.threeD) {
            val hl = Color(0xFFFFE7B8).copy(alpha = 0.30f)
            drawLine(hl, Offset(left - 0.8f, top - 0.8f), Offset(right - 0.8f, bottom - 0.8f), width * 0.9f)
            drawLine(hl, Offset(right - 0.8f, top - 0.8f), Offset(left - 0.8f, bottom - 0.8f), width * 0.9f)
        }
        drawLine(color, Offset(left, top), Offset(right, bottom), width)
        drawLine(color, Offset(right, top), Offset(left, bottom), width)
    }
}

private fun DrawScope.drawFlowerDots(geo: Geo, style: BoardStyle) {
    if (style.photo) {
        // 사진처럼 화점은 동그라미가 아니라 작은 × 표시입니다(졸·병 줄 양 끝).
        val color = style.dot.copy(alpha = 0.9f)
        val w = geo.cell * 0.017f
        val arm = geo.cell * 0.085f
        for (x in intArrayOf(0, 8)) for (y in intArrayOf(3, 6)) {
            val c = Offset(geo.ox + x * geo.cell, geo.oy + y * geo.cell)
            if (style.threeD) {
                val hl = Color(0xFFFFE7B8).copy(alpha = 0.30f)
                drawLine(hl, Offset(c.x - arm - 0.8f, c.y - arm - 0.8f), Offset(c.x + arm - 0.8f, c.y + arm - 0.8f), w * 0.9f, cap = StrokeCap.Round)
                drawLine(hl, Offset(c.x - arm - 0.8f, c.y + arm - 0.8f), Offset(c.x + arm - 0.8f, c.y - arm - 0.8f), w * 0.9f, cap = StrokeCap.Round)
            }
            drawLine(color, Offset(c.x - arm, c.y - arm), Offset(c.x + arm, c.y + arm), w, cap = StrokeCap.Round)
            drawLine(color, Offset(c.x - arm, c.y + arm), Offset(c.x + arm, c.y - arm), w, cap = StrokeCap.Round)
        }
        return
    }
    val color = style.dot.copy(alpha = 0.7f)
    val r = geo.cell * 0.07f
    for (x in intArrayOf(1, 7)) for (y in intArrayOf(2, 7)) {
        drawCircle(color, r, Offset(geo.ox + x * geo.cell, geo.oy + y * geo.cell))
    }
}

/* ---------------- 직전 수 표시 (마지막에 둔 수) ---------------- */

private val lastGold = Color(0xFFFFC95E)
private val glowWhite = Color(0xFFFFF6E0)

/**
 * 마지막으로 둔 알의 **아래쪽** 표시 — 판과 어우러지는 은은한 온기.
 *
 * 굵은 테는 여기서 그리지 않습니다. 판 위에서 시인성을 내는 테·브래킷은 알 위에 얹는
 * [drawLastMoveOver] 가 맡고, 여기서는 알 뒤로 번지는 부드러운 빛과 출발 칸 표시만 남깁니다.
 * 그래서 금빛 테가 판 나무·격자선과 부딪히지 않고, 마지막 수만 조용히 도드라집니다.
 */
private fun DrawScope.drawLastMoveUnder(geo: Geo, style: BoardStyle, m: Move?, userSide: Side) {
    if (m == null || m.isPass) return
    val from = geo.point(m.fx, m.fy, userSide)
    val to = geo.point(m.tx, m.ty, userSide)

    // 1) 도착 칸 둘레의 넓고 부드러운 온기 — 하얀 빛에서 금빛으로 잦아듭니다.
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                glowWhite.copy(alpha = if (style.photo) 0.48f else 0.38f),
                lastGold.copy(alpha = 0.30f),
                Color(0x00FFC95E)
            ),
            center = to,
            radius = geo.cell * 1.06f
        ),
        radius = geo.cell * 1.06f,
        center = to
    )

    // 2) 출발 칸 — 크고 또렷한 금빛 고리 하나(어두운 밑테 + 금빛 테 + 가운데 점).
    drawCircle(Color(0xFF2A1B08).copy(alpha = 0.34f), geo.cell * 0.150f, from)
    drawCircle(
        color = lastGold.copy(alpha = 0.90f),
        radius = geo.cell * 0.150f,
        center = from,
        style = Stroke(width = geo.cell * 0.040f)
    )
    drawCircle(lastGold.copy(alpha = 0.60f), geo.cell * 0.088f, from)
}

/**
 * 마지막으로 둔 알의 **위쪽** 강조 — 한눈에 딱 띄되 판과 어우러지게.
 *
 * - 알 바로 바깥에 어두운 헤어라인 + 금빛 테를 겹쳐, 밝은 원목에서도 짙은 판에서도 윤곽이 또렷합니다.
 * - 네 모서리에 짧은 금빛 브래킷을 두어 '어느 칸에 둔 수인지'가 한 번에 읽힙니다.
 * - 수가 떨어진 직후에는 [landPulse] 로 금빛 테가 한 번 퍼지며 잦아듭니다(0 = 막 떨어짐, 1 = 잦아듦).
 */
private fun DrawScope.drawLastMoveOver(
    geo: Geo,
    board: Board,
    style: BoardStyle,
    m: Move?,
    userSide: Side,
    landPulse: Float
) {
    if (m == null || m.isPass) return
    val to = geo.point(m.tx, m.ty, userSide)
    val piece = board.at(m.tx, m.ty)
    val scale = piece?.let { pieceScale(it.kind) } ?: 0.86f
    val r = geo.cell * 0.5f * scale

    // 0) 수가 떨어진 직후 한 번 퍼지는 금빛 물결 — 시선을 끌고 곧 잦아듭니다.
    val p = landPulse.coerceIn(0f, 1f)
    if (p < 0.995f) {
        val e = 1f - (1f - p) * (1f - p)
        drawCircle(
            color = lastGold.copy(alpha = 0.62f * (1f - p)),
            radius = r * (1.05f + 0.60f * e),
            center = to,
            style = Stroke(width = geo.cell * 0.060f * (1f - p) + 1f)
        )
    }

    // 1) 받침 테 — 밝은 판에서는 어두운 헤어라인, 짙은 판에서는 밝은 빛 테로 받쳐
    //    어떤 판·알 색에서도 금빛 테가 떠 보이게 합니다.
    val onDark = style.face[1].luminance() < 0.42f
    drawCircle(
        color = if (onDark) Color(0xFFFFF3D0).copy(alpha = 0.42f)
        else Color(0xFF241505).copy(alpha = 0.62f),
        radius = r * 1.100f,
        center = to,
        style = Stroke(width = geo.cell * 0.070f)
    )
    // 2) 금빛 테 — 알 바로 바깥의 또렷하고 굵은 한 줄.
    drawCircle(
        color = lastGold.copy(alpha = 1f),
        radius = r * 1.070f,
        center = to,
        style = Stroke(width = geo.cell * 0.042f)
    )
    // 3) 테 안쪽의 옅은 흰 빛 — 알과 테 사이가 부드럽게 이어집니다.
    drawCircle(
        color = Color.White.copy(alpha = 0.42f),
        radius = r * 0.995f,
        center = to,
        style = Stroke(width = geo.cell * 0.020f)
    )

    // 4) 칸의 네 모서리에 놓는 길고 굵은 금빛 브래킷 — 어느 칸에 둔 수인지 한눈에 짚어 줍니다.
    val d = geo.cell * 0.525f
    val arm = geo.cell * 0.225f
    val w = geo.cell * 0.045f
    for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
        val cx = to.x + sx * d
        val cy = to.y + sy * d
        val xa = cx - sx * arm
        val ya = cy - sy * arm
        // 어두운 밑선 → 금빛 윗선 순서로 그려 가느다란 입체감을 줍니다.
        val dark = Color(0xFF241505).copy(alpha = 0.52f)
        drawLine(dark, Offset(xa, cy), Offset(cx, cy), w * 1.45f, cap = StrokeCap.Round)
        drawLine(dark, Offset(cx, cy), Offset(cx, ya), w * 1.45f, cap = StrokeCap.Round)
        drawLine(lastGold.copy(alpha = 1f), Offset(xa, cy), Offset(cx, cy), w, cap = StrokeCap.Round)
        drawLine(lastGold.copy(alpha = 1f), Offset(cx, cy), Offset(cx, ya), w, cap = StrokeCap.Round)
    }
}

/**
 * 이동 가능한 빈 칸 표시 — 작고 깔끔한 주황-붉은 4모서리 브래킷.
 * 예전의 크고 투박한 괄호보다 짧고 얇게 그려, 판 위에서 표시만 조용히 도드라집니다.
 */
private fun DrawScope.drawTargetBrackets(c: Offset, cell: Float, color: Color) {
    val d = cell * 0.315f      // 모서리까지의 거리 — 알보다 작게
    val arm = cell * 0.140f    // 브래킷 한쪽 길이
    val w = cell * 0.031f      // 선 굵기
    for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
        val cx = c.x + sx * d
        val cy = c.y + sy * d
        drawLine(
            color.copy(alpha = 0.92f),
            Offset(cx - sx * arm, cy),
            Offset(cx, cy),
            w,
            cap = StrokeCap.Round
        )
        drawLine(
            color.copy(alpha = 0.92f),
            Offset(cx, cy),
            Offset(cx, cy - sy * arm),
            w,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawHint(geo: Geo, m: Move, userSide: Side) {
    val from = geo.point(m.fx, m.fy, userSide)
    val to = geo.point(m.tx, m.ty, userSide)
    val color = Color(0xFF22A98A)
    val dash = PathEffect.dashPathEffect(floatArrayOf(geo.cell * 0.16f, geo.cell * 0.12f), 0f)
    drawLine(color, from, to, geo.cell * 0.055f, cap = StrokeCap.Round, pathEffect = dash)
    drawCircle(color.copy(alpha = 0.18f), geo.cell * 0.32f, to)
    drawCircle(color, geo.cell * 0.32f, to, style = Stroke(geo.cell * 0.05f))
    drawCircle(color.copy(alpha = 0.85f), geo.cell * 0.09f, from)
}

/* ---------------- 알 그리기 ---------------- */

/**
 * 칸 너비에 대한 알 지름 비율 — 참고 사진처럼 판을 꽉 채우게 크게 잡되,
 * 격자선이 숨 쉴 수 있도록 예전보다 5% 작게 잡았습니다.
 * 궁은 칸의 91.2%, 차·포·마·상은 85.5%, 사·졸/병은 64.6%.
 */
private fun pieceScale(kind: Kind): Float = when (kind) {
    Kind.GENERAL -> 0.912f
    Kind.CHARIOT, Kind.CANNON, Kind.HORSE, Kind.ELEPHANT -> 0.855f
    Kind.ADVISOR, Kind.SOLDIER -> 0.646f
}

private fun DrawScope.drawPieces(
    geo: Geo,
    board: Board,
    selected: Int?,
    userSide: Side,
    targets: Set<Int>,
    pieceStyle: PieceStyle,
    sprites: PieceSprites?,
    pickColor: Color,
    skipIndex: Int,
    pulse: Float = 0f
) {
    // 알 밑에 깔리는 합법수 표시
    for (i in targets) {
        val x = Rules.xOf(i)
        val y = Rules.yOf(i)
        val p = geo.point(x, y, userSide)
        if (board.at(x, y) == null) {
            drawTargetBrackets(p, geo.cell, pickColor)
        }
    }

    for (y in 0 until Board.HEIGHT) {
        for (x in 0 until Board.WIDTH) {
            val piece = board.at(x, y) ?: continue
            val idx = Rules.index(x, y)
            if (selected == idx || idx == skipIndex) continue
            drawPiece(geo, piece, geo.point(x, y, userSide), geo.cell, pieceStyle, sprites)
        }
    }

    // 선택한 알은 맨 위에 — 3D 알은 살짝 공중으로 떠오릅니다.
    if (selected != null) {
        val x = Rules.xOf(selected)
        val y = Rules.yOf(selected)
        val piece = board.at(x, y)
        if (piece != null) {
            val c = geo.point(x, y, userSide)
            val lift = pieceLift(pieceStyle, geo.cell, selected = true, pulse = pulse)
            drawPiece(geo, piece, c, geo.cell, pieceStyle, sprites, lift = lift)
            // 알 몸통에 가렸던 파란 발광이 알 둘레로 보이게 한 겹 더 그립니다.
            val r = geo.cell * 0.5f * pieceScale(piece.kind)
            drawCircle(
                Color(0xFF3D7BFF).copy(alpha = 0.34f),
                r * 1.32f,
                c,
                style = Stroke(geo.cell * 0.12f)
            )
            drawCircle(
                Color(0xFF4D8BFF).copy(alpha = 0.80f),
                r * 1.06f,
                c,
                style = Stroke(geo.cell * 0.032f)
            )
        }
    }

    // 잡을 수 있는 알 위의 표시
    for (i in targets) {
        val x = Rules.xOf(i)
        val y = Rules.yOf(i)
        if (board.at(x, y) != null) {
            val p = geo.point(x, y, userSide)
            drawCircle(pickColor.copy(alpha = 0.88f), geo.cell * 0.47f, p, style = Stroke(geo.cell * 0.038f))
            drawCircle(Color.White.copy(alpha = 0.30f), geo.cell * 0.42f, p, style = Stroke(geo.cell * 0.013f))
        }
    }
}

private val piecePaint by lazy {
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
}

/**
 * 3D 알이 선택되었을 때 공중으로 떠오르는 높이(px). 다른 테마는 0.
 * 그림자는 판에 그대로 남겨 두고 알만 띄워, 손에 들고 있는 느낌을 냅니다.
 */
internal fun pieceLift(style: PieceStyle, cell: Float, selected: Boolean, pulse: Float = 0f): Float =
    if (!style.threeD || !selected) 0f
    else cell * (0.105f + 0.025f * pulse.coerceIn(0f, 1f))

private fun DrawScope.drawPiece(
    geo: Geo,
    piece: Piece,
    center: Offset,
    cell: Float,
    style: PieceStyle,
    sprites: PieceSprites? = null,
    alpha: Float = 1f,
    lift: Float = 0f
) {
    val a = alpha.coerceIn(0f, 1f)
    if (a <= 0.01f) return

    // 참고 사진과 같은 팔각 알 스프라이트가 있으면 그것을 그립니다.
    val sprite = if (style.photo) sprites?.of(piece.side, piece.kind) else null
    if (sprite != null) {
        val diameter = cell * pieceScale(piece.kind)
        val box = diameter / PieceSprites.SPRITE_PIECE_FRACTION
        val left = center.x - box / 2f
        val top = center.y - box / 2f - lift
        drawImage(
            image = sprite,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(sprite.width, sprite.height),
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(box.roundToInt(), box.roundToInt()),
            alpha = a,
            filterQuality = FilterQuality.High
        )
        return
    }

    val c = Offset(center.x, center.y - lift)
    val r = cell * 0.5f * pieceScale(piece.kind) * 0.98f
    val thick = r * (if (style.threeD) 0.34f else 0.20f) + lift * 0.45f

    // 1) 바닥 그림자 — 공중에 뜬 3D 알은 그림자가 더 멀고 옅게 깔립니다.
    val lifted = lift > 0.01f
    val spread = if (lifted) 1f + lift / (r * 3.2f) else 1f
    val far = if (lifted) (1f - (lift / (cell * 0.55f)).coerceIn(0f, 0.55f)) else 1f
    val sy = center.y + thick * 0.98f + lift * 0.90f
    drawOval(
        color = Color.Black.copy(alpha = 0.20f * far * a),
        topLeft = Offset(center.x - r * 1.10f * spread, sy - r * 0.34f * spread),
        size = Size(r * 2.20f * spread, r * 0.92f * spread)
    )
    drawOval(
        color = Color.Black.copy(alpha = 0.26f * far * a),
        topLeft = Offset(center.x - r * 0.90f * spread, sy - r * 0.24f * spread),
        size = Size(r * 1.80f * spread, r * 0.68f * spread)
    )

    // 2) 옆면(두께) — 아래로 내려 그린 어두운 나무 단면
    drawPath(
        octagon(Offset(c.x, c.y + thick), r * 0.998f),
        Brush.verticalGradient(
            colors = style.wall.map { it.copy(alpha = a) },
            startY = c.y - r + thick,
            endY = c.y + r + thick
        )
    )
    // 옆면 아래 어두운 테
    drawPath(
        octagon(Offset(c.x, c.y + thick), r * 0.99f),
        style.edge.copy(alpha = 0.55f * a),
        style = Stroke(width = r * 0.03f)
    )
    if (style.threeD) {
        // 옆면 위쪽 모서리에 스치는 빛 — 두께가 살아 보입니다.
        drawPath(
            octagon(Offset(c.x, c.y + thick), r * 0.955f),
            Color.White.copy(alpha = 0.20f * a),
            style = Stroke(width = r * 0.045f)
        )
    }

    // 3) 윗면 — 빛이 왼쪽 위에서 드는 나무 알
    drawPath(
        octagon(c, r),
        Brush.radialGradient(
            colors = style.face.map { it.copy(alpha = a) },
            center = Offset(c.x - r * 0.34f, c.y - r * 0.40f),
            radius = r * 1.85f
        )
    )

    if (style.threeD) {
        // 3-1) 윗면 베벨 — 가장자리에서 안쪽으로 꺾이며 빛이 돌아갑니다.
        drawPath(
            octagon(c, r * 0.965f),
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.42f * a),
                    Color.White.copy(alpha = 0.04f * a),
                    Color.Black.copy(alpha = 0.16f * a),
                    Color.Black.copy(alpha = 0.30f * a)
                ),
                start = Offset(c.x - r, c.y - r),
                end = Offset(c.x + r, c.y + r)
            ),
            style = Stroke(width = r * 0.085f)
        )
        // 3-2) 윗면 빛 반사 — 왼쪽 위 달걀 모양의 또렷한 하이라이트
        drawOval(
            color = Color.White.copy(alpha = 0.34f * a),
            topLeft = Offset(c.x - r * 0.62f, c.y - r * 0.68f),
            size = Size(r * 0.70f, r * 0.34f)
        )
        drawOval(
            color = Color.White.copy(alpha = 0.16f * a),
            topLeft = Offset(c.x - r * 0.50f, c.y - r * 0.58f),
            size = Size(r * 0.42f, r * 0.18f)
        )
        // 3-3) 오른쪽 아래로 도는 은은한 그늘
        drawPath(
            octagon(c, r * 0.93f),
            Color.Black.copy(alpha = 0.07f * a),
            style = Stroke(width = r * 0.07f)
        )
    }

    // 4) 테두리 — 얇고 깔끔한 한 줄(여러 겹의 팔각 선을 걷어냈습니다).
    drawPath(octagon(c, r * 0.988f), style.edge.copy(alpha = 0.92f * a), style = Stroke(width = r * 0.075f))
    // 테 안쪽의 부드러운 빛 — 입체감만 남깁니다.
    drawPath(octagon(c, r * 0.916f), Color.White.copy(alpha = 0.18f * a), style = Stroke(width = r * 0.03f))

    // 5) 윗면 하이라이트(왼쪽 위)와 그늘(오른쪽 아래)
    drawArc(
        color = Color.White.copy(alpha = (if (style.threeD) 0.40f else 0.32f) * a),
        startAngle = 196f,
        sweepAngle = 96f,
        useCenter = false,
        topLeft = Offset(c.x - r * 0.86f, c.y - r * 0.86f),
        size = Size(r * 1.72f, r * 1.72f),
        style = Stroke(width = r * 0.05f, cap = StrokeCap.Round)
    )
    drawArc(
        color = Color.Black.copy(alpha = 0.18f * a),
        startAngle = 20f,
        sweepAngle = 80f,
        useCenter = false,
        topLeft = Offset(c.x - r * 0.90f, c.y - r * 0.90f),
        size = Size(r * 1.80f, r * 1.80f),
        style = Stroke(width = r * 0.045f)
    )

    // 6) 궁은 얇은 금빛 테를 한 겹만
    if (piece.kind == Kind.GENERAL) {
        drawPath(octagon(c, r * 0.988f), Ink.gold.copy(alpha = 0.7f * a), style = Stroke(width = r * 0.028f))
    }

    // 7) 한자 — 음각처럼 아래에 그림자, 위에 글자
    val hanja = piece.kind.hanja(piece.side)
    val paint = piecePaint
    paint.textSize = r * 1.10f
    val fm = paint.fontMetrics
    val baseline = c.y - (fm.ascent + fm.descent) / 2f
    val deep = style.threeD

    paint.color = Color.Black.copy(alpha = (if (deep) 0.42f else 0.35f) * a).toArgb()
    drawIntoCanvas {
        it.nativeCanvas.drawText(hanja, c.x + r * (if (deep) 0.026f else 0.018f), baseline + r * (if (deep) 0.042f else 0.030f), paint)
    }
    paint.color = Color.White.copy(alpha = (if (deep) 0.22f else 0.14f) * a).toArgb()
    drawIntoCanvas {
        it.nativeCanvas.drawText(hanja, c.x - r * 0.012f, baseline - r * (if (deep) 0.030f else 0.020f), paint)
    }
    paint.color = (if (piece.side == Side.CHO) style.choText else style.hanText)
        .copy(alpha = a).toArgb()
    drawIntoCanvas {
        it.nativeCanvas.drawText(hanja, c.x, baseline, paint)
    }
}

internal fun octagon(c: Offset, r: Float): Path {
    val k = 0.42f
    val path = Path()
    path.moveTo(c.x + r, c.y - r * k)
    path.lineTo(c.x + r, c.y + r * k)
    path.lineTo(c.x + r * k, c.y + r)
    path.lineTo(c.x - r * k, c.y + r)
    path.lineTo(c.x - r, c.y + r * k)
    path.lineTo(c.x - r, c.y - r * k)
    path.lineTo(c.x - r * k, c.y - r)
    path.lineTo(c.x + r * k, c.y - r)
    path.close()
    return path
}

/**
 * 잡은 기물을 알 아이콘으로 보여 주는 칸.
 * (대국 화면 위·아래쪽에 잡힌 순서대로 쌓입니다. 알을 크게 그리고, 많으면 다음 줄로 넘깁니다.)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CapturedRow(
    kinds: List<Kind>,
    side: Side,
    pieceStyle: PieceStyle,
    tokenSize: Dp = 30.dp,
    maxVisible: Int = 24,
    maxPerRow: Int = 12,
    modifier: Modifier = Modifier
) {
    if (kinds.isEmpty()) return
    val shown = kinds.take(maxVisible)
    val rest = kinds.size - shown.size
    FlowRow(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(1.dp),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
        maxItemsInEachRow = maxPerRow
    ) {
        shown.forEach { kind ->
            PieceToken(side = side, kind = kind, pieceStyle = pieceStyle, tokenSize = tokenSize)
        }
        if (rest > 0) {
            Text("+$rest", color = Ink.muted, fontSize = 12.sp)
        }
    }
}

/** 장기알 하나를 작게 그린 아이콘(잡은 알 표시·테마 미리보기). */
@Composable
fun PieceToken(
    side: Side,
    kind: Kind,
    pieceStyle: PieceStyle,
    tokenSize: Dp = 24.dp
) {
    val res = LocalContext.current.resources
    val sprites = remember(res) { PieceSprites.get(res) }
    Canvas(modifier = Modifier.size(tokenSize)) {
        // 알 지름이 이 작은 칸의 86% 가 되도록 맞춥니다(테두리·그림자 여백 확보).
        val cell = size.width * 0.86f / pieceScale(kind)
        drawPiece(
            geo = Geo(size.width, size.height),
            piece = Piece(side, kind),
            center = Offset(size.width / 2f, size.height / 2f - size.height * 0.04f),
            cell = cell,
            style = pieceStyle,
            sprites = sprites
        )
    }
}
