package com.jinisoft.jini.agent.briefing

/**
 * 아침 브리핑에 쓰는 날씨·공기 값.
 *
 * Open-Meteo(무료, 키 없음)에서 받아 옵니다. 받은 값은 기기에만 두고,
 * 요청에는 개인정보가 들어가지 않습니다(위치 좌표만).
 */
data class WeatherSnapshot(
    val temperatureC: Double?,
    val highC: Double?,
    val lowC: Double?,
    val precipitationProbability: Int?,
    val weatherCode: Int?,
    val pm10: Double? = null,
    val pm25: Double? = null,
    val fetchedAt: Long = 0,
    val fromCache: Boolean = false
) {
    /** WMO 날씨 코드 → 한국어. */
    val condition: String
        get() = when (weatherCode) {
            null -> "날씨 정보 없음"
            0 -> "맑음"
            1 -> "대체로 맑음"
            2 -> "구름 조금"
            3 -> "흐림"
            45, 48 -> "안개"
            in 51..57 -> "이슬비"
            in 61..65 -> "비"
            66, 67 -> "어는 비"
            in 71..77 -> "눈"
            in 80..82 -> "소나기"
            85, 86 -> "소나기 눈"
            in 95..99 -> "뇌우"
            else -> "날씨 정보 없음"
        }

    /** 미세먼지(PM10) 등급 — 환경부 기준. */
    val dustGrade: String?
        get() = pm10?.let { value ->
            when {
                value <= 30 -> "좋음"
                value <= 80 -> "보통"
                value <= 150 -> "나쁨"
                else -> "매우 나쁨"
            }
        }

    /** 초미세먼지(PM2.5) 등급 — 환경부 기준. */
    val ultraDustGrade: String?
        get() = pm25?.let { value ->
            when {
                value <= 15 -> "좋음"
                value <= 35 -> "보통"
                value <= 75 -> "나쁨"
                else -> "매우 나쁨"
            }
        }
}

/** 뉴스 한 줄. */
data class NewsItem(
    val title: String,
    val link: String,
    val source: String? = null
)

/** 아침 브리핑 문장 한 벌. */
data class MorningBriefing(
    val title: String,
    val body: String
)
