package com.jinisoft.jinibasket.update

import java.util.Locale

/**
 * 내려받기 진행률을 사람이 읽는 글로 만듭니다.
 * 서비스(알림바)와 화면이 같은 글을 쓰도록 한 곳에 둡니다. 순수 Kotlin 이라 단위 테스트로 확인합니다.
 */
object UpdateFormat {

    /** 12,345,678 → `11.8 MB` */
    fun sizeText(bytes: Long): String = when {
        bytes <= 0L -> "0 B"
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }

    /** 전체 크기를 모르면 null. */
    fun percent(done: Long, total: Long): Float? =
        if (total <= 0L) null else (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)

    /** 예: `내려받는 중 42% (2.4 MB / 5.7 MB)` — 크기를 모르면 `내려받는 중 2.4 MB` */
    fun progressLabel(done: Long, total: Long): String {
        val percent = percent(done, total)
            ?: return "내려받는 중 ${sizeText(done)}"
        val shown = (percent * 100f).toInt().coerceIn(0, 100)
        return "내려받는 중 $shown% (${sizeText(done)} / ${sizeText(total)})"
    }
}
