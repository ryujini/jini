package com.jinisoft.jini.agent.briefing

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jinisoft.jini.agent.collect.AgentTime
import com.jinisoft.jini.agent.data.AgentStore
import com.jinisoft.jini.agent.data.DailyReport
import com.jinisoft.jini.agent.data.ReportKind
import com.jinisoft.jini.agent.service.AgentNotifications

/**
 * 아침 브리핑(매일 설정 시각, 기본 07:30).
 *
 * 오늘 날씨·기온·강수확률·미세먼지(Open-Meteo) + 주요 뉴스 TOP 5(Google News 한국 RSS)
 * + 개인화 행동 추천을 한 알림으로 보내고 DAILY_REPORT 에 남깁니다.
 * 오프라인이면 마지막으로 받은 날씨(캐시)를 쓰고, 뉴스는 생략합니다.
 */
class MorningBriefingWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext
        val repository = AgentStore.repository(app)
        val settings = runCatching { repository.settings() }.getOrNull() ?: return Result.success()
        if (!settings.morningBriefingEnabled) return Result.success()

        val now = System.currentTimeMillis()
        val (lat, lon) = BriefingLocation.coordinates(app, settings)

        val weather = runCatching {
            WeatherClient(cache = PrefsWeatherCache(app)).current(lat, lon)
        }.getOrNull()
        val news = runCatching { NewsClient().top(5) }.getOrDefault(emptyList())
        val recommendations = runCatching {
            repository.recommendationsSince(AgentTime.startOfDaysAgo(now, 1)).take(3)
        }.getOrDefault(emptyList())

        val briefing = BriefingComposer.morning(now, weather, news, recommendations)
        runCatching {
            repository.saveReport(
                DailyReport(
                    date = AgentTime.todayKey(now),
                    kind = ReportKind.MORNING,
                    generatedAt = now,
                    title = briefing.title,
                    summary = briefing.body,
                    newPatternCount = 0,
                    recommendationCount = recommendations.size
                )
            )
        }
        AgentNotifications.postBriefing(app, briefing.title, briefing.body)
        return Result.success()
    }
}
