package com.ryujini.jinijanggi

import android.content.Context
import android.content.Intent
import com.jinisoft.jini.core.common.JiniFeatureEntry
import com.jinisoft.jini.core.common.JiniFeatureIcons

/** 지니장기 — 통합 앱의 기능 진입점. */
object JanggiFeatureEntry : JiniFeatureEntry {

    override val id: String = "janggi"
    override val displayName: String = "지니장기"
    override val description: String = "Fairy-Stockfish 와 두는 장기"
    override val iconKey: String = JiniFeatureIcons.JANGGI

    override fun launchIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java)
}
