package com.ryujini.cleanshieldbrowser

import android.content.Context
import org.json.JSONObject

/**
 * 자주 가는 **페이지** 기록 (v1.6.0 → v1.0.14).
 *
 * 첫 화면의 "자주 가는 사이트 TOP 5" 를 만들기 위해, 실제 웹페이지가 열릴 때마다 그 페이지의
 * 방문 횟수와 제목을 SharedPreferences("visit_stats" JSON)에 쌓습니다.
 *
 * ## v1.0.14 — 사이트(도메인)가 아니라 **페이지 URL 전체**로 셉니다 (사용자 요구)
 *
 * 사용자 신고: `"홈 화면 접속통계 순위 목록을 메인 페이지가 아닌 특정 상세 페이지 URL 기준으로"`.
 * 예전에는 `news.example.co.kr/a` 와 `news.example.co.kr/b` 를 `example.co.kr` 하나로 합쳐 셌기
 * 때문에, 실제로 자주 본 상세 페이지가 어디였는지 순위에 나타나지 않았습니다. 지금은 **방문한
 * 주소 전체(경로·쿼리 포함)** 를 열쇠로 셉니다. `#` 뒤(책갈피)만 떼어 같은 페이지로 봅니다.
 *
 * - `about:blank`·`data:`·앱의 첫 화면·오류 페이지는 넣지 않습니다.
 * - 화면에는 제목과 함께 [Entry.shortUrl](호스트 + 경로, 길면 줄임)을 보여 주어, 긴 주소가
 *   카드 레이아웃을 깨뜨리지 않게 합니다.
 */
class VisitStats(context: Context) {

    private val prefs = context.getSharedPreferences("clean_shield", Context.MODE_PRIVATE)

    /**
     * @param key 페이지 열쇠(방문한 주소 전체, `#` 뒤 제거)
     * @param url 마지막으로 방문한 주소(같은 열쇠면 같은 주소)
     */
    data class Entry(val key: String, val title: String, val url: String, val count: Int, val at: Long) {

        /** 목록에 곁들여 보여 줄 짧은 주소 — 호스트 + 경로(쿼리 포함), 72자에서 줄임. */
        val shortUrl: String
            get() {
                val text = url
                    .removePrefix("https://")
                    .removePrefix("http://")
                    .let { if (it.startsWith("www.")) it.removePrefix("www.") else it }
                return if (text.length <= 72) text else text.take(69) + "…"
            }
    }

    /** 실제 페이지가 열렸을 때 한 번 부릅니다. */
    fun record(url: String, title: String?) {
        val key = pageKey(url) ?: return
        val cleanTitle = label(title).ifBlank { AdBlocker.hostOfUrl(key) }

        val store = load()
        val entry = store.optJSONObject(key) ?: JSONObject()
        entry.put("count", entry.optInt("count", 0) + 1)
        entry.put("title", cleanTitle)
        entry.put("url", url.take(500))
        entry.put("at", System.currentTimeMillis())
        store.put(key, entry)

        // 오래 쓰면 끝없이 늘어나므로, 많이 간 페이지 위주로 [MAX_PAGES] 곳만 남깁니다.
        if (store.length() > MAX_PAGES) {
            val trimmed = JSONObject()
            list(store).take(MAX_PAGES).forEach { item -> trimmed.put(item.key, store.optJSONObject(item.key)) }
            prefs.edit().putString(KEY, trimmed.toString()).apply()
            return
        }
        prefs.edit().putString(KEY, store.toString()).apply()
    }

    /**
     * 방문 횟수 많은 순서로 상위 limit 곳 (v2.0.0).
     * 즐겨찾기에 넣은 페이지도 빠지지 않고 함께 셉니다.
     */
    fun top(limit: Int): List<Entry> {
        return list(load()).take(limit)
    }

    /**
     * 페이지 제목이 늦게 도착했을 때, 횟수는 그대로 두고 제목만 채웁니다.
     * (onPageFinished 시점에는 title 이 비어 있을 때가 있습니다.)
     */
    fun retitle(url: String, title: String?) {
        val cleanTitle = label(title)
        if (cleanTitle.isBlank()) return
        val key = pageKey(url) ?: return
        val store = load()
        val entry = store.optJSONObject(key) ?: return
        if (entry.optString("title") == cleanTitle) return
        entry.put("title", cleanTitle)
        store.put(key, entry)
        prefs.edit().putString(KEY, store.toString()).apply()
    }

    /** 자주 가는 목록에서 한 페이지를 지웁니다. 지웠으면 true. */
    fun remove(url: String): Boolean {
        val key = pageKey(url) ?: return false
        val store = load()
        if (!store.has(key)) return false
        store.remove(key)
        prefs.edit().putString(KEY, store.toString()).apply()
        return true
    }

    /**
     * 방문한 주소 전체를 열쇠로 만듭니다. `#` 뒤(책갈피)만 떼고, 주소 끝의 `/` 하나는 정리합니다.
     * (같은 글을 `.../post` 로 열든 `.../post/` 로 열든 한 곳으로 셉니다.)
     */
    private fun pageKey(url: String): String? {
        val lower = url.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return null
        if (lower.contains("start.clean.shield")) return null
        val host = AdBlocker.hostOfUrl(url)
        if (host.isBlank() || host == "localhost") return null
        if (AdBlocker.rootDomain(host).isBlank()) return null
        val noFragment = url.substringBefore('#').trim()
        return if (noFragment.length > 12 && noFragment.endsWith("/")) {
            noFragment.dropLast(1)
        } else {
            noFragment
        }
    }

    private fun label(title: String?): String =
        (title ?: "").replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex(" {2,}"), " ")
            .trim()
            .take(60)

    fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    private fun load(): JSONObject {
        return try {
            JSONObject(prefs.getString(KEY, "{}") ?: "{}")
        } catch (t: Throwable) {
            JSONObject()
        }
    }

    private fun list(store: JSONObject): List<Entry> {
        val out = ArrayList<Entry>()
        val keys = store.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val obj = store.optJSONObject(key) ?: continue
            val url = obj.optString("url")
            if (url.isBlank()) continue
            out.add(
                Entry(
                    key = key,
                    title = obj.optString("title").ifBlank { AdBlocker.hostOfUrl(key) },
                    url = url,
                    count = obj.optInt("count", 0),
                    at = obj.optLong("at", 0L)
                )
            )
        }
        out.sortWith(compareByDescending<Entry> { it.count }.thenByDescending { it.at })
        return out
    }

    companion object {
        private const val KEY = "visit_stats"

        /** 페이지 단위로 세므로 예전(도메인 단위 120곳)보다 넉넉하게 둡니다. */
        private const val MAX_PAGES = 300
    }
}
