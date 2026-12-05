package com.jinisoft.jini.core.crashlog

/** 이슈를 실제로 만드는 통로. 단위 테스트에서는 가짜로 바꿔 끼웁니다. */
fun interface CrashIssueTransport {
    fun createIssue(repo: String, token: String, payload: CrashIssuePayload): CrashIssueResult
}

/** 이슈 만들기 결과. [status] 는 HTTP 상태 코드(네트워크 자체가 실패하면 0). */
data class CrashIssueResult(
    val ok: Boolean,
    val status: Int = 0,
    val detail: String = ""
) {
    companion object {
        fun success(status: Int): CrashIssueResult = CrashIssueResult(ok = true, status = status)

        fun failure(status: Int, detail: String = ""): CrashIssueResult =
            CrashIssueResult(ok = false, status = status, detail = detail)

        /** 422: 제목·본문·라벨이 규칙에 맞지 않음(가장 흔한 원인은 저장소에 없는 라벨). */
        const val STATUS_UNPROCESSABLE = 422
    }
}

/** 한 번 돌린 결과 요약. 로그·화면 표시에 씁니다. */
data class CrashUploadReport(
    val enabled: Boolean,
    val considered: Int,
    val uploaded: Int,
    val duplicate: Int,
    val failed: Int
) {
    val summary: String
        get() = if (!enabled) {
            "자동 업로드 꺼짐(토큰 없음)"
        } else {
            "올림 ${uploaded}건 · 이미 올림 ${duplicate}건 · 실패 ${failed}건 (대상 ${considered}건)"
        }
}

/**
 * 기기 안에 쌓인 오류 기록을 GitHub Issue 로 올립니다(v1.0.12).
 *
 * - 토큰이 비어 있으면 아무 것도 하지 않습니다(빌드에 토큰이 안 들어간 경우).
 * - 이미 올린 오류는 [CrashUploadMarker] 표시로 건너뜁니다.
 * - 실패하면 표시를 남기지 않으므로 다음 실행 때 다시 시도합니다.
 * - 저장소에 `crash-log` 라벨이 없어 422 가 오면, 라벨을 빼고 한 번 더 보냅니다.
 */
class CrashIssueUploader(
    private val store: CrashLogStore,
    private val marker: CrashUploadMarker,
    private val transport: CrashIssueTransport,
    private val token: String,
    private val versionName: String,
    private val versionCode: Int,
    private val repo: String = CrashIssueBuilder.REPO,
    private val maxPerRun: Int = 10
) {

    /** 남아 있는 오류 중 아직 안 올린 것을 (최신 순으로) 올립니다. */
    fun uploadPending(): CrashUploadReport {
        if (token.isBlank()) {
            return CrashUploadReport(enabled = false, considered = 0, uploaded = 0, duplicate = 0, failed = 0)
        }
        var considered = 0
        var uploaded = 0
        var duplicate = 0
        var failed = 0
        var attempts = 0
        for (entry in store.list()) {
            if (attempts >= maxPerRun) break
            if (!CrashIssueBuilder.shouldUpload(entry)) continue
            considered++
            val fingerprint = CrashIssueBuilder.fingerprint(entry)
            if (marker.isUploaded(fingerprint)) {
                duplicate++
                continue
            }
            attempts++
            if (upload(entry, fingerprint).ok) uploaded++ else failed++
        }
        return CrashUploadReport(
            enabled = true,
            considered = considered,
            uploaded = uploaded,
            duplicate = duplicate,
            failed = failed
        )
    }

    /** 한 건만 올립니다. 성공했을 때만 '올림' 표시를 남깁니다. */
    fun upload(entry: CrashLogEntry, fingerprint: String = CrashIssueBuilder.fingerprint(entry)): CrashIssueResult {
        if (token.isBlank()) return CrashIssueResult.failure(0, "토큰 없음")
        if (marker.isUploaded(fingerprint)) return CrashIssueResult.success(0)
        val payload = CrashIssueBuilder.build(entry, versionName, versionCode)
        var result = transport.createIssue(repo, token, payload)
        if (!result.ok && result.status == CrashIssueResult.STATUS_UNPROCESSABLE && payload.labels.isNotEmpty()) {
            // 라벨이 저장소에 없으면 422 가 옵니다. 라벨 없이도 이슈는 만들 수 있습니다.
            result = transport.createIssue(repo, token, payload.copy(labels = emptyList()))
        }
        if (result.ok) marker.markUploaded(fingerprint)
        return result
    }
}
