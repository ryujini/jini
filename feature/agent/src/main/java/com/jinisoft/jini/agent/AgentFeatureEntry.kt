package com.jinisoft.jini.agent

import android.content.Context
import android.content.Intent
import com.jinisoft.jini.core.common.JiniFeatureEntry
import com.jinisoft.jini.core.common.JiniFeatureIcons

/**
 * 지니 에이전트 — 앱 사용·알림 패턴을 기기 안에서만 분석하는 개인 비서.
 *
 * 통합 앱의 아홉 번째 카드입니다. 다른 프로그램처럼 자기 화면([MainActivity])만 내놓고,
 * 홈·설정은 `JiniFeatureCatalog` 가 맡습니다.
 */
object AgentFeatureEntry : JiniFeatureEntry {

    override val id: String = "agent"
    override val displayName: String = "지니 에이전트"
    override val description: String = "앱 사용·알림 습관을 기기 안에서 분석하는 개인 비서"
    override val iconKey: String = JiniFeatureIcons.AGENT

    override fun launchIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java)
}
