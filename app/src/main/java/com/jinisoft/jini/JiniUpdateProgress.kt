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
