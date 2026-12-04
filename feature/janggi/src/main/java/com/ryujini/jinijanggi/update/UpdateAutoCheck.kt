package com.ryujini.jinijanggi.update

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.ryujini.jinijanggi.net.NetworkPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * 앱을 켤 때 조용히 새 버전을 확인하고 미리 받아 두는 일(v1.0.13).
 *
 * - 앱이 시작되면 GitHub 최신 릴리스를 확인합니다(사용자에게 묻지 않음).
 * - 새 버전이 있고, 사용자가 그 버전을 "나중에"라고 하지 않았으면, 화면 조작 없이
 *   [UpdateDownloadService] 로 APK 를 미리 받아 둡니다(알림바에 진행률만 보임).
 * - 다 받으면 앱 안에서 "새 버전이 준비됐어요" 창을 띄웁니다([com.ryujini.jinijanggi.ui.AutoUpdatePrompt]).
 * - 설정 › **외부 인터넷 연결 허용** 이 꺼져 있으면([NetworkPolicy]) 확인조차 하지 않습니다.
 *
 * 왠만하면 Wi-Fi 에서만 미리 받습니다 — 사용자가 시키지 않은 내려받기로 데이터 요금을
 * 쓰지 않도록. (설정에서 직접 '내려받아 설치'를 누르면 Wi-Fi 가 아니어도 받습니다.)
 */
object UpdateAutoCheck {

    private const val PREFS = "jini_update"
    private const val KEY_SKIP_VERSION = "skip_version"
    private const val KEY_SKIP_UNTIL = "skip_until"

    /** "나중에"를 누른 버전은 이 기간 동안 다시 묻지도, 미리 받지도 않습니다. */
    private const val SNOOZE_MS = 3L * 24 * 60 * 60 * 1000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var started = false

    /** 앱 시작 때 한 번만 부릅니다. 이미 받는 중이거나 받아 둔 것이 있으면 아무 것도 하지 않습니다. */
    fun checkAndPrefetch(context: Context) {
        // '외부 인터넷 연결 허용' 이 꺼져 있으면 바깥으로 나가지 않습니다.
        if (!NetworkPolicy.isAllowed()) return
        if (started) return
        started = true
        val app = context.applicationContext
        // 단위 테스트(Robolectric)에서는 네트워크를 건드리지 않습니다.
        if (Build.FINGERPRINT.startsWith("robolectric")) return
        scope.launch { runCatching { run(app) } }
    }

    /**
     * 설정에서 '외부 인터넷 연결 허용' 을 다시 켰을 때 — 이번 실행에서 한 번만 확인하는 문을 열고
     * 다시 확인합니다. (앱을 켜 둔 채 스위치를 켜도 곧바로 업데이트를 확인합니다.)
     */
    fun checkNow(context: Context) {
        started = false
        checkAndPrefetch(context)
    }

    private fun run(context: Context) {
        if (!NetworkPolicy.isAllowed()) return
        if (UpdateDownloadStore.state.value !is UpdateDownloadState.Idle) return
        if (!onUnmeteredNetwork(context)) return
        val release = UpdateChecker.fetchLatest()
        val version = release.version
        if (!UpdateChecker.isNewer(version, com.ryujini.jinijanggi.BuildConfig.VERSION_NAME)) return
        val url = release.apkUrl ?: return
        if (isSnoozed(context, version)) return
        if (UpdateDownloadStore.state.value !is UpdateDownloadState.Idle) return
        // 이미 받아 둔 APK 가 있으면 다시 받지 않고 바로 "준비 완료"로 알려 줍니다.
        val done = File(UpdateChecker.updateDir(context), UpdateChecker.apkName(version))
        if (done.isFile && done.length() > 100_000L) {
            UpdateDownloadStore.set(UpdateDownloadState.Ready(version, done.absolutePath, auto = true))
            return
        }
        UpdateDownloadService.start(context, version, url, release.name, auto = true)
    }

    /** Wi-Fi 처럼 요금이 붙지 않는 연결인가. 확실하지 않으면 false(미리 받지 않음). */
    fun onUnmeteredNetwork(context: Context): Boolean {
        return try {
            val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val network = manager.activeNetwork ?: return false
                val caps = manager.getNetworkCapabilities(network) ?: return false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    !manager.isActiveNetworkMetered
            } else {
                !manager.isActiveNetworkMetered
            }
        } catch (e: Exception) {
            false
        }
    }

    /* ---------------- "나중에" 기억 ---------------- */

    /** "나중에"를 눌러 두어 지금은 묻지 않는 버전. 없으면 null. */
    fun skippedVersion(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val version = prefs.getString(KEY_SKIP_VERSION, null) ?: return null
        val until = prefs.getLong(KEY_SKIP_UNTIL, 0L)
        return if (System.currentTimeMillis() < until) version else null
    }

    fun isSnoozed(context: Context, version: String): Boolean =
        skippedVersion(context)?.let { it == UpdateChecker.versionOf(version) } == true

    /** 이 버전은 3일 동안 다시 묻지 않습니다. */
    fun snooze(context: Context, version: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_SKIP_VERSION, UpdateChecker.versionOf(version))
            .putLong(KEY_SKIP_UNTIL, System.currentTimeMillis() + SNOOZE_MS)
            .apply()
    }
}
