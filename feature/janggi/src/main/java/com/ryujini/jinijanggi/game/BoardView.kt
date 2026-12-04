package com.ryujini.jinijanggi.game

/**
 * 판을 화면에 놓는 순서.
 *
 * 사용자가 고른 진영은 **항상 화면 아래쪽**에 옵니다.
 * - 초(楚)는 판 번호 y=0 이 자기 진영이므로, 초를 잡으면 판을 위아래로 뒤집어 y=0 이 화면 맨 아래(9행)로 갑니다.
 * - 한(漢)은 y=9 가 자기 진영이라 뒤집지 않습니다.
 *
 * 가로(파일)는 뒤집지 않습니다. 장기에서는 파일보다 위아래 진영이 중요하고,
 * 좌우를 뒤집으면 차림(마상 배치)을 읽는 방향이 헷갈리기 때문입니다.
 */
object BoardView {

    /** 판의 y(0=초 진영, 9=한 진영)가 화면 몇 번째 줄(0=맨 위, 9=맨 아래)인지. */
    fun screenRow(y: Int, userSide: Side): Int =
        if (userSide == Side.CHO) Board.HEIGHT - 1 - y else y

    /** 화면 줄을 다시 판의 y로. screenRow 와 같은 함수(뒤집기는 두 번 하면 제자리). */
    fun boardRow(row: Int, userSide: Side): Int = screenRow(row, userSide)

    fun screenCol(x: Int, userSide: Side): Int = x

    fun boardCol(col: Int, userSide: Side): Int = col
}
