package com.ryujini.jiniphoto.retouch

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PointF
import android.graphics.RectF
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseDetector
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.tasks.await
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** 원클릭 자동 보정 결과. */
data class AutoPortraitResult(
    val originalBitmap: Bitmap,
    val retouchedBitmap: Bitmap,
    val foregroundMask: FloatArray,
    val width: Int,
    val height: Int,
)

/**
 * v1.0.6 원클릭 인물 보정 파이프라인.
 *
 * **인물 보정** 단추를 한 번 누르면 아래 네 가지가 한 번에 끝납니다.
 *  1. 잡티 제거 — 얼굴 안에서 주변 피부보다 어둡거나 붉은 점만 주변 색으로 덮습니다.
 *  2. 수염 자국 정리 — 턱·볼의 푸른 그늘·거뭇한 자리를 주변 피부색으로 부드럽게 덮습니다.
 *  3. 얼굴선 슬림 — 턱·광대를 얼굴 폭 비율만큼 안으로 당깁니다.
 *  4. 체형 슬림 — 어깨·허리 선을 몸 폭 비율만큼 안으로 당깁니다.
 *
 * 얼굴·자세는 ML Kit(face-detection·pose-detection), 사람/배경 구분은 셀피 분할
 * (segmentation-selfie)로 구합니다. 배경(`fgMask < 0.5`)은 워프에서 보호되므로
 * 뒤 배경·옷자락이 휘어 보이지 않습니다.
 *
 * 무거운 계산은 부르는 쪽(백그라운드 서비스)의 스레드에서 그대로 돌고,
 * ML Kit 작업만 `await()` 로 기다립니다.
 */
class AutoPortraitPipeline {

    private val faceDetector: FaceDetector by lazy {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
            .build()
        FaceDetection.getClient(options)
    }

    private val poseDetector: PoseDetector by lazy {
        val options = PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.SINGLE_IMAGE_MODE)
            .build()
        PoseDetection.getClient(options)
    }

    private val segmenter: Segmenter by lazy {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .enableRawSizeMask()
            .build()
        Segmentation.getClient(options)
    }

    /**
     * 인물 보정을 한 번에 실행합니다.
     *
     * @param slimStrength   얼굴선·체형을 당기는 세기(얼굴 폭·어깨 폭 대비 비율). 0 이면 윤곽은 그대로.
     * @param blemishStrength 잡티를 덮는 세기(0~1).
     * @param shaveStrength  수염 자국을 덮는 세기(0~1).
     */
    suspend fun processAllInOne(
        source: Bitmap,
        slimStrength: Float = DEFAULT_SLIM,
        blemishStrength: Float = DEFAULT_BLEMISH,
        shaveStrength: Float = DEFAULT_SHAVE,
    ): AutoPortraitResult {
        val width = source.width
        val height = source.height
        val original = source.copy(Bitmap.Config.ARGB_8888, false)
        var current = source.copy(Bitmap.Config.ARGB_8888, true)

        val inputImage = InputImage.fromBitmap(current, 0)
        val faces = runCatching { faceDetector.process(inputImage).await() }.getOrDefault(emptyList())
        val pose = runCatching { poseDetector.process(inputImage).await() }.getOrNull()
        val foreground = foregroundMask(inputImage, width, height)

        for (face in faces) {
            val box = RectF(face.boundingBox)
            if (blemishStrength > 0f) {
                current = autoRemoveFaceBlemishes(current, box, foreground, blemishStrength)
            }
            if (shaveStrength > 0f) {
                current = autoRemoveBeardArea(current, box, foreground, shaveStrength)
            }
            if (slimStrength > 0f) {
                current = autoSlimFaceLine(current, box, foreground, slimStrength)
            }
        }

        if (slimStrength > 0f && pose != null) {
            current = autoSlimBodyLine(current, pose, foreground, slimStrength)
        }

        return AutoPortraitResult(
            originalBitmap = original,
            retouchedBitmap = current,
            foregroundMask = foreground,
            width = width,
            height = height,
        )
    }

    /** ML Kit 자원을 닫습니다(서비스가 한 번 쓰고 버릴 때). */
    fun close() {
        runCatching { faceDetector.close() }
        runCatching { poseDetector.close() }
        runCatching { segmenter.close() }
    }

    // ── 사람/배경 마스크 ────────────────────────────────────────────

    /** 셀피 분할 마스크를 사진 크기(0~1)로 펼칩니다. 실패하면 전부 사람(1)로 봅니다. */
    private suspend fun foregroundMask(image: InputImage, width: Int, height: Int): FloatArray {
        val mask = FloatArray(width * height) { 1f }
        val segMask = runCatching { segmenter.process(image).await() }.getOrNull() ?: return mask
        val maskWidth = segMask.width
        val maskHeight = segMask.height
        if (maskWidth <= 0 || maskHeight <= 0) return mask
        val raw = segMask.buffer
        raw.rewind()
        val rawFloats = FloatArray(maskWidth * maskHeight)
        var index = 0
        while (raw.hasRemaining() && index < rawFloats.size) {
            rawFloats[index++] = raw.float
        }
        for (y in 0 until height) {
            val sy = min(maskHeight - 1, ((y.toFloat() / height) * maskHeight).toInt())
            for (x in 0 until width) {
                val sx = min(maskWidth - 1, ((x.toFloat() / width) * maskWidth).toInt())
                mask[y * width + x] = rawFloats[sy * maskWidth + sx].coerceIn(0f, 1f)
            }
        }
        return mask
    }

    // ── 1) 잡티 제거 ────────────────────────────────────────────────

    private fun autoRemoveFaceBlemishes(
        source: Bitmap,
        faceBox: RectF,
        fgMask: FloatArray,
        strength: Float,
    ): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val out = pixels.copyOf()

        val left = max(0, faceBox.left.toInt())
        val right = min(w - 1, faceBox.right.toInt())
        val top = max(0, faceBox.top.toInt())
        val bottom = min(h - 1, faceBox.bottom.toInt())
        if (right <= left || bottom <= top) return source

        val gridStep = max(4, (faceBox.width() / 28f).toInt())
        val patchRadius = max(5f, faceBox.width() * 0.025f)

        for (cy in top..bottom step gridStep) {
            for (cx in left..right step gridStep) {
                val cIdx = cy * w + cx
                if (fgMask[cIdx] < 0.55f) continue

                val centerColor = pixels[cIdx]
                val cR = Color.red(centerColor).toFloat()
                val cG = Color.green(centerColor).toFloat()
                val cB = Color.blue(centerColor).toFloat()
                val cLum = 0.299f * cR + 0.587f * cG + 0.114f * cB

                var sumR = 0f
                var sumG = 0f
                var sumB = 0f
                var sumLum = 0f
                var count = 0

                val rOuter = (patchRadius * 2.2f).toInt()
                val rInner = (patchRadius * 0.8f).toInt()
                for (dy in -rOuter..rOuter step 2) {
                    val ny = cy + dy
                    if (ny !in 0 until h) continue
                    for (dx in -rOuter..rOuter step 2) {
                        val nx = cx + dx
                        if (nx !in 0 until w) continue
                        val dist = hypot(dx.toDouble(), dy.toDouble())
                        if (dist in rInner.toDouble()..rOuter.toDouble()) {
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
                }

                if (count < 4) continue
                val avgR = sumR / count
                val avgG = sumG / count
                val avgB = sumB / count
                val avgLum = sumLum / count

                val isDarkSpot = (avgLum - cLum) > 14f
                val isRedBlemish = (cR - cG) > 18f && (cR - avgR) > 10f

                if (isDarkSpot || isRedBlemish) {
                    val target = Color.rgb(
                        avgR.roundToInt().coerceIn(0, 255),
                        avgG.roundToInt().coerceIn(0, 255),
                        avgB.roundToInt().coerceIn(0, 255),
                    )
                    val rInt = patchRadius.toInt()
                    for (dy in -rInt..rInt) {
                        val py = cy + dy
                        if (py !in 0 until h) continue
                        for (dx in -rInt..rInt) {
                            val px = cx + dx
                            if (px !in 0 until w) continue
                            val pIdx = py * w + px
                            if (fgMask[pIdx] < 0.5f) continue
                            val d = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                            if (d <= patchRadius) {
                                val alpha = ((1f - d / patchRadius) * strength * 0.85f).coerceIn(0f, 1f)
                                out[pIdx] = blend(out[pIdx], target, alpha)
                            }
                        }
                    }
                }
            }
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(out, 0, w, 0, 0, w, h)
        }
    }

    // ── 2) 수염 자국 정리 ───────────────────────────────────────────

    private fun autoRemoveBeardArea(
        source: Bitmap,
        faceBox: RectF,
        fgMask: FloatArray,
        strength: Float,
    ): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val out = pixels.copyOf()

        val beardLeft = max(0, (faceBox.left + faceBox.width() * 0.20f).toInt())
        val beardRight = min(w - 1, (faceBox.right - faceBox.width() * 0.20f).toInt())
        val beardTop = max(0, (faceBox.top + faceBox.height() * 0.56f).toInt())
        val beardBottom = min(h - 1, (faceBox.top + faceBox.height() * 0.98f).toInt())
        if (beardRight <= beardLeft || beardBottom <= beardTop) return source

        val cheekTop = max(0, (faceBox.top + faceBox.height() * 0.36f).toInt())
        val cheekBottom = max(cheekTop + 1, (faceBox.top + faceBox.height() * 0.54f).toInt())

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

        if (skinCount == 0) return source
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

                if (blueShadowScore > 8f || darkStubbleScore > 32f) {
                    val localSkin = sampleNearbySkinColor(pixels, fgMask, w, h, x, y, avgSkinR, avgSkinG, avgSkinB)
                    val factor = (
                        (blueShadowScore.coerceAtLeast(0f) / 45f) +
                            (darkStubbleScore.coerceAtLeast(0f) / 110f)
                        ).coerceIn(0f, 1f) * strength * fgMask[idx]
                    out[idx] = blend(c, localSkin, factor)
                }
            }
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(out, 0, w, 0, 0, w, h)
        }
    }

    /** 주변의 살색 평균 — 수염 자리를 덮을 '피부색'을 고릅니다. */
    private fun sampleNearbySkinColor(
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

    // ── 3) 얼굴선 슬림 ──────────────────────────────────────────────

    private fun autoSlimFaceLine(
        source: Bitmap,
        faceBox: RectF,
        fgMask: FloatArray,
        strength: Float,
    ): Bitmap {
        var current = source
        val jawY = faceBox.top + faceBox.height() * 0.72f
        val cheekY = faceBox.top + faceBox.height() * 0.52f
        val pullX = max(4f, faceBox.width() * 0.065f * strength * SLIM_GAIN)
        val radius = max(24f, faceBox.width() * 0.24f)

        current = applyBackgroundProtectedWarp(current, fgMask, faceBox.left, jawY, +pullX, 0f, radius, 0.65f)
        current = applyBackgroundProtectedWarp(current, fgMask, faceBox.right, jawY, -pullX, 0f, radius, 0.65f)
        current = applyBackgroundProtectedWarp(current, fgMask, faceBox.left, cheekY, +pullX * 0.65f, 0f, radius * 0.9f, 0.5f)
        current = applyBackgroundProtectedWarp(current, fgMask, faceBox.right, cheekY, -pullX * 0.65f, 0f, radius * 0.9f, 0.5f)
        return current
    }

    // ── 4) 체형 슬림 ────────────────────────────────────────────────

    /**
     * 어깨·허리 선을 몸 안쪽으로 당깁니다(배경 보호).
     *
     * 어깨 랜드마크의 폭을 기준으로 좌·우 실루엣 지점을 잡고, 허리(골반과 어깨의 중간)를
     * 가장 크게, 겨드랑이 쪽을 조금 덜 당겨 자연스러운 곡선을 만듭니다.
     */
    private fun autoSlimBodyLine(
        source: Bitmap,
        pose: Pose,
        fgMask: FloatArray,
        strength: Float,
    ): Bitmap {
        val ls: PointF? = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)?.position
        val rs: PointF? = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)?.position
        val lh: PointF? = pose.getPoseLandmark(PoseLandmark.LEFT_HIP)?.position
        val rh: PointF? = pose.getPoseLandmark(PoseLandmark.RIGHT_HIP)?.position
        if (ls == null || rs == null) return source

        val shoulderWidth = abs(ls.x - rs.x)
        if (shoulderWidth < 8f) return source

        var current = source
        val shoulderY = (ls.y + rs.y) / 2f
        val hipY = if (lh != null && rh != null) (lh.y + rh.y) / 2f else shoulderY + shoulderWidth * 1.1f
        val waistY = (shoulderY + hipY) / 2f
        val pull = max(3f, shoulderWidth * 0.09f * strength * SLIM_GAIN)
        val radius = max(40f, shoulderWidth * 0.55f)

        val leftEdge = min(ls.x, lh?.x ?: ls.x)
        val rightEdge = max(rs.x, rh?.x ?: rs.x)

        // 허리 — 가장 크게.
        current = applyBackgroundProtectedWarp(current, fgMask, leftEdge, waistY, +pull, 0f, radius, 0.75f)
        current = applyBackgroundProtectedWarp(current, fgMask, rightEdge, waistY, -pull, 0f, radius, 0.75f)
        // 겨드랑이 — 조금 덜.
        val chestY = shoulderY + (waistY - shoulderY) * 0.45f
        current = applyBackgroundProtectedWarp(
            current, fgMask, leftEdge + shoulderWidth * 0.05f, chestY, +pull * 0.55f, 0f, radius * 0.8f, 0.5f,
        )
        current = applyBackgroundProtectedWarp(
            current, fgMask, rightEdge - shoulderWidth * 0.05f, chestY, -pull * 0.55f, 0f, radius * 0.8f, 0.5f,
        )
        // 골반 — 살짝.
        if (lh != null && rh != null) {
            current = applyBackgroundProtectedWarp(current, fgMask, lh.x, hipY, +pull * 0.45f, 0f, radius, 0.5f)
            current = applyBackgroundProtectedWarp(current, fgMask, rh.x, hipY, -pull * 0.45f, 0f, radius, 0.5f)
        }
        return current
    }

    // ── 워프 · 혼합 ─────────────────────────────────────────────────

    /**
     * 배경을 보호하는 역방향 워프.
     *
     * 반경 [radius] 안에서 목적지 픽셀 (x, y)는 원본 (x - dx·w, y - dy·w)에서 가져옵니다.
     * 가중치 w 는 가장자리에서 0(코사인 감쇠)이고, **원본 쪽 사람 마스크(fgMask)** 가
     * 0.5보다 작으면 아무것도 하지 않습니다 — 뒤 배경·창틀·옷자락이 함께 휘지 않습니다.
     */
    private fun applyBackgroundProtectedWarp(
        source: Bitmap,
        fgMask: FloatArray,
        cx: Float,
        cy: Float,
        dx: Float,
        dy: Float,
        radius: Float,
        falloff: Float,
    ): Bitmap {
        val w = source.width
        val h = source.height
        val r = max(1f, radius)
        if (abs(dx) < 0.05f && abs(dy) < 0.05f) return source

        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val out = pixels.copyOf()

        val x0 = max(0, (cx - r).toInt())
        val x1 = min(w - 1, (cx + r).toInt())
        val y0 = max(0, (cy - r).toInt())
        val y1 = min(h - 1, (cy + r).toInt())
        if (x1 <= x0 || y1 <= y0) return source

        for (y in y0..y1) {
            for (x in x0..x1) {
                val d = hypot((x - cx).toDouble(), (y - cy).toDouble()).toFloat()
                if (d >= r) continue
                // 가장자리에서 0, 중심에서 1 — 부드러운 S 곡선.
                val t = 1f - d / r
                val smooth = t * t * (3f - 2f * t)
                val weight = smooth * falloff
                if (weight <= 0.001f) continue

                val sx = x - dx * weight
                val sy = y - dy * weight
                if (sx < 0f || sy < 0f || sx > w - 1f || sy > h - 1f) continue

                // 원본 쪽이 배경이면 그 픽셀을 끌어오지 않습니다(배경 보호).
                val srcIdx = sy.roundToInt().coerceIn(0, h - 1) * w + sx.roundToInt().coerceIn(0, w - 1)
                if (fgMask[srcIdx] < 0.5f) continue
                // 사람 경계에서 서서히만 섞습니다.
                val mix = fgMask[srcIdx].coerceIn(0f, 1f)
                val sampled = bilinear(pixels, w, h, sx, sy)
                val dstIdx = y * w + x
                out[dstIdx] = blend(out[dstIdx], sampled, mix)
            }
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(out, 0, w, 0, 0, w, h)
        }
    }

    /** 이중선형 보간으로 픽셀을 읽습니다(가장자리는 가장 가까운 값). */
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

        return Color.argb(
            interpolate(24),
            interpolate(16),
            interpolate(8),
            interpolate(0),
        )
    }

    /** 두 색을 [alpha] 만큼 섞습니다(0 = c1, 1 = c2). */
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

    companion object {
        /** 기본 세기 — 자동 보정에서 쓰는 값. */
        const val DEFAULT_SLIM = 0.22f
        const val DEFAULT_BLEMISH = 0.45f
        const val DEFAULT_SHAVE = 0.55f

        /** 슬림 세기를 화면 비율로 옮길 때의 배율(0.22 → 얼굴 폭의 약 1.4%). */
        private const val SLIM_GAIN = 1.0f
    }
}
