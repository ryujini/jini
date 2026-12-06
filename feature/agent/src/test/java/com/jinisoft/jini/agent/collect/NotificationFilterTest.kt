package com.jinisoft.jini.agent.collect

import com.jinisoft.jini.agent.TestData
import com.jinisoft.jini.agent.data.AgentSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 민감 알림 필터와 알림 기록 만들기 — 무엇을 남기고 무엇을 버리는가. */
class NotificationFilterTest {

    private val at = TestData.millisAt(day = 12, hour = 9)
    private val own = "com.jinisoft.jini"

    private fun payload(
        packageName: String = "com.kakao.talk",
        title: String? = "엄마",
        text: String? = "밥 먹었니",
        category: String? = "msg",
        ongoing: Boolean = false,
        groupSummary: Boolean = false,
        clearable: Boolean = true,
        sender: String? = null
    ) = NotificationPayload(
        packageName = packageName,
        postedAt = at,
        title = title,
        text = text,
        category = category,
        ongoing = ongoing,
        groupSummary = groupSummary,
        clearable = clearable,
        senderName = sender
    )

    @Test
    fun `우리 앱과 안드로이드 시스템 알림은 기록하지 않는다`() {
        assertNull(NotificationLogBuilder.build(payload(packageName = own), AgentSettings(), own, "지니", at))
        assertNull(NotificationLogBuilder.build(payload(packageName = "android"), AgentSettings(), own, "안드로이드", at))
        assertNull(
            NotificationLogBuilder.build(
                payload(packageName = "com.android.systemui"),
                AgentSettings(),
                own,
                "시스템 UI",
                at
            )
        )
    }

    @Test
    fun `설정에서 제외한 민감 앱 알림은 행 자체를 만들지 않는다`() {
        val settings = AgentSettings(sensitivePackagesCsv = "com.kakao.talk, com.nhn.android.mail")
        val record = NotificationLogBuilder.build(payload(), settings, own, "카카오톡", at)
        assertNull(record)
        assertTrue(settings.sensitivePackages.contains("com.kakao.talk"))
    }

    @Test
    fun `상시 알림과 묶음 요약 알림은 건너뛴다`() {
        assertNull(
            NotificationLogBuilder.build(
                payload(ongoing = true, clearable = false),
                AgentSettings(),
                own,
                "카카오톡",
                at
            )
        )
        assertNull(
            NotificationLogBuilder.build(
                payload(groupSummary = true),
                AgentSettings(),
                own,
                "카카오톡",
                at
            )
        )
    }

    @Test
    fun `본문 저장을 켜지 않으면 제목·내용을 남기지 않는다`() {
        val record = NotificationLogBuilder.build(payload(), AgentSettings(), own, "카카오톡", at)
        assertNotNull(record)
        assertNull(record!!.title)
        assertNull(record.body)
        // 앱·시각·카테고리는 남아 빈도 분석에 쓰입니다.
        assertEquals("com.kakao.talk", record.packageName)
        assertEquals("msg", record.category)
        assertTrue(record.sensitive)
    }

    @Test
    fun `본문 저장을 켜면 제목·내용이 남는다`() {
        val settings = AgentSettings(includeNotificationText = true)
        val record = NotificationLogBuilder.build(payload(), settings, own, "카카오톡", at)
        assertNotNull(record)
        assertEquals("엄마", record!!.title)
        assertEquals("밥 먹었니", record.body)
    }

    @Test
    fun `연락처 허용을 켜지 않으면 발신자 이름을 남기지 않는다`() {
        val record = NotificationLogBuilder.build(payload(sender = "엄마"), AgentSettings(), own, "카카오톡", at)
        assertNull(record!!.senderName)
        val allowed = NotificationLogBuilder.build(
            payload(sender = "엄마"),
            AgentSettings(useContacts = true),
            own,
            "카카오톡",
            at
        )
        assertEquals("엄마", allowed!!.senderName)
    }

    @Test
    fun `알림 수집을 끄면 아무것도 만들지 않는다`() {
        val settings = AgentSettings(notificationCollectionEnabled = false)
        assertNull(NotificationLogBuilder.build(payload(), settings, own, "카카오톡", at))
    }

    @Test
    fun `기록에는 시간대와 요일이 채워진다`() {
        val record = NotificationLogBuilder.build(payload(), AgentSettings(), own, "카카오톡", at)!!
        assertEquals(TestData.millisAt(day = 12, hour = 9), record.postedAt)
        assertEquals(3, record.hourSlot)
        assertFalse(record.date.isBlank())
        assertTrue(record.dayOfWeek in 1..7)
    }

    @Test
    fun `번들 요약이 아닌 일반 알림은 통과한다`() {
        val record = NotificationLogBuilder.build(payload(), AgentSettings(), own, "카카오톡", at)
        assertNotNull(record)
    }
}
