package com.ryujini.cleanshieldbrowser

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.ServiceCompat
import com.tim.notification.VpnServiceNotification

/**
 * 앱 안 VPN 이 켜져 있는 동안 내려 주는 알림 (v2.3.1, 요구사항 3).
 *
 * `com.tim.openvpn` 엔진은 VPN 을 [Service.startForeground] 로 돌려야 하므로 알림이 꼭
 * 필요합니다. 엔진의 기본 알림은 영어("VPN Service")라, 같은 자리에 한국어 안내를 내려 줍니다.
 *
 * 엔진은 이 클래스를 **클래스 이름으로** 찾아 생성하므로(생성자 `(Service, NotificationManager)`),
 * 패키지·생성자 모양을 바꾸면 안 됩니다. 알림의 [Notification.Builder] 는 앱이 백그라운드에
 * 있어도 시스템이 그려 주며, 누르면 지니브라우저가 열립니다.
 *
 * ## v1.0.14 — 알림이 ``연결됨`` 이라고 먼저 말하던 문제
 *
 * 사용자 신고: `"연결됐다고 알림창은 떴는데 지니브라우저 VPN 화면에는 '연결중'으로 뜬다"`.
 * 원인은 이 알림의 제목이 **무조건** "지니브라우저 VPN 연결됨" 이었기 때문입니다. VPN 서비스가
 * 시작되는 순간(=연결을 시도하기 전)부터 그 글자가 떠 있어, 실제로는 아직 붙는 중이어도
 * 사용자에게는 "연결됨"으로 보였습니다.
 *
 * 지금은 기기의 VPN 인터페이스(`tun`)가 실제로 올라왔는지([VpnTunnel.hostVpnUp])를 보고 제목을
 * 고릅니다. 엔진이 `tun` 을 여는 때는 서버 설정을 받아 인증을 마친 뒤이므로, 그 전에는
 * "연결 중…" 으로만 보입니다. 1분마다 다시 그려([withTimer]) 상태가 바뀌면 제목도 따라갑니다.
 */
class JiniVpnNotification(
    private val service: Service,
    private val notificationManager: NotificationManager
) : VpnServiceNotification {

    /**
     * v1.0.14: 1분마다 알림을 다시 그립니다(연결 중 → 연결됨).
     * (엔진의 알림 갱신기는 [createNotification] 을 다시 불러 줍니다.)
     */
    override fun withTimer(): Boolean = true

    override fun start() {
        ServiceCompat.startForeground(
            service,
            NOTIFICATION_ID,
            createNotification(""),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )
    }

    override fun stop() {
        ServiceCompat.stopForeground(service, ServiceCompat.STOP_FOREGROUND_REMOVE)
        runCatching { notificationManager.cancel(NOTIFICATION_ID) }
    }

    @Suppress("DEPRECATION")
    override fun createNotification(description: String): Notification {
        // v1.0.14: 알림이 실제보다 앞서 "연결됨"이라고 말하지 않게, 기기의 tun 이 올라왔는지로 정합니다.
        val tunnelUp = VpnTunnel.hostVpnUp(service) == true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "VPN 연결",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                this.description = "지니브라우저의 무료 VPN 이 켜져 있는 동안 보입니다"
                setSound(null, null)
                enableVibration(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(service, CHANNEL_ID)
        } else {
            Notification.Builder(service)
        }
        val launchIntent = service.packageManager.getLaunchIntentForPackage(service.packageName)
        if (launchIntent != null) {
            builder.setContentIntent(
                PendingIntent.getActivity(
                    service, 0, launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        }
        return builder
            .setWhen(0)
            .setShowWhen(false)
            .setSmallIcon(R.drawable.ic_vpn_notify)
            .setContentTitle(if (tunnelUp) "지니브라우저 VPN 연결됨" else "지니브라우저 VPN 연결 중…")
            .setContentText(
                description.ifBlank {
                    val country = VpnTunnel.serverCountry(service)?.takeIf { it.isNotBlank() }
                    val ip = VpnTunnel.serverIp(service)
                    if (!tunnelUp) {
                        "VPNGate " + (country ?: "서버") + " 에 연결하는 중입니다…"
                    } else {
                        "VPNGate " + (country ?: "서버") + (if (ip != null) " · " + ip else "") +
                            " · 끄려면 앱 설정에서"
                    }
                }
            )
            .setOngoing(true)
            .build()
    }

    override fun updateNotification(notification: Notification) {
        runCatching { notificationManager.notify(NOTIFICATION_ID, notification) }
    }

    companion object {
        const val NOTIFICATION_ID = 99031
        const val CHANNEL_ID = "jini_vpn"
    }
}
