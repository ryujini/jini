package com.jinisoft.jini.agent.briefing

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/** 브리핑용 바깥 요청(무료·키 없는 주소만). 요청에 개인정보는 넣지 않습니다. */
class BriefingNetwork(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
) {

    fun get(url: String): String? = try {
        val request = Request.Builder().url(url).header("User-Agent", "JiniAgent/1.0").build()
        client.newCall(request).execute().use { response ->
            if (response.isSuccessful) response.body?.string() else null
        }
    } catch (e: IOException) {
        null
    } catch (t: Throwable) {
        null
    }

    fun weatherUrl(latitude: Double, longitude: Double): String =
        "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude" +
            "&current=temperature_2m,weather_code" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&timezone=auto&forecast_days=1"

    fun airQualityUrl(latitude: Double, longitude: Double): String =
        "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$latitude&longitude=$longitude" +
            "&current=pm10,pm2_5&timezone=auto"

    /** Google News 한국 RSS — 제목·링크만 읽습니다. */
    fun newsUrl(): String = "https://news.google.com/rss?hl=ko&gl=KR&ceid=KR:ko"
}

/** 마지막으로 받은 날씨를 기기에 남겨 둘 곳(오프라인일 때 사용). */
interface WeatherCache {
    fun load(): WeatherSnapshot?
    fun save(snapshot: WeatherSnapshot)
}

/** SharedPreferences 에 한 줄로 저장합니다. */
class PrefsWeatherCache(context: Context) : WeatherCache {

    private val prefs = context.applicationContext
        .getSharedPreferences("jini_agent_briefing", Context.MODE_PRIVATE)

    override fun load(): WeatherSnapshot? {
        val raw = prefs.getString(KEY, null) ?: return null
        val parts = raw.split(';')
        if (parts.size < 8) return null
        fun d(value: String): Double? = value.takeIf { it != "-" }?.toDoubleOrNull()
        fun i(value: String): Int? = value.takeIf { it != "-" }?.toIntOrNull()
        return WeatherSnapshot(
            temperatureC = d(parts[0]),
            highC = d(parts[1]),
            lowC = d(parts[2]),
            precipitationProbability = i(parts[3]),
            weatherCode = i(parts[4]),
            pm10 = d(parts[5]),
            pm25 = d(parts[6]),
            fetchedAt = parts[7].toLongOrNull() ?: 0,
            fromCache = true
        )
    }

    override fun save(snapshot: WeatherSnapshot) {
        val line = listOf(
            snapshot.temperatureC?.toString() ?: "-",
            snapshot.highC?.toString() ?: "-",
            snapshot.lowC?.toString() ?: "-",
            snapshot.precipitationProbability?.toString() ?: "-",
            snapshot.weatherCode?.toString() ?: "-",
            snapshot.pm10?.toString() ?: "-",
            snapshot.pm25?.toString() ?: "-",
            snapshot.fetchedAt.toString()
        ).joinToString(";")
        prefs.edit().putString(KEY, line).apply()
    }

    private companion object {
        const val KEY = "last_weather"
    }
}

/**
 * 아침 브리핑의 날씨·미세먼지.
 *
 * 온라인: Open-Meteo 두 주소에서 받아 캐시에 남깁니다.
 * 오프라인: 마지막 캐시를 "이전 값" 표시와 함께 돌려줍니다. 캐시도 없으면 null(브리핑에서 날씨 생략).
 */
class WeatherClient(
    private val network: BriefingNetwork = BriefingNetwork(),
    private val cache: WeatherCache,
    private val clock: () -> Long = System::currentTimeMillis
) {

    fun current(latitude: Double, longitude: Double): WeatherSnapshot? {
        val weatherJson = network.get(network.weatherUrl(latitude, longitude))
        val airJson = network.get(network.airQualityUrl(latitude, longitude))
        val air = airJson?.let { OpenMeteoParser.parseAirQuality(it) }
        val parsed = weatherJson?.let {
            OpenMeteoParser.parseWeather(it, clock())?.copy(pm10 = air?.first, pm25 = air?.second)
        }
        if (parsed != null) {
            cache.save(parsed)
            return parsed
        }
        return cache.load()
    }
}

/** 상위 뉴스 5건. 실패하면 빈 목록(브리핑에서 뉴스 생략). */
class NewsClient(private val network: BriefingNetwork = BriefingNetwork()) {

    fun top(limit: Int = 5): List<NewsItem> {
        val xml = network.get(network.newsUrl()) ?: return emptyList()
        return NewsRssParser.parse(xml, limit)
    }
}
