package com.jinisoft.jinibasket.update

import android.content.Context
import java.io.File

/**
 * 내려받은 APK 를 두는 곳. 앱 전용 캐시 폴더(`cacheDir/updates`)라 저장소 권한이 필요 없고,
 * [androidx.core.content.FileProvider] 로만 설치 화면에 내줍니다.
 */
object UpdateStore {

    private const val DIR = "updates"

    fun dir(context: Context): File = File(context.cacheDir, DIR).apply { mkdirs() }

    /** 아직 지우지 않은 APK 중 가장 최근 것. 설치 버튼이 이 파일을 씁니다. */
    fun pendingApk(context: Context): File? =
        dir(context).listFiles()
            ?.filter { it.isFile && it.name.endsWith(".apk", ignoreCase = true) && it.length() > 0L }
            ?.maxByOrNull { it.lastModified() }

    /** 새로 받기 전에 예전 파일을 지웁니다([keep] 은 남깁니다). */
    fun clearExcept(context: Context, keep: File?) {
        dir(context).listFiles()?.forEach { file ->
            if (file.absolutePath != keep?.absolutePath) {
                runCatching { file.delete() }
            }
        }
    }
}
