package com.jinisoft.jini.agent.recommend

import com.jinisoft.jini.agent.TestData
import com.jinisoft.jini.agent.data.AgentSettings
import com.jinisoft.jini.agent.data.PatternType
import com.jinisoft.jini.agent.data.Recommendation
import com.jinisoft.jini.agent.data.RecommendationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 추천 엔진 — 중복 방지·신뢰도 문턱·최대 개수·문장 확인. */
class RecommendationEngineTest {

    private val now = TestData.millisAt(day = 12, hour = 10)
    private val settings = AgentSettings(recommendationEnabled = true, recommendationMinConfidence = 0.5)

    @Test
    fun `추천을 끄면 아무것도 만들지 않는다`() {
        val patterns = listOf(TestData.pattern(confidence = 0.9))
        val result = RecommendationEngine.build(patterns, settings.copy(recommendationEnabled = false), emptyList(), now)
        assertTrue(result.isEmpty())
    }

    @Test
    fun `신뢰도가 문턱보다 낮은 패턴은 추천하지 않는다`() {
        val patterns = listOf(
            TestData.pattern(confidence = 0.42, dedupKey = "FREQUENT_APP|low"),
            TestData.pattern(confidence = 0.80, dedupKey = "FREQUENT_APP|high")
        )
        val result = RecommendationEngine.build(patterns, settings, emptyList(), now)
        assertEquals(1, result.size)
        assertTrue(result.first().dedupKey.contains("high"))
    }

    @Test
    fun `같은 추천을 다시 만들지 않는다`() {
        val pattern = TestData.pattern(confidence = 0.8)
        val first = RecommendationEngine.build(listOf(pattern), settings, emptyList(), now)
        assertEquals(1, first.size)

        // 이미 만든 추천과 같은 dedupKey 가 최근 목록에 있으면 건너뜁니다.
        val existing = listOf(
            Recommendation(
                id = 1,
                type = RecommendationType.FREQUENT_APP,
                title = first.first().title,
                body = first.first().body,
                packageName = pattern.packageName,
                dedupKey = first.first().dedupKey,
                confidence = pattern.confidence,
                createdAt = now - 60_000
            )
        )
        val second = RecommendationEngine.build(listOf(pattern), settings, existing, now)
        assertTrue(second.isEmpty())
    }

    @Test
    fun `한 번에 최대 세 개만 신뢰도 순으로 만든다`() {
        val patterns = (1..5).map { index ->
            TestData.pattern(
                confidence = 0.5 + index * 0.05,
                dedupKey = "FREQUENT_APP|app$index",
                packageName = "com.example.app$index"
            )
        }
        val result = RecommendationEngine.build(patterns, settings, emptyList(), now)
        assertEquals(3, result.size)
        assertTrue(result[0].confidence >= result[1].confidence)
        assertTrue(result[1].confidence >= result[2].confidence)
    }

    @Test
    fun `시간대 패턴 추천에는 앱 이름과 시간대가 들어간다`() {
        val pattern = TestData.pattern(
            type = PatternType.TIME_OF_DAY,
            appLabel = "카카오톡",
            confidence = 0.8,
            dedupKey = "TIME_OF_DAY|com.kakao.talk|3",
            hourSlot = 3
        )
        val result = RecommendationEngine.build(listOf(pattern), settings, emptyList(), now)
        assertEquals(1, result.size)
        val rec = result.first()
        assertEquals(RecommendationType.TIME_REMINDER, rec.type)
        assertTrue(rec.title.contains("카카오톡"))
        assertTrue(rec.title.contains("09~12시"))
        assertEquals(9, rec.dueHour)
        assertFalse(rec.body.isBlank())
    }

    @Test
    fun `흐름 패턴 추천은 두 앱을 함께 보여 준다`() {
        val pattern = TestData.pattern(
            type = PatternType.APP_SEQUENCE,
            appLabel = "카카오톡",
            confidence = 0.75,
            dedupKey = "APP_SEQUENCE|a|b"
        ).copy(secondaryPackage = "com.example.photo", secondaryLabel = "갤러리")
        val result = RecommendationEngine.build(listOf(pattern), settings, emptyList(), now)
        assertEquals(1, result.size)
        assertTrue(result.first().title.contains("갤러리"))
        assertEquals(RecommendationType.WORKFLOW, result.first().type)
    }
}
