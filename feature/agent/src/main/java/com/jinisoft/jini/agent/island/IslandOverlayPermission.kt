package com.jinisoft.jini.agent.island

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * '다른 앱 위에 그리기'(SYSTEM_ALERT_WINDOW) 권한 확인과 설정 화면 바로가기.
 *
 * 앱이 스스로 켤 수는 없습니다. 없는 동안에는 **알약만 보이지 않고** 에이전트 자체는 그대로 동작합니다
 * (사양 §9-3).
 */
object IslandOverlayPermission {

    /** 지금 다른 앱 위에 그릴 수 있는가. */
    fun canDraw(context: Context): Boolean =
        runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)

    /** 이 앱의 '다른 앱 위에 표시' 설정 화면(안드로이드 6.0+). */
    fun settingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
            .setData(Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** 설정 화면을 열어 봅니다(열 수 없으면 false). */
    fun openSettings(context: Context): Boolean =
        runCatching { context.startActivity(settingsIntent(context)) }.isSuccess
}
