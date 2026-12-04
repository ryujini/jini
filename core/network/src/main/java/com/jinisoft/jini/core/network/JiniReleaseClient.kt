package com.jinisoft.jini.core.network

import com.jinisoft.jini.core.common.JiniVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** GitHub 릴리스 하나를 앱이 쓰기 좋게 줄인 것. */
data class JiniRelease(
    val tag: String,
    val title: String,
    val notes: String,
    val htmlUrl: String,
    val apkUrl: String?,
    val apkSizeBytes: Long = 0L,
    val publishedAt: String = ""
) {
    val version: String get() = tag.removePrefix("v").removePrefix("V")

    fun isNewerThan(currentVersion: String): Boolean = JiniVersion.isNewer(version, currentVersion)
}

/** GitHub 공개 API 로 새 버전을 확인합니다(토큰 없이, 시간당 한도 안에서). */
class JiniReleaseClient(
    private val client: OkHttpClient = defaultClient()
) {

    suspend fun latest(owner: String, repo: String): Result<JiniRelease> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://api.github.com/repos/$owner/$repo/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Jini-Android/1.0")
                .build()
            client.newCall(request).execute().use { response ->
                if (response.code == 404) throw IllegalStateException("아직 릴리스가 없습니다")
                if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
                val body = response.body?.string().orEmpty()
                parseRelease(body)
            }
        }
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        /** 릴리스 JSON 해석. 단위 테스트에서 그대로 씁니다. */
        fun parseRelease(json: String): JiniRelease {
            val root = JSONObject(json)
            var apkUrl: String? = null
            var apkSize = 0L
            val assets = root.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url").ifBlank { null }
                        apkSize = asset.optLong("size", 0L)
                        break
                    }
                }
            }
            return JiniRelease(
                tag = root.optString("tag_name"),
                title = root.optString("name").ifBlank { root.optString("tag_name") },
                notes = root.optString("body"),
                htmlUrl = root.optString("html_url"),
                apkUrl = apkUrl,
                apkSizeBytes = apkSize,
                publishedAt = root.optString("published_at")
            )
        }
    }
}
