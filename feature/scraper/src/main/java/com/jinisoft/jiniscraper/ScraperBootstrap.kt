package com.jinisoft.jiniscraper

import android.content.Context
import android.webkit.CookieManager
import com.jinisoft.jiniscraper.data.ExternalNetwork
import com.jinisoft.jiniscraper.data.FichierStore
import com.jinisoft.jiniscraper.data.PageDatabase
import com.jinisoft.jiniscraper.data.ResultStore
import com.jinisoft.jiniscraper.data.SettingsStore
import com.jinisoft.jiniscraper.fichier.FichierAndroidSource
import com.jinisoft.jiniscraper.fichier.FichierCenter
import com.jinisoft.jiniscraper.net.OkHttpStaticSource
import com.jinisoft.jiniscraper.scraper.ScrapeCenter
import com.jinisoft.jiniscraper.service.FichierForegroundService
import com.jinisoft.jiniscraper.service.FichierNotifications
import com.jinisoft.jiniscraper.service.ScraperForegroundService
import com.jinisoft.jiniscraper.web.WebViewDynamicSource

/**
 * 지니스크랩이 앱 시작 때 해 두어야 하는 준비.
 *
 * 원래 이 일은 [JiniScraperApp](각자 앱의 Application)이 했습니다. 통합 앱에는 Application 이
 * 하나뿐이므로, 그 자리에서 하던 일을 여기로 옮겨 통합 앱이 대신 부릅니다.
 * ([JiniScraperApp] 도 이 함수를 부르므로 각자 앱으로 빌드해도 그대로 돌아갑니다.)
 */
object ScraperBootstrap {

    @Volatile
    private var installed = false

    lateinit var dynamicSource: WebViewDynamicSource
        private set

    fun install(context: Context) {
        if (installed) return
        installed = true
        val app = context.applicationContext

        ExternalNetwork.install(app)
        dynamicSource = WebViewDynamicSource(app)
        FichierNotifications.createChannels(app)
        CookieManager.getInstance().setAcceptCookie(true)

        // 마지막 추출 결과는 기기 안 파일에만 저장하고, 앱을 다시 열면 그대로 보여 줍니다.
        val store = FichierStore(app)
        val settings = SettingsStore(app)
        val staticSource = OkHttpStaticSource(
            cookieProvider = { url ->
                runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
            },
        )
        FichierCenter.install(
            pageSource = FichierAndroidSource(
                staticSource = staticSource,
                dynamicSource = dynamicSource,
            ),
            onRunStarted = { FichierForegroundService.start(app) },
            onSaved = { state ->
                if (state.phase == com.jinisoft.jiniscraper.fichier.FichierPhase.IDLE) {
                    store.clear()
                } else {
                    store.save(state)
                }
            },
        )
        FichierCenter.restore(store.load())

        // 구글·네이버 검색 스크래퍼(v1.0.6) — 통합 화면의 '구글/네이버' 가 이 실행기를 씁니다.
        val resultStore = ResultStore(app)
        ScrapeCenter.install(
            static = staticSource,
            dynamic = dynamicSource,
            scrapeOptions = settings.scrapeOptions(),
            onRunStarted = { ScraperForegroundService.start(app) },
            onResultSaved = { result -> resultStore.save(result) },
            onResultCleared = { resultStore.clear() },
            pages = PageDatabase(app),
        )
        ScrapeCenter.restoreSaved(resultStore.load())
    }
}
