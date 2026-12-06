package com.jinisoft.jini.agent.briefing

import com.jinisoft.jini.agent.TestData
import com.jinisoft.jini.agent.analyze.BehaviorAnalyzer
import com.jinisoft.jini.agent.collect.AgentTime
import com.jinisoft.jini.agent.data.Recommendation
import com.jinisoft.jini.agent.data.RecommendationType
import com.jinisoft.jini.agent.data.ReportKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 브리핑 입력 해석과 문장 만들기 — 네트워크 없이 검증합니다. */
class BriefingTest {

    @Test
    fun `Open-Meteo 날씨 응답을 읽는다`() {
        val json = """
            {"current":{"temperature_2m":-1.2,"weather_code":3},
             "daily":{"temperature_2m_max":[3.1],"temperature_2m_min":[-4.0],
                      "precipitation_probability_max":[20]}}
        """.trimIndent()
        val snapshot = OpenMeteoParser.parseWeather(json, fetchedAt = 1000)
        assertNotNull(snapshot)
        assertEquals(-1.2, snapshot!!.temperatureC!!, 0.001)
        assertEquals(3.1, snapshot.highC!!, 0.001)
        assertEquals(-4.0, snapshot.lowC!!, 0.001)
        assertEquals(20, snapshot.precipitationProbability)
        assertEquals("흐림", snapshot.condition)
    }

    @Test
    fun `날씨 응답이 깨졌으면 null 이다`() {
        assertNull(OpenMeteoParser.parseWeather("not json", 0))
        assertNull(OpenMeteoParser.parseWeather("{}", 0))
    }

    @Test
    fun `미세먼지 응답과 등급을 읽는다`() {
        val air = OpenMeteoParser.parseAirQuality("""{"current":{"pm10":31.0,"pm2_5":14.5}}""")
        assertNotNull(air)
        assertEquals(31.0, air!!.first!!, 0.001)
        val snapshot = WeatherSnapshot(
            temperatureC = 0.0, highC = 1.0, lowC = -1.0,
            precipitationProbability = 0, weatherCode = 0,
            pm10 = 31.0, pm25 = 14.5
        )
        assertEquals("보통", snapshot.dustGrade)
        assertEquals("좋음", snapshot.ultraDustGrade)
    }

    @Test
    fun `Google News RSS 에서 제목과 언론사를 뽑는다`() {
        val xml = """
            <?xml version="1.0"?>
            <rss><channel>
              <item><title>첫 번째 뉴스 - 연합뉴스</title><link>https://news.example/1</link></item>
              <item><title><![CDATA[두 번째 &amp; 뉴스]]></title><link>https://news.example/2</link></item>
            </channel></rss>
        """.trimIndent()
        val items = NewsRssParser.parse(xml, limit = 5)
        assertEquals(2, items.size)
        assertEquals("첫 번째 뉴스", items[0].title)
        assertEquals("연합뉴스", items[0].source)
        assertEquals("https://news.example/1", items[0].link)
        assertEquals("두 번째 & 뉴스", items[1].title)
        assertNull(items[1].source)
    }

    @Test
    fun `RSS 가 비어 있으면 빈 목록이다`() {
        assertTrue(NewsRssParser.parse("").isEmpty())
        assertTrue(NewsRssParser.parse("<rss><channel></channel></rss>").isEmpty())
    }

    @Test
    fun `아침 브리핑에는 날씨·뉴스·행동 제안이 들어간다`() {
        val now = TestData.millisAt(day = 12, hour = 7, minute = 30)
        val weather = WeatherSnapshot(
            temperatureC = 2.0, highC = 5.0, lowC = -3.0,
            precipitationProbability = 40, weatherCode = 61, pm10 = 20.0, pm25 = 8.0
        )
        val news = listOf(
            NewsItem("첫 뉴스", "https://n/1", "연합뉴스"),
            NewsItem("둘째 뉴스", "https://n/2", "KBS")
        )
        val recs = listOf(
            Recommendation(
                type = RecommendationType.TIME_REMINDER,
                title = "09~12시 카카오톡",
                body = "이 시간대에 자주 엽니다",
                packageName = "com.kakao.talk",
                dedupKey = "REC|x",
                confidence = 0.8,
                createdAt = now
            )
        )
        val briefing = BriefingComposer.morning(now, weather, news, recs)
        assertTrue(briefing.body.contains("비"))
        assertTrue(briefing.body.contains("강수확률 40%"))
        assertTrue(briefing.body.contains("미세먼지 좋음"))
        assertTrue(briefing.body.contains("첫 뉴스"))
        assertTrue(briefing.body.contains("09~12시 카카오톡"))
        assertTrue(briefing.title.contains("아침 브리핑"))
    }

    @Test
    fun `오프라인이면 날씨 대신 안내를 넣는다`() {
        val now = TestData.millisAt(day = 12, hour = 7, minute = 30)
        val briefing = BriefingComposer.morning(now, weather = null, news = emptyList(), recommendations = emptyList())
        assertTrue(briefing.body.contains("날씨를 받지 못했"))
        assertTrue(briefing.body.contains("뉴스를 받지 못했"))
    }

    @Test
    fun `저녁 보고서에는 많이 쓴 앱과 시간대가 담긴다`() {
        val now = TestData.millisAt(day = 12, hour = 21)
        val usage = listOf(
            TestData.usage("com.kakao.talk", "카카오톡", TestData.millisAt(day = 12, hour = 9), 30),
            TestData.usage("com.kakao.talk", "카카오톡", TestData.millisAt(day = 12, hour = 10), 15),
            TestData.usage("com.example.map", "지도", TestData.millisAt(day = 12, hour = 18), 20)
        )
        val notifications = listOf(TestData.notification(at = TestData.millisAt(day = 12, hour = 9)))
        val summary = BehaviorAnalyzer.summarize(usage, notifications, now, windowDays = 1)
        val recs = listOf(
            Recommendation(
                type = RecommendationType.FREQUENT_APP,
                title = "요즘 자주 여는 앱: 카카오톡",
                body = "6번 열었습니다",
                dedupKey = "REC|FREQUENT_APP|com.kakao.talk",
                confidence = 0.8,
                createdAt = now
            )
        )
        val report = BriefingComposer.evening(now, AgentTime.todayKey(now), summary, newPatternCount = 2, recommendations = recs)
        assertEquals(ReportKind.EVENING, report.kind)
        assertTrue(report.summary.contains("카카오톡"))
        assertTrue(report.summary.contains("지도"))
        assertTrue(report.summary.contains("새로 발견한 패턴 2개"))
        assertTrue(report.topAppsCsv.contains("com.kakao.talk|카카오톡|45|2"))
        assertEquals(1, report.recommendationCount)
    }

    @Test
    fun `다음 브리핑까지 남은 시간을 계산한다`() {
        val now = TestData.millisAt(day = 12, hour = 6, minute = 0)
        val delay = AgentTime.delayUntilNext(now, 7, 30)
        assertEquals(90L * 60 * 1000, delay)

        // 이미 지난 시각이면 내일 같은 시각까지.
        val after = TestData.millisAt(day = 12, hour = 8, minute = 0)
        val nextDay = AgentTime.delayUntilNext(after, 7, 30)
        assertTrue(nextDay > 23L * 60 * 60 * 1000)
    }
}
