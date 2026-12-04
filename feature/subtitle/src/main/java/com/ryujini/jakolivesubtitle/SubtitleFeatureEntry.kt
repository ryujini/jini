package com.ryujini.jakolivesubtitle

import android.content.Context
import android.content.Intent
import com.jinisoft.jini.core.common.JiniFeatureEntry
import com.jinisoft.jini.core.common.JiniFeatureIcons

/**
 * 일영한자막 — 통합 앱의 기능 진입점.
 *
 * 원래 앱이 안드로이드 10(API 29)부터였으므로, 그보다 낮은 기기에서는 카드를 잠급니다.
 */
object SubtitleFeatureEntry : JiniFeatureEntry {

    override val id: String = "subtitle"
    override val displayName: String = "일영한자막"
    override val description: String = "일본어·영어 음성과 화면을 한글로"
    override val iconKey: String = JiniFeatureIcons.SUBTITLE
    override val requiredApiLevel: Int = 29

    override fun launchIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java)
}
