package com.jinisoft.jini.core.crashlog

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Base64

/**
 * v1.0.16 (이슈 #5): 사용자가 남긴 기록에 붙인 **사진**.
 *
 * 기록 본문(텍스트)에 `attachments: a.jpg, b.jpg` 로 이름만 적어 두고, 실제 사진 파일은
 * `filesDir/logs/attachments/` 에 둡니다. 기록을 이슈로 올릴 때 이 사진들도 함께 올려
 * 본문에 `![첨부사진](주소)` 로 보이게 합니다.
 */
data class IssueAttachment(
    /** `filesDir/logs/attachments/` 안의 파일 이름. */
    val name: String,
    val file: File,
    val mimeType: String = "image/jpeg"
)

/** 사진 올리기 결과. [url] 이 있으면 이슈 본문에 그대로 넣습니다. */
data class AttachmentUploadResult(
    val url: String? = null,
    val status: Int = 0,
    val detail: String = ""
) {
    val ok: Boolean get() = url != null

    companion object {
        fun success(url: String, status: Int = 201): AttachmentUploadResult =
            AttachmentUploadResult(url = url, status = status)

        fun failure(status: Int, detail: String = ""): AttachmentUploadResult =
            AttachmentUploadResult(url = null, status = status, detail = detail)
    }
}

/** 사진을 저장소에 올리고 이슈 본문에 넣을 주소를 받아 오는 통로(단위 테스트에서 바꿔 끼움). */
fun interface IssueAttachmentUploader {
    fun upload(repo: String, token: String, attachment: IssueAttachment, tag: String): AttachmentUploadResult
}

/**
 * GitHub Contents API 로 사진을 저장소의 전용 브랜치(`jini-attachments`)에 올립니다.
 *
 * 왜 `main` 이 아닌가: `main` 에 커밋하면 매번 APK 빌드 워크플로가 돌기 때문입니다.
 * 전용 브랜치에만 쌓으면 빌드가 돌지 않고, 사진 주소(`raw.githubusercontent.com`)는
 * 이슈 본문에 그대로 그려집니다.
 *
 * 토큰에 `Contents: Read and write` 권한이 없으면 401/403 이 오고, 그때는 [AttachmentUploadResult.ok]
 * 가 false 입니다. 부르는 쪽([CrashIssueUploader])이 그 경우 기기에 저장된 파일 이름을 본문에
 * 남기도록 되어 있어, 사진이 안 올라가도 기록은 깨지지 않습니다.
 */
class GitHubContentsAttachmentUploader(
    private val connectTimeoutMs: Int = 5_000,
    private val readTimeoutMs: Int = 15000,
    private val userAgent: String = "jini-crash-reporter"
) : IssueAttachmentUploader {

    override fun upload(
        repo: String,
        token: String,
        attachment: IssueAttachment,
        tag: String
    ): AttachmentUploadResult {
        if (token.isBlank()) return AttachmentUploadResult.failure(0, "토큰 없음")
        val bytes = runCatching { attachment.file.readBytes() }.getOrNull()
            ?: return AttachmentUploadResult.failure(0, "사진 파일을 읽을 수 없습니다")
        if (bytes.isEmpty()) return AttachmentUploadResult.failure(0, "빈 사진 파일")

        val path = "attachments/" + safeTag(tag) + "/" + safeName(attachment.name)

        // 1) 전용 브랜치가 없으면 만들어 둡니다(있으면 그대로).
        if (!branchExists(repo, token)) {
            val created = createBranch(repo, token)
            if (!created) return AttachmentUploadResult.failure(0, "사진 브랜치를 만들 수 없습니다")
        }

        // 2) 사진을 올립니다.
        val body = buildString {
            append("{")
            append("\"message\":").append(CrashIssueBuilder.jsonString("지니 개선사항 첨부사진 " + attachment.name))
            append(",\"content\":").append(CrashIssueBuilder.jsonString(Base64.getEncoder().encodeToString(bytes)))
            append(",\"branch\":").append(CrashIssueBuilder.jsonString(BRANCH))
            append("}")
        }
        val (status, text) = request(
            method = "PUT",
            url = "https://api.github.com/repos/$repo/contents/$path",
            token = token,
            body = body
        )
        if (status !in 200..299) return AttachmentUploadResult.failure(status, text.take(300))
        val url = downloadUrl(text)
            ?: return AttachmentUploadResult.failure(status, "응답에서 사진 주소를 찾지 못했습니다")
        return AttachmentUploadResult.success(url, status)
    }

    private fun branchExists(repo: String, token: String): Boolean {
        val (status, _) = request(
            method = "GET",
            url = "https://api.github.com/repos/$repo/git/ref/heads/$BRANCH",
            token = token
        )
        return status in 200..299
    }

    /** `main` 의 최신 커밋에서 전용 브랜치를 만듭니다. */
    private fun createBranch(repo: String, token: String): Boolean {
        val (headStatus, headText) = request(
            method = "GET",
            url = "https://api.github.com/repos/$repo/git/ref/heads/$BASE_BRANCH",
            token = token
        )
        if (headStatus !in 200..299) return false
        val sha = stringValue(headText, "sha") ?: return false
        val body = "{\"ref\":" + CrashIssueBuilder.jsonString("refs/heads/$BRANCH") +
            ",\"sha\":" + CrashIssueBuilder.jsonString(sha) + "}"
        val (status, _) = request(
            method = "POST",
            url = "https://api.github.com/repos/$repo/git/refs",
            token = token,
            body = body
        )
        // 이미 다른 기기가 만들어 422 가 오는 경우도 성공으로 봅니다.
        return status in 200..299 || status == 422
    }

    private fun request(
        method: String,
        url: String,
        token: String,
        body: String? = null
    ): Pair<Int, String> {
        var conn: HttpURLConnection? = null
        return try {
            val opened = URL(url).openConnection() as HttpURLConnection
            conn = opened
            opened.requestMethod = method
            opened.connectTimeout = connectTimeoutMs
            opened.readTimeout = readTimeoutMs
            opened.setRequestProperty("Authorization", "Bearer $token")
            opened.setRequestProperty("Accept", "application/vnd.github+json")
            opened.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            opened.setRequestProperty("User-Agent", userAgent)
            if (body != null) {
                opened.doOutput = true
                opened.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                val bytes = body.toByteArray(StandardCharsets.UTF_8)
                opened.setFixedLengthStreamingMode(bytes.size)
                opened.outputStream.use { it.write(bytes) }
            }
            val status = opened.responseCode
            val text = runCatching {
                val stream = if (status >= 400) opened.errorStream else opened.inputStream
                stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }
            }.getOrNull().orEmpty()
            status to text
        } catch (t: Throwable) {
            0 to "${t.javaClass.simpleName}: ${t.message ?: ""}"
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    /** 응답 JSON 에서 `"download_url": "..."` 값만 꺼냅니다(안드로이드에 기대지 않는 순수 문자열 처리). */
    private fun downloadUrl(json: String): String? = stringValue(json, "download_url")

    private fun stringValue(json: String, key: String): String? {
        val needle = "\"" + key + "\""
        val at = json.indexOf(needle)
        if (at < 0) return null
        val colon = json.indexOf(':', at + needle.length)
        if (colon < 0) return null
        var i = colon + 1
        while (i < json.length && json[i].isWhitespace()) i++
        if (i >= json.length || json[i] != '"') return null
        i++
        val out = StringBuilder()
        while (i < json.length) {
            val ch = json[i]
            if (ch == '\\' && i + 1 < json.length) {
                out.append(json[i + 1])
                i += 2
                continue
            }
            if (ch == '"') return out.toString().takeIf { it.isNotBlank() }
            out.append(ch)
            i++
        }
        return null
    }

    private fun safeTag(tag: String): String =
        tag.replace(Regex("[^A-Za-z0-9_-]"), "").take(40).ifBlank { "misc" }

    private fun safeName(name: String): String {
        val cleaned = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
        return if (cleaned.isBlank()) "photo.jpg" else cleaned
    }

    companion object {
        /** 사진을 쌓아 두는 전용 브랜치(빌드 워크플로가 돌지 않는 곳). */
        const val BRANCH = "jini-attachments"

        /** 브랜치를 만들 때 기준이 되는 브랜치. */
        const val BASE_BRANCH = "main"
    }
}
