package com.jinisoft.jinimemo

import android.content.Context
import android.content.Intent
import com.jinisoft.jini.core.common.JiniFeatureEntry
import com.jinisoft.jini.core.common.JiniFeatureIcons

/** 지니메모 — 통합 앱의 기능 진입점. */
object MemoFeatureEntry : JiniFeatureEntry {

    override val id: String = "memo"
    override val displayName: String = "지니메모"
    override val description: String = "메모·일정·손글씨, 구글 드라이브 동기화"
    override val iconKey: String = JiniFeatureIcons.MEMO

    override fun launchIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java)
}
