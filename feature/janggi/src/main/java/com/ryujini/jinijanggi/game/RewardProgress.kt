package com.ryujini.jinijanggi.game

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * 5승 사진 보상 진행도.
 *
 * 사진은 모두 3장이고, 한 장은 **5조각 직소 퍼즐**로 나뉘어 있습니다.
 * 아직 못 연 조각은 어두운 퍼즐 판의 빈 자리(조각 경계선만 보이는 슬롯)로 남아 있고,
 * 한 판 이길 때마다 아직 못 연 조각 중 **하나가 무작위로 제자리에 맞춰져** 사진이 드러납니다.
 * 한 장이 다 맞춰지면(5승) 다음 사진으로 넘어갑니다.
 *
 * [mask] 는 지금 사진에서 맞춰진 조각을 나타내는 5비트 표식입니다(0b00000 ~ 0b11111).
 * 앱을 껐다 켜도 어느 조각이 맞춰졌는지 그대로 남도록 글자로 인코딩합니다.
 *
 * 이 파일은 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 검증합니다.
 */
data class RewardProgress(
    /** 지금 열고 있는 사진 번호(0부터). 3이면 세 장 모두 완성입니다. */
    val photoIndex: Int = 0,
    /** 지금 사진에서 맞춰진 조각 비트(0~31). 비트 i 가 1이면 i번 조각이 제자리에 맞춰진 것입니다. */
    val mask: Int = 0
) {
    /** 지금 사진에서 맞춰진 조각 수(0~5). */
    val revealed: Int get() = (mask and RewardRules.FULL_MASK).countOneBits()
}

/** 퍼즐 조각 하나의 꼭짓점(사진 기준 0~1 비율 좌표, y는 위에서 아래로). */
data class PuzzlePoint(val x: Float, val y: Float)

/**
 * 5조각 직소 퍼즐의 모양.
 *
 * 사진을 위 3조각 · 아래 2조각으로 나누고, 조각 사이 선마다 **볼록 탭과 오목 홈**을
 * 서로 맞물리게 그립니다. 두 조각은 같은 곡선을 공유하므로(한쪽은 볼록, 다른 쪽은 오목)
 * 이어 붙이면 사진이 빈틈·겹침 없이 정확히 5조각으로 덮입니다.
 *
 * 조각 면적은 0.19~0.21 로 고르게 잡아 "균형 잡힌" 퍼즐이 되게 했습니다.
 */
object RewardJigsaw {

    /** 조각 수 — [RewardRules.STEPS] 와 같습니다. */
    const val PIECES = 5

    /** 위 줄(3조각)과 아래 줄(2조각)을 가르는 가로선. */
    const val ROW_CUT = 0.62f

    /** 위 줄의 세로선 두 개. */
    private const val TOP_CUT_1 = 0.34f
    private const val TOP_CUT_2 = 0.66f

    /** 아래 줄의 세로선. */
    private const val BOTTOM_CUT = 0.50f

    /**
     * 조각 경계선 하나.
     *
     * [bulge] 는 탭이 볼록해지는 쪽입니다. 기준 방향(왼→오른, 위→아래)의 왼쪽 법선이 `+1` 입니다.
     * 같은 선을 두 조각이 함께 쓰므로, 한쪽에서는 볼록 탭, 다른 쪽에서는 오목 홈이 됩니다.
     */
    private class Cut(
        val x0: Float,
        val y0: Float,
        val x1: Float,
        val y1: Float,
        val bulge: Int
    ) {
        val length: Float get() = hypot(x1 - x0, y1 - y0)

        /** 캐노니컬 방향(시작 → 끝)으로 표본을 만듭니다. */
        fun samples(): List<PuzzlePoint> {
            val len = length
            if (len <= 0f) return listOf(PuzzlePoint(x0, y0), PuzzlePoint(x1, y1))
            val ux = (x1 - x0) / len
            val uy = (y1 - y0) / len
            // 왼쪽 법선(화면 좌표계: y 가 아래로 증가)
            val nx = -uy
            val ny = ux
            val amp = min(len * 0.26f, 0.058f) * bulge
            val steps = 26
            val out = ArrayList<PuzzlePoint>(steps + 1)
            for (i in 0..steps) {
                val u = i.toFloat() / steps
                val off = amp * knob(u)
                out.add(PuzzlePoint(x0 + ux * len * u + nx * off, y0 + uy * len * u + ny * off))
            }
            return out
        }

        /** 선 위 [u](0~1) 지점에서 탭이 얼마나 볼록한지 — 목이 좁고 머리가 둥근 모양. */
        private fun knob(u: Float): Float {
            if (u <= 0.30f || u >= 0.70f) return 0f
            val p = (u - 0.30f) / 0.40f
            val head = kotlin.math.sin(Math.PI * p.toDouble()).pow(0.55).toFloat()
            val neck = -0.16f * gauss(p, 0.20f, 0.075f) - 0.16f * gauss(p, 0.80f, 0.075f)
            return head + neck
        }

        private fun gauss(x: Float, center: Float, sigma: Float): Float {
            val t = (x - center) / sigma
            return kotlin.math.exp(-(t * t)).toFloat()
        }

        fun matches(a: PuzzlePoint, b: PuzzlePoint): Boolean =
            close(a.x, x0) && close(a.y, y0) && close(b.x, x1) && close(b.y, y1)

        private fun close(v: Float, target: Float): Boolean = abs(v - target) < 0.0005f
    }

    private val CUTS: List<Cut> = listOf(
        // 위 줄 세로선 — 아래로 내려가는 선
        Cut(TOP_CUT_1, 0f, TOP_CUT_1, ROW_CUT, +1),
        Cut(TOP_CUT_2, 0f, TOP_CUT_2, ROW_CUT, -1),
        // 아래 줄 세로선
        Cut(BOTTOM_CUT, ROW_CUT, BOTTOM_CUT, 1f, +1),
        // 가로선(네 토막) — 왼쪽에서 오른쪽으로
        Cut(0f, ROW_CUT, TOP_CUT_1, ROW_CUT, +1),
        Cut(TOP_CUT_1, ROW_CUT, BOTTOM_CUT, ROW_CUT, -1),
        Cut(BOTTOM_CUT, ROW_CUT, TOP_CUT_2, ROW_CUT, +1),
        Cut(TOP_CUT_2, ROW_CUT, 1f, ROW_CUT, -1)
    )

    /** 조각 i 의 시계방향 꼭짓점 목록(변은 잘린 선이면 곡선 표본으로 대체됩니다). */
    val PIECE_POLYGONS: List<List<PuzzlePoint>> = listOf(
        // 0. 왼쪽 위
        polygon(
            listOf(
                PuzzlePoint(0f, 0f), PuzzlePoint(TOP_CUT_1, 0f),
                PuzzlePoint(TOP_CUT_1, ROW_CUT), PuzzlePoint(0f, ROW_CUT)
            )
        ),
        // 1. 가운데 위
        polygon(
            listOf(
                PuzzlePoint(TOP_CUT_1, 0f), PuzzlePoint(TOP_CUT_2, 0f),
                PuzzlePoint(TOP_CUT_2, ROW_CUT), PuzzlePoint(BOTTOM_CUT, ROW_CUT),
                PuzzlePoint(TOP_CUT_1, ROW_CUT)
            )
        ),
        // 2. 오른쪽 위
        polygon(
            listOf(
                PuzzlePoint(TOP_CUT_2, 0f), PuzzlePoint(1f, 0f),
                PuzzlePoint(1f, ROW_CUT), PuzzlePoint(TOP_CUT_2, ROW_CUT)
            )
        ),
        // 3. 왼쪽 아래
        polygon(
            listOf(
                PuzzlePoint(0f, ROW_CUT), PuzzlePoint(TOP_CUT_1, ROW_CUT),
                PuzzlePoint(BOTTOM_CUT, ROW_CUT), PuzzlePoint(BOTTOM_CUT, 1f),
                PuzzlePoint(0f, 1f)
            )
        ),
        // 4. 오른쪽 아래
        polygon(
            listOf(
                PuzzlePoint(BOTTOM_CUT, ROW_CUT), PuzzlePoint(TOP_CUT_2, ROW_CUT),
                PuzzlePoint(1f, ROW_CUT), PuzzlePoint(1f, 1f),
                PuzzlePoint(BOTTOM_CUT, 1f)
            )
        )
    )

    fun polygon(index: Int): List<PuzzlePoint> = PIECE_POLYGONS[index.coerceIn(0, PIECES - 1)]

    /** 조각 하나의 면적(0~1 비율). 탭의 볼록함·오목함까지 반영합니다. */
    fun area(index: Int): Float = areaOf(polygon(index))

    fun areaOf(points: List<PuzzlePoint>): Float {
        if (points.size < 3) return 0f
        var sum = 0f
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            sum += a.x * b.y - b.x * a.y
        }
        return abs(sum) / 2f
    }

    /** 조각의 경계 상자 [left, top, right, bottom]. */
    fun bounds(index: Int): FloatArray {
        val pts = polygon(index)
        var l = 1f
        var t = 1f
        var r = 0f
        var b = 0f
        for (p in pts) {
            if (p.x < l) l = p.x
            if (p.y < t) t = p.y
            if (p.x > r) r = p.x
            if (p.y > b) b = p.y
        }
        return floatArrayOf(l, t, r, b)
    }

    /** (x, y) 가 조각 안에 있는가(광선 세기). */
    fun contains(index: Int, x: Float, y: Float): Boolean = containsPolygon(polygon(index), x, y)

    fun containsPolygon(points: List<PuzzlePoint>, x: Float, y: Float): Boolean {
        var inside = false
        var j = points.size - 1
        for (i in points.indices) {
            val pi = points[i]
            val pj = points[j]
            if ((pi.y > y) != (pj.y > y)) {
                val cx = (pj.x - pi.x) * (y - pi.y) / (pj.y - pi.y) + pi.x
                if (x < cx) inside = !inside
            }
            j = i
        }
        return inside
    }

    /** 조각 [index] 의 경계선을 따라가는 점 목록을 하나로 이어 붙입니다. */
    private fun polygon(corners: List<PuzzlePoint>): List<PuzzlePoint> {
        val out = ArrayList<PuzzlePoint>(corners.size * 12)
        for (i in corners.indices) {
            val a = corners[i]
            val b = corners[(i + 1) % corners.size]
            val edge = edgePoints(a, b)
            if (out.isEmpty()) {
                out.addAll(edge)
            } else {
                // 앞 점과 겹치는 첫 점은 건너뜁니다.
                out.addAll(edge.drop(1))
            }
        }
        // 마지막 점이 첫 점과 같으면 덜어 냅니다.
        if (out.size > 2) {
            val f = out.first()
            val l = out.last()
            if (abs(f.x - l.x) < 0.0005f && abs(f.y - l.y) < 0.0005f) out.removeAt(out.size - 1)
        }
        return out
    }

    /** a → b 로 가는 변의 점 목록 — 잘린 선이면 그 선의 표본(방향에 맞춰)을 돌려줍니다. */
    private fun edgePoints(a: PuzzlePoint, b: PuzzlePoint): List<PuzzlePoint> {
        for (cut in CUTS) {
            if (cut.matches(a, b)) return cut.samples()
            if (cut.matches(b, a)) return cut.samples().reversed()
        }
        return listOf(a, b)
    }

    /** 조각 하나를 무작위로 고를 때 쓰는 기본 순서(테스트·미리보기용). */
    fun shuffled(random: Random = Random.Default): List<Int> = (0 until PIECES).shuffled(random)
}

object RewardRules {

    /** 보상 사진 장수. */
    const val PHOTO_COUNT = 3

    /** 한 장을 다 맞추는 데 필요한 승리 수(조각 수). */
    const val STEPS = 5

    /** 다섯 조각이 모두 맞춰진 표식. */
    const val FULL_MASK = (1 shl STEPS) - 1

    val INITIAL = RewardProgress()

    /**
     * 한 판 이겼을 때의 진행도.
     * 아직 안 맞춘 조각 중 **무작위로 하나**를 제자리에 맞춥니다.
     * 다섯 조각이 모두 맞으면 다음 사진으로 넘어갑니다.
     */
    fun onWin(p: RewardProgress, random: Random = Random.Default): RewardProgress {
        if (allDone(p)) return p
        val opened = p.mask and FULL_MASK
        val closedBits = (0 until STEPS).filter { opened and (1 shl it) == 0 }
        if (closedBits.isEmpty()) return p
        val nextMask = opened or (1 shl closedBits[random.nextInt(closedBits.size)])
        if (nextMask != FULL_MASK) return RewardProgress(p.photoIndex, nextMask)
        val photo = p.photoIndex + 1
        return if (photo >= PHOTO_COUNT) RewardProgress(PHOTO_COUNT, 0) else RewardProgress(photo, 0)
    }

    /**
     * 이긴 직후 화면에 **단독으로 크게** 보여 줄 진행도.
     *
     * 5승째로 사진 한 장이 완성되면, 다음 사진의 빈 퍼즐이 아니라
     * 방금 완성된 사진이 **다 맞춰진 모습**으로 보여야 합니다.
     */
    fun showcase(before: RewardProgress, after: RewardProgress): RewardProgress =
        if (after.photoIndex != before.photoIndex && !allDone(before)) {
            RewardProgress(currentPhoto(before), FULL_MASK)
        } else {
            after
        }

    /** 세 장 모두 다 열었는가. */
    fun allDone(p: RewardProgress): Boolean = p.photoIndex >= PHOTO_COUNT

    /** 지금 화면에 보여 줄 사진 번호(0부터, 완성 뒤에는 마지막 장). */
    fun currentPhoto(p: RewardProgress): Int =
        p.photoIndex.coerceIn(0, PHOTO_COUNT - 1)

    /** 지금 사진에서 맞춰진 조각 수(완성 뒤에는 5). */
    fun currentRevealed(p: RewardProgress): Int =
        if (allDone(p)) STEPS else p.revealed.coerceIn(0, STEPS)

    /** 지금 사진의 조각 표식(완성 뒤에는 전부 맞춰진 상태). */
    fun currentMask(p: RewardProgress): Int =
        if (allDone(p)) FULL_MASK else p.mask and FULL_MASK

    /** 조각 [index] 가 맞춰졌는가. */
    fun isRegionRevealed(p: RewardProgress, index: Int): Boolean =
        index in 0 until STEPS && currentMask(p) and (1 shl index) != 0

    /** 완성한 사진 수 — 화면 아래 점 표시에 씁니다. */
    fun completedPhotos(p: RewardProgress): Int =
        if (allDone(p)) PHOTO_COUNT else p.photoIndex

    /**
     * 이미 다 맞춘 사진 번호 목록(0부터, 완성한 순서).
     * 사진첩이 이 목록으로 지난 보상을 다시 꺼내 보여 줍니다.
     */
    fun completedPhotoIndices(p: RewardProgress): List<Int> =
        (0 until completedPhotos(p)).toList()

    /** 사진첩에 크게 띄울 한 장 — 완성한 사진만 꺼낼 수 있습니다(아직이면 null). */
    fun albumPhoto(p: RewardProgress, index: Int): RewardProgress? =
        if (index in completedPhotoIndices(p)) RewardProgress(index, FULL_MASK) else null

    /** 사진첩 탭에 쓰는 글자 — "완성한 보상 (2장)". */
    fun albumLabel(p: RewardProgress): String =
        "완성한 보상 (${completedPhotos(p)}장)"

    /** 사진 한 장의 이름 — "1번째 사진". */
    fun photoLabel(index: Int): String = "${index + 1}번째 사진"

    fun decode(text: String?): RewardProgress {
        if (text.isNullOrBlank()) return INITIAL
        val f = text.split(',')
        // v1.0.9 부터: "v2,사진,조각표식"
        if (f.size >= 3 && f[0].trim() == VERSION) {
            val photo = f[1].toIntOrNull()?.coerceIn(0, PHOTO_COUNT) ?: return INITIAL
            val mask = f[2].toIntOrNull()?.and(FULL_MASK) ?: 0
            return RewardProgress(photo, mask)
        }
        // v1.0.8 까지: "사진,칸수" — 앞에서부터 차례로 열린 것으로 되살립니다.
        if (f.size < 2) return INITIAL
        val photo = f[0].toIntOrNull()?.coerceIn(0, PHOTO_COUNT) ?: return INITIAL
        val revealed = f[1].toIntOrNull()?.coerceIn(0, STEPS) ?: return INITIAL
        return RewardProgress(photo, if (revealed >= STEPS) FULL_MASK else (1 shl revealed) - 1)
    }

    fun encode(p: RewardProgress): String = "$VERSION,${p.photoIndex},${p.mask and FULL_MASK}"

    private const val VERSION = "v2"
}
