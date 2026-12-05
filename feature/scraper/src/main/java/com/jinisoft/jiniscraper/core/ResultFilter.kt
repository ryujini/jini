package com.jinisoft.jiniscraper.core

/** 결과 화면에서 고를 수 있는 링크 종류(콤보박스 항목). */
enum class ResultKind(val label: String, val shortLabel: String) {
    ALL("전체", "전체"),
    DOWNLOAD("다운로드 링크", "다운로드"),
    VIDEO("동영상 링크", "동영상"),
    NEWS("뉴스 링크", "뉴스"),
    IMAGE("사진 링크", "사진"),
    OTHER("기타 링크", "기타"),
}

/**
 * 결과 목록 위의 **글자 필터 방식** (v1.0.8).
 *
 * 사용자 요청: 지금 있는 합집합(OR) 필터는 그대로 두고, 그 아래에서 **교집합(AND)** 도
 * 골라 걸러 볼 수 있게 하라.
 */
enum class FilterMode(val label: String, val shortLabel: String) {
    /** 칩 중 **하나라도** 들어 있으면 통과. */
    OR("합집합 (OR)", "OR"),

    /** 칩이 **모두** 들어 있어야 통과. */
    AND("교집합 (AND)", "AND"),
    ;

    fun matches(words: List<String>, text: String): Boolean {
        if (words.isEmpty()) return true
        return if (this == OR) words.any { text.contains(it) } else words.all { text.contains(it) }
    }
}

/**
 * 결과 목록을 걸러 줍니다(화면과 단위 테스트가 함께 쓰는 순수 로직).
 *
 * 1. **종류별 보기** — 검색 링크(제목·주소)는 그대로 두고, 그 안의 링크만 고른 종류로 남깁니다.
 *    고른 종류의 링크가 하나도 없는 검색 링크는 목록에서 뺍니다.
 * 2. **글자 필터(칩)** — v1.0.8. 제목·주소·요약·출처·하위 링크 이름/주소에서 찾습니다.
 *    [FilterMode.OR] 는 칩 중 하나라도, [FilterMode.AND] 는 칩이 모두 들어 있어야 통과합니다.
 *    글 전체가 맞으면 그대로, 하위 링크 하나만 맞으면 **그 하위 링크만** 남깁니다.
 */
object ResultFilter {

    fun apply(result: ScrapeResult, kind: ResultKind): List<SearchLink> {
        val wanted = when (kind) {
            ResultKind.ALL -> return result.links
            ResultKind.DOWNLOAD -> LinkKind.DOWNLOAD
            ResultKind.VIDEO -> LinkKind.VIDEO
            ResultKind.NEWS -> LinkKind.NEWS
            ResultKind.IMAGE -> LinkKind.IMAGE
            ResultKind.OTHER -> LinkKind.OTHER
        }
        return result.links.mapNotNull { link ->
            val kept = link.links.filter { it.kind == wanted }
            if (kept.isEmpty()) null else link.copy(links = kept, note = null)
        }
    }

    /** 종류로 거른 결과에 글자 필터를 이어서 적용합니다. */
    fun apply(
        result: ScrapeResult,
        kind: ResultKind,
        chips: List<String>,
        mode: FilterMode,
    ): List<SearchLink> = filterText(apply(result, kind), chips, mode)

    /** 글자 필터만 적용합니다(종류 필터와 별개로 쓸 때). */
    fun filterText(links: List<SearchLink>, chips: List<String>, mode: FilterMode): List<SearchLink> {
        val words = chips.mapNotNull { chip -> chip.trim().lowercase().takeIf { it.isNotEmpty() } }
        if (words.isEmpty()) return links
        return links.mapNotNull { link ->
            if (mode.matches(words, haystack(link))) return@mapNotNull link
            // 하위 링크 하나만 맞으면 그 하위 링크만 남깁니다(제목을 함께 보여 주려고 카드는 유지).
            val kept = link.links.filter { child -> mode.matches(words, childText(child)) }
            if (kept.isEmpty()) null else link.copy(links = kept, note = null)
        }
    }

    /** 검색 링크 하나에서 찾을 글자 전부 — 제목·주소·요약·출처·안내 + 하위 링크. */
    fun haystack(link: SearchLink): String = buildString {
        append(link.title).append('\n')
        append(link.url).append('\n')
        append(link.snippet.orEmpty()).append('\n')
        append(link.source.orEmpty()).append('\n')
        append(link.note.orEmpty())
        link.links.forEach { child -> append('\n').append(childText(child)) }
    }.lowercase()

    private fun childText(child: DownloadLink): String =
        (child.label + "\n" + child.url + "\n" + child.contentType).lowercase()

    fun count(result: ScrapeResult, kind: ResultKind): Int = when (kind) {
        ResultKind.ALL -> result.fileCount
        ResultKind.DOWNLOAD -> result.downloadCount
        ResultKind.VIDEO -> result.videoCount
        ResultKind.NEWS -> result.newsCount
        ResultKind.IMAGE -> result.imageCount
        ResultKind.OTHER -> result.otherCount
    }

    fun isEmpty(result: ScrapeResult, kind: ResultKind): Boolean = count(result, kind) == 0

    /** 검색 조건에서 고른 종류를 결과 콤보의 초기 선택으로 씁니다. */
    fun initialKind(chosen: ResultKind): ResultKind = chosen
}
