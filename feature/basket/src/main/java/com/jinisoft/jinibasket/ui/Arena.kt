package com.jinisoft.jinibasket.ui

import androidx.compose.ui.geometry.Offset
import com.jinisoft.jinibasket.game.Lane
import com.jinisoft.jinibasket.game.Side

/** 레인 하나의 경사로와 받침 위치(모두 0~1 비율). */
data class LaneShape(
    val rampFromX: Float,
    val rampFromY: Float,
    val rampToX: Float,
    val rampToY: Float,
    val catchX: Float,
    val catchY: Float
) {
    val rampFrom: Offset get() = Offset(rampFromX, rampFromY)
    val rampTo: Offset get() = Offset(rampToX, rampToY)
    val catchPoint: Offset get() = Offset(catchX, catchY)
}

/**
 * 놀이 영역 좌표계. 화면이 왼쪽·오른쪽 두 구역으로 나뉘고, 각 구역에 위·아래 두 레인이 있습니다.
 * 작물은 경사로를 굴러 내려와 받침선(catchY)에서 그 쪽 바구니와 만납니다.
 */
object Arena {

    /** 왼쪽 바구니와 오른쪽 바구니의 경계(화면 너비 비율). */
    const val CENTER_X = 0.5f

    val shapes: Map<Lane, LaneShape> = mapOf(
        Lane.TOP_LEFT to LaneShape(
            rampFromX = 0.095f, rampFromY = 0.020f,
            rampToX = 0.285f, rampToY = 0.180f,
            catchX = 0.285f, catchY = 0.445f
        ),
        Lane.TOP_RIGHT to LaneShape(
            rampFromX = 0.905f, rampFromY = 0.020f,
            rampToX = 0.715f, rampToY = 0.180f,
            catchX = 0.715f, catchY = 0.445f
        ),
        Lane.BOTTOM_LEFT to LaneShape(
            rampFromX = 0.095f, rampFromY = 0.505f,
            rampToX = 0.285f, rampToY = 0.665f,
            catchX = 0.285f, catchY = 0.895f
        ),
        Lane.BOTTOM_RIGHT to LaneShape(
            rampFromX = 0.905f, rampFromY = 0.505f,
            rampToX = 0.715f, rampToY = 0.665f,
            catchX = 0.715f, catchY = 0.895f
        )
    )

    fun shape(lane: Lane): LaneShape = shapes.getValue(lane)

    /** 터치한 x 가 어느 쪽 바구니 구역인지. */
    fun sideAt(x: Float): Side = if (x < CENTER_X) Side.LEFT else Side.RIGHT

    /** 터치한 자리가 위 레인인지 아래 레인인지. */
    fun isTopHalf(y: Float): Boolean = y < 0.5f

    /** 화면을 터치한 자리가 어느 레인인지 (좌상·우상·좌하·우하). */
    fun laneAt(x: Float, y: Float): Lane = Lane.of(sideAt(x), isTopHalf(y))

    /** 작물이 받침선에 닿는 순간의 화면 위치(0~1). */
    fun catchPoint(lane: Lane): Offset = shape(lane).catchPoint

    /** 그 쪽 바구니가 지금 지키는 레인의 받침점. */
    fun catchPoint(lane: Lane?): Offset? = lane?.let { shape(it).catchPoint }
}
