package com.jinisoft.jini.core.resources

import com.jinisoft.jini.core.common.JiniResourceSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * OkHttp 로 파일을 받습니다. 저장은 항상 임시 파일(.part)에 하고,
 * 다 받은 뒤 해시를 확인하고 나서야 제자리로 옮깁니다(:core:resources 의 관리자가 맡습니다).
 */
class OkHttpDownloadEngine(
    private val client: OkHttpClient = defaultClient()
) : DownloadEngine {

    override suspend fun download(
        spec: JiniResourceSpec,
        target: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ) = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        for (url in spec.urls) {
            try {
                downloadOnce(url, target, onProgress)
                return@withContext
            } catch (t: Throwable) {
                lastError = t
                target.delete()
            }
        }
        throw lastError ?: IllegalStateException("내려받을 주소가 없습니다: ${spec.id}")
    }

    private fun downloadOnce(
        url: String,
        target: File,
        onProgress: (Long, Long) -> Unit
    ) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Jini-Android/1.0 (+https://github.com/ryujini/jini)")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            val body = response.body ?: throw IllegalStateException("응답 본문이 없습니다")
            val total = body.contentLength()
            target.parentFile?.mkdirs()
            var written = 0L
            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var lastReport = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        written += read
                        if (written - lastReport > 512 * 1024) {
                            lastReport = written
                            onProgress(written, total)
                        }
                    }
                    output.flush()
                }
            }
            onProgress(written, if (total > 0) total else written)
        }
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
