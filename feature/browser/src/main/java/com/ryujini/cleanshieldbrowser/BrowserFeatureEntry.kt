package com.ryujini.cleanshieldbrowser

import android.content.Context
import android.content.Intent
import com.jinisoft.jini.core.common.JiniFeatureEntry
import com.jinisoft.jini.core.common.JiniFeatureIcons

/**
 * 지니브라우저 — 통합 앱의 기능 진입점.
 *
 * 원래 앱이 안드로이드 10(API 29)부터였으므로, 그보다 낮은 기기에서는 카드를 잠급니다.
 */
object BrowserFeatureEntry : JiniFeatureEntry {

    override val id: String = "browser"
    override val displayName: String = "지니브라우저"
    override val description: String = "광고 차단·VPN·번역이 붙은 브라우저"
    override val iconKey: String = JiniFeatureIcons.BROWSER
    override val requiredApiLevel: Int = 29

    override fun launchIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java)
}
