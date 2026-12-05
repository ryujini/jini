package com.jinisoft.jiniscraper.data

import android.content.Context
import org.json.JSONArray

/**
 * v1.0.14: 최근 검색어 목록의 규칙 (순수 로직 — 단위 테스트로 검증).
 *
 * 사용자 요구: `"검색어 입력창에서 이전에 검색했던 키워드를 1탭으로 바로 선택"`.
 * - 방금 쓴 검색어를 맨 앞에 둡니다(같은 말은 대소문자 구분 없이 하나만).
 * - 최대 [MAX] 개만 남깁니다.
 * - 빈 문자열·줄바꿈만 있는 값은 넣지 않습니다.
 */
object KeywordHistorySpec {

    const val MAX = 15

    fun add(existing: List<String>, keyword: String?): List<String> {
        val clean = (keyword ?: "").replace(Regex("[\\r\\n\\t]+"), " ").trim()
        if (clean.isEmpty()) return existing
        return (listOf(clean) + existing.filterNot { it.equals(clean, ignoreCase = true) })
            .take(MAX)
    }

    fun remove(existing: List<String>, keyword: String?): List<String> {
        val clean = (keyword ?: "").trim()
        return existing.filterNot { it.equals(clean, ignoreCase = true) }
    }
}

/**
 * v1.0.14: 이전에 검색한 키워드를 기기에 기억해 두는 곳.
 * 서버로 보내지 않고 앱 안 설정(`jini_scraper_history`)에만 둡니다.
 */
class KeywordHistoryStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun list(): List<String> {
        val raw = prefs.getString(KEY_KEYWORDS, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = ArrayList<String>()
        for (i in 0 until array.length()) {
            val value = array.optString(i).trim()
            if (value.isNotEmpty()) out += value
        }
        return out.take(KeywordHistorySpec.MAX)
    }

    /** 새 검색어를 맨 앞에 넣고, 바뀐 목록을 돌려줍니다. */
    fun add(keyword: String?): List<String> {
        val next = KeywordHistorySpec.add(list(), keyword)
        save(next)
        return next
    }

    fun remove(keyword: String?): List<String> {
        val next = KeywordHistorySpec.remove(list(), keyword)
        save(next)
        return next
    }

    fun clear(): List<String> {
        prefs.edit().remove(KEY_KEYWORDS).apply()
        return emptyList()
    }

    private fun save(keywords: List<String>) {
        prefs.edit().putString(KEY_KEYWORDS, JSONArray(keywords).toString()).apply()
    }

    companion object {
        private const val PREFS = "jini_scraper_history"
        private const val KEY_KEYWORDS = "keyword_history"
    }
}
