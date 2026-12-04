package com.jini.meeting

import android.content.Context
import android.content.Intent
import com.jinisoft.jini.core.common.JiniFeatureEntry
import com.jinisoft.jini.core.common.JiniFeatureIcons

/** 지니회의 — 통합 앱의 기능 진입점. */
object MeetingFeatureEntry : JiniFeatureEntry {

    override val id: String = "meeting"
    override val displayName: String = "지니회의"
    override val description: String = "회의 녹음·자막·요약(온디바이스)"
    override val iconKey: String = JiniFeatureIcons.MEETING

    override fun launchIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java)
}
