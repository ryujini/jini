package com.ryujini.jinijanggi.net

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 설정 › **외부 인터넷 연결 허용** (v1.0.14, 기본 켜짐).
 *
 * 지니장기의 로컬 기능(대국·복기·사활·사진첩·5승 보상)은 인터넷 없이도 모두 돌아갑니다.
 * 이 스위치를 **끄면** 앱이 바깥으로 나가는 모든 연결을 멈춥니다.
 *
 *  - 앱 시작 시 새 버전 확인과 APK 미리 받기([com.ryujini.jinijanggi.update.UpdateAutoCheck])
 *  - 설정 › 업데이트의 확인·내려받기([com.ryujini.jinijanggi.update.UpdateChecker],
 *    [com.ryujini.jinijanggi.update.UpdateDownloadService])
 *  - AdMob 광고 요청([com.ryujini.jinijanggi.ui.InterstitialHelper])
 *
 * 값은 앱의 설정 저장소(`jini_janggi`)에 그대로 남고, 설정 › 전체 초기화에서 함께 지워져
 * 처음 상태(켜짐)로 돌아갑니다.
 *
 * 화면이 이 값을 바로 따라 그리도록 Compose 상태로 들고 있으며, 서비스·광고 코드처럼 화면 밖에서도
 * [isAllowed] 로 같은 값을 읽습니다.
 */
object NetworkPolicy {

    /** 설정 저장소 이름 — 앱의 다른 설정과 같은 곳을 씁니다. */
    const val PREFS = "jini_janggi"

    /** 저장 키. */
    const val KEY = "internetAllowed"

    /** 지금 외부 인터넷을 써도 되는가(기본 켜짐). */
    var allowed by mutableStateOf(true)
        private set

    /** 저장된 값을 읽어 옵니다(앱 시작 때 한 번). */
    fun load(context: Context) {
        allowed = prefs(context).getBoolean(KEY, true)
    }

    /** 스위치를 바꾸고 바로 저장합니다. */
    fun set(context: Context, on: Boolean) {
        allowed = on
        prefs(context).edit().putBoolean(KEY, on).apply()
    }

    /** 저장하지 않고 메모리 값만 처음(켜짐)으로 — 전체 초기화가 부릅니다. */
    fun resetInMemory() {
        allowed = true
    }

    /** 화면 밖(서비스·광고·업데이트 코드)에서 읽는 값. */
    fun isAllowed(): Boolean = allowed

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
