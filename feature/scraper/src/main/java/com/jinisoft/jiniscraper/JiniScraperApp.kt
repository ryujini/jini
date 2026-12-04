package com.jinisoft.jiniscraper

import android.app.Application
import com.jinisoft.jiniscraper.data.CrashLogWriter
import com.jinisoft.jiniscraper.web.WebViewDynamicSource

/**
 * 지니스크랩이 각자 앱으로 빌드될 때의 Application.
 *
 * 통합 앱(지니)에서는 이 클래스가 Application 으로 쓰이지 않습니다. 대신 [ScraperBootstrap] 이
 * 같은 준비를 하고, 화면은 [ScraperBootstrap.dynamicSource] 를 봅니다.
 * (예전 소스를 그대로 두어 각자 앱 빌드도 깨지지 않게 합니다.)
 */
class JiniScraperApp : Application() {

    val dynamicSource: WebViewDynamicSource get() = ScraperBootstrap.dynamicSource

    override fun onCreate() {
        super.onCreate()
        installCrashLogger()
        ScraperBootstrap.install(this)
    }

    /**
     * 지니 앱 공통 규칙 — 예기치 않은 오류가 나면 사용자 조작 없이 바로
     * `지니오류기록_yyyyMMdd-HHmmss.txt` 를 공개 Downloads 폴더에 남깁니다.
     */
    private fun installCrashLogger() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { CrashLogWriter.write(this, thread, error) }
            if (previous != null) {
                previous.uncaughtException(thread, error)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
    }
}
