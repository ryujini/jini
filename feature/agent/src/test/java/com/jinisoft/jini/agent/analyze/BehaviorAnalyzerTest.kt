package com.jinisoft.jini.agent.analyze

import com.jinisoft.jini.agent.TestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 기간 요약 — 앱별 횟수·평균 시간, 시간대·요일 분포, 알림 수. */
class BehaviorAnalyzerTest {

    private val now = TestData.millisAt(day = 12, hour = 22)

    @Test
    fun `앱별 실행 횟수와 평균 사용 시간을 센다`() {
        val usage = listOf(
            TestData.usage("com.a", "에이", TestData.millisAt(day = 11, hour = 9), minutes = 10),
            TestData.usage("com.a", "에이", TestData.millisAt(day = 11, hour = 10), minutes = 20),
            TestData.usage("com.b", "비", TestData.millisAt(day = 12, hour = 9), minutes = 5)
        )
        val summary = BehaviorAnalyzer.summarize(usage, emptyList(), now, 7)
        assertEquals(3, summary.totalLaunches)
        assertEquals(35L * 60_000L, summary.totalUsageMs)
        assertEquals("com.a", summary.topApps.first().packageName)
        assertEquals(2, summary.topApps.first().launches)
        assertEquals(15L * 60_000L, summary.topApps.first().avgMsPerLaunch)
    }

    @Test
    fun `시간대와 요일 분포를 센다`() {
        val usage = listOf(
            TestData.usage(at = TestData.millisAt(day = 11, hour = 9)),
            TestData.usage(at = TestData.millisAt(day = 11, hour = 10)),
            TestData.usage(at = TestData.millisAt(day = 12, hour = 21))
        )
        val summary = BehaviorAnalyzer.summarize(usage, emptyList(), now, 7)
        assertEquals(2, summary.hourHistogram[3]) // 09~12시
        assertEquals(1, summary.hourHistogram[7]) // 21~24시
        assertEquals(3, summary.weekdayHistogram.sum())
    }

    @Test
    fun `알림이 많은 앱 순서로 보여 준다`() {
        val notifications = listOf(
            TestData.notification("com.chat", "톡", TestData.millisAt(day = 11, hour = 9)),
            TestData.notification("com.chat", "톡", TestData.millisAt(day = 11, hour = 10)),
            TestData.notification("com.news", "뉴스", TestData.millisAt(day = 11, hour = 10))
        )
        val summary = BehaviorAnalyzer.summarize(emptyList(), notifications, now, 7)
        assertEquals(3, summary.notificationTotal)
        assertEquals("톡" to 2, summary.topNotificationApps.first())
    }

    @Test
    fun `기록이 아예 없으면 데이터 부족으로 표시한다`() {
        val summary = BehaviorAnalyzer.summarize(emptyList(), emptyList(), now, 7)
        assertTrue(summary.insufficientData)
        assertTrue(summary.topApps.isEmpty())
    }

    @Test
    fun `하루치 기록만 있어도 요약은 만든다`() {
        val usage = listOf(TestData.usage(at = TestData.millisAt(day = 12, hour = 9)))
        val summary = BehaviorAnalyzer.summarize(usage, emptyList(), now, 1)
        assertFalse(summary.insufficientData)
        assertEquals(1, summary.activeDays)
    }
}
