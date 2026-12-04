package com.ryujini.jiniphoto

import android.content.Context
import android.content.Intent
import com.jinisoft.jini.core.common.JiniFeatureEntry
import com.jinisoft.jini.core.common.JiniFeatureIcons

/** 지니포토 — 통합 앱의 기능 진입점. */
object PhotoFeatureEntry : JiniFeatureEntry {

    override val id: String = "photo"
    override val displayName: String = "지니포토"
    override val description: String = "얼굴·포즈·글자 인식과 사진 보정"
    override val iconKey: String = JiniFeatureIcons.PHOTO

    override fun launchIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java)
}
