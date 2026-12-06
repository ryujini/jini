package com.jinisoft.jini.agent.data

import com.jinisoft.jini.agent.FakeAppUsageDao
import com.jinisoft.jini.agent.FakeBehaviorPatternDao
import com.jinisoft.jini.agent.FakeDailyReportDao
import com.jinisoft.jini.agent.FakeNotificationDao
import com.jinisoft.jini.agent.FakeRecommendationDao
import com.jinisoft.jini.agent.FakeSettingsDao
import com.jinisoft.jini.agent.TestData
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 저장소(Repository) 검증 — 실제 Room 대신 인메모리 DAO 를 끼워 같은 로직을 확인합니다.
 *
 * 중복 패턴 병합, 추천 재생성 방지, 보관 기간 정리, 전체 초기화가 핵심입니다.
 */
class AgentRepositoryTest {

    private val usageDao = FakeAppUsageDao()
    private val notificationDao = FakeNotificationDao()
    private val patternDao = FakeBehaviorPatternDao()
    private val recommendationDao = FakeRecommendationDao()
    private val reportDao = FakeDailyReportDao()
    private val settingsDao = FakeSettingsDao()

    private fun repository(clock: () -> Long = { TestData.millisAt(day = 12, hour = 10) }) =
        RoomAgentRepository(
            usageDao = usageDao,
            notificationDao = notificationDao,
            patternDao = patternDao,
            recommendationDao = recommendationDao,
            reportDao = reportDao,
            settingsDao = settingsDao,
            clock = clock
        )

    @Test
    fun `처음 설정을 읽으면 안전한 기본값을 저장한다`() = runTest {
        val repo = repository()
        val settings = repo.settings()
        assertFalse(settings.collectionEnabled)
        assertFalse(settings.includeNotificationText)
        assertEquals(30, settings.retentionDays)
        assertTrue(settingsDao.row != null)
    }

    @Test
    fun `같은 패턴은 새 행 없이 횟수와 신뢰도만 갱신한다`() = runTest {
        val repo = repository()
        val first = TestData.pattern(occurrences = 5, confidence = 0.55)
        repo.savePatterns(listOf(first))
        assertEquals(1, patternDao.rows.size)

        val second = TestData.pattern(occurrences = 9, confidence = 0.72)
        repo.savePatterns(listOf(second))
        assertEquals(1, patternDao.rows.size)
        assertEquals(9, patternDao.rows.first().occurrences)
        assertEquals(0.72, patternDao.rows.first().confidence, 0.0001)
    }

    @Test
    fun `같은 추천은 3일 안에 다시 넣지 않는다`() = runTest {
        val now = TestData.millisAt(day = 12, hour = 10)
        val repo = repository { now }
        val rec = Recommendation(
            type = RecommendationType.TIME_REMINDER,
            title = "09~12시 카카오톡",
            body = "자주 여는 시간입니다",
            packageName = "com.kakao.talk",
            dedupKey = "REC|TIME_OF_DAY|com.kakao.talk|3",
            confidence = 0.8,
            createdAt = now
        )
        val saved = repo.addRecommendations(listOf(rec), now)
        assertEquals(1, saved.size)

        // 같은 날 다시 → 걸러짐
        val sameDay = repo.addRecommendations(listOf(rec), now + 60 * 60 * 1000L)
        assertTrue(sameDay.isEmpty())

        // 3일 뒤 → 다시 만들 수 있음
        val later = repo.addRecommendations(listOf(rec), now + 4L * 24 * 60 * 60 * 1000)
        assertEquals(1, later.size)
    }

    @Test
    fun `보관 기간이 지난 기록만 지운다`() = runTest {
        val now = TestData.millisAt(day = 12, hour = 10)
        val repo = repository { now }
        val old = now - 40L * 24 * 60 * 60 * 1000
        repo.addUsage(listOf(TestData.usage(at = old), TestData.usage(at = now - 60_000)))
        repo.addNotifications(listOf(TestData.notification(at = old)))
        assertEquals(2, usageDao.rows.size)

        val removed = repo.purgeOlderThan(cutoff = now - 30L * 24 * 60 * 60 * 1000)
        assertEquals(2, removed)
        assertEquals(1, usageDao.rows.size)
        assertTrue(notificationDao.rows.isEmpty())
    }

    @Test
    fun `전체 초기화는 기록을 모두 지우고 설정을 기본값으로 돌린다`() = runTest {
        val repo = repository()
        repo.saveSettings(AgentSettings(includeNotificationText = true, retentionDays = 7))
        repo.addUsage(listOf(TestData.usage(at = TestData.millisAt(day = 11, hour = 9))))
        repo.savePatterns(listOf(TestData.pattern()))
        repo.saveReport(
            DailyReport(
                date = "2026-12-11",
                kind = ReportKind.EVENING,
                generatedAt = TestData.millisAt(day = 11, hour = 21),
                title = "하루 보고서",
                summary = "요약"
            )
        )

        repo.clearAllData()

        assertTrue(usageDao.rows.isEmpty())
        assertTrue(patternDao.rows.isEmpty())
        assertTrue(reportDao.rows.isEmpty())
        assertTrue(recommendationDao.rows.isEmpty())
        val settings = repo.settings()
        assertFalse(settings.includeNotificationText)
        assertEquals(30, settings.retentionDays)
    }

    @Test
    fun `기록 한 건 삭제는 있는 것만 지운다`() = runTest {
        val repo = repository()
        repo.addUsage(listOf(TestData.usage(at = TestData.millisAt(day = 11, hour = 9))))
        val id = usageDao.rows.first().id
        assertTrue(repo.deleteUsage(id))
        assertFalse(repo.deleteUsage(id))
        assertTrue(usageDao.rows.isEmpty())
    }

    @Test
    fun `설정을 저장하면 다시 읽을 때 그대로다`() = runTest {
        val repo = repository()
        repo.saveSettings(
            AgentSettings(
                notificationCollectionEnabled = false,
                recommendationMinConfidence = 0.6,
                morningHour = 8,
                sensitivePackagesCsv = "com.kakao.talk"
            )
        )
        val loaded = repo.settings()
        assertFalse(loaded.notificationCollectionEnabled)
        assertEquals(0.6, loaded.recommendationMinConfidence, 0.0001)
        assertEquals(8, loaded.morningHour)
        assertEquals(listOf("com.kakao.talk"), loaded.sensitivePackages)
    }
}
