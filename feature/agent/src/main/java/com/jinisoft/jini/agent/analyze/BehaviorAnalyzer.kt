package com.jinisoft.jini.agent.analyze

import com.jinisoft.jini.agent.collect.AgentTime
import com.jinisoft.jini.agent.data.AppUsage
import com.jinisoft.jini.agent.data.NotificationLog

/** 앱 하나의 사용 요약. */
data class AppUsageStat(
    val packageName: String,
    val appLabel: String,
    val launches: Int,
    val totalMs: Long
) {
    val avgMsPerLaunch: Long get() = if (launches <= 0) 0 else totalMs / launches
    val minutes: Long get() = totalMs / 60_000L
}

/**
 * 대시보드·보고서가 쓰는 "이 기간의 사용 요약".
 *
 * 세는 방식은 단순하고 투명하게: 세션 수 = 실행 횟수, 세션 길이 합 = 사용 시간.
 */
data class BehaviorSummary(
    val windowDays: Int,
    val totalLaunches: Int,
    val totalUsageMs: Long,
    val activeDays: Int,
    val topApps: List<AppUsageStat>,
    /** 0~7 (3시간 묶음). */
    val hourHistogram: List<Int>,
    /** index 0=월 … 6=일. */
    val weekdayHistogram: List<Int>,
    val notificationTotal: Int,
    val topNotificationApps: List<Pair<String, Int>>,
    val insufficientData: Boolean
) {
    val totalMinutes: Long get() = totalUsageMs / 60_000L
}

/** 기간 안의 기록을 앱·시간대·요일별로 셉니다(자체 엔진, 외부 API 없음). */
object BehaviorAnalyzer {

    fun summarize(
        usage: List<AppUsage>,
        notifications: List<NotificationLog>,
        now: Long,
        windowDays: Int,
        topLimit: Int = 5
    ): BehaviorSummary {
        val launchesByHour = IntArray(AgentTime.SLOTS_PER_DAY)
        val launchesByWeekday = IntArray(7)
        usage.forEach { item ->
            if (item.hourSlot in launchesByHour.indices) launchesByHour[item.hourSlot]++
            val weekdayIndex = item.dayOfWeek - 1
            if (weekdayIndex in launchesByWeekday.indices) launchesByWeekday[weekdayIndex]++
        }

        val topApps = usage.groupBy { it.packageName }
            .map { (pkg, items) ->
                AppUsageStat(
                    packageName = pkg,
                    appLabel = items.first().appLabel,
                    launches = items.size,
                    totalMs = items.sumOf { it.durationMs }
                )
            }
            .sortedWith(compareByDescending<AppUsageStat> { it.launches }.thenByDescending { it.totalMs })
            .take(topLimit)

        val notificationCounts = notifications.groupingBy { it.packageName }.eachCount()
        val labels = notifications.groupBy { it.packageName }.mapValues { it.value.first().appLabel }
        val topNotificationApps = notificationCounts.entries
            .sortedByDescending { it.value }
            .take(topLimit)
            .map { it.key to it.value }

        val activeDays = usage.map { it.date }.distinct().size
        // 요약은 그날 기록만으로 충분합니다. (패턴 판단은 PatternDetector 가 이틀 이상을 요구합니다.)
        val noData = usage.isEmpty() && notifications.isEmpty()

        return BehaviorSummary(
            windowDays = windowDays,
            totalLaunches = usage.size,
            totalUsageMs = usage.sumOf { it.durationMs },
            activeDays = activeDays,
            topApps = topApps,
            hourHistogram = launchesByHour.toList(),
            weekdayHistogram = launchesByWeekday.toList(),
            notificationTotal = notifications.size,
            topNotificationApps = topNotificationApps.map { (pkg, count) ->
                (labels[pkg] ?: pkg) to count
            },
            insufficientData = noData
        )
    }
}
