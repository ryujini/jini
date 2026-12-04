package com.jinisoft.jini.core.resources

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import com.jinisoft.jini.core.common.JiniResourceSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * 앱 전체가 공유하는 리소스 관리자에 닿는 창구.
 *
 * Application.onCreate 에서 [init] 한 번, 그리고 필요할 때 [startIfNeeded] 만 부르면
 * 나머지(진행률·알림·재시도 상태 기억)는 이 모듈이 맡습니다.
 */
object JiniResources {

    @Volatile
    private var instance: JiniResourceManager? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun init(context: Context, specs: List<JiniResourceSpec>, onStatusChanged: (ResourceStatus) -> Unit = {}) {
        if (instance != null) return
        JiniResourceNotifications.createChannel(context)
        val root = File(context.filesDir, "resources")
        instance = JiniResourceManager(
            specs = specs,
            rootDir = root,
            engine = OkHttpDownloadEngine(),
            stateStore = FileResourceStateStore(File(context.filesDir, "resources/state.txt")),
            onStatusChanged = onStatusChanged
        )
    }

    fun manager(): JiniResourceManager? = instance

    fun overall(): OverallProgress =
        instance?.overall() ?: OverallProgress(0, 0, 0, false, 0f)

    /** 받을 것이 남아 있으면 백그라운드 서비스를 띄웁니다(이미 돌고 있으면 안드로이드가 알아서 합칩니다). */
    fun startIfNeeded(context: Context) {
        val manager = instance ?: return
        if (!manager.hasPending()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(context, Intent(context, JiniResourceService::class.java))
            } else {
                context.startService(Intent(context, JiniResourceService::class.java))
            }
        }
    }

    /** 화면에서 '지금 받기'를 눌렀을 때. */
    fun startNow(context: Context) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(context, Intent(context, JiniResourceService::class.java))
            } else {
                context.startService(Intent(context, JiniResourceService::class.java))
            }
        }
    }

    suspend fun retry(id: String): Boolean = instance?.retry(id) ?: false

    /** 서비스가 부르는 실제 다운로드 루프. */
    suspend fun downloadAll(): OverallProgress {
        val manager = instance ?: return overall()
        manager.ensureDownloaded(retryFailed = true)
        return manager.overall()
    }

    fun onStatusChangedListener(listener: (ResourceStatus) -> Unit) {
        // 서비스가 진행률 갱신에 쓰는 통로(간단히 스코프에 붙입니다).
        instance?.let { manager ->
            scope.launch {
                manager.statuses.collect { map -> map.values.forEach(listener) }
            }
        }
    }
}
