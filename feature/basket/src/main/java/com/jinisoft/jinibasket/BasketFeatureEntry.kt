package com.jinisoft.jinibasket

import android.content.Context
import android.content.Intent
import com.jinisoft.jini.core.common.JiniFeatureEntry
import com.jinisoft.jini.core.common.JiniFeatureIcons

/**
 * 지니바구니 — 통합 앱의 기능 진입점.
 *
 * 화면은 예전 앱의 [MainActivity] 를 그대로 엽니다(기능 동작을 바꾸지 않기 위해).
 */
object BasketFeatureEntry : JiniFeatureEntry {

    override val id: String = "basket"
    override val displayName: String = "지니바구니"
    override val description: String = "바구니에 과일을 담는 미니 게임"
    override val iconKey: String = JiniFeatureIcons.BASKET

    override fun launchIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java)
}
