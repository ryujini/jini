package com.jinisoft.jinibasket.update

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.jinisoft.jinibasket.MainActivity
import com.jinisoft.jinibasket.R
import com.jinisoft.jinibasket.data.InternetPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * 새 APK 를 화면이 꺼지거나 다른 앱으로 넘어가도 끝까지 받는 포그라운드 서비스.
 *
 * - `DownloadManager` 를 쓰지 않습니다. 최근 안드로이드에서는 DownloadManager 의 완료 알림을
 *   눌러도 설치 화면이 열리지 않고 '내 파일'로 보내는 경우가 있어, 직접 받아 앱 전용 캐시에 둡니다.
 * - 받는 동안 알림바에 진행률과 막대를 보여 주고, 끝나면 앱이 화면에 보일 때는 곧바로
 *   패키지 설치 화면을 열고, 아니면 누르면 설치 화면이 열리는 알림을 남깁니다.
 * - 파일은 [InstallHelper] 의 FileProvider 주소로 넘깁니다.
 */
class UpdateService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var lastPercent: Int = -1
    private var lastNotifyAt: Long = 0L
    private var version: String = ""
    /** 앱이 켜질 때 조용히 미리 받은 경우(설치 화면을 바로 띄우지 않고 화면에서 물어봅니다). */
    private var autoStart: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != ACTION_DOWNLOAD) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        // 설정에서 '외부 인터넷 연결 허용'을 껐으면 내려받지 않습니다.
        if (!InternetPolicy.isAllowed(this)) {
            UpdateBus.set(
                UpdateState(phase = UpdatePhase.FAILED, status = InternetPolicy.BLOCKED_MESSAGE)
            )
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (job?.isActive == true) {
            // 이미 받고 있으면 겹쳐 받지 않습니다.
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val url = intent.getStringExtra(EXTRA_URL)?.takeIf { it.isNotBlank() }
        val name = intent.getStringExtra(EXTRA_NAME)?.takeIf { it.isNotBlank() }
        version = intent.getStringExtra(EXTRA_VERSION).orEmpty()
        autoStart = intent.getBooleanExtra(EXTRA_AUTO, false)

        if (url == null || name == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        UpdateBus.update {
            it.copy(
                phase = UpdatePhase.DOWNLOADING,
                status = "v$version 내려받는 중…",
                percent = 0f,
            )
        }
        startForegroundCompat(
            buildProgressNotification(
                UpdateFormat.progressLabel(0L, 0L),
                percent = null,
            )
        )

        job = scope.launch {
            val result = runCatching { download(url, name) { done, total -> publish(done, total) } }
            val file = result.getOrNull()

            if (file == null) {
                val reason = friendlyError(result.exceptionOrNull())
                UpdateBus.update { it.copy(phase = UpdatePhase.FAILED, status = reason, percent = null) }
                notifyFailure(reason)
            } else {
                onDownloaded(file)
            }
            withContext(Dispatchers.Main) {
                ServiceCompat.stopForeground(this@UpdateService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    // ------------------------------------------------------------ 내려받기

    /** APK 를 `cacheDir/updates` 에 받고, 진행률을 알림과 화면에 알립니다. */
    private fun download(url: String, name: String, onProgress: (Long, Long) -> Unit): File {
        val safeName = name.replace(Regex("[^A-Za-z0-9._-]"), "_").let {
            if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk"
        }
        val dir = UpdateStore.dir(this)
        UpdateStore.clearExcept(this, keep = null)
        val target = File(dir, safeName)
        val part = File(dir, "$safeName.part")

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/octet-stream")
                setRequestProperty("User-Agent", "JiniBasket-Android")
            }
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("서버가 APK 를 주지 않았어요(오류 $code)")

            val total = connection.contentLengthLong
            var done = 0L
            var lastTick = 0L
            connection.inputStream.use { input ->
                FileOutputStream(part).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        // 내려받는 도중 설정에서 인터넷을 끄면 바로 멈춥니다.
                        if (!InternetPolicy.isAllowed(this@UpdateService)) {
                            throw IOException(InternetPolicy.BLOCKED_MESSAGE)
                        }
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        val now = System.currentTimeMillis()
                        if (now - lastTick >= 200L) {
                            lastTick = now
                            onProgress(done, total)
                        }
                    }
                    output.flush()
                }
            }
            onProgress(done, if (total > 0L) total else done)

            if (done <= 0L) throw IOException("빈 파일을 받았어요")
            if (!looksLikeApk(part)) throw IOException("APK 가 아닌 파일을 받았어요")
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            return target
        } finally {
            connection?.disconnect()
            if (part.exists()) part.delete()
        }
    }

    /** APK 는 ZIP 이라 첫 두 글자가 `PK` 입니다(오류 페이지 HTML 을 걸러 냅니다). */
    private fun looksLikeApk(file: File): Boolean {
        if (!file.isFile || file.length() < 4L) return false
        return runCatching {
            file.inputStream().use { input ->
                val head = ByteArray(2)
                input.read(head) == 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()
            }
        }.getOrDefault(false)
    }

    private fun publish(done: Long, total: Long) {
        val label = UpdateFormat.progressLabel(done, total)
        val percent = UpdateFormat.percent(done, total)
        UpdateBus.update { current ->
            current.copy(
                phase = UpdatePhase.DOWNLOADING,
                status = label,
                percent = percent,
            )
        }

        // 알림은 1초에 한 번, 퍼센트가 바뀔 때만 새로 그립니다(배터리 절약).
        val shown = percent?.let { (it * 100f).toInt() } ?: -1
        val now = System.currentTimeMillis()
        if (shown == lastPercent && now - lastNotifyAt < 1_000L) return
        lastPercent = shown
        lastNotifyAt = now
        notifySafe(NOTIFICATION_PROGRESS, buildProgressNotification(label, percent))
    }

    // ------------------------------------------------------------ 다 받은 뒤

    private fun onDownloaded(file: File) {
        UpdateBus.update {
            it.copy(
                phase = UpdatePhase.DOWNLOADED,
                status = "v$version 내려받기 완료",
                percent = 1f,
                readyApkPath = file.absolutePath,
            )
        }
        cancelProgressNotification()

        // '알 수 없는 앱 설치'가 꺼져 있으면 설치 화면이 막히므로 설정으로 안내합니다.
        if (!InstallHelper.canInstall(this)) {
            notifyInstallPermission(file)
            return
        }

        // 사용자가 직접 '내려받아 설치'를 누른 경우, 앱이 화면에 보이면 곧바로 설치 화면을 엽니다.
        // 앱이 켜질 때 조용히 미리 받은 경우에는 화면이 '지금 바로 업데이트할까요?' 를 물어봅니다.
        if (!autoStart && AppVisibility.visible) {
            val error = InstallHelper.launch(this, file)
            if (error == null) return
            UpdateBus.update { it.copy(status = error) }
        }
        // 백그라운드면 알림을 눌러 바로 설치 화면을 열 수 있게 합니다.
        if (!AppVisibility.visible) {
            notifyReady(file)
        }
    }

    // ------------------------------------------------------------ 알림

    private fun buildProgressNotification(label: String, percent: Float?): Notification {
        val builder = NotificationCompat.Builder(this, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_stat_update)
            .setContentTitle("지니바구니 업데이트")
            .setContentText(label)
            .setStyle(NotificationCompat.BigTextStyle().bigText(label))
            .setContentIntent(openAppIntent())
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
        if (percent == null) {
            builder.setProgress(0, 0, true)
        } else {
            builder.setProgress(100, (percent * 100f).toInt().coerceIn(0, 100), false)
        }
        return builder.build()
    }

    /** 다 받았고, 누르면 곧바로 안드로이드 설치 화면이 열리는 알림. */
    private fun notifyReady(file: File) {
        val title = "지니바구니 v$version 준비 완료"
        val text = "눌러서 바로 설치하세요."
        val builder = NotificationCompat.Builder(this, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_stat_update)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(InstallHelper.installPendingIntent(this, file, REQUEST_INSTALL))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        notifySafe(NOTIFICATION_DONE, builder.build())
    }

    /** '알 수 없는 앱 설치'를 켜러 가는 알림. 켜고 나면 화면의 '설치하기'를 누르면 됩니다. */
    private fun notifyInstallPermission(file: File) {
        val text = "눌러서 '알 수 없는 앱 설치'를 허용한 뒤, 앱의 업데이트 화면에서 설치하세요."
        val settings = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:$packageName"),
        )
        val pending = PendingIntent.getActivity(
            this,
            REQUEST_SETTINGS,
            settings,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_stat_update)
            .setContentTitle("지니바구니 v$version 설치 준비 완료")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        notifySafe(NOTIFICATION_DONE, builder.build())
        // 파일 경로는 화면 몫으로 남겨 둡니다.
        UpdateBus.update { it.copy(readyApkPath = file.absolutePath) }
    }

    private fun notifyFailure(reason: String) {
        cancelProgressNotification()
        val builder = NotificationCompat.Builder(this, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_stat_update)
            .setContentTitle("지니바구니 업데이트를 받지 못했어요")
            .setContentText(reason)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reason))
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        notifySafe(NOTIFICATION_DONE, builder.build())
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        REQUEST_OPEN,
        Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun notifySafe(id: Int, notification: Notification) {
        // 알림 권한이 없으면(안드로이드 13+) 조용히 넘어갑니다. 앱이 죽지 않게.
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return
        runCatching { NotificationManagerCompat.from(this).notify(id, notification) }
    }

    private fun cancelProgressNotification() {
        runCatching { NotificationManagerCompat.from(this).cancel(NOTIFICATION_PROGRESS) }
    }

    private fun startForegroundCompat(notification: Notification) {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_PROGRESS,
            notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            },
        )
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_PROGRESS) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_PROGRESS,
                    "업데이트 내려받기",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "새 버전 APK 를 내려받는 동안 진행률을 보여 줍니다."
                    setShowBadge(false)
                }
            )
        }
        if (manager.getNotificationChannel(CHANNEL_DONE) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_DONE,
                    "업데이트 설치",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "내려받기가 끝나면 눌러서 설치할 수 있게 알려 줍니다."
                    setShowBadge(true)
                }
            )
        }
    }

    private fun friendlyError(error: Throwable?): String = when (error) {
        null -> "알 수 없는 이유로 내려받지 못했어요."
        is IOException -> "내려받지 못했어요: ${error.message ?: "인터넷 연결을 확인해 주세요."}"
        else -> "내려받지 못했어요: ${error.message ?: error.javaClass.simpleName}"
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_DOWNLOAD = "com.jinisoft.jinibasket.action.UPDATE_DOWNLOAD"

        private const val EXTRA_URL = "url"
        private const val EXTRA_NAME = "name"
        private const val EXTRA_VERSION = "version"
        private const val EXTRA_AUTO = "auto"

        private const val CHANNEL_PROGRESS = "update_download"
        private const val CHANNEL_DONE = "update_done"
        private const val NOTIFICATION_PROGRESS = 7101
        private const val NOTIFICATION_DONE = 7102
        private const val REQUEST_INSTALL = 7201
        private const val REQUEST_SETTINGS = 7202
        private const val REQUEST_OPEN = 7203

        /**
         * 새 APK 내려받기를 시작합니다. 앱이 화면에 보일 때 부르세요. 시작했으면 true.
         * [auto] 가 true 면 앱이 켜질 때 조용히 미리 받는 것이고, 끝나도 설치 화면을 바로 열지 않습니다.
         */
        fun start(context: Context, info: UpdateChecker.Info, auto: Boolean = false): Boolean {
            if (UpdateBus.isDownloading()) return false
            // 설정에서 '외부 인터넷 연결 허용'을 껐으면 시작하지 않습니다.
            if (!InternetPolicy.isAllowed(context)) {
                UpdateBus.set(
                    UpdateState(phase = UpdatePhase.FAILED, status = InternetPolicy.BLOCKED_MESSAGE)
                )
                return false
            }
            val apk = info.apk ?: run {
                UpdateBus.set(
                    UpdateState(
                        phase = UpdatePhase.FAILED,
                        status = "릴리스에 APK 가 없어요. 릴리스 페이지에서 받아 주세요.",
                        info = info,
                    )
                )
                return false
            }
            // 화면(설정)이 진행률·새 버전을 바로 그릴 수 있게 미리 알려 둡니다.
            UpdateBus.set(
                UpdateState(
                    phase = UpdatePhase.DOWNLOADING,
                    status = "v${info.version} 내려받는 중…",
                    percent = 0f,
                    info = info,
                )
            )
            val intent = Intent(context, UpdateService::class.java).apply {
                action = ACTION_DOWNLOAD
                putExtra(EXTRA_URL, apk.url)
                putExtra(EXTRA_NAME, apk.name)
                putExtra(EXTRA_VERSION, info.version)
                putExtra(EXTRA_AUTO, auto)
            }
            return try {
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (e: Exception) {
                UpdateBus.set(
                    UpdateState(
                        phase = UpdatePhase.FAILED,
                        status = "다운로드를 시작하지 못했어요: ${e.message ?: e.javaClass.simpleName}",
                        info = info,
                    )
                )
                false
            }
        }

        /**
         * 내려받기를 바로 멈춥니다(설정에서 '외부 인터넷 연결 허용'을 끓 때).
         * 진행 중이던 포그라운드 알림도 함께 사라집니다.
         */
        fun cancel(context: Context) {
            UpdateBus.set(UpdateState())
            runCatching { context.stopService(Intent(context, UpdateService::class.java)) }
        }
    }
}
