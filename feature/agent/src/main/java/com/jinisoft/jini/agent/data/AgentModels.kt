package com.jinisoft.jini.agent.data

/**
 * 지니 에이전트가 다루는 기록의 모양.
 *
 * 모든 값은 **기기 안** Room DB 에서만 오갑니다. 여기 있는 모델은 DB 행(entity)과
 * 화면·분석 엔진 사이를 잇는 순수 코틀린 값이라 단위 테스트에서 그대로 쓸 수 있습니다.
 */

/** 행동 패턴 종류. */
enum class PatternType {
    /** 자주 쓰는 앱(횟수 기준). */
    FREQUENT_APP,

    /** 특정 시간대(3시간 묶음)에 반복해서 여는 앱. */
    TIME_OF_DAY,

    /** 특정 요일·시간대에 반복해서 여는 앱. */
    WEEKDAY_TIME,

    /** 연달아 여는 앱 순서(A 다음 B). */
    APP_SEQUENCE,

    /** 알림을 자주 받는 앱. */
    NOTIFICATION_FREQUENCY;

    companion object {
        fun from(value: String): PatternType =
            entries.firstOrNull { it.name == value } ?: FREQUENT_APP
    }
}

/** 추천 종류. */
enum class RecommendationType {
    /** 지금쯤 여는 앱을 알려 줍니다. */
    TIME_REMINDER,

    /** 오늘 많이 쓴 앱 요약 추천. */
    FREQUENT_APP,

    /** A 다음 B 로 이어지는 흐름 추천. */
    WORKFLOW,

    /** 알림 확인 습관 추천. */
    NOTIFICATION_HABIT;

    companion object {
        fun from(value: String): RecommendationType =
            entries.firstOrNull { it.name == value } ?: TIME_REMINDER
    }
}

/** 하루 보고서 종류(아침 브리핑 / 저녁 보고서). */
enum class ReportKind {
    MORNING,
    EVENING;

    companion object {
        fun from(value: String): ReportKind = entries.firstOrNull { it.name == value } ?: EVENING
    }
}

/** 앱 사용 기록 한 줄(세션 하나). */
data class AppUsage(
    val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    /** yyyy-MM-dd (기기 시간대). */
    val date: String,
    val startAt: Long,
    val endAt: Long,
    val durationMs: Long,
    /** 시작 시각의 3시간 묶음(0~7). */
    val hourSlot: Int,
    /** 1=월 … 7=일. */
    val dayOfWeek: Int
) {
    val durationMinutes: Long get() = durationMs / 60_000L
}

/** 알림 기록 한 줄. 본문은 사용자가 허용했을 때만 채워집니다. */
data class NotificationLog(
    val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    val postedAt: Long,
    val date: String,
    val hourSlot: Int,
    val dayOfWeek: Int,
    val category: String? = null,
    /** READ_CONTACTS 를 허용하고 발신자와 맞았을 때만. */
    val senderName: String? = null,
    val title: String? = null,
    val body: String? = null,
    val sensitive: Boolean = false,
    val createdAt: Long = 0
)

/** 학습된 행동 패턴. */
data class BehaviorPattern(
    val id: Long = 0,
    val type: PatternType,
    val packageName: String,
    val appLabel: String,
    val secondaryPackage: String? = null,
    val secondaryLabel: String? = null,
    val hourSlot: Int? = null,
    val dayOfWeek: Int? = null,
    val occurrences: Int,
    val distinctDays: Int,
    val confidence: Double,
    /** 같은 패턴을 다시 만들지 않기 위한 열쇠. */
    val dedupKey: String,
    val windowDays: Int,
    val firstSeenAt: Long,
    val lastSeenAt: Long,
    val detectedAt: Long
)

/** 사용자에게 보여 준(또는 보여 줄) 추천. */
data class Recommendation(
    val id: Long = 0,
    val type: RecommendationType,
    val title: String,
    val body: String,
    val packageName: String? = null,
    val dedupKey: String,
    val confidence: Double,
    /** 몇 시쯤 보여 줄 추천인지(없으면 아무 때나). */
    val dueHour: Int? = null,
    val createdAt: Long,
    val shownAt: Long? = null,
    val actedAt: Long? = null,
    val dismissed: Boolean = false
)

/** 아침 브리핑·저녁 보고서 한 건. */
data class DailyReport(
    val id: Long = 0,
    val date: String,
    val kind: ReportKind,
    val generatedAt: Long,
    val title: String,
    val summary: String,
    /** "패키지|이름|분|횟수" 를 ';' 로 이은 문자열. */
    val topAppsCsv: String = "",
    val newPatternCount: Int = 0,
    val recommendationCount: Int = 0
)

/**
 * 사용자 설정(USER_SETTINGS 한 줄).
 *
 * 기본값은 "수집은 꺼짐, 알림 본문은 받지 않음"입니다. 사용자가 START 를 눌러야 켜집니다.
 */
data class AgentSettings(
    val collectionEnabled: Boolean = false,
    val notificationCollectionEnabled: Boolean = true,
    /** 알림 제목·내용까지 저장할지(기본 OFF — 개인정보 최소 수집). */
    val includeNotificationText: Boolean = false,
    val recommendationEnabled: Boolean = true,
    val recommendationMinConfidence: Double = 0.5,
    val morningBriefingEnabled: Boolean = true,
    val eveningReportEnabled: Boolean = true,
    val morningHour: Int = 7,
    val morningMinute: Int = 30,
    val eveningHour: Int = 21,
    val eveningMinute: Int = 0,
    /** 기록 보관 기간(일). 0 이면 기간 없이 보관. */
    val retentionDays: Int = 30,
    /** 민감 앱(알림을 아예 기록하지 않을 패키지) 목록, 쉼표 구분. */
    val sensitivePackagesCsv: String = "",
    val weatherLatitude: Double = 37.5665,
    val weatherLongitude: Double = 126.9780,
    val useContacts: Boolean = false,
    val useLocation: Boolean = false,
    val consentAgreedAt: Long? = null
) {
    val sensitivePackages: List<String>
        get() = sensitivePackagesCsv.split(',', ';', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    companion object {
        /** 설정 화면에서 쓰는 보관 기간 선택지. */
        val RETENTION_CHOICES = listOf(7, 14, 30, 90, 0)
    }
}
