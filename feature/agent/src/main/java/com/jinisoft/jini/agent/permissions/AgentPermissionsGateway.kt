package com.jinisoft.jini.agent.permissions

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jinisoft.jini.agent.island.IslandOverlayPermission
import com.jinisoft.jini.agent.service.AgentPermissions

/**
 * 권한 확인과 "설정 화면 바로가기".
 *
 * 앱이 스스로 권한을 켤 수는 없습니다. 확인만 하고, 없으면 해당 설정 화면으로 보냅니다.
 * 권한이 없는 기능은 화면에서 잠그고, 서비스 쪽에서도 조용히 건너뜁니다.
 */
object AgentPermissionsGateway {

    fun snapshot(context: Context): AgentPermissions = AgentPermissions(
        usageAccess = hasUsageAccess(context),
        notificationAccess = hasNotificationAccess(context),
        postNotifications = canPostNotifications(context),
        contacts = granted(context, Manifest.permission.READ_CONTACTS),
        location = granted(context, Manifest.permission.ACCESS_COARSE_LOCATION) ||
            granted(context, Manifest.permission.ACCESS_FINE_LOCATION),
        overlay = canDrawOverlays(context)
    )

    /** 상단 알약을 띄우려면 필요한 '다른 앱 위에 표시' 권한. */
    fun canDrawOverlays(context: Context): Boolean = IslandOverlayPermission.canDraw(context)

    /** '다른 앱 위에 표시' 설정 화면. */
    fun overlayAccessIntent(context: Context): Intent = IslandOverlayPermission.settingsIntent(context)

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasNotificationAccess(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun canPostNotifications(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            granted(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }

    fun granted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** 앱 사용 기록 접근 설정 화면. */
    fun usageAccessIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * 앱 사용 기록 설정을 열고, 열렸는지 돌려줍니다(v1.0.17).
     *
     * **이 앱 항목으로 바로 가도록** 패키지를 실어 보내고(목록 전체가 아니라 `지니` 의 사용 접근 화면),
     * 기기가 패키지를 붙인 주소를 받아 주지 않으면 일반 사용 접근 목록으로 넘어갑니다.
     */
    fun openUsageAccessSettings(context: Context): Boolean {
        val app = context.applicationContext
        val specific = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            .setData(Uri.fromParts("package", app.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { app.startActivity(specific) }.isSuccess) return true
        val general = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { app.startActivity(general) }.isSuccess
    }

    /** 알림 접근 설정 화면. */
    fun notificationAccessIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** 이 앱의 알림 설정(알림 표시 권한을 껐을 때). */
    fun appNotificationSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** 앱 상세 설정(연락처·위치 권한). */
    fun appSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
