package com.jinisoft.jini.agent.island

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.jinisoft.jini.agent.MainActivity
import com.jinisoft.jini.agent.R
import com.jinisoft.jini.agent.service.AgentNotifications
import com.jinisoft.jini.core.crashlog.JiniCrashLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 상단 알약을 떠 있게 유지하는 포그라운드 서비스.
 *
 * 알약이 보이는 동안만 살아 있고, 상태가 비면 스스로 꺼집니다([DynamicIslandController] 가 켜고,
 * 여기서는 [DynamicIslandController.state] 만 지켜봅니다).
 *
 * 안드로이드 14+ 에서는 `foregroundServiceType="specialUse"` 로 선언합니다
 * (다른 앱 위에 계속 표시하는 성격의 서비스).
 */
class DynamicIslandService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var overlay: DynamicIslandOverlay? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
        startForegroundSafely()
        val created = DynamicIslandOverlay(this, DynamicIslandController.state)
        overlay = created
        if (!created.show()) {
            // 권한이 없거나 창을 붙이지 못했습니다. 에이전트는 계속 동작해야 하므로 조용히 끝냅니다.
            stopSelf()
            return
        }
        scope.launch {
            // 알약이 정리되면 서비스도 끝냅니다.
            DynamicIslandController.state.first { !it.visible }
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        overlay?.hide()
        overlay = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundSafely() {
        val notification = buildNotification(this)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    AgentNotifications.ID_ISLAND,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(AgentNotifications.ID_ISLAND, notification)
            }
        } catch (t: Throwable) {
            // 백그라운드 시작 제한 등: 알약 없이 에이전트만 돕니다.
            JiniCrashLogging.reportNonFatal("agent:island", t, "상단 알약 서비스를 시작하지 못했습니다")
            stopSelf()
        }
    }

    companion object {

        const val CHANNEL_ISLAND = "agent_island"

        /** 알약 서비스를 켭니다(이미 켜져 있으면 그대로). 실패해도 예외를 밖으로 던지지 않습니다. */
        fun ensureStarted(context: Context) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, DynamicIslandService::class.java)
                )
            }.onFailure {
                JiniCrashLogging.reportNonFatal("agent:island", it, "상단 알약 서비스 요청 실패")
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.startService(
                    Intent(context, DynamicIslandService::class.java).setAction(ACTION_STOP)
                )
            }
        }

        const val ACTION_STOP = "com.jinisoft.jini.agent.island.STOP"

        /**
         * 알약 서비스의 상시 알림.
         *
         * 상단 상태바에는 지니 에이전트 상시 알림([AgentNotifications.status]) 아이콘 하나만 보이도록
         * 이 알림은 중요도를 [NotificationManager.IMPORTANCE_MIN] 으로 낮춥니다(알림 창에서만 보입니다).
         */
        fun buildNotification(context: Context): Notification {
            val open = PendingIntent.getActivity(
                context,
                21,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            return NotificationCompat.Builder(context, CHANNEL_ISLAND)
                .setSmallIcon(R.drawable.ic_agent_status)
                .setContentTitle("지니 에이전트 · 상단 표시 중")
                .setContentText("상단 알약에 진행 단계와 경과 시간을 보여 줍니다")
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setShowWhen(false)
                .setContentIntent(open)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .build()
        }

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ISLAND) != null) return
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ISLAND,
                    "지니 에이전트 상단 알약",
                    NotificationManager.IMPORTANCE_MIN
                ).apply {
                    description = "상단 알약을 유지하는 동안 조용히 표시되는 알림입니다."
                    setShowBadge(false)
                }
            )
        }
    }
}
