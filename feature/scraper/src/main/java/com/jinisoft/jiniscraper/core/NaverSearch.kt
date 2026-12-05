package com.jinisoft.jiniscraper.core

/** 네이버 검색·뉴스 주소 만들기. */
object NaverSearch {

    /**
     * 네이버 검색 주소 (v1.0.8).
     *
     * 사용자 요청: 최초 진입 페이지가 **네이버 뉴스**가 아니라 **네이버 통합검색**에서
     * 시작하도록 하라. 그래서 기본값([news] = false)은 네이버 통합검색(`where=nexearch`)입니다.
     * 뉴스만 보고 싶을 때만 [news] = true 로 뉴스 탭(`where=news`) 주소를 만듭니다.
     *
     * 예전에는 뉴스 검색에 쓰지도 않는 빈 값(`pd=3&ds=&de=&docid=&related=0&mynews=0…`)을
     * 잔뜩 붙여, 주소가 길고 모바일 검색으로 자주 넘겨졌습니다. 필요한 값(검색어·정렬·시작 위치)만
     * 남긴 짧은 주소를 씁니다.
     */
    fun buildUrl(query: String, news: Boolean = false, page: Int = 1): String {
        val q = UrlTools.encode(query.trim()).replace("+", "%20")
        val start = (page - 1) * 10 + 1
        return if (news) {
            "https://search.naver.com/search.naver?where=news&query=$q&sort=1&start=$start"
        } else {
            // 통합검색 — 뉴스·블로그·카페·지식iN·동영상 등 모든 결과가 한 화면에 섞여 나옵니다.
            "https://search.naver.com/search.naver?where=nexearch&query=$q&start=$start"
        }
    }

    fun label(query: String, news: Boolean = false): String =
        (if (news) "네이버 뉴스 검색 · " else "네이버 검색 · ") + query.trim()
}
