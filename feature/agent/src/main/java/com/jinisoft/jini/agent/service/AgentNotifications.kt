package com.jinisoft.jini.agent.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.jinisoft.jini.agent.MainActivity
import com.jinisoft.jini.agent.R

/**
 * 지니 에이전트의 알림(상시 알림 + 브리핑).
 *
 * 상시 알림 문구는 사양 그대로입니다: 제목 `Genie Agent`,
 * 내용 `개인 행동 분석 서비스 작동 중`, 액션 `지니 에이전트 열기` / `일시 중지` / `종료`.
 */
object AgentNotifications {

    const val CHANNEL_STATUS = "agent_status"
    const val CHANNEL_BRIEFING = "agent_briefing"
    const val ID_STATUS = 4701
    const val ID_BRIEFING = 4702

    /** 상단 알약을 떠 있게 유지하는 서비스 알림(중요도 MIN — 알림 창에서만 보입니다). */
    const val ID_ISLAND = 4703

    /** 같은 앱의 에이전트 알림을 한 묶음으로 보여 주기 위한 그룹 키. */
    const val GROUP_AGENT = "jini_agent"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_STATUS) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_STATUS,
                    "지니 에이전트 상태",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "지니 에이전트가 켜져 있는 동안 계속 보이는 알림입니다."
                    setShowBadge(false)
                }
            )
        }
        if (manager.getNotificationChannel(CHANNEL_BRIEFING) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_BRIEFING,
                    "지니 에이전트 브리핑",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "아침 브리핑과 저녁 하루 보고서, 행동 추천을 알려 줍니다."
                }
            )
        }
    }

    fun status(context: Context, paused: Boolean): Notification {
        ensureChannels(context)
        val open = PendingIntent.getActivity(
            context,
            1,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pause = PendingIntent.getService(
            context,
            2,
            Intent(context, AgentService::class.java).setAction(
                if (paused) AgentService.ACTION_RESUME else AgentService.ACTION_PAUSE
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            context,
            3,
            Intent(context, AgentService::class.java).setAction(AgentService.ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_STATUS)
            // 시계 옆 상태 표시줄에 보이는 전용 아이콘(알약 + 렌즈 모양).
            .setSmallIcon(R.drawable.ic_agent_status)
            .setContentTitle("Genie Agent")
            .setContentText(
                if (paused) "개인 행동 분석 일시 중지됨" else "개인 행동 분석 서비스 작동 중"
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            // 포그라운드 서비스 알림은 기본적으로 10초 뒤에야 보입니다.
            // 바로 표시해야 시작하자마자 상태 표시줄 아이콘이 뜨고, 그동안 불필요한 안내 알림도 뜨지 않습니다.
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setGroup(GROUP_AGENT)
            .setContentIntent(open)
            .addAction(0, "지니 에이전트 열기", open)
            .addAction(0, if (paused) "다시 시작" else "일시 중지", pause)
            .addAction(0, "종료", stop)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun postBriefing(context: Context, title: String, body: String, id: Int = ID_BRIEFING) {
        ensureChannels(context)
        val open = PendingIntent.getActivity(
            context,
            11,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_BRIEFING)
            .setSmallIcon(R.drawable.ic_agent_status)
            .setContentTitle(title)
            .setContentText(body.lineSequence().firstOrNull { it.isNotBlank() } ?: body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setGroup(GROUP_AGENT)
            .setContentIntent(open)
            .build()
        post(context, id, notification)
    }

    fun post(context: Context, id: Int, notification: Notification) {
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (t: SecurityException) {
            // 알림 권한이 없으면 조용히 넘어갑니다(기록은 이미 저장됨).
        }
    }
}
