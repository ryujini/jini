package com.jinisoft.jiniscraper

import android.content.Context
import android.content.Intent
import com.jinisoft.jini.core.common.JiniFeatureEntry
import com.jinisoft.jini.core.common.JiniFeatureIcons
import com.jinisoft.jini.core.common.JiniFeatureInitializer
import com.jinisoft.jini.core.common.JiniResourceSpec

/**
 * 지니스크랩 — 통합 앱의 기능 진입점.
 *
 * 스크랩 화면은 WebView 로 페이지를 열어 주소를 뽑아야 해서, 앱 시작 때 실행기를 먼저 준비합니다.
 */
object ScraperFeatureEntry : JiniFeatureEntry {

    override val id: String = "scraper"
    override val displayName: String = "지니스크랩"
    override val description: String = "1fichier 등 파일 주소를 뽑아 내려받기"
    override val iconKey: String = JiniFeatureIcons.SCRAPER

    override fun launchIntent(context: Context): Intent {
        ScraperBootstrap.install(context)
        return Intent(context, MainActivity::class.java)
    }
}

/** 앱 시작 때 스크랩 실행기를 준비해 둡니다(예전 JiniScraperApp 이 하던 일). */
object ScraperFeatureInitializer : JiniFeatureInitializer {
    override fun init(context: Context) {
        ScraperBootstrap.install(context)
    }
}
