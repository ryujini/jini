package com.jinisoft.jini.agent.collect

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * 시간대·날짜 계산을 한 곳에 모읍니다.
 *
 * 분석은 "3시간 묶음(하루 8칸)"과 "요일(1=월~7=일)"로만 패턴을 셉니다.
 * 이렇게 하면 7일·30일 창이 달라져도 같은 규칙으로 비교할 수 있습니다.
 */
object AgentTime {

    /** 하루를 3시간씩 8칸으로 나눕니다(0~7). */
    const val SLOTS_PER_DAY = 8

    fun hourSlot(hourOfDay: Int): Int = (hourOfDay.coerceIn(0, 23)) / 3

    fun slotStartHour(slot: Int): Int = slot.coerceIn(0, SLOTS_PER_DAY - 1) * 3

    /** "06~09시" 처럼 사람이 읽는 이름. */
    fun slotLabel(slot: Int): String {
        val start = slotStartHour(slot)
        return "%02d~%02d시".format(start, start + 3)
    }

    fun dateKey(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate().toString()

    /** 1=월 … 7=일 (java.time 과 같은 번호). */
    fun dayOfWeek(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Int =
        Instant.ofEpochMilli(epochMillis).atZone(zone).dayOfWeek.value

    fun dayLabel(dayOfWeek: Int): String =
        listOf("월", "화", "수", "목", "금", "토", "일").getOrNull(dayOfWeek - 1) ?: "?"

    fun hourOf(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Int =
        Instant.ofEpochMilli(epochMillis).atZone(zone).hour

    fun startOfDay(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
            .atStartOfDay(zone).toInstant().toEpochMilli()

    fun startOfDaysAgo(now: Long, days: Int, zone: ZoneId = ZoneId.systemDefault()): Long {
        val day = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().minusDays(days.toLong())
        return day.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun todayKey(now: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toString()

    fun yesterdayKey(now: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(now).atZone(zone).toLocalDate().minusDays(1).toString()

    /** "12월 6일 (토)" 처럼 보고서 제목에 쓰는 날짜. */
    fun prettyDate(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
        val day = dayLabel(date.dayOfWeek.value)
        return "${date.monthValue}월 ${date.dayOfMonth}일 ($day)"
    }

    /** 다음 [hour]:[minute] 까지 남은 밀리초(오늘이 지났으면 내일). */
    fun delayUntilNext(
        now: Long,
        hour: Int,
        minute: Int,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        val nowZoned = Instant.ofEpochMilli(now).atZone(zone)
        var target: LocalDateTime = nowZoned.toLocalDate().atTime(LocalTime.of(hour, minute))
        if (!target.isAfter(nowZoned.toLocalDateTime())) {
            target = target.plusDays(1)
        }
        return target.atZone(zone).toInstant().toEpochMilli() - now
    }

    fun dateKeyOfLocal(date: LocalDate): String = date.toString()

    fun millisOfDay(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val zoned = Instant.ofEpochMilli(epochMillis).atZone(zone)
        return zoned.toLocalTime().toSecondOfDay() * 1000L
    }
}
