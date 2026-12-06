package com.jinisoft.jini.agent.recommend

import com.jinisoft.jini.agent.collect.AgentTime
import com.jinisoft.jini.agent.data.AgentSettings
import com.jinisoft.jini.agent.data.BehaviorPattern
import com.jinisoft.jini.agent.data.PatternType
import com.jinisoft.jini.agent.data.Recommendation
import com.jinisoft.jini.agent.data.RecommendationType

/**
 * 패턴 → 추천 문장.
 *
 * 규칙
 * - 사용자가 설정에서 추천을 끄면 아무것도 만들지 않습니다.
 * - 신뢰도가 설정값(기본 0.5)보다 낮은 패턴은 추천하지 않습니다(추측 금지).
 * - 같은 dedupKey 는 [RecommendationPolicy] 기간(3일) 안에 다시 만들지 않습니다.
 * - 한 번에 최대 [MAX_PER_RUN]개만, 신뢰도 높은 순서로 보여 줍니다.
 */
object RecommendationEngine {

    const val MAX_PER_RUN = 3

    fun build(
        patterns: List<BehaviorPattern>,
        settings: AgentSettings,
        existing: List<Recommendation>,
        now: Long
    ): List<Recommendation> {
        if (!settings.recommendationEnabled) return emptyList()
        val threshold = settings.recommendationMinConfidence.coerceIn(0.3, 0.95)
        val existingKeys = existing.map { it.dedupKey }.toSet()

        val drafts = patterns
            .asSequence()
            .filter { it.confidence >= threshold }
            .filter { "REC|${it.dedupKey}" !in existingKeys }
            .sortedWith(compareByDescending<BehaviorPattern> { it.confidence }.thenByDescending { it.occurrences })
            .map { pattern -> toRecommendation(pattern, now) }
            .distinctBy { it.dedupKey }
            .take(MAX_PER_RUN)
            .toList()
        return drafts
    }

    fun dedupKeyOf(pattern: BehaviorPattern): String = "REC|${pattern.dedupKey}"

    private fun toRecommendation(pattern: BehaviorPattern, now: Long): Recommendation {
        val title: String
        val body: String
        val type: RecommendationType
        val dueHour: Int?

        when (pattern.type) {
            PatternType.FREQUENT_APP -> {
                type = RecommendationType.FREQUENT_APP
                dueHour = null
                title = "요즘 자주 여는 앱: ${pattern.appLabel}"
                body = "최근 ${pattern.windowDays}일 동안 ${pattern.occurrences}번 열었습니다. " +
                    "필요한 일이 끝났다면 잠시 닫아 두는 건 어떨까요?"
            }

            PatternType.TIME_OF_DAY -> {
                type = RecommendationType.TIME_REMINDER
                dueHour = pattern.hourSlot?.let { AgentTime.slotStartHour(it) }
                title = "${AgentTime.slotLabel(pattern.hourSlot ?: 0)} ${pattern.appLabel}"
                body = "이 시간대에 ${pattern.occurrences}번(${pattern.distinctDays}일) 열었습니다. " +
                    "지금 확인할 일이 있으면 지니가 함께 볼게요."
            }

            PatternType.WEEKDAY_TIME -> {
                type = RecommendationType.TIME_REMINDER
                dueHour = pattern.hourSlot?.let { AgentTime.slotStartHour(it) }
                title = "${AgentTime.dayLabel(pattern.dayOfWeek ?: 1)}요일 ${AgentTime.slotLabel(pattern.hourSlot ?: 0)} ${pattern.appLabel}"
                body = "최근 ${pattern.windowDays}일 중 ${pattern.distinctDays}일, " +
                    "이 요일·시간대에 ${pattern.occurrences}번 열었습니다."
            }

            PatternType.APP_SEQUENCE -> {
                type = RecommendationType.WORKFLOW
                dueHour = null
                title = "${pattern.appLabel} 다음엔 ${pattern.secondaryLabel ?: "다음 앱"}"
                body = "${pattern.appLabel}을(를) 연 뒤 ${pattern.secondaryLabel}을(를) " +
                    "${pattern.occurrences}번 이어서 열었습니다(${pattern.distinctDays}일). " +
                    "한 번에 정리할 수 있게 순서를 기억해 둘게요."
            }

            PatternType.NOTIFICATION_FREQUENCY -> {
                type = RecommendationType.NOTIFICATION_HABIT
                dueHour = null
                title = "${pattern.appLabel} 알림이 잦습니다"
                body = "최근 ${pattern.windowDays}일 동안 ${pattern.occurrences}건(${pattern.distinctDays}일) " +
                    "받았습니다. 알림을 줄이거나 하루 한 번 모아 보는 것도 방법입니다."
            }
        }

        return Recommendation(
            type = type,
            title = title,
            body = body,
            packageName = pattern.packageName,
            dedupKey = dedupKeyOf(pattern),
            confidence = pattern.confidence,
            dueHour = dueHour,
            createdAt = now
        )
    }
}
