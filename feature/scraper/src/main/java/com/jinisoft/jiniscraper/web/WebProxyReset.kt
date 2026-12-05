package com.jinisoft.jiniscraper.web

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 앱(프로세스) 전체에 걸려 있는 WebView 프록시 설정을 지웁니다(v1.0.12).
 *
 * ## 왜 필요한가
 *
 * 지니브라우저는 SNI 우회를 위해 `127.0.0.1` 의 로컬 프록시를 띄우고
 * `ProxyController.setProxyOverride(...)` 로 **앱 안 모든 WebView** 의 연결을 그리로 보냅니다.
 * 그런데 지니브라우저를 나가면 프록시 소켓만 닫히고 프록시 설정은 (앱이 살아 있는 동안) 그대로 남습니다.
 * 그 상태에서 지니스크랩이 WebView 로 페이지를 열면, 이미 죽은 프록시로 연결을 시도해
 * `net::ERR_PROXY_CONNECTION_FAILED` 가 납니다.
 *
 * ## 고침
 *
 * 페이지를 불러오기 전에 이 함수로 프록시 설정을 확실히 지우고, 지워진 뒤에(콜백) 불러옵니다.
 * 기기가 프록시 설정을 지원하지 않거나 호출이 실패해도 페이지는 그대로 열리도록 했습니다.
 */
object WebProxyReset {

    private const val TAG = "JiniProxyReset"

    /** WebView 제공자가 콜백을 주지 않을 때를 대비한 안전장치(이 시간이 지나면 그냥 진행). */
    private const val FALLBACK_MS = 1_200L

    private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }

    /** 이 기기의 WebView 가 프록시 설정을 지원하는지. */
    fun supported(): Boolean = runCatching {
        WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)
    }.getOrDefault(false)

    /**
     * 프록시 설정을 지운 뒤 [onReady] 를 메인 스레드에서 한 번만 부릅니다.
     * 지원하지 않는 기기에서는 곧바로 [onReady] 를 부릅니다.
     */
    fun clearThen(onReady: () -> Unit) {
        if (!supported()) {
            onReady()
            return
        }
        val started = AtomicBoolean(false)
        val once = {
            if (started.compareAndSet(false, true)) onReady()
        }
        val executor = Executor { task -> mainHandler.post(task) }
        try {
            ProxyController.getInstance().clearProxyOverride(executor) { once() }
        } catch (t: Throwable) {
            Log.w(TAG, "프록시 설정을 지우지 못했습니다", t)
            once()
        }
        mainHandler.postDelayed({ once() }, FALLBACK_MS)
    }
}
