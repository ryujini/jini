package com.jinisoft.jinibasket.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 설정 화면의 `외부 인터넷 연결 허용` 스위치.
 *
 * - 기본값은 켜짐(ON)입니다.
 * - 끄면 앱이 밖으로 연결하는 모든 일을 하지 않습니다:
 *   새 버전 확인(api.github.com), APK 내려받기, 릴리스 페이지 열기.
 * - 게임 규칙·소리·기록 저장은 폰 안에서만 이루어지므로 꺼져 있어도 그대로 즐길 수 있습니다.
 * - 지금은 광고 SDK 가 없어 따로 막을 광고 요청은 없습니다.
 */
object InternetPolicy {

    private const val PREFS = "jini_basket_settings"
    private const val KEY_ALLOWED = "internet_allowed"

    /** 처음 설치했을 때의 값. */
    const val DEFAULT_ALLOWED = true

    /** 꺼져 있을 때 화면에 보여 줄 안내. */
    const val BLOCKED_MESSAGE = "'외부 인터넷 연결 허용'이 꺼져 있어요. 설정에서 켜면 새 버전을 확인하고 내려받을 수 있어요."

    @Volatile
    private var loaded = false

    private val _allowed = MutableStateFlow(DEFAULT_ALLOWED)

    /** 화면이 바로 따라 그릴 수 있게 흘려보내는 값. */
    val allowed: StateFlow<Boolean> = _allowed.asStateFlow()

    /** 지금 설정값. 처음 읽을 때 폰에 저장된 값을 한 번 읽어 옵니다. */
    fun isAllowed(context: Context): Boolean {
        ensureLoaded(context)
        return _allowed.value
    }

    /** 설정값을 바꾸고 폰에 저장합니다. */
    fun setAllowed(context: Context, allowed: Boolean) {
        loaded = true
        _allowed.value = allowed
        prefs(context).edit().putBoolean(KEY_ALLOWED, allowed).apply()
    }

    /** 폰에 저장된 값을 다시 읽습니다(앱을 켤 때 한 번). */
    fun reload(context: Context) {
        synchronized(this) {
            _allowed.value = prefs(context).getBoolean(KEY_ALLOWED, DEFAULT_ALLOWED)
            loaded = true
        }
    }

    private fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            _allowed.value = prefs(context).getBoolean(KEY_ALLOWED, DEFAULT_ALLOWED)
            loaded = true
        }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
