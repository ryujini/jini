package com.jinisoft.jini.core.crashlog

import java.security.MessageDigest

/**
 * GitHub Issue 로 올릴 오류 한 건의 내용(v1.0.12).
 *
 * 안드로이드에 기대지 않는 순수 코틀린이라, 제목·본문·JSON 모양과 중복 판별 지문(fingerprint)을
 * 단위 테스트에서 그대로 확인할 수 있습니다. 실제로 보내는 일은 [CrashIssueTransport] 가 맡습니다.
 */
data class CrashIssuePayload(
    val title: String,
    val body: String,
    val labels: List<String>,
    /** 같은 오류를 두 번 올리지 않기 위한 지문(스택트레이스 SHA-256). */
    val fingerprint: String
) {

    /**
     * `POST /repos/{owner}/{repo}/issues` 에 보낼 JSON.
     *
     * 라벨은 저장소에 그 라벨이 있을 때만 넣을 수 있어서, 없으면 빼고 보낼 수 있게 따로 만듭니다.
     */
    fun toJson(): String = buildString {
        append("{\"title\":")
        append(CrashIssueBuilder.jsonString(title))
        append(",\"body\":")
        append(CrashIssueBuilder.jsonString(body))
        if (labels.isNotEmpty()) {
            append(",\"labels\":[")
            append(labels.joinToString(",") { CrashIssueBuilder.jsonString(it) })
            append(']')
        }
        append('}')
    }
}

/**
 * 오류 기록 한 건을 GitHub Issue 제목·본문으로 바꿉니다.
 *
 * - 제목: `[Crash] v1.0.12 (13) · IllegalStateException: 메모 저장 실패`
 * - 본문: 발생 시각 · 앱 버전 · 기기 · 모듈/화면 · 전체 스택트레이스
 * - 중복 방지: 모듈 + 요약 + 스택트레이스의 SHA-256 을 지문으로 씁니다(같은 오류는 한 번만).
 */
object CrashIssueBuilder {

    /** 오류 기록을 모으는 저장소(비공개가 아니라 공개 저장소입니다 — 이슈 본문도 공개됩니다). */
    const val REPO = "ryujini/jini"

    /** 이슈에 붙이는 라벨. 저장소에 라벨이 없으면 라벨 없이 다시 보냅니다. */
    const val LABEL = "crash-log"

    /** v1.0.14: 홈에서 남긴 기록의 모듈 이름(이 접두어로 사용자 기록을 구분합니다). */
    const val MODULE_PATCH_TEST = "patch-test"
    const val MODULE_IMPROVEMENT = "improvement"

    /** GitHub 이슈 제목은 256자까지입니다. 여유를 두고 자릅니다. */
    const val TITLE_LIMIT = 200

    /** 본문에 넣는 스택트레이스 최대 길이(GitHub 본문 한도 65,536자 안에서 안전하게). */
    const val BODY_STACK_LIMIT = 20_000

    /** 스택트레이스가 백틱을 품고 있어도 깨지지 않도록 네 개짜리 울타리를 씁니다. */
    private const val FENCE = "````"

    /** 앱을 죽인 오류인지. */
    fun isCrash(entry: CrashLogEntry): Boolean = entry.fatal

    /** 진짜 예외(스택트레이스가 있는 오류)인지. 네트워크 실패 같은 한 줄 메시지와 구분합니다. */
    fun hasStackTrace(entry: CrashLogEntry): Boolean =
        entry.stacktrace.isNotBlank() && !entry.stacktrace.contains("(스택트레이스 없음)")

    /**
     * 자동으로 이슈를 올릴 오류인지.
     *
     * 앱을 죽인 크래시는 모두, 그리고 기능이 잡아서 넘긴 예외도 올립니다.
     * (요약 문자열만 있는 '네트워크 실패' 같은 기록까지 이슈로 만들면 저장소가 금세 지저분해집니다.)
     *
     * v1.0.14: 홈 › 패치 정보에서 남긴 **패치 테스트 실패**(`patch-test`)와
     * **개선사항**(`improvement`)도 같은 업로드 경로로 올립니다(사용자 요구).
     */
    fun shouldUpload(entry: CrashLogEntry): Boolean =
        isCrash(entry) || hasStackTrace(entry) || isUserNote(entry)

    /** 사용자가 홈에서 남긴 기록(패치 테스트 실패·개선사항)인지. */
    fun isUserNote(entry: CrashLogEntry): Boolean =
        entry.module.startsWith(MODULE_PATCH_TEST) || entry.module.startsWith(MODULE_IMPROVEMENT)

    /** 같은 오류인지 가리는 지문. 모듈·요약·스택트레이스가 모두 같아야 같은 오류로 봅니다. */
    fun fingerprint(entry: CrashLogEntry): String =
        sha256(entry.module + "\n" + entry.summary + "\n" + entry.stacktrace)

    fun title(entry: CrashLogEntry, versionName: String, versionCode: Int): String {
        val prefix = when {
            entry.module.startsWith(MODULE_PATCH_TEST) -> "[패치실패] v$versionName ($versionCode) · "
            entry.module.startsWith(MODULE_IMPROVEMENT) -> "[개선사항] v$versionName ($versionCode) · "
            else -> "[Crash] v$versionName ($versionCode) · "
        }
        val room = (TITLE_LIMIT - prefix.length).coerceAtLeast(24)
        val summary = entry.summary.replace(Regex("\\s+"), " ").trim().ifBlank { "알 수 없는 오류" }
        return prefix + summary.take(room)
    }

    fun body(
        entry: CrashLogEntry,
        versionName: String,
        versionCode: Int,
        fingerprint: String,
        /** v1.0.16 (이슈 #5): 사진을 올려 받은 주소(또는 기기 저장 위치 안내) 한 줄씩. */
        attachmentLines: List<String> = emptyList()
    ): String {
        val stack = entry.stacktrace.ifBlank { "(스택트레이스 없음)" }
        val trimmed = stack.length > BODY_STACK_LIMIT
        val shown = if (trimmed) stack.take(BODY_STACK_LIMIT) else stack
        return buildString {
            appendLine("<!-- jini-crash:${fingerprint.take(12)} -->")
            appendLine(
                if (isUserNote(entry)) {
                    "지니 홈 › 패치 정보에서 사용자가 남긴 기록입니다."
                } else {
                    "지니 앱이 자동으로 올린 오류 기록입니다."
                }
            )
            appendLine()
            appendLine("- 발생 시각: ${entry.timeLabel}")
            appendLine("- 앱 버전: $versionName ($versionCode)")
            if (entry.appVersion.isNotBlank() && entry.appVersion != "$versionName ($versionCode)") {
                appendLine("- 기록 당시 버전 표기: ${entry.appVersion}")
            }
            appendLine("- 기기: ${entry.deviceInfo.ifBlank { "(알 수 없음)" }}")
            appendLine("- 모듈/화면: ${entry.module}")
            appendLine("- 치명 여부: " + if (entry.fatal) "치명 (앱이 종료됨)" else "오류 (앱은 계속 동작)")
            if (entry.threadName.isNotBlank()) appendLine("- 스레드: ${entry.threadName}")
            appendLine("- 요약: ${entry.summary}")
            if (entry.note.isNotBlank()) appendLine("- 참고: ${entry.note.replace('\n', ' ')}")
            appendLine("- 지문: ${fingerprint.take(12)}")
            appendLine()
            appendLine(if (isUserNote(entry)) "### 남긴 내용" else "### 스택트레이스")
            appendLine(FENCE)
            appendLine(shown)
            if (trimmed) appendLine("… (${stack.length - BODY_STACK_LIMIT}자 생략)")
            appendLine(FENCE)
            if (attachmentLines.isNotEmpty()) {
                appendLine()
                appendLine("### 첨부 사진")
                attachmentLines.forEach { appendLine(it) }
            }
        }
    }

    fun build(
        entry: CrashLogEntry,
        versionName: String,
        versionCode: Int,
        attachmentLines: List<String> = emptyList()
    ): CrashIssuePayload {
        val fingerprint = fingerprint(entry)
        return CrashIssuePayload(
            title = title(entry, versionName, versionCode),
            body = body(entry, versionName, versionCode, fingerprint, attachmentLines),
            labels = listOf(LABEL),
            fingerprint = fingerprint
        )
    }

    /** JSON 문자열 값 하나를 안전하게 감쌉니다(따옴표·역슬래시·줄바꿈·제어문자). */
    fun jsonString(value: String): String = buildString {
        append('"')
        for (ch in value) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                else -> if (ch < ' ') append("\\u%04x".format(ch.code)) else append(ch)
            }
        }
        append('"')
    }

    fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        val hex = CharArray(digest.size * 2)
        val digits = "0123456789abcdef"
        digest.forEachIndexed { index, byte ->
            val value = byte.toInt() and 0xFF
            hex[index * 2] = digits[value ushr 4]
            hex[index * 2 + 1] = digits[value and 0x0F]
        }
        return String(hex)
    }
}
