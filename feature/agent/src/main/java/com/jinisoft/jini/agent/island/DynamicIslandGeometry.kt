package com.jinisoft.jini.agent.island

/**
 * 화면 위쪽 컷아웃(카메라 홀·노치)의 사각 영역.
 *
 * 안드로이드 `Rect` 를 그대로 쓰면 JVM 단위 테스트에서 값이 0 으로 채워지므로,
 * 계산에 필요한 값만 담는 작은 자료형을 따로 둡니다.
 */
data class CutoutBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
    val centerX: Int get() = left + width / 2

    /** 화면 위쪽 가장자리에 붙은 컷아웃인가(위쪽 컷아웃만 알약 정렬에 씁니다). */
    fun isTopCutout(screenHeightPx: Int): Boolean =
        height > 0 && top <= screenHeightPx / 3 && bottom <= screenHeightPx / 3
}

/** 알약을 놓을 자리(화면 픽셀). */
data class IslandPlacement(val centerX: Int, val top: Int)

/**
 * 알약 배치 계산(순수 함수).
 *
 * 사양(AGENTS.md §9-1):
 * - 위쪽 컷아웃이 있으면 **그 가로 중심**에 맞춥니다(펀치홀이 한쪽에 있는 기기도 그 자리에).
 * - 세로는 상태 표시줄·컷아웃 띠의 **바로 아래**에 붙여, 어떤 기기에서도 상태 표시줄에 가려지지 않게 합니다.
 *   ([verticalGapPx] 만큼만 띄웁니다.)
 * - 화면 가장자리를 넘지 않게 여백만큼 잘라 냅니다.
 *
 * 컷아웃 정보가 없는 기기(대부분의 구형·일반 폰)는 상태 표시줄 아래 화면 가운데에 놓입니다.
 */
object DynamicIslandGeometry {

    /**
     * @param screenWidthPx 화면 폭(px)
     * @param screenHeightPx 화면 높이(px)
     * @param cutout 위쪽 컷아웃 영역(없으면 null)
     * @param statusBarHeightPx 상태 표시줄 높이(px)
     * @param pillHeightPx 접힌 알약의 높이(px) — 펼쳐질 때는 이 자리에서 아래로 자랍니다.
     * @param edgeMarginPx 화면 양옆 최소 여백(px)
     * @param verticalGapPx 띠 아래로 띄우는 간격(px)
     */
    fun placement(
        screenWidthPx: Int,
        screenHeightPx: Int,
        cutout: CutoutBounds?,
        statusBarHeightPx: Int,
        pillHeightPx: Int,
        edgeMarginPx: Int = 0,
        verticalGapPx: Int = 0
    ): IslandPlacement {
        val width = screenWidthPx.coerceAtLeast(1)
        val height = screenHeightPx.coerceAtLeast(1)
        val pill = pillHeightPx.coerceAtLeast(0)
        val topCutout = cutout?.takeIf { it.isTopCutout(height) }

        // 알약이 놓이는 세로 띠: 상태 표시줄과 컷아웃 중 더 아래까지 내려온 쪽.
        val bandBottom = maxOf(statusBarHeightPx.coerceAtLeast(0), topCutout?.bottom ?: 0)
        val top = (bandBottom + verticalGapPx.coerceIn(0, height))
            .coerceIn(0, (height - pill).coerceAtLeast(0))

        val margin = edgeMarginPx.coerceIn(0, width / 2)
        val desiredCenter = topCutout?.centerX ?: (width / 2)
        val centerX = desiredCenter.coerceIn(margin, (width - margin).coerceAtLeast(margin))

        return IslandPlacement(centerX = centerX, top = top)
    }
}
