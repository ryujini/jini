package com.jinisoft.jiniscraper.core

/** 구글 검색 주소 만들기. */
object GoogleSearch {

    /**
     * 구글 검색 주소 (v1.0.8).
     *
     * 사용자 요청: 최초 진입 페이지가 구글 첫 화면이 아니라 **구글 검색 결과**
     * (`https://www.google.com/search`)에서 시작하도록 하라. 그래서 언제나 `/search` 주소를
     * 만들고, 검색어·결과 수·언어를 함께 넣습니다. `pws=0` 은 개인화(검색 기록) 때문에 결과가
     * 달라지지 않게 하는 값입니다.
     */
    fun buildUrl(query: String, page: Int = 0, perPage: Int = 20): String {
        val q = UrlTools.encode(query.trim()).replace("+", "%20")
        val start = if (page > 0) "&start=${page * 10}" else ""
        return "https://www.google.com/search?q=$q&num=$perPage&hl=ko&gl=kr&pws=0&ie=UTF-8$start"
    }

    fun label(query: String): String = "Google 검색 · ${query.trim()}"
}
