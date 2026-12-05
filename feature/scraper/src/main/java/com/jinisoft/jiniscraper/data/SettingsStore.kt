package com.jinisoft.jiniscraper.data

import android.content.Context
import com.jinisoft.jiniscraper.core.ScrapeOptions

/** 설정 값의 허용 범위(순수 로직 — 단위 테스트로 검증). */
object ScrapeSettingsSpec {
    val MAX_LINK_OPTIONS: List<Int> = listOf(10, 20, 30, 50)
    const val DEFAULT_MAX_LINKS = 20

    fun normalizeMaxLinks(value: Int): Int =
        if (value in MAX_LINK_OPTIONS) value else DEFAULT_MAX_LINKS
}

/**
 * v1.0.14: 결과를 메일로 보낼 때 쓰는 **받는 메일 주소** 규칙 (순수 로직 — 단위 테스트 가능).
 *
 * 안드로이드는 백그라운드 자동 발송을 허용하지 않으므로, 여기서는 주소만 보관하고
 * 메일 앱의 작성 화면에 받는 사람·제목·본문을 미리 채워 열어 줍니다.
 */
object MailAddressSpec {

    private val PATTERN = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")

    /** 앞뒤 공백·중간 공백·줄바꿈을 없앱니다. */
    fun normalize(raw: String?): String = (raw ?: "").trim().replace(Regex("[\\r\\n\\t ]+"), "")

    fun isValid(raw: String?): Boolean {
        val value = normalize(raw)
        return value.length in 3..254 && PATTERN.matches(value)
    }
}

/** 화면 테마. 기본(라이트)과 다크 두 가지입니다. */
enum class ThemeMode {
    LIGHT,
    DARK,
    ;

    companion object {
        fun from(raw: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DARK
    }
}

/** 기기에 저장하는 스크랩 설정. */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun maxSearchLinks(): Int =
        ScrapeSettingsSpec.normalizeMaxLinks(prefs.getInt(KEY_MAX_LINKS, ScrapeSettingsSpec.DEFAULT_MAX_LINKS))

    fun setMaxSearchLinks(value: Int) {
        prefs.edit().putInt(KEY_MAX_LINKS, ScrapeSettingsSpec.normalizeMaxLinks(value)).apply()
    }

    fun followLinks(): Boolean = prefs.getBoolean(KEY_FOLLOW_LINKS, true)

    fun setFollowLinks(value: Boolean) {
        prefs.edit().putBoolean(KEY_FOLLOW_LINKS, value).apply()
    }

    /** 외부 인터넷 연결 허용(기본값 켜짐). */
    fun externalNetworkAllowed(): Boolean = prefs.getBoolean(KEY_EXTERNAL_NETWORK, true)

    fun setExternalNetworkAllowed(value: Boolean) {
        prefs.edit().putBoolean(KEY_EXTERNAL_NETWORK, value).apply()
    }

    /** 화면 테마(기본값 다크 — 지금까지의 화면 그대로). */
    fun themeMode(): ThemeMode = ThemeMode.from(prefs.getString(KEY_THEME, null))

    /**
     * v1.0.14: 결과를 보낼 **받는 메일 주소**. 비어 있으면 아직 정하지 않은 것입니다.
     * (1fichier 결과의 [메일] 단추가 처음 한 번 물어보고 여기에 저장합니다.)
     */
    fun mailAddress(): String = MailAddressSpec.normalize(prefs.getString(KEY_MAIL_TO, null))

    /** 받는 메일 주소를 저장합니다. 형식이 맞지 않으면 아무 것도 바꾸지 않고 false. */
    fun setMailAddress(value: String?): Boolean {
        val clean = MailAddressSpec.normalize(value)
        if (!MailAddressSpec.isValid(clean)) return false
        prefs.edit().putString(KEY_MAIL_TO, clean).apply()
        return true
    }

    /** 받는 메일 주소를 지웁니다. */
    fun clearMailAddress() {
        prefs.edit().remove(KEY_MAIL_TO).apply()
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
    }

    /** 마지막 조회 조건(주소·검색어·건수·결과 필터) — 앱을 다시 열어도 그대로 채워 둡니다. */
    fun lastQuery(): QueryMemory = QueryMemory(
        address = prefs.getString(KEY_ADDRESS, null).orEmpty(),
        keyword = prefs.getString(KEY_KEYWORD, null).orEmpty(),
        count = prefs.getString(KEY_COUNT, null).orEmpty(),
        filter = prefs.getString(KEY_FILTER, null).orEmpty(),
        chips = prefs.getString(KEY_CHIPS, null)
            .orEmpty()
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() },
        source = prefs.getString(KEY_SOURCE, null).orEmpty(),
    )

    fun setLastQuery(query: QueryMemory) {
        prefs.edit()
            .putString(KEY_ADDRESS, query.address)
            .putString(KEY_KEYWORD, query.keyword)
            .putString(KEY_COUNT, query.count)
            .putString(KEY_FILTER, query.filter)
            .putString(KEY_CHIPS, query.chips.joinToString("\n"))
            .putString(KEY_SOURCE, query.source)
            .apply()
    }

    fun scrapeOptions(): ScrapeOptions = ScrapeOptions(
        followSearchLinks = followLinks(),
        maxSearchLinks = maxSearchLinks(),
    )

    companion object {
        private const val PREFS = "jini_scraper_settings"
        private const val KEY_MAX_LINKS = "max_search_links"
        private const val KEY_FOLLOW_LINKS = "follow_search_links"
        private const val KEY_EXTERNAL_NETWORK = "external_network_allowed"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_MAIL_TO = "mail_to"
        private const val KEY_ADDRESS = "last_address"
        private const val KEY_KEYWORD = "last_keyword"
        private const val KEY_COUNT = "last_count"
        private const val KEY_FILTER = "last_filter"
        private const val KEY_CHIPS = "last_chips"
        private const val KEY_SOURCE = "last_source"
    }
}

/** 마지막으로 쓰던 조회 조건. */
data class QueryMemory(
    val address: String = "",
    val keyword: String = "",
    val count: String = "",
    val filter: String = "",
    /**
     * 결과 목록 위의 필터 칩(OR) — 줄바꿈으로 이어 저장합니다. (v1.0.7: 조회 필터 → 결과 필터 칩)
     */
    val chips: List<String> = emptyList(),
    /** 마지막으로 고른 조회 대상(구글/네이버/1피처). */
    val source: String = "",
)
