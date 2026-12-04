package com.jinisoft.jinibasket.update

import android.content.Context
import com.jinisoft.jinibasket.data.InternetPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 앱을 켤 때 조용히 새 버전을 확인하고, 있으면 사용자가 누르지 않아도 미리 받아 둡니다.
 *
 * 다 받으면 화면이 "새 버전이 준비됐어요. 지금 바로 업데이트할까요?" 를 물어보고,
 * '나중에'를 고른 버전은 다시 묻지 않습니다(더 새 버전이 나오면 다시 물어봅니다).
 */
object UpdateAutoCheck {

    private const val PREFS = "jini_basket_update"
    private const val KEY_SKIP_VERSION = "skip_version"

    @Volatile
    private var started = false

    /** 앱 실행 때 한 번만 확인합니다. 사용자가 '나중에'한 버전이면 건너뜁니다. */
    suspend fun checkOnLaunch(context: Context, currentVersion: String) {
        // 통합 앱에서는 프로그램별 자동 업데이트를 켜지 않습니다(설정 › 새 버전 확인 하나로 모음).
        if (com.jinisoft.jini.core.common.JiniHostMode.hosted) return
        if (started) return
        started = true
        if (UpdateBus.state.value.phase != UpdatePhase.IDLE) return
        // 설정에서 '외부 인터넷 연결 허용'을 껐으면 새 버전을 확인하지 않습니다.
        if (!InternetPolicy.isAllowed(context)) return

        val result = withContext(Dispatchers.IO) { UpdateChecker.fetch() }
        val info = (result as? UpdateChecker.Result.Success)?.info ?: return

        // 새 버전이 아니거나, 이미 '나중에'를 고른 버전이면 조용히 넘어갑니다.
        if (!Version.isNewer(info.version, currentVersion)) return
        if (skippedVersion(context) == info.version) return
        if (info.apk == null) return

        UpdateService.start(context, info, auto = true)
    }

    /** '나중에'를 고른 버전. */
    fun skippedVersion(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SKIP_VERSION, null)

    /** 이 버전은 다시 묻지 않습니다. */
    fun skip(context: Context, version: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SKIP_VERSION, version)
            .apply()
    }

    /** 다시 확인하기를 눌렀을 때처럼, 건너뛰기 기록을 지웁니다. */
    fun clearSkip(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SKIP_VERSION)
            .apply()
    }

    /** 앱 버전 이름(예: `1.1.1`). */
    fun appVersion(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "?"
}
