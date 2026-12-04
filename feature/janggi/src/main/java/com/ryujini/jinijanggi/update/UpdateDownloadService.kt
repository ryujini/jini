package com.ryujini.jinijanggi.update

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
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.ryujini.jinijanggi.MainActivity
import com.ryujini.jinijanggi.R
import com.ryujini.jinijanggi.net.NetworkPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File

/**
 * 업데이트 APK 를 화면과 상관없이 내려받는 서비스(v1.0.13).
 *
 * 전에는 설정 화면의 코루틴이 직접 내려받아서, 설정을 닫거나 앱을 다른 화면으로 보내면
 * 내려받기가 끊겼습니다. 이제는 `foregroundServiceType="dataSync"` 인 포그라운드 서비스가
 * 내려받고, 알림바에 진행률을 계속 보여 줍니다. 화면이 꺼져도, 앱이 백그라운드로 가도
 * 이어집니다.
 *
 * 다 받으면 알림을 "설치 준비 완료" 로 바꾸고, 그 알림을 누르면 [InstallApkActivity] 가
 * 설치 화면을 띄웁니다. 앱이 화면에 떠 있는 동안 완료된 경우에는 설정 화면이 곧바로
 * 설치 화면을 엽니다.
 */
class UpdateDownloadService : Service() {

    companion object {
        const val ACTION_START = "com.ryujini.jinijanggi.update.START"
        const val ACTION_CANCEL = "com.ryujini.jinijanggi.update.CANCEL"

        const val EXTRA_VERSION = "version"
        const val EXTRA_URL = "url"
        const val EXTRA_NAME = "name"
        const val EXTRA_AUTO = "auto"

        private const val CHANNEL_ID = "update_download"
        /** 진행률 알림. 완료/실패 때도 같은 번호를 써서 한 줄로 바뀌게 합니다. */
        private const val NOTIFICATION_ID = 1020
        /** 화면이 꺼져도 네트워크를 계속 쓰도록 잡아 두는 시간(넉넉히 30분). */
        private const val WAKE_LOCK_MS = 30 * 60 * 1000L
        /** 알림 갱신은 이 간격보다 자주 하지 않습니다(배터리·알림 소음). */
        private const val NOTIFY_INTERVAL_MS = 400L

        /** 이 서비스로 내려받기를 시작합니다. '외부 인터넷 연결 허용' 이 꺼져 있으면 시작하지 않습니다. */
        fun start(
            context: Context,
            version: String,
            apkUrl: String,
            releaseName: String = "",
            auto: Boolean = false
        ) {
            if (!NetworkPolicy.isAllowed()) {
                UpdateDownloadStore.reset()
                return
            }
            val intent = Intent(context, UpdateDownloadService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_VERSION, version)
                putExtra(EXTRA_URL, apkUrl)
                putExtra(EXTRA_NAME, releaseName)
                putExtra(EXTRA_AUTO, auto)
            }
            androidx.core.content.ContextCompat.startForegroundService(context, intent)
        }

        /** 진행 중인 내려받기를 취소합니다. */
        fun cancel(context: Context) {
            val intent = Intent(context, UpdateDownloadService::class.java).apply {
                action = ACTION_CANCEL
            }
            runCatching { context.startService(intent) }
            UpdateDownloadStore.reset()
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    @Volatile
    private var cancelled = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                cancelled = true
                job?.cancel()
                job = null
                UpdateDownloadStore.reset()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
                return START_NOT_STICKY
            }

            ACTION_START -> {
                // 스위치를 끈 뒤에 늦게 도착한 시작 요청이면 바로 물러납니다.
                if (!NetworkPolicy.isAllowed()) {
                    UpdateDownloadStore.reset()
                    stopSelf(startId)
                    return START_NOT_STICKY
                }
                val version = intent.getStringExtra(EXTRA_VERSION)
                val url = intent.getStringExtra(EXTRA_URL)
                if (version.isNullOrBlank() || url.isNullOrBlank()) {
                    UpdateDownloadStore.reset()
                    stopSelf(startId)
                    return START_NOT_STICKY
                }
                ensureChannel()
                startInForeground(version)
                begin(
                    version = version,
                    url = url,
                    name = intent.getStringExtra(EXTRA_NAME).orEmpty(),
                    auto = intent.getBooleanExtra(EXTRA_AUTO, false),
                    startId = startId
                )
                return START_NOT_STICKY
            }

            else -> {
                stopSelf(startId)
                return START_NOT_STICKY
            }
        }
    }

    override fun onDestroy() {
        cancelled = true
        job?.cancel()
        job = null
        scope.cancel()
        super.onDestroy()
    }

    /** 내려받기 한 건. 이미 내려받는 중이면 그것을 취소하고 새로 시작합니다. */
    private fun begin(version: String, url: String, name: String, auto: Boolean, startId: Int) {
        cancelled = false
        job?.cancel()
        UpdateDownloadStore.set(UpdateDownloadState.Running(version, 0L, -1L))

        val power = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = power?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "jini-janggi:update-download")
            ?.apply {
                setReferenceCounted(false)
                runCatching { acquire(WAKE_LOCK_MS) }
            }

        job = scope.launch {
            var lastNotifyAt = 0L
            var lastPercent = -2
            try {
                UpdateChecker.clearOldApks(this@UpdateDownloadService, version)
                val info = ReleaseInfo(
                    tag = "v${UpdateChecker.versionOf(version)}",
                    version = UpdateChecker.versionOf(version),
                    name = name.ifBlank { "지니장기 v${UpdateChecker.versionOf(version)}" },
                    apkUrl = url
                )
                val file = UpdateChecker.download(
                    context = this@UpdateDownloadService,
                    info = info,
                    onProgress = { done, total ->
                        UpdateDownloadStore.set(UpdateDownloadState.Running(version, done, total))
                        val progress = DownloadProgress(done, total)
                        val now = System.currentTimeMillis()
                        val finished = total > 0L && done >= total
                        if (finished || now - lastNotifyAt >= NOTIFY_INTERVAL_MS || progress.percent != lastPercent) {
                            lastNotifyAt = now
                            lastPercent = progress.percent ?: -1
                            notifyDownloading(version, progress)
                        }
                    },
                    isCancelled = { cancelled || !NetworkPolicy.isAllowed() }
                )
                if (cancelled || !NetworkPolicy.isAllowed()) throw UpdateChecker.Cancelled()
                UpdateDownloadStore.set(UpdateDownloadState.Ready(version, file.absolutePath, auto = auto))
                notifyReady(version, file)
                // 설정에서 직접 '내려받아 설치'를 눌러 받은 것이고 앱이 화면에 떠 있으면 곧바로
                // 설치 화면을 엽니다. 백그라운드면 안드로이드가 막으므로 알림을 누를 때 열리고,
                // 앱이 시작할 때 미리 받아 둔 것(auto)은 앱이 "업데이트할까요?" 를 먼저 묻습니다.
                if (!auto && AppVisibility.isForeground) {
                    runCatching {
                        startActivity(InstallApkActivity.intent(this@UpdateDownloadService, version, file))
                    }
                }
            } catch (e: UpdateChecker.Cancelled) {
                UpdateDownloadStore.reset()
                stopForeground(STOP_FOREGROUND_REMOVE)
            } catch (e: Exception) {
                UpdateDownloadStore.set(
                    UpdateDownloadState.Failed(
                        version,
                        "내려받지 못했습니다 · 인터넷 연결을 확인해 주세요"
                    )
                )
                notifyFailed(version, e.message)
            } finally {
                runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
            }
            if (UpdateDownloadStore.state.value is UpdateDownloadState.Ready ||
                UpdateDownloadStore.state.value is UpdateDownloadState.Failed
            ) {
                // 완료/실패 알림은 남겨 두고(눌러서 설치·다시 시도), 포그라운드만 뗍니다.
                stopForeground(STOP_FOREGROUND_DETACH)
            }
            stopSelfResult(startId)
        }
    }

    /* ------------------------------------------------------------ 알림 */

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "업데이트 내려받기",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "지니장기 새 버전 APK 를 내려받는 동안 진행률을 보여 줍니다."
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    private fun builder(): NotificationCompat.Builder =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_update_download)
            .setColor(0xFFD4AF37.toInt())
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

    private fun startInForeground(version: String) {
        val notification = builder()
            .setContentTitle("지니장기 v$version 내려받는 중")
            .setContentText("0%")
            .setSilent(true)
            .setProgress(100, 0, true)
            .setOngoing(true)
            .setContentIntent(openAppIntent())
            .build()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        )
    }

    private fun notifyDownloading(version: String, progress: DownloadProgress) {
        val percent = progress.percent
        val notification = builder()
            .setContentTitle("지니장기 v$version 내려받는 중")
            .setContentText(progress.detail())
            .setSubText(if (percent != null) "${progress.short()} · 앱을 닫아도 계속됩니다" else "앱을 닫아도 계속됩니다")
            .setSilent(true)
            .setProgress(100, percent ?: 0, percent == null)
            .setOngoing(true)
            .setContentIntent(openAppIntent())
            .addAction(
                R.drawable.ic_update_download,
                "취소",
                PendingIntent.getService(
                    this,
                    11,
                    Intent(this, UpdateDownloadService::class.java).setAction(ACTION_CANCEL),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()
        notify(NOTIFICATION_ID, notification)
    }

    private fun notifyReady(version: String, file: File) {
        val notification = builder()
            .setContentTitle("지니장기 v$version 설치 준비 완료")
            .setContentText("눌러서 설치하세요")
            .setSubText("설치하면 대국 기록·설정은 그대로 남습니다")
            .setProgress(0, 0, false)
            .setOngoing(false)
            .setAutoCancel(true)
            .setContentIntent(InstallApkActivity.pendingIntent(this, version, file))
            .addAction(
                R.drawable.ic_update_download,
                "설치",
                InstallApkActivity.pendingIntent(this, version, file)
            )
            .build()
        notify(NOTIFICATION_ID, notification)
    }

    private fun notifyFailed(version: String, detail: String?) {
        val notification = builder()
            .setContentTitle("지니장기 v$version 내려받지 못했습니다")
            .setContentText(detail?.takeIf { it.isNotBlank() }?.let { "눌러서 다시 확인하세요 · $it" } ?: "눌러서 다시 확인하세요")
            .setProgress(0, 0, false)
            .setOngoing(false)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()
        notify(NOTIFICATION_ID, notification)
    }

    private fun notify(id: Int, notification: Notification) {
        runCatching {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(id, notification)
        }
    }

    /** 알림을 눌렀을 때 앱 화면(설정)으로 돌아갑니다. */
    private fun openAppIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        return PendingIntent.getActivity(
            this,
            12,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
