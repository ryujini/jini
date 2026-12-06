package com.jinisoft.jini.agent.collect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 실행 사건 → 세션 묶기(UsageStats 를 대신할 순수 계산). */
class UsageSessionBuilderTest {

    private val own = "com.jinisoft.jini"
    private val label: (String) -> String = { pkg -> pkg.substringAfterLast('.') }

    @Test
    fun `전환하면 앞 앱 세션이 그 시각에 닫힌다`() {
        val base = 1_000_000L
        val events = listOf(
            RawUsageEvent("com.a", RawUsageEvent.Kind.START, base),
            RawUsageEvent("com.b", RawUsageEvent.Kind.START, base + 60_000),
            RawUsageEvent("com.b", RawUsageEvent.Kind.STOP, base + 120_000)
        )
        val sessions = UsageSessionBuilder.build(events, base + 300_000, own, label)
        assertEquals(2, sessions.size)
        assertEquals("com.a", sessions[0].packageName)
        assertEquals(60_000L, sessions[0].durationMs)
        assertEquals("com.b", sessions[1].packageName)
        assertEquals(60_000L, sessions[1].durationMs)
    }

    @Test
    fun `종료 사건이 없어도 창 끝에서 닫힌다`() {
        val base = 2_000_000L
        val events = listOf(RawUsageEvent("com.a", RawUsageEvent.Kind.START, base))
        val sessions = UsageSessionBuilder.build(events, base + 30_000, own, label)
        assertEquals(1, sessions.size)
        assertEquals(30_000L, sessions[0].durationMs)
    }

    @Test
    fun `너무 긴 세션은 최대 길이로 자른다`() {
        val base = 3_000_000L
        val events = listOf(
            RawUsageEvent("com.a", RawUsageEvent.Kind.START, base),
            RawUsageEvent("com.a", RawUsageEvent.Kind.STOP, base + 10 * 60 * 60 * 1000L)
        )
        val sessions = UsageSessionBuilder.build(events, base + 10 * 60 * 60 * 1000L, own, label)
        assertEquals(UsageSessionBuilder.MAX_SESSION_MS, sessions[0].durationMs)
    }

    @Test
    fun `우리 앱과 시스템 화면은 세지 않는다`() {
        val base = 4_000_000L
        val events = listOf(
            RawUsageEvent(own, RawUsageEvent.Kind.START, base),
            RawUsageEvent("com.a", RawUsageEvent.Kind.START, base + 10_000),
            RawUsageEvent("com.android.systemui", RawUsageEvent.Kind.START, base + 20_000),
            RawUsageEvent("com.a", RawUsageEvent.Kind.STOP, base + 30_000)
        )
        val sessions = UsageSessionBuilder.build(events, base + 60_000, own, label)
        assertEquals(listOf("com.a"), sessions.map { it.packageName })
    }

    @Test
    fun `1초 미만 깜빡임은 기록하지 않는다`() {
        val base = 5_000_000L
        val events = listOf(
            RawUsageEvent("com.a", RawUsageEvent.Kind.START, base),
            RawUsageEvent("com.a", RawUsageEvent.Kind.STOP, base + 400)
        )
        val sessions = UsageSessionBuilder.build(events, base + 10_000, own, label)
        assertTrue(sessions.isEmpty())
    }

    @Test
    fun `같은 앱 같은 시작 시각은 중복으로 걸러진다`() {
        val base = 6_000_000L
        val sessions = UsageSessionBuilder.build(
            listOf(RawUsageEvent("com.a", RawUsageEvent.Kind.START, base)),
            base + 30_000,
            own,
            label
        )
        val kept = UsageSessionBuilder.dropDuplicates(setOf("com.a@$base"), sessions)
        assertTrue(kept.isEmpty())
    }

    @Test
    fun `세션에는 시간대와 요일이 채워진다`() {
        val at = com.jinisoft.jini.agent.TestData.millisAt(day = 12, hour = 14)
        val sessions = UsageSessionBuilder.build(
            listOf(RawUsageEvent("com.a", RawUsageEvent.Kind.START, at)),
            at + 60_000,
            own,
            label
        )
        // 14시 → 3시간 묶음 4번째 칸(0부터 세어 4).
        assertEquals(4, sessions[0].hourSlot)
        assertTrue(sessions[0].dayOfWeek in 1..7)
    }
}
