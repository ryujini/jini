package com.jinisoft.jini

import java.util.Locale

/**
 * 업데이트 다운로드의 진행률·표시 문구·중복 실행 판단(v1.0.12).
 *
 * 안드로이드에 기대지 않는 순수 함수만 모아 두어, 기기 없이 단위 테스트로 확인합니다.
 * 실제 내려받기는 [JiniUpdates] 가 합니다.
 */
object JiniUpdateProgress {

    /** 진행률(0~100). 서버가 전체 크기를 알려 주지 않았으면(total <= 0) 0. */
    fun percentOf(downloadedBytes: Long, totalBytes: Long): Int =
        if (totalBytes <= 0L) 0 else ((downloadedBytes * 100) / totalBytes).toInt().coerceIn(0, 100)

    /** 사람이 읽는 크기 표기(전체 크기를 모르면 "?"). */
    fun megabytes(bytes: Long): String =
        if (bytes < 0L) "?" else String.format(Locale.US, "%.1fMB", bytes / (1024.0 * 1024.0))

    /** 진행 줄에 쓰는 문구: "45% · 12.3MB / 27.4MB". */
    fun progressLabel(downloadedBytes: Long, totalBytes: Long): String =
        "${percentOf(downloadedBytes, totalBytes)}% · ${megabytes(downloadedBytes)} / ${megabytes(totalBytes)}"

    /**
     * 다시 시도하기 전에 기다릴 시간(ms).
     *
     * 첫 실패는 짧게(1.5초), 다음은 조금 길게(4초) 기다립니다. 핸드폰 네트워크가
     * 잠깐 끊겼다 돌아오는 시간을 벌어 주기 위함입니다.
     */
    fun retryDelayMs(attempt: Int): Long = when {
        attempt <= 1 -> 1_500L
        attempt == 2 -> 4_000L
        else -> 8_000L
    }

    /**
     * 이어 받기(Range) 요청 헤더.
     *
     * 이미 받은 바이트가 있을 때만 붙입니다. 이게 없으면 매번 처음부터 받아야 해서
     * 큰 APK(약 58MB)를 두 번 받는 일이 생깁니다.
     */
    fun rangeHeader(resumeFrom: Long): String? =
        if (resumeFrom > 0L) "bytes=$resumeFrom-" else null

    /** 서버가 '이어서 보냄(206 Partial Content)'으로 답했는가. */
    fun isPartialResponse(statusCode: Int, resumeFrom: Long): Boolean =
        resumeFrom > 0L && statusCode == 206

    /** 다시 시도할 가치가 있는 HTTP 상태인가(시간 초과·요청 과다·서버 오류). */
    fun isRetryableStatus(statusCode: Int): Boolean =
        statusCode == 408 || statusCode == 429 || statusCode >= 500

    /**
     * 새 다운로드를 시작해도 되는지.
     *
     * - 받는 중: 언제나 안 됩니다(두 번 눌러 같은 파일에 동시에 쓰는 것을 막습니다).
     * - 같은 버전을 이미 다 받아 파일이 남아 있음: 다시 받지 않습니다(설치 버튼으로 안내).
     * - 실패했거나 다른 버전: 다시 시작할 수 있습니다.
     */
    fun canStart(state: JiniUpdates.DownloadState, version: String): Boolean = when (state) {
        is JiniUpdates.DownloadState.Downloading -> false
        is JiniUpdates.DownloadState.Ready ->
            !(state.version == version && state.file.isFile && state.file.length() > 0L)
        else -> true
    }
}
