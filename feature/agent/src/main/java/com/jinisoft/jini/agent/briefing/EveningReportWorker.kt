package com.jinisoft.jini.agent.briefing

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jinisoft.jini.agent.analyze.BehaviorAnalyzer
import com.jinisoft.jini.agent.analyze.PatternDetector
import com.jinisoft.jini.agent.collect.AgentTime
import com.jinisoft.jini.agent.data.AgentStore
import com.jinisoft.jini.agent.data.ReportKind
import com.jinisoft.jini.agent.service.AgentNotifications

/**
 * 저녁 하루 보고서(매일 설정 시각, 기본 21:00).
 *
 * 당일 많이 쓴 앱 TOP 5(사용 시간·실행 횟수)·시간대별 패턴·새로 발견한 패턴·추천 내역을
 * DAILY_REPORT(EVENING) 에 저장하고 알림으로 알립니다.
 */
class EveningReportWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext
        val repository = AgentStore.repository(app)
        val settings = runCatching { repository.settings() }.getOrNull() ?: return Result.success()
        if (!settings.eveningReportEnabled) return Result.success()

        val now = System.currentTimeMillis()
        val todayStart = AgentTime.startOfDay(now)
        val weekStart = AgentTime.startOfDaysAgo(now, 7)

        val todayUsage = runCatching { repository.usageBetween(todayStart, now) }.getOrDefault(emptyList())
        val todayNotifications = runCatching { repository.notificationsBetween(todayStart, now) }.getOrDefault(emptyList())
        val summary = BehaviorAnalyzer.summarize(todayUsage, todayNotifications, now, windowDays = 1, topLimit = 5)

        // 새로 발견한 패턴: 오늘 처음 보는 dedupKey 만 셉니다.
        val weekUsage = runCatching { repository.usageBetween(weekStart, now) }.getOrDefault(emptyList())
        val weekNotifications = runCatching { repository.notificationsBetween(weekStart, now) }.getOrDefault(emptyList())
        val detection = PatternDetector.detect(weekUsage, weekNotifications, now, windowDays = 7)
        val known = runCatching { repository.patternsOnce().map { it.dedupKey }.toSet() }.getOrDefault(emptySet())
        val newPatterns = detection.patterns.filter { it.dedupKey !in known }
        if (detection.patterns.isNotEmpty()) {
            runCatching { repository.savePatterns(detection.patterns) }
        }

        val recommendations = runCatching {
            repository.recommendationsSince(todayStart)
        }.getOrDefault(emptyList())

        val report = BriefingComposer.evening(
            now = now,
            date = AgentTime.todayKey(now),
            summary = summary,
            newPatternCount = newPatterns.size,
            recommendations = recommendations
        )
        runCatching { repository.saveReport(report) }
        AgentNotifications.postBriefing(app, report.title, report.summary)
        return Result.success()
    }
}
