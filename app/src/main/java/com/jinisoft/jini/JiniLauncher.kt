package com.jinisoft.jini

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.jinisoft.jini.core.common.JiniFeatureEntry
import com.jinisoft.jini.core.crashlog.JiniCrashLogging

/** 프로그램을 여는 일과, 열리지 않을 때의 안내를 한 곳에 모읍니다. */
object JiniLauncher {

    fun open(context: Context, feature: JiniFeatureEntry): Boolean {
        val intent: Intent? = try {
            feature.launchIntent(context)
        } catch (t: Throwable) {
            JiniCrashLogging.reportNonFatal(
                module = feature.logModule,
                throwable = t,
                summary = "${feature.displayName}: 화면을 준비하지 못했습니다"
            )
            null
        }
        if (intent == null) {
            Toast.makeText(context, "${feature.displayName}을(를) 이 기기에서 열 수 없습니다", Toast.LENGTH_SHORT).show()
            return false
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            JiniCrashLogging.reportNonFatal(
                module = feature.logModule,
                throwable = e,
                summary = "${feature.displayName}: 화면을 찾지 못했습니다"
            )
            Toast.makeText(context, "${feature.displayName} 화면을 찾지 못했습니다", Toast.LENGTH_SHORT).show()
            false
        }
    }
}
