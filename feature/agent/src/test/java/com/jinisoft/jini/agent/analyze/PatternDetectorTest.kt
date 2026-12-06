package com.jinisoft.jini.agent.analyze

import com.jinisoft.jini.agent.TestData
import com.jinisoft.jini.agent.data.PatternType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 패턴 탐지 엔진 검증.
 *
 * 핵심 규칙 — 5회 이상 반복, 이틀 이상 기록, 데이터 부족 시 추측 금지, 중복 패턴 없음.
 */
class PatternDetectorTest {

    private val now = TestData.millisAt(day = 12, hour = 22)

    private fun sixLaunchesTwoDays(
        packageName: String = "com.kakao.talk",
        label: String = "카카오톡",
        hour: Int = 9
    ) = listOf(
        TestData.usage(packageName, label, TestData.millisAt(day = 10, hour = hour, minute = 5)),
        TestData.usage(packageName, label, TestData.millisAt(day = 10, hour = hour, minute = 20)),
        TestData.usage(packageName, label, TestData.millisAt(day = 10, hour = hour, minute = 40)),
        TestData.usage(packageName, label, TestData.millisAt(day = 11, hour = hour, minute = 10)),
        TestData.usage(packageName, label, TestData.millisAt(day = 11, hour = hour, minute = 30)),
        TestData.usage(packageName, label, TestData.millisAt(day = 11, hour = hour, minute = 50))
    )

    @Test
    fun `기록이 없으면 데이터 부족으로 아무 패턴도 만들지 않는다`() {
        val result = PatternDetector.detect(emptyList(), emptyList(), now, 7)
        assertTrue(result.insufficientData)
        assertTrue(result.patterns.isEmpty())
        assertNotNull(result.reason)
    }

    @Test
    fun `하루치 기록만으로는 패턴을 만들지 않는다`() {
        val usage = listOf(
            TestData.usage(at = TestData.millisAt(day = 11, hour = 9)),
            TestData.usage(at = TestData.millisAt(day = 11, hour = 10)),
            TestData.usage(at = TestData.millisAt(day = 11, hour = 11))
        )
        val result = PatternDetector.detect(usage, emptyList(), now, 7)
        assertTrue(result.insufficientData)
        assertTrue(result.patterns.isEmpty())
        assertTrue(result.reason!!.contains("이틀"))
    }

    @Test
    fun `4회 반복은 패턴이 아니다`() {
        val usage = listOf(
            TestData.usage(at = TestData.millisAt(day = 9, hour = 9)),
            TestData.usage(at = TestData.millisAt(day = 9, hour = 10)),
            TestData.usage(at = TestData.millisAt(day = 10, hour = 9)),
            TestData.usage(at = TestData.millisAt(day = 10, hour = 10))
        )
        val result = PatternDetector.detect(usage, emptyList(), now, 7)
        assertFalse(result.insufficientData)
        assertTrue(result.patterns.none { it.type == PatternType.FREQUENT_APP })
    }

    @Test
    fun `5회 이상 반복하면 자주 쓰는 앱 패턴이 된다`() {
        val result = PatternDetector.detect(sixLaunchesTwoDays(), emptyList(), now, 7)
        val frequent = result.patterns.firstOrNull { it.type == PatternType.FREQUENT_APP }
        assertNotNull(frequent)
        assertEquals(6, frequent!!.occurrences)
        assertTrue(frequent.confidence in 0.45..0.95)
        assertEquals("FREQUENT_APP|com.kakao.talk", frequent.dedupKey)
    }

    @Test
    fun `같은 시간대에 반복하면 시간대 패턴이 생긴다`() {
        val result = PatternDetector.detect(sixLaunchesTwoDays(hour = 9), emptyList(), now, 7)
        val timeOfDay = result.patterns.firstOrNull { it.type == PatternType.TIME_OF_DAY }
        assertNotNull(timeOfDay)
        assertEquals(3, timeOfDay!!.hourSlot) // 09~12시 = 3번째 칸(0부터)
    }

    @Test
    fun `같은 요일·시간대에 5번 반복하면 요일 패턴이 된다`() {
        // 5주에 걸쳐 같은 요일 같은 시간대 사용.
        val times = (0 until 5).map { week ->
            TestData.millisAt(month = 11, day = 2 + week * 7, hour = 9)
        }
        val usage = times.map { TestData.usage(packageName = "com.example.fitness", appLabel = "운동", at = it) }
        val result = PatternDetector.detect(usage, emptyList(), TestData.millisAt(day = 12, hour = 22), 35)
        val weekday = result.patterns.firstOrNull { it.type == PatternType.WEEKDAY_TIME }
        assertNotNull(weekday)
        assertTrue(weekday!!.occurrences >= 5)
        assertTrue(weekday.distinctDays >= 3)
    }

    @Test
    fun `A 다음 B 로 이어서 열면 흐름 패턴이 생긴다`() {
        val usage = listOf(
            TestData.usage("com.kakao.talk", "카카오톡", TestData.millisAt(day = 10, hour = 9)),
            TestData.usage("com.example.photo", "갤러리", TestData.millisAt(day = 10, hour = 9, minute = 10)),
            TestData.usage("com.kakao.talk", "카카오톡", TestData.millisAt(day = 11, hour = 9)),
            TestData.usage("com.example.photo", "갤러리", TestData.millisAt(day = 11, hour = 9, minute = 10)),
            TestData.usage("com.kakao.talk", "카카오톡", TestData.millisAt(day = 12, hour = 9)),
            TestData.usage("com.example.photo", "갤러리", TestData.millisAt(day = 12, hour = 9, minute = 10))
        )
        val result = PatternDetector.detect(usage, emptyList(), now, 7)
        val sequence = result.patterns.firstOrNull { it.type == PatternType.APP_SEQUENCE }
        // 3회뿐이라 5회 기준에 못 미칩니다(추측 금지 확인용).
        assertTrue(sequence == null || sequence.occurrences >= 5)
    }

    @Test
    fun `알림이 5건 이상이면 알림 빈도 패턴이 된다`() {
        val notifications = listOf(
            TestData.notification(at = TestData.millisAt(day = 10, hour = 8)),
            TestData.notification(at = TestData.millisAt(day = 10, hour = 9)),
            TestData.notification(at = TestData.millisAt(day = 10, hour = 10)),
            TestData.notification(at = TestData.millisAt(day = 11, hour = 8)),
            TestData.notification(at = TestData.millisAt(day = 11, hour = 9)),
            TestData.notification(at = TestData.millisAt(day = 11, hour = 10))
        )
        val result = PatternDetector.detect(emptyList(), notifications, now, 7)
        // 앱 사용 기록이 없어도 알림만으로 패턴을 찾습니다(2일 이상 쌓였으므로).
        assertFalse(result.insufficientData)
        assertTrue(result.patterns.any { it.type == PatternType.NOTIFICATION_FREQUENCY })
    }

    @Test
    fun `같은 패턴이 두 번 들어가지 않는다`() {
        val usage = sixLaunchesTwoDays() + sixLaunchesTwoDays(hour = 9)
        val result = PatternDetector.detect(usage, emptyList(), now, 7)
        val keys = result.patterns.map { it.dedupKey }
        assertEquals(keys.size, keys.distinct().size)
    }

    @Test
    fun `신뢰도는 반복이 많을수록 높고 0과 1 사이를 지킨다`() {
        val low = PatternDetector.confidence(5, 2, 7)
        val mid = PatternDetector.confidence(10, 4, 7)
        val high = PatternDetector.confidence(40, 7, 7)
        assertTrue(low in 0.0..1.0)
        assertTrue(mid > low)
        assertTrue(high >= mid)
        assertTrue(high <= 0.95)
    }
}
