package com.jinisoft.jini.core.crashlog

import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * GitHub REST API 로 이슈를 만드는 실제 통로(v1.0.12).
 *
 * `POST https://api.github.com/repos/{owner}/{repo}/issues` 에
 * `Authorization: Bearer <fine-grained PAT>`(Issues: Read and write)로 보냅니다.
 * 토큰은 빌드할 때 환경변수(`CRASH_REPORT_TOKEN`)로만 들어오고 소스·로그에는 남기지 않습니다.
 *
 * 반드시 백그라운드 스레드에서 부릅니다(안드로이드에서는 네트워크를 메인 스레드에서 못 씁니다).
 */
class GitHubIssueTransport(
    private val connectTimeoutMs: Int = 5_000,
    private val readTimeoutMs: Int = 8_000,
    private val userAgent: String = "jini-crash-reporter"
) : CrashIssueTransport {

    override fun createIssue(repo: String, token: String, payload: CrashIssuePayload): CrashIssueResult {
        var conn: HttpURLConnection? = null
        try {
            val url = URL("https://api.github.com/repos/$repo/issues")
            val opened = url.openConnection() as HttpURLConnection
            conn = opened
            opened.requestMethod = "POST"
            opened.doOutput = true
            opened.connectTimeout = connectTimeoutMs
            opened.readTimeout = readTimeoutMs
            opened.setRequestProperty("Authorization", "Bearer $token")
            opened.setRequestProperty("Accept", "application/vnd.github+json")
            opened.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            opened.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            opened.setRequestProperty("User-Agent", userAgent)

            val bytes = payload.toJson().toByteArray(StandardCharsets.UTF_8)
            opened.setFixedLengthStreamingMode(bytes.size)
            opened.outputStream.use { it.write(bytes) }

            val status = opened.responseCode
            if (status in 200..299) return CrashIssueResult.success(status)
            val body = runCatching {
                val stream = if (status >= 400) opened.errorStream else opened.inputStream
                stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }
            }.getOrNull().orEmpty()
            return CrashIssueResult.failure(status, body.take(400))
        } catch (t: Throwable) {
            // 네트워크 없음·시간 초과·DNS 실패 등. 표시를 남기지 않으므로 다음 실행에 다시 시도합니다.
            return CrashIssueResult.failure(0, "${t.javaClass.simpleName}: ${t.message ?: ""}")
        } finally {
            runCatching { conn?.disconnect() }
        }
    }
}
