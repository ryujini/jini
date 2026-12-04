package com.jinisoft.jinibasket.update

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/**
 * 내려받은 APK 를 안드로이드 패키지 설치 화면으로 넘깁니다.
 *
 * 파일은 앱 전용 캐시에 있고 [FileProvider] 로 `content://` 주소를 만들어 넘기므로
 * 저장소 권한이 없어도 되고, 설치 화면이 파일을 직접 읽을 수 있습니다.
 * `FLAG_GRANT_READ_URI_PERMISSION` 을 주소와 함께 넘겨야 설치 화면이 APK 를 읽습니다.
 */
object InstallHelper {

    const val APK_MIME = "application/vnd.android.package-archive"

    fun authority(context: Context): String = "${context.packageName}.updates"

    fun uriFor(context: Context, apk: File): Uri =
        FileProvider.getUriForFile(context, authority(context), apk)

    /** 설치 화면을 여는 인텐트. 알림(PendingIntent)에도 그대로 넣습니다. */
    fun installIntent(context: Context, apk: File): Intent =
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uriFor(context, apk), APK_MIME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

    /**
     * 알림에 달 PendingIntent. 누르면 곧바로 안드로이드 설치 화면이 열립니다.
     * `FLAG_IMMUTABLE` 인 PendingIntent 에서도 설치 화면이 APK 를 읽도록 clipData 로 권한을 한 번 더 답니다.
     */
    fun installPendingIntent(context: Context, apk: File, requestCode: Int): PendingIntent {
        val uri = uriFor(context, apk)
        val intent = installIntent(context, apk).apply {
            clipData = ClipData.newRawUri(apk.name, uri)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** 이 앱이 '알 수 없는 앱 설치'를 허용받았는지. 안드로이드 8.0 미만은 늘 허용. */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /** '알 수 없는 앱 설치' 설정 화면을 엽니다(앱이 화면에 보일 때만 부르세요). */
    fun openInstallSettings(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        return try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * 설치 화면을 바로 엽니다. 성공하면 null, 실패하면 안내 글.
     * 알림을 누르지 않고 앱이 화면에 보일 때 바로 부를 수 있습니다.
     */
    fun launch(context: Context, apk: File): String? {
        if (!apk.isFile || apk.length() <= 0L) return "내려받은 파일이 없습니다. 다시 받아 주세요."
        if (!canInstall(context)) return "설정에서 '알 수 없는 앱 설치'를 허용해 주세요."
        return try {
            context.startActivity(installIntent(context, apk))
            null
        } catch (e: ActivityNotFoundException) {
            "설치 화면을 열 수 없습니다. 내 파일 앱에서 ${apk.name} 을(를) 눌러 주세요."
        } catch (e: SecurityException) {
            "설치 권한이 없습니다. 설정에서 '알 수 없는 앱 설치'를 허용해 주세요."
        }
    }
}
