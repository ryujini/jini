package com.jinisoft.jini

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.io.File

/**
 * 새 버전을 다 받았을 때 상단 알림창에 띄우는 알림(v1.0.12).
 *
 * 제보: "다 받아지면 알림창에 떠서 설치할 수 있게 해 줘야지. 한 번 닫아지면 설치하기 힘드네."
 *
 * - 알림을 탭하면 `PendingIntent` 가 곧바로 안드로이드 설치 화면(ACTION_VIEW + package-archive)을 엽니다.
 *   설치 화면을 닫았더라도 알림은 남아 있어 다시 눌러 설치할 수 있습니다.
 * - `POST_NOTIFICATIONS` 권한이 없으면 알림만 조용히 건너뜁니다(설정 화면의 '설치하기' 버튼은 그대로 동작).
 */
object JiniUpdateNotifier {

    private const val TAG = "JiniUpdateNotify"
    const val CHANNEL_ID = "jini_updates"
    private const val NOTIFICATION_ID = 1201

    /** 알림창을 띄울 수 있는지(안드로이드 13부터는 권한이 있어야 합니다). */
    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /** 채널은 알림을 띄우기 전에 한 번 만들어 두면 됩니다(같은 이름으로 다시 만들어도 안전). */
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "앱 업데이트",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "지니 새 버전을 다 받았을 때 설치 안내를 보여 줍니다"
        }
        runCatching { manager.createNotificationChannel(channel) }
    }

    fun notifyReady(context: Context, version: String, apk: File) {
        if (!canPost(context)) {
            Log.i(TAG, "알림 권한이 없어 완료 알림을 건너뜁니다")
            return
        }
        ensureChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val install = JiniUpdates.installIntent(context, apk)
        val pending = PendingIntent.getActivity(
            context,
            version.hashCode(),
            install,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("지니 v$version 다운로드 완료")
            .setContentText("눌러서 바로 설치하세요")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("지니 v$version 을(를) 다 받았습니다. 이 알림을 누르면 설치 화면이 열립니다.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
            .onFailure { Log.w(TAG, "완료 알림을 띄우지 못했습니다", it) }
    }

    /** 설치를 마쳤거나 사용자가 알림을 지웠을 때 정리합니다. */
    fun clear(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching { manager.cancel(NOTIFICATION_ID) }
    }
}
