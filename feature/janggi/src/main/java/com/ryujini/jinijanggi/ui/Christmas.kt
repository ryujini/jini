package com.ryujini.jinijanggi.ui

import java.time.LocalDate
import java.util.Calendar

/**
 * 크리스마스 이브(12/24)와 크리스마스(12/25) 판별.
 *
 * 이 날에는 설정의 🎄 스위치가 켜져 있으면 일반 배경음악 대신 캐롤이 흐릅니다.
 * 날짜만 보는 순수한 규칙이라 단위 테스트로 확인합니다.
 */
object ChristmasRules {

    /** 크리스마스 이브와 크리스마스. */
    val DAYS = 24..25

    /** 12월 24~25일인가. */
    fun isChristmas(month: Int, day: Int): Boolean = month == 12 && day in DAYS

    /** 오늘 기준. */
    fun isChristmas(date: LocalDate): Boolean = isChristmas(date.monthValue, date.dayOfMonth)

    /** 기기 달력 기준. */
    fun isChristmas(calendar: Calendar): Boolean =
        isChristmas(calendar.get(Calendar.MONTH) + 1, calendar.get(Calendar.DAY_OF_MONTH))

    fun today(): LocalDate = LocalDate.now()

    fun isChristmasToday(): Boolean = isChristmas(today())
}
