package com.jinisoft.jini.core.resources

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/**
 * 리소스 내려받기 알림. 화면을 보고 있지 않아도 진행률이 보이고, 다 받으면 알려 줍니다.
 */
object JiniResourceNotifications {

    const val CHANNEL_ID = "jini_resources"
    private const val NOTIFICATION_ID = 7101
    private const val DONE_ID = 7102

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "지니 리소스 내려받기",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "음성·비전 모델처럼 앱에 넣지 않은 파일을 처음 실행할 때 받습니다."
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun progress(context: Context, overall: OverallProgress, text: String? = null): Notification {
        val body = text ?: overall.label()
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("지니 리소스를 내려받고 있습니다")
            .setContentText(body)
            .setProgress(100, (overall.fraction * 100).toInt().coerceIn(0, 100), overall.total == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .build()
    }

    fun completed(context: Context, overall: OverallProgress, openIntent: Intent? = null): Notification {
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("지니 리소스 준비 완료")
            .setContentText(if (overall.failed > 0) "일부 파일을 받지 못했습니다. 설정 › 리소스에서 다시 시도할 수 있습니다." else "필요한 파일을 모두 받았습니다.")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
        if (openIntent != null) {
            val pending = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.setContentIntent(pending)
        }
        return builder.build()
    }

    fun notifyProgress(context: Context, overall: OverallProgress) {
        runCatching { notify(context, NOTIFICATION_ID, progress(context, overall)) }
    }

    fun notifyCompleted(context: Context, overall: OverallProgress, openIntent: Intent?) {
        runCatching {
            notify(context, DONE_ID, completed(context, overall, openIntent))
        }
    }

    fun cancel(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }

    private fun notify(context: Context, id: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}
