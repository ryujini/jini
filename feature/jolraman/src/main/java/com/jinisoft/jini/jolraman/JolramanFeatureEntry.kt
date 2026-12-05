package com.jinisoft.jini.jolraman

import android.content.Context
import android.content.Intent
import com.jinisoft.jini.core.common.JiniFeatureEntry
import com.jinisoft.jini.core.common.JiniFeatureIcons

/** 지니졸라맨 — 리니지1 스타일 2D RPG(1단계 오프라인). 통합 앱의 기능 진입점. */
object JolramanFeatureEntry : JiniFeatureEntry {

    override val id: String = "jolraman"
    override val displayName: String = "지니졸라맨"
    override val description: String = "리니지1 스타일 졸라맨 RPG · 오프라인 사냥 · 강화"
    override val iconKey: String = JiniFeatureIcons.JOLRAMAN

    override fun launchIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java)
}
