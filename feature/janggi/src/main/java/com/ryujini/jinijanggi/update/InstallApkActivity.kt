package com.ryujini.jinijanggi.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import java.io.File

/**
 * 알림을 눌렀을 때 설치 화면만 띄우고 사라지는 얇은 화면(v1.0.13).
 *
 * 내려받기가 끝났는데 앱이 백그라운드에 있으면, 안드로이드는 백그라운드 앱이 설치 화면을
 * 갑자기 띄우는 것을 막습니다. 그래서 알림을 누르는 순간(사용자가 직접 누른 것이라 허용됨)
 * 이 화면이 설치 인텐트를 띄웁니다.
 */
class InstallApkActivity : ComponentActivity() {

    companion object {
        const val EXTRA_VERSION = "version"
        const val EXTRA_PATH = "path"

        /**
         * 이 화면을 여는 인텐트. 내려받기가 끝났을 때 앱이 화면에 떠 있으면 서비스가 이것으로
         * 곧바로 설치 화면을 띄웁니다.
         */
        fun intent(context: Context, version: String, file: File): Intent =
            Intent(context, InstallApkActivity::class.java).apply {
                putExtra(EXTRA_VERSION, version)
                putExtra(EXTRA_PATH, file.absolutePath)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

        /** "설치 준비 완료" 알림이 여는 인텐트(백그라운드에서 끝났을 때). */
        fun pendingIntent(context: Context, version: String, file: File): PendingIntent =
            PendingIntent.getActivity(
                context,
                version.hashCode(),
                intent(context, version, file),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val path = intent.getStringExtra(EXTRA_PATH)
        val file = path?.let(::File)
        if (file == null || !file.isFile) {
            Toast.makeText(this, "내려받은 APK 를 찾지 못했습니다 · 설정에서 다시 내려받아 주세요", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        if (!UpdateChecker.canInstall(this)) {
            Toast.makeText(
                this,
                "이 앱의 '출처를 알 수 없는 앱 설치'를 허용한 뒤 알림을 다시 눌러 주세요",
                Toast.LENGTH_LONG
            ).show()
            runCatching { startActivity(UpdateChecker.installSettingsIntent(this)) }
            finish()
            return
        }
        val opened = runCatching { startActivity(UpdateChecker.installIntent(this, file)) }.isSuccess
        if (!opened) {
            Toast.makeText(this, "설치 화면을 열지 못했습니다 · releases 페이지에서 직접 받아 주세요", Toast.LENGTH_LONG).show()
        }
        finish()
    }
}
