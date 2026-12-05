package com.ryujini.jiniphoto.retouch

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * v1.0.6 원클릭 자동 인물 보정 — **이미 앱에 들어 있는 MediaPipe 결과**로 처리합니다.
 *
 * 지니포토의 [MediaPipeAnalyzer] 가 이미 얼굴 메시(468점)·포즈(33점)·사람 마스크를 뽑아 주므로
 * ML Kit 을 새로 넣지 않아도 같은 일을 할 수 있습니다(APK 크기 증가 0).
 *
 *  1. 잡티 제거 — 얼굴 안에서 주변 피부보다 어둡거나 붉은 점만 주변 색으로 덮습니다.
 *  2. 수염 자국 정리 — 턱·볼의 푸른 그늘·거뭇한 자리를 주변 피부색으로 부드럽게 덮습니다.
 *  3. 얼굴선 슬림 — 턱·광대를 얼굴 폭 비율만큼 안으로 당깁니다.
 *  4. 체형 슬림 — 어깨·허리 선을 몸 폭 비율만큼 안으로 당깁니다.
 *
 * 모든 워프는 사람 마스크([mask])로 배경을 보호합니다(`mask < 0.5` 는 건드리지 않음).
 */
object AutoPortrait {

    const val DEFAULT_SLIM = 0.22f
    const val DEFAULT_BLEMISH = 0.45f
    const val DEFAULT_SHAVE = 0.55f

    /** MediaPipe 포즈 점 번호. */
    private const val LEFT_SHOULDER = 11
    private const val RIGHT_SHOULDER = 12
    private const val LEFT_HIP = 23
    private const val RIGHT_HIP = 24

    /**
     * 픽셀 배열을 그 자리에서 보정합니다.
     *
     * @param pixels ARGB_8888 픽셀(가로 w, 세로 h)
     * @param mask   사람 마스크(0~1, w*h). 없으면 전부 사람으로 봅니다.
     */
    fun apply(
        pixels: IntArray,
        w: Int,
        h: Int,
        faces: List<FaceMesh>,
        pose: List<Pt?>,
        mask: FloatArray?,
        slimStrength: Float = DEFAULT_SLIM,
        blemishStrength: Float = DEFAULT_BLEMISH,
        shaveStrength: Float = DEFAULT_SHAVE,
    ) {
        val fgMask = mask ?: FloatArray(w * h) { 1f }
        faces.forEach { face ->
            val box = faceBox(face) ?: return@forEach
            if (blemishStrength > 0f) removeBlemishes(pixels, w, h, box, fgMask, blemishStrength)
            if (shaveStrength > 0f) removeBeard(pixels, w, h, box, fgMask, shaveStrength)
            if (slimStrength > 0f) slimFaceLine(pixels, w, h, box, fgMask, slimStrength)
        }
        if (slimStrength > 0f && pose.size > RIGHT_SHOULDER) {
            slimBodyLine(pixels, w, h, pose, fgMask, slimStrength)
        }
    }

    /** 얼굴 메시 테두리에서 얼굴 상자(px)를 만듭니다. */
    private fun faceBox(face: FaceMesh): FloatArray? {
        val points = face.oval.ifEmpty { face.points }
        if (points.isEmpty()) return null
        var left = Float.MAX_VALUE
        var top = Float.MAX_VALUE
        var right = -Float.MAX_VALUE
        var bottom = -Float.MAX_VALUE
        points.forEach { p ->
            left = min(left, p.x)
            top = min(top, p.y)
            right = max(right, p.x)
            bottom = max(bottom, p.y)
        }
        if (right - left < 8f || bottom - top < 8f) return null
        return floatArrayOf(left, top, right, bottom)
    }

    // ── 1) 잡티 ────────────────────────────────────────────────────

    private fun removeBlemishes(
        pixels: IntArray,
        w: Int,
        h: Int,
        box: FloatArray,
        fgMask: FloatArray,
        strength: Float,
    ) {
        val left = max(0, box[0].toInt())
        val right = min(w - 1, box[2].toInt())
        val top = max(0, box[1].toInt())
        val bottom = min(h - 1, box[3].toInt())
        if (right <= left || bottom <= top) return

        val faceWidth = box[2] - box[0]
        val gridStep = max(4, (faceWidth / 28f).toInt())
        val patchRadius = max(5f, faceWidth * 0.025f)
        val rOuter = (patchRadius * 2.2f).toInt()
        val rInner = (patchRadius * 0.8f).toInt()
        val rInt = patchRadius.toInt()

        for (cy in top..bottom step gridStep) {
            for (cx in left..right step gridStep) {
                val cIdx = cy * w + cx
                if (fgMask[cIdx] < 0.55f) continue
                val c = pixels[cIdx]
                val cR = Color.red(c).toFloat()
                val cG = Color.green(c).toFloat()
                val cLum = 0.299f * cR + 0.587f * Color.green(c) + 0.114f * Color.blue(c)

                var sumR = 0f
                var sumG = 0f
                var sumB = 0f
                var sumLum = 0f
                var count = 0
                for (dy in -rOuter..rOuter step 2) {
                    val ny = cy + dy
                    if (ny !in 0 until h) continue
                    for (dx in -rOuter..rOuter step 2) {
                        val nx = cx + dx
                        if (nx !in 0 until w) continue
                        val dist = hypot(dx.toDouble(), dy.toDouble())
                        if (dist < rInner || dist > rOuter) continue
                        val nIdx = ny * w + nx
                        if (fgMask[nIdx] < 0.45f) continue
                        val nc = pixels[nIdx]
                        val nr = Color.red(nc).toFloat()
                        val ng = Color.green(nc).toFloat()
                        val nb = Color.blue(nc).toFloat()
                        sumR += nr
                        sumG += ng
                        sumB += nb
                        sumLum += 0.299f * nr + 0.587f * ng + 0.114f * nb
                        count++
                    }
                }
                if (count < 4) continue
                val avgR = sumR / count
                val avgG = sumG / count
                val avgB = sumB / count
                val avgLum = sumLum / count

                val isDarkSpot = (avgLum - cLum) > 14f
                val isRedBlemish = (cR - cG) > 18f && (cR - avgR) > 10f
                if (!isDarkSpot && !isRedBlemish) continue

                val target = Color.rgb(
                    avgR.roundToInt().coerceIn(0, 255),
                    avgG.roundToInt().coerceIn(0, 255),
                    avgB.roundToInt().coerceIn(0, 255),
                )
                for (dy in -rInt..rInt) {
                    val py = cy + dy
                    if (py !in 0 until h) continue
                    for (dx in -rInt..rInt) {
                        val px = cx + dx
                        if (px !in 0 until w) continue
                        val pIdx = py * w + px
                        if (fgMask[pIdx] < 0.5f) continue
                        val d = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                        if (d > patchRadius) continue
                        val alpha = ((1f - d / patchRadius) * strength * 0.85f).coerceIn(0f, 1f)
                        pixels[pIdx] = blend(pixels[pIdx], target, alpha)
                    }
                }
            }
        }
    }

    // ── 2) 수염 자국 ───────────────────────────────────────────────

    private fun removeBeard(
        pixels: IntArray,
        w: Int,
        h: Int,
        box: FloatArray,
        fgMask: FloatArray,
        strength: Float,
    ) {
        val faceWidth = box[2] - box[0]
        val faceHeight = box[3] - box[1]
        val beardLeft = max(0, (box[0] + faceWidth * 0.20f).toInt())
        val beardRight = min(w - 1, (box[2] - faceWidth * 0.20f).toInt())
        val beardTop = max(0, (box[1] + faceHeight * 0.56f).toInt())
        val beardBottom = min(h - 1, (box[1] + faceHeight * 0.98f).toInt())
        if (beardRight <= beardLeft || beardBottom <= beardTop) return

        val cheekTop = max(0, (box[1] + faceHeight * 0.36f).toInt())
        val cheekBottom = max(cheekTop + 1, (box[1] + faceHeight * 0.54f).toInt())

        var skinR = 0f
        var skinG = 0f
        var skinB = 0f
        var skinCount = 0
        for (y in cheekTop..cheekBottom step 2) {
            for (x in beardLeft..beardRight step 2) {
                val idx = y * w + x
                if (fgMask[idx] < 0.6f) continue
                val c = pixels[idx]
                val r = Color.red(c).toFloat()
                val g = Color.green(c).toFloat()
                val b = Color.blue(c).toFloat()
                if (r > g && r > b) {
                    skinR += r
                    skinG += g
                    skinB += b
                    skinCount++
                }
            }
        }
        if (skinCount == 0) return
        val avgSkinR = skinR / skinCount
        val avgSkinG = skinG / skinCount
        val avgSkinB = skinB / skinCount

        for (y in beardTop..beardBottom) {
            for (x in beardLeft..beardRight) {
                val idx = y * w + x
                if (fgMask[idx] < 0.55f) continue
                val c = pixels[idx]
                val r = Color.red(c).toFloat()
                val g = Color.green(c).toFloat()
                val b = Color.blue(c).toFloat()

                val blueShadowScore = (b - r) + (avgSkinR - r) * 0.5f
                val darkStubbleScore = (avgSkinR - r) + (avgSkinG - g) + (avgSkinB - b)
                if (blueShadowScore <= 8f && darkStubbleScore <= 32f) continue

                val localSkin = nearbySkin(pixels, fgMask, w, h, x, y, avgSkinR, avgSkinG, avgSkinB)
                val factor = (
                    (blueShadowScore.coerceAtLeast(0f) / 45f) +
                        (darkStubbleScore.coerceAtLeast(0f) / 110f)
                    ).coerceIn(0f, 1f) * strength * fgMask[idx]
                pixels[idx] = blend(c, localSkin, factor)
            }
        }
    }

    private fun nearbySkin(
        pixels: IntArray,
        fgMask: FloatArray,
        w: Int,
        h: Int,
        cx: Int,
        cy: Int,
        fallbackR: Float,
        fallbackG: Float,
        fallbackB: Float,
    ): Int {
        var sr = 0f
        var sg = 0f
        var sb = 0f
        var cnt = 0
        val radius = 12
        for (dy in -radius..radius step 3) {
            val ny = cy + dy
            if (ny !in 0 until h) continue
            for (dx in -radius..radius step 3) {
                val nx = cx + dx
                if (nx !in 0 until w) continue
                val nIdx = ny * w + nx
                if (fgMask[nIdx] < 0.65f) continue
                val c = pixels[nIdx]
                val r = Color.red(c).toFloat()
                val g = Color.green(c).toFloat()
                val b = Color.blue(c).toFloat()
                if (r >= b && (r + g + b) > (fallbackR + fallbackG + fallbackB) * 0.75f) {
                    sr += r
                    sg += g
                    sb += b
                    cnt++
                }
            }
        }
        return if (cnt > 0) {
            Color.rgb((sr / cnt).roundToInt(), (sg / cnt).roundToInt(), (sb / cnt).roundToInt())
        } else {
            Color.rgb(fallbackR.roundToInt(), fallbackG.roundToInt(), fallbackB.roundToInt())
        }
    }

    // ── 3) 얼굴선 ──────────────────────────────────────────────────

    private fun slimFaceLine(
        pixels: IntArray,
        w: Int,
        h: Int,
        box: FloatArray,
        fgMask: FloatArray,
        strength: Float,
    ) {
        val faceWidth = box[2] - box[0]
        val faceHeight = box[3] - box[1]
        val jawY = box[1] + faceHeight * 0.72f
        val cheekY = box[1] + faceHeight * 0.52f
        val pullX = max(4f, faceWidth * 0.065f * strength)
        val radius = max(24f, faceWidth * 0.24f)

        warp(pixels, w, h, fgMask, box[0], jawY, +pullX, 0f, radius, 0.65f)
        warp(pixels, w, h, fgMask, box[2], jawY, -pullX, 0f, radius, 0.65f)
        warp(pixels, w, h, fgMask, box[0], cheekY, +pullX * 0.65f, 0f, radius * 0.9f, 0.5f)
        warp(pixels, w, h, fgMask, box[2], cheekY, -pullX * 0.65f, 0f, radius * 0.9f, 0.5f)
    }

    // ── 4) 체형 ────────────────────────────────────────────────────

    private fun slimBodyLine(
        pixels: IntArray,
        w: Int,
        h: Int,
        pose: List<Pt?>,
        fgMask: FloatArray,
        strength: Float,
    ) {
        val ls = pose.getOrNull(LEFT_SHOULDER) ?: return
        val rs = pose.getOrNull(RIGHT_SHOULDER) ?: return
        val lh = pose.getOrNull(LEFT_HIP)
        val rh = pose.getOrNull(RIGHT_HIP)

        val shoulderWidth = abs(ls.x - rs.x)
        if (shoulderWidth < 8f) return

        val shoulderY = (ls.y + rs.y) / 2f
        val hipY = if (lh != null && rh != null) (lh.y + rh.y) / 2f else shoulderY + shoulderWidth * 1.1f
        val waistY = (shoulderY + hipY) / 2f
        val pull = max(3f, shoulderWidth * 0.09f * strength)
        val radius = max(40f, shoulderWidth * 0.55f)
        val leftEdge = min(ls.x, lh?.x ?: ls.x)
        val rightEdge = max(rs.x, rh?.x ?: rs.x)

        warp(pixels, w, h, fgMask, leftEdge, waistY, +pull, 0f, radius, 0.75f)
        warp(pixels, w, h, fgMask, rightEdge, waistY, -pull, 0f, radius, 0.75f)

        val chestY = shoulderY + (waistY - shoulderY) * 0.45f
        warp(pixels, w, h, fgMask, leftEdge + shoulderWidth * 0.05f, chestY, +pull * 0.55f, 0f, radius * 0.8f, 0.5f)
        warp(pixels, w, h, fgMask, rightEdge - shoulderWidth * 0.05f, chestY, -pull * 0.55f, 0f, radius * 0.8f, 0.5f)

        if (lh != null && rh != null) {
            warp(pixels, w, h, fgMask, lh.x, hipY, +pull * 0.45f, 0f, radius, 0.5f)
            warp(pixels, w, h, fgMask, rh.x, hipY, -pull * 0.45f, 0f, radius, 0.5f)
        }
    }

    // ── 워프 · 혼합 ─────────────────────────────────────────────────

    /**
     * 배경을 보호하는 역방향 워프.
     *
     * 목적지 (x, y) 는 원본 (x - dx·w, y - dy·w) 에서 가져오고, 가중치는 가장자리에서 0 으로
     * 잦아드는 S 곡선입니다. **원본 쪽 사람 마스크가 0.5 미만이면 건너뛰므로** 뒤 배경이
     * 함께 휘지 않습니다.
     */
    private fun warp(
        pixels: IntArray,
        w: Int,
        h: Int,
        fgMask: FloatArray,
        cx: Float,
        cy: Float,
        dx: Float,
        dy: Float,
        radius: Float,
        falloff: Float,
    ) {
        if (abs(dx) < 0.05f && abs(dy) < 0.05f) return
        val r = max(1f, radius)
        val x0 = max(0, (cx - r).toInt())
        val x1 = min(w - 1, (cx + r).toInt())
        val y0 = max(0, (cy - r).toInt())
        val y1 = min(h - 1, (cy + r).toInt())
        if (x1 <= x0 || y1 <= y0) return

        val source = pixels.copyOf()
        for (y in y0..y1) {
            for (x in x0..x1) {
                val d = hypot((x - cx).toDouble(), (y - cy).toDouble()).toFloat()
                if (d >= r) continue
                val t = 1f - d / r
                val smooth = t * t * (3f - 2f * t)
                val weight = smooth * falloff
                if (weight <= 0.001f) continue

                val sx = x - dx * weight
                val sy = y - dy * weight
                if (sx < 0f || sy < 0f || sx > w - 1f || sy > h - 1f) continue

                val srcIdx = sy.roundToInt().coerceIn(0, h - 1) * w + sx.roundToInt().coerceIn(0, w - 1)
                if (fgMask[srcIdx] < 0.5f) continue
                val idx = y * w + x
                pixels[idx] = blend(pixels[idx], bilinear(source, w, h, sx, sy), fgMask[srcIdx].coerceIn(0f, 1f))
            }
        }
    }

    private fun bilinear(pixels: IntArray, w: Int, h: Int, x: Float, y: Float): Int {
        val x0 = x.toInt().coerceIn(0, w - 1)
        val y0 = y.toInt().coerceIn(0, h - 1)
        val x1 = (x0 + 1).coerceAtMost(w - 1)
        val y1 = (y0 + 1).coerceAtMost(h - 1)
        val fx = (x - x0).coerceIn(0f, 1f)
        val fy = (y - y0).coerceIn(0f, 1f)

        val c00 = pixels[y0 * w + x0]
        val c10 = pixels[y0 * w + x1]
        val c01 = pixels[y1 * w + x0]
        val c11 = pixels[y1 * w + x1]

        fun channel(c: Int, shift: Int): Float = ((c shr shift) and 0xFF).toFloat()
        fun interpolate(shift: Int): Int {
            val top = channel(c00, shift) * (1f - fx) + channel(c10, shift) * fx
            val bottom = channel(c01, shift) * (1f - fx) + channel(c11, shift) * fx
            return (top * (1f - fy) + bottom * fy).roundToInt().coerceIn(0, 255)
        }
        return Color.argb(interpolate(24), interpolate(16), interpolate(8), interpolate(0))
    }

    private fun blend(c1: Int, c2: Int, alpha: Float): Int {
        val a = alpha.coerceIn(0f, 1f)
        if (a <= 0f) return c1
        if (a >= 1f) return c2
        val r = (Color.red(c1) * (1f - a) + Color.red(c2) * a).roundToInt().coerceIn(0, 255)
        val g = (Color.green(c1) * (1f - a) + Color.green(c2) * a).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(c1) * (1f - a) + Color.blue(c2) * a).roundToInt().coerceIn(0, 255)
        val al = (Color.alpha(c1) * (1f - a) + Color.alpha(c2) * a).roundToInt().coerceIn(0, 255)
        return Color.argb(al, r, g, b)
    }

    /** 비트맵에서 바로 쓰는 편의 함수(테스트·미리보기용). */
    fun applyToBitmap(
        source: Bitmap,
        faces: List<FaceMesh>,
        pose: List<Pt?>,
        mask: FloatArray?,
        slimStrength: Float = DEFAULT_SLIM,
        blemishStrength: Float = DEFAULT_BLEMISH,
        shaveStrength: Float = DEFAULT_SHAVE,
    ): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        apply(pixels, w, h, faces, pose, mask, slimStrength, blemishStrength, shaveStrength)
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }
}
