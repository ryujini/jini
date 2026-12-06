package com.jinisoft.jini.agent.service

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.jinisoft.jini.agent.collect.AppLabelResolver
import com.jinisoft.jini.agent.collect.ContactNameResolver
import com.jinisoft.jini.agent.collect.NotificationLogBuilder
import com.jinisoft.jini.agent.collect.NotificationPayload
import com.jinisoft.jini.agent.data.AgentStore
import com.jinisoft.jini.agent.permissions.AgentPermissionsGateway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 알림 접근 권한을 받았을 때만 동작하는 알림 수집기.
 *
 * - 사용자가 에이전트를 켜고(STOP 아님) 알림 수집을 켜 두었을 때만 저장합니다.
 * - 민감 앱 필터(`SensitiveNotificationFilter`)를 통과한 알림만 기록합니다.
 * - 본문(제목·내용)은 설정의 "알림 본문 저장"이 켜져 있을 때만 남깁니다.
 * - 메신저 대화 화면을 열어 읽는 일은 하지 않습니다(알림에 실린 값만 봅니다).
 */
class AgentNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var state: AgentStateStore
    private lateinit var labels: AppLabelResolver
    private val repository by lazy { AgentStore.repository(this) }

    override fun onCreate() {
        super.onCreate()
        state = AgentStateStore(this)
        labels = AppLabelResolver(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (!state.collecting) return
        val payload = payloadOf(this, sbn) ?: return
        scope.launch {
            runCatching {
                val settings = repository.settings()
                val label = labels.labelOf(payload.packageName)
                val record = NotificationLogBuilder.build(
                    payload = payload,
                    settings = settings,
                    ownPackage = packageName,
                    appLabel = label,
                    now = System.currentTimeMillis()
                ) ?: return@runCatching
                repository.addNotifications(listOf(record))
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {

        /** 알림 하나에서 우리가 남길 값만 추립니다. 값이 없으면 null(기록하지 않음). */
        fun payloadOf(context: Context, sbn: StatusBarNotification): NotificationPayload? {
            val notification: Notification = sbn.notification ?: return null
            val extras = notification.extras ?: return null
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            val text = (extras.getCharSequence(Notification.EXTRA_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT))?.toString()

            val flags = notification.flags
            val groupSummary = flags and Notification.FLAG_GROUP_SUMMARY != 0
            val ongoing = flags and Notification.FLAG_ONGOING_EVENT != 0

            val people = runCatching {
                extras.getCharSequenceArray(Notification.EXTRA_PEOPLE)
            }.getOrNull()
            val phone = ContactNameResolver.phoneFromPeople(people)
            val sender = if (phone != null && AgentPermissionsGateway.granted(
                    context,
                    android.Manifest.permission.READ_CONTACTS
                )
            ) {
                ContactNameResolver(context.applicationContext).nameForPhone(phone)
            } else {
                null
            }

            return NotificationPayload(
                packageName = sbn.packageName,
                postedAt = sbn.postTime,
                title = title,
                text = text,
                category = notification.category,
                ongoing = ongoing,
                groupSummary = groupSummary,
                clearable = sbn.isClearable,
                senderName = sender
            )
        }
    }
}
