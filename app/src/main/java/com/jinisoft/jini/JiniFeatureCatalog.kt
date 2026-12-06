package com.jinisoft.jini

import com.jinisoft.jini.core.common.JiniFeatureEntry
import com.jinisoft.jini.core.common.JiniFeatureInitializer
import com.jinisoft.jini.core.common.JiniFeatureRegistry

/**
 * 통합 앱에 들어온 지니 프로그램 목록.
 *
 * 프로그램을 더하거나 빼려면 feature 모듈을 추가하고 이 목록에 한 줄만 넣으면 됩니다.
 * (홈 화면·설정·리소스 안내는 모두 이 목록을 보고 움직입니다.)
 *
 * v1.0.7: 사용자 요구로 지니포토(`feature:photo`)를 통합 앱에서 뻐습니다.
 * v1.0.13: 리니지1 스타일 2D RPG `지니졸라맨`(`feature:jolraman`)을 더했습니다.
 * v1.0.15: 앱 사용·알림 습관을 기기 안에서 분석하는 `지니 에이전트`(`feature:agent`)를 더했습니다.
 *
 * 순서 = 홈 화면 카드 순서입니다.
 */
object JiniFeatureCatalog {

    /** 기능 모듈이 내놓는 진입점들. */
    private val entries: List<JiniFeatureEntry> = listOf(
        com.jinisoft.jinimemo.MemoFeatureEntry,
        com.ryujini.cleanshieldbrowser.BrowserFeatureEntry,
        com.jinisoft.jiniscraper.ScraperFeatureEntry,
        com.jini.meeting.MeetingFeatureEntry,
        com.ryujini.jakolivesubtitle.SubtitleFeatureEntry,
        com.ryujini.jinijanggi.JanggiFeatureEntry,
        com.jinisoft.jinibasket.BasketFeatureEntry,
        com.jinisoft.jini.jolraman.JolramanFeatureEntry,
        com.jinisoft.jini.agent.AgentFeatureEntry // 지니 에이전트(아홉 번째 카드)
    )

    /** 앱 시작 때 각 기능이 해 두어야 하는 준비. */
    private val initializers: List<JiniFeatureInitializer> = listOf(
        com.jinisoft.jiniscraper.ScraperFeatureInitializer
    )

    val registry: JiniFeatureRegistry by lazy { JiniFeatureRegistry(entries) }

    val featureInitializers: List<JiniFeatureInitializer> get() = initializers

    /** 잘못 만든 항목이 있으면 앱이 이상해지기 전에 로그로 남깁니다. */
    fun problems(): List<String> = JiniFeatureRegistry.validate(entries)
}
