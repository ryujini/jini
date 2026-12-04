package com.jinisoft.jini.core.resources

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 무거운 리소스를 화면 없이도 끝까지 받는 전경 서비스.
 *
 * 사용자가 앱을 나가거나 화면을 꺼도 멈추지 않고, 알림바에 진행률을 보여 줍니다.
 * 다 받으면 완료 알림을 남기고 스스로 내려갑니다.
 */
class JiniResourceService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = JiniResources.manager()
        if (manager == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (job?.isActive == true) return START_STICKY

        val initial = manager.overall()
        startInForeground(JiniResourceNotifications.progress(this, initial))

        job = scope.launch {
            val collector = launch {
                manager.statuses.collect { map ->
                    val overall = manager.overall()
                    JiniResourceNotifications.notifyProgress(this@JiniResourceService, overall)
                }
            }
            try {
                val result = JiniResources.downloadAll()
                collector.cancel()
                val open = packageManager.getLaunchIntentForPackage(packageName)
                JiniResourceNotifications.notifyCompleted(this@JiniResourceService, result, open)
            } finally {
                collector.cancel()
                JiniResourceNotifications.cancel(this@JiniResourceService)
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun startInForeground(notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    companion object {
        private const val NOTIFICATION_ID = 7101
    }
}
