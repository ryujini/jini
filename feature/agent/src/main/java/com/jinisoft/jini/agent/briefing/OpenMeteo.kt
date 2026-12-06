package com.jinisoft.jini.agent.briefing

import org.json.JSONObject

/**
 * Open-Meteo 응답 해석(순수 함수).
 *
 * 예시 날씨: `{"current":{"temperature_2m":-1.2,"weather_code":3},
 *             "daily":{"temperature_2m_max":[3.1],"temperature_2m_min":[-4.0],
 *                      "precipitation_probability_max":[20]}}`
 * 예시 공기: `{"current":{"pm10":31.0,"pm2_5":14.5}}`
 */
object OpenMeteoParser {

    fun parseWeather(json: String, fetchedAt: Long, fromCache: Boolean = false): WeatherSnapshot? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val current = root.optJSONObject("current")
        val daily = root.optJSONObject("daily")

        fun firstDouble(name: String): Double? {
            val array = daily?.optJSONArray(name) ?: return null
            if (array.length() == 0) return null
            return if (array.isNull(0)) null else array.optDouble(0).takeUnless { it.isNaN() }
        }

        val temperature = current?.let { cur ->
            if (cur.has("temperature_2m") && !cur.isNull("temperature_2m")) cur.optDouble("temperature_2m") else null
        }
        val code = current?.let { cur ->
            if (cur.has("weather_code") && !cur.isNull("weather_code")) cur.optInt("weather_code") else null
        }

        if (temperature == null && daily == null) return null

        return WeatherSnapshot(
            temperatureC = temperature,
            highC = firstDouble("temperature_2m_max"),
            lowC = firstDouble("temperature_2m_min"),
            precipitationProbability = firstDouble("precipitation_probability_max")?.toInt(),
            weatherCode = code,
            fetchedAt = fetchedAt,
            fromCache = fromCache
        )
    }

    fun parseAirQuality(json: String): Pair<Double?, Double?>? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val current = root.optJSONObject("current") ?: return null
        val pm10 = if (current.has("pm10") && !current.isNull("pm10")) current.optDouble("pm10") else null
        val pm25 = if (current.has("pm2_5") && !current.isNull("pm2_5")) current.optDouble("pm2_5") else null
        if (pm10 == null && pm25 == null) return null
        return pm10 to pm25
    }
}

/**
 * Google News 한국 RSS 해석.
 *
 * XML 파서 대신 아주 단순한 태그 스캐너를 씁니다. 안드로이드 밖(JVM 단위 테스트)에서도
 * 같은 코드로 결과를 확인하려는 목적이고, RSS 는 모양이 단순해 이 정도로 충분합니다.
 */
object NewsRssParser {

    fun parse(xml: String, limit: Int = 5): List<NewsItem> {
        if (xml.isBlank()) return emptyList()
        val items = ArrayList<NewsItem>()
        var cursor = 0
        while (items.size < limit) {
            val start = xml.indexOf("<item", cursor).takeIf { it >= 0 } ?: break
            val end = xml.indexOf("</item>", start).takeIf { it >= 0 } ?: break
            val block = xml.substring(start, end)
            cursor = end + "</item>".length

            val rawTitle = tag(block, "title") ?: continue
            val link = tag(block, "link") ?: continue
            val (title, source) = splitSource(rawTitle)
            if (title.isBlank()) continue
            items.add(NewsItem(title = title, link = link.trim(), source = source))
        }
        return items
    }

    /** Google News 제목은 "제목 - 언론사" 형태입니다. */
    fun splitSource(rawTitle: String): Pair<String, String?> {
        val clean = rawTitle.trim()
        val marker = clean.lastIndexOf(" - ")
        if (marker <= 0) return clean to null
        val title = clean.substring(0, marker).trim()
        val source = clean.substring(marker + 3).trim()
        return if (source.isBlank() || title.isBlank()) clean to null else title to source
    }

    private fun tag(block: String, name: String): String? {
        val open = "<$name"
        val start = block.indexOf(open).takeIf { it >= 0 } ?: return null
        val afterOpen = block.indexOf('>', start).takeIf { it >= 0 } ?: return null
        val close = block.indexOf("</$name>", afterOpen).takeIf { it >= 0 } ?: return null
        val raw = block.substring(afterOpen + 1, close)
        return decode(stripCdata(raw))
    }

    private fun stripCdata(value: String): String {
        val start = value.indexOf("<![CDATA[")
        if (start < 0) return value
        val end = value.indexOf("]]>", start).takeIf { it >= 0 } ?: return value
        return value.substring(start + 9, end)
    }

    private fun decode(value: String): String = value
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&amp;", "&")
        .trim()
}
