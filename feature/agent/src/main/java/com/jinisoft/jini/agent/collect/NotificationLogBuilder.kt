package com.jinisoft.jini.agent.collect

import com.jinisoft.jini.agent.data.AgentSettings
import com.jinisoft.jini.agent.data.NotificationLog

/**
 * 알림 하나에서 우리가 보는 값만 추려 놓은 것.
 *
 * 알림 리스너(안드로이드)가 이 모양으로 바꿔 넘기고, 나머지 판단은 순수 함수가 합니다.
 */
data class NotificationPayload(
    val packageName: String,
    val postedAt: Long,
    val title: String? = null,
    val text: String? = null,
    val category: String? = null,
    val ongoing: Boolean = false,
    val groupSummary: Boolean = false,
    val clearable: Boolean = true,
    /** READ_CONTACTS 를 허용했을 때만 채워집니다. */
    val senderName: String? = null
)

/**
 * 민감 앱·알림 제외 규칙.
 *
 * 1) 우리 앱·안드로이드 시스템 화면 알림은 세지 않습니다(소음).
 * 2) 사용자가 설정에서 지정한 민감 앱은 **행 자체를 만들지 않습니다**.
 * 3) 상시(진행 중) 알림·묶음 요약 알림은 같은 일을 여러 번 세게 되어 건너뜁니다.
 * 4) 메신저 대화 내용은 사용자가 "알림 본문 저장"을 켜지 않으면 읽지도 저장하지도 않습니다.
 *    (다른 앱의 대화 화면을 열어 보는 일은 이 앱이 하지 않습니다.)
 */
object SensitiveNotificationFilter {

    val SYSTEM_PACKAGES = setOf("android", "com.android.systemui")

    fun shouldSkip(payload: NotificationPayload, ownPackage: String, sensitivePackages: Collection<String>): Boolean {
        if (payload.packageName.isBlank()) return true
        if (payload.packageName == ownPackage) return true
        if (payload.packageName in SYSTEM_PACKAGES) return true
        if (payload.packageName in sensitivePackages) return true
        if (payload.groupSummary) return true
        if (payload.ongoing && !payload.clearable) return true
        return false
    }

    /** 통화·문자·메일처럼 내용이 민감한 분류인지. */
    fun isSensitiveCategory(category: String?): Boolean = when (category?.lowercase()) {
        "call", "msg", "email" -> true
        else -> false
    }
}

/**
 * 알림 사건 → 저장할 기록 한 줄.
 *
 * 저장하지 않을 알림이면 null. 본문은 [AgentSettings.includeNotificationText] 를 켠 경우에만,
 * 발신자 이름은 [AgentSettings.useContacts] 를 켠 경우에만 남깁니다.
 */
object NotificationLogBuilder {

    fun build(
        payload: NotificationPayload,
        settings: AgentSettings,
        ownPackage: String,
        appLabel: String,
        now: Long
    ): NotificationLog? {
        if (!settings.notificationCollectionEnabled) return null
        if (SensitiveNotificationFilter.shouldSkip(payload, ownPackage, settings.sensitivePackages)) return null

        val keepText = settings.includeNotificationText
        val sender = payload.senderName?.takeIf { settings.useContacts && it.isNotBlank() }
        val sensitive = SensitiveNotificationFilter.isSensitiveCategory(payload.category) || sender != null

        return NotificationLog(
            packageName = payload.packageName,
            appLabel = appLabel,
            postedAt = payload.postedAt,
            date = AgentTime.dateKey(payload.postedAt),
            hourSlot = AgentTime.hourSlot(AgentTime.hourOf(payload.postedAt)),
            dayOfWeek = AgentTime.dayOfWeek(payload.postedAt),
            category = payload.category,
            senderName = sender,
            title = payload.title?.takeIf { keepText }?.trim()?.takeIf { it.isNotEmpty() },
            body = payload.text?.takeIf { keepText }?.trim()?.takeIf { it.isNotEmpty() },
            sensitive = sensitive,
            createdAt = now
        )
    }
}
