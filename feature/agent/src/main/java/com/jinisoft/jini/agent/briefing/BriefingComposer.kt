package com.jinisoft.jini.agent.briefing

import com.jinisoft.jini.agent.analyze.BehaviorSummary
import com.jinisoft.jini.agent.collect.AgentTime
import com.jinisoft.jini.agent.data.DailyReport
import com.jinisoft.jini.agent.data.Recommendation
import com.jinisoft.jini.agent.data.ReportKind

/**
 * 브리핑·보고서 문장 만들기(순수 함수).
 *
 * 네트워크나 DB 없이 값만 받아 문장을 만들기 때문에 단위 테스트로 그대로 확인합니다.
 */
object BriefingComposer {

    /** 아침 인사말. 07:30 기준이지만 시간대에 따라 다르게 인사합니다. */
    fun greeting(hour: Int): String = when (hour) {
        in 0..4 -> "늦은 밤이네요"
        in 5..8 -> "좋은 아침입니다"
        in 9..11 -> "좋은 아침입니다"
        in 12..17 -> "좋은 오후입니다"
        in 18..21 -> "좋은 저녁입니다"
        else -> "늦은 시간입니다"
    }

    fun morning(
        now: Long,
        weather: WeatherSnapshot?,
        news: List<NewsItem>,
        recommendations: List<Recommendation>
    ): MorningBriefing {
        val hour = AgentTime.hourOf(now)
        val body = StringBuilder()
        body.append(greeting(hour)).append(", 류지니님.\n")

        body.append("\n[오늘 날씨]\n")
        if (weather == null) {
            body.append("날씨를 받지 못했어요(오프라인).\n")
        } else {
            val temp = weather.temperatureC?.let { "${formatTemp(it)}°" } ?: "-"
            body.append("${weather.condition} $temp")
            if (weather.highC != null || weather.lowC != null) {
                body.append(" (최고 ${weather.highC?.let(::formatTemp) ?: "-"}° / 최저 ${weather.lowC?.let(::formatTemp) ?: "-"}°)")
            }
            body.append("\n")
            weather.precipitationProbability?.let { body.append("강수확률 $it%\n") }
            if (weather.pm10 != null || weather.pm25 != null) {
                body.append("미세먼지 ${weather.dustGrade ?: "-"}")
                weather.pm25?.let { body.append(" · 초미세먼지 ${weather.ultraDustGrade ?: "-"}") }
                body.append("\n")
            }
            if (weather.fromCache && weather.fetchedAt > 0) {
                body.append("(마지막으로 받은 값: ${AgentTime.prettyDate(weather.fetchedAt)} ${" %02d:%02d".format(AgentTime.hourOf(weather.fetchedAt), minuteOf(weather.fetchedAt))})\n")
            }
        }

        body.append("\n[오늘의 주요 뉴스]\n")
        if (news.isEmpty()) {
            body.append("뉴스를 받지 못했어요(오프라인).\n")
        } else {
            news.take(5).forEachIndexed { index, item ->
                body.append("${index + 1}. ${item.title}")
                item.source?.let { body.append(" - $it") }
                body.append("\n")
            }
        }

        if (recommendations.isNotEmpty()) {
            body.append("\n[지니의 행동 제안]\n")
            recommendations.take(3).forEach { rec ->
                body.append("· ${rec.title}\n  ${rec.body}\n")
            }
        }

        val title = "${AgentTime.prettyDate(now)} 아침 브리핑"
        return MorningBriefing(title = title, body = body.toString().trimEnd())
    }

    /**
     * 저녁 보고서.
     *
     * 당일 많이 쓴 앱 TOP 5(사용 시간·실행 횟수), 시간대별 패턴, 새로 발견한 패턴 수,
     * 오늘 만든 추천 수를 담아 [DailyReport] 로 돌려줍니다(호출하는 쪽이 DAILY_REPORT 에 저장).
     */
    fun evening(
        now: Long,
        date: String,
        summary: BehaviorSummary,
        newPatternCount: Int,
        recommendations: List<Recommendation>
    ): DailyReport {
        val body = StringBuilder()
        if (summary.insufficientData) {
            body.append("오늘은 기록이 적어 보고서를 만들기 어려웠어요.\n")
            body.append("지니 에이전트를 켜 두면 내일부터 쌓입니다.\n")
        } else {
            body.append("오늘 앱을 ${summary.totalLaunches}번 열고 ${summary.totalMinutes}분 사용했어요.\n")
            body.append("기록이 있는 날: ${summary.activeDays}일\n")

            body.append("\n[많이 쓴 앱 TOP ${summary.topApps.size}]\n")
            summary.topApps.forEachIndexed { index, stat ->
                body.append("${index + 1}. ${stat.appLabel} — ${stat.minutes}분 · ${stat.launches}회\n")
            }

            val peak = summary.hourHistogram.indexOfFirst { it == summary.hourHistogram.maxOrNull() }
            if (peak >= 0 && summary.hourHistogram[peak] > 0) {
                body.append("\n[시간대]\n")
                body.append("가장 많이 연 시간대: ${AgentTime.slotLabel(peak)} (${summary.hourHistogram[peak]}회)\n")
            }

            if (summary.notificationTotal > 0) {
                body.append("\n[알림]\n")
                body.append("오늘 알림 ${summary.notificationTotal}건")
                summary.topNotificationApps.take(3).firstOrNull()?.let { (label, count) ->
                    body.append(" · 가장 많은 앱: $label ${count}건")
                }
                body.append("\n")
            }
        }

        if (newPatternCount > 0) {
            body.append("\n새로 발견한 패턴 ${newPatternCount}개\n")
        }
        if (recommendations.isNotEmpty()) {
            body.append("\n[오늘의 추천]\n")
            recommendations.take(3).forEach { rec ->
                body.append("· ${rec.title}\n")
            }
        }

        return DailyReport(
            date = date,
            kind = ReportKind.EVENING,
            generatedAt = now,
            title = "${AgentTime.prettyDate(now)} 하루 보고서",
            summary = body.toString().trimEnd(),
            topAppsCsv = summary.topApps.joinToString(";") { "${it.packageName}|${it.appLabel}|${it.minutes}|${it.launches}" },
            newPatternCount = newPatternCount,
            recommendationCount = recommendations.size
        )
    }

    fun formatTemp(value: Double): String {
        val rounded = Math.round(value * 10.0) / 10.0
        return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString() else rounded.toString()
    }

    private fun minuteOf(epochMillis: Long): Int {
        val zone = java.time.ZoneId.systemDefault()
        return java.time.Instant.ofEpochMilli(epochMillis).atZone(zone).minute
    }
}
