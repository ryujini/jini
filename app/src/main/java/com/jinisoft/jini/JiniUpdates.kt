package com.jinisoft.jini

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.jinisoft.jini.core.crashlog.JiniCrashLogging
import com.jinisoft.jini.core.network.JiniRelease
import com.jinisoft.jini.core.network.JiniReleaseClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * 통합 앱의 새 버전 확인.
 *
 * 프로그램별 업데이트 확인(예전 각자 앱의 기능)은 통합 앱에서는 쓰지 않습니다.
 * 새 버전은 이 앱 하나(ryujini/jini)의 릴리스에서만 받습니다.
 */
object JiniUpdates {

    const val OWNER = "ryujini"
    const val REPO = "jini"

    private val client = JiniReleaseClient()
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    suspend fun check(): Result<JiniRelease> = client.latest(OWNER, REPO)

    /** APK 를 cacheDir/updates 로 받아 설치 화면을 엽니다. */
    suspend fun downloadAndInstall(
        context: Context,
        release: JiniRelease,
        onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val url = release.apkUrl ?: throw IllegalStateException("이 릴리스에는 APK 가 없습니다")
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val target = File(dir, "jini-${release.version}.apk")
            if (!target.isFile || target.length() == 0L) {
                val request = Request.Builder().url(url).header("User-Agent", "Jini-Android/1.0").build()
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
                    val body = response.body ?: throw IllegalStateException("응답 본문이 없습니다")
                    val total = body.contentLength()
                    var written = 0L
                    body.byteStream().use { input ->
                        target.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                written += read
                                onProgress(written, total)
                            }
                        }
                    }
                }
            }
            target
        }.onFailure { t ->
            JiniCrashLogging.reportNonFatal("app:update", t, "새 버전 내려받기 실패")
        }
    }

    fun install(context: Context, apk: File) {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure {
                Toast.makeText(context, "설치 화면을 열지 못했습니다", Toast.LENGTH_SHORT).show()
                JiniCrashLogging.reportNonFatal("app:update", it, "설치 화면 열기 실패")
            }
    }
}
