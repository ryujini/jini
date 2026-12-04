package com.jinisoft.jinibasket.update

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * 새 버전 확인. GitHub 공개 저장소의 최신 릴리스
 * (`api.github.com/repos/ryujini/jini-basket/releases/latest`)를 읽어 지금 앱 버전과 견줍니다.
 *
 * 토큰이 필요 없고, 실패해도 게임 사용에는 지장이 없습니다.
 * 네트워크를 직접 부르므로 [fetch] 는 IO 스레드에서 부르세요.
 */
object UpdateChecker {

    // 통합 앱(지니)에서는 프로그램별 APK 를 따로 받지 않습니다.
    // 새 버전은 통합 앱 하나(ryujini/jini)의 릴리스에서만 받으므로, 확인 주소도 그쪽을 봅니다.
    const val REPO = "ryujini/jini"
    private const val API = "https://api.github.com/repos/$REPO/releases/latest"

    /** 릴리스에 붙은 APK 하나. */
    data class Apk(val name: String, val url: String, val sizeBytes: Long)

    data class Info(
        val tag: String,
        val version: String,
        val pageUrl: String,
        val notes: String,
        val publishedAt: String,
        val apk: Apk?,
    )

    sealed class Result {
        data class Success(val info: Info) : Result()
        data class Failure(val message: String) : Result()
    }

    /** 최신 릴리스를 읽어 옵니다. 실패해도 예외를 던지지 않고 안내 글을 돌려줍니다. */
    fun fetch(timeoutMs: Int = 15_000): Result {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "JiniBasket-Android")
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                return Result.Failure(
                    if (code == 403 || code == 429) {
                        "GitHub 확인 한도를 넘었어요. 잠시 뒤 다시 시도해 주세요."
                    } else {
                        "새 버전 정보를 받지 못했어요(오류 $code)."
                    }
                )
            }
            val raw = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val info = parse(raw) ?: return Result.Failure("릴리스 내용을 읽지 못했어요.")
            Result.Success(info)
        } catch (e: Exception) {
            Result.Failure("인터넷 연결을 확인해 주세요. (${e.message ?: e.javaClass.simpleName})")
        } finally {
            connection?.disconnect()
        }
    }

    /** GitHub 릴리스 JSON → [Info]. 내용이 이상하면 null. */
    internal fun parse(raw: String): Info? {
        return try {
            val json = JSONObject(raw)
            val tag = json.optString("tag_name")
            if (tag.isBlank()) return null

            var apk: Apk? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (index in 0 until assets.length()) {
                    val item = assets.optJSONObject(index) ?: continue
                    val name = item.optString("name")
                    if (!name.endsWith(".apk", ignoreCase = true)) continue
                    val url = item.optString("browser_download_url")
                    if (url.isBlank()) continue
                    val candidate = Apk(
                        name = name,
                        url = url,
                        sizeBytes = item.optLong("size"),
                    )
                    // 이름이 jini-basket 으로 시작하는 APK 를 우선 고릅니다.
                    if (apk == null || name.startsWith("jini-basket")) {
                        apk = candidate
                    }
                    if (name.startsWith("jini-basket")) break
                }
            }

            Info(
                tag = tag,
                version = Version.normalize(tag),
                pageUrl = json.optString("html_url"),
                notes = json.optString("body"),
                publishedAt = json.optString("published_at"),
                apk = apk,
            )
        } catch (e: Exception) {
            null
        }
    }

    /** 릴리스 페이지 주소(APK 가 없을 때 브라우저로 열기). */
    fun pageUrl(info: Info?): String =
        info?.pageUrl?.takeIf { it.isNotBlank() } ?: "https://github.com/$REPO/releases"
}
