package com.ryujini.jinijanggi.update

/**
 * 내려받기 진행 상황 하나.
 *
 * 알림바 진행률과 설정 화면의 "내려받는 중…" 글자를 같은 규칙으로 만들기 위해 따로 두었습니다.
 * 안드로이드에 기대지 않는 순수 Kotlin 이라 단위 테스트로 검증합니다.
 *
 * @param done 지금까지 받은 바이트
 * @param total 전체 바이트 (모르면 -1)
 */
data class DownloadProgress(val done: Long, val total: Long) {

    /** 0~100. 전체 크기를 모르면 null(알 수 없음). */
    val percent: Int?
        get() = if (total > 0L) ((done.coerceAtLeast(0L) * 100L) / total).toInt().coerceIn(0, 100) else null

    /** 알림바에 넣을 짧은 글자: "42%" 또는 "3.2MB". */
    fun short(): String = percent?.let { "$it%" } ?: "${mega(done)}MB"

    /** 설정 화면에 넣을 글자: "3.2MB / 12.4MB(42%)" 또는 "3.2MB". */
    fun detail(): String {
        val got = "${mega(done)}MB"
        val p = percent ?: return got
        return if (total > 0L) "$got / ${mega(total)}MB($p%)" else "$got($p%)"
    }

    /** 파일 크기를 소수 한 자리 MB 로. */
    private fun mega(bytes: Long): String {
        val tenths = (bytes.coerceAtLeast(0L) * 10L) / 1_000_000L
        return "${tenths / 10}.${tenths % 10}"
    }

    companion object {
        /** 아직 아무것도 모를 때. */
        val START = DownloadProgress(0L, -1L)
    }
}
