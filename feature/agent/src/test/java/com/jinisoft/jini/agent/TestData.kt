package com.jinisoft.jini.agent

import com.jinisoft.jini.agent.collect.AgentTime
import com.jinisoft.jini.agent.data.AppUsage
import com.jinisoft.jini.agent.data.BehaviorPattern
import com.jinisoft.jini.agent.data.NotificationLog
import com.jinisoft.jini.agent.data.PatternType
import java.time.LocalDateTime
import java.time.ZoneId

/** 단위 테스트에서 쓰는 값 만들기. 시간은 기기 시간대로 계산합니다. */
object TestData {

    fun millisAt(year: Int = 2026, month: Int = 12, day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

    fun usage(
        packageName: String = "com.example.app",
        appLabel: String = "예시앱",
        at: Long,
        minutes: Long = 5
    ): AppUsage {
        val duration = minutes * 60_000L
        return AppUsage(
            packageName = packageName,
            appLabel = appLabel,
            date = AgentTime.dateKey(at),
            startAt = at,
            endAt = at + duration,
            durationMs = duration,
            hourSlot = AgentTime.hourSlot(AgentTime.hourOf(at)),
            dayOfWeek = AgentTime.dayOfWeek(at)
        )
    }

    fun notification(
        packageName: String = "com.example.chat",
        appLabel: String = "예시톡",
        at: Long,
        category: String? = "msg"
    ): NotificationLog = NotificationLog(
        packageName = packageName,
        appLabel = appLabel,
        postedAt = at,
        date = AgentTime.dateKey(at),
        hourSlot = AgentTime.hourSlot(AgentTime.hourOf(at)),
        dayOfWeek = AgentTime.dayOfWeek(at),
        category = category,
        createdAt = at
    )

    fun pattern(
        type: PatternType = PatternType.FREQUENT_APP,
        packageName: String = "com.example.app",
        appLabel: String = "예시앱",
        occurrences: Int = 6,
        distinctDays: Int = 3,
        confidence: Double = 0.7,
        dedupKey: String = "FREQUENT_APP|$packageName",
        hourSlot: Int? = null,
        dayOfWeek: Int? = null
    ): BehaviorPattern = BehaviorPattern(
        type = type,
        packageName = packageName,
        appLabel = appLabel,
        hourSlot = hourSlot,
        dayOfWeek = dayOfWeek,
        occurrences = occurrences,
        distinctDays = distinctDays,
        confidence = confidence,
        dedupKey = dedupKey,
        windowDays = 7,
        firstSeenAt = 0,
        lastSeenAt = 0,
        detectedAt = 0
    )
}
