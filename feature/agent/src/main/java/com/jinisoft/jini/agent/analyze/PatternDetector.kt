package com.jinisoft.jini.agent.analyze

import com.jinisoft.jini.agent.data.AppUsage
import com.jinisoft.jini.agent.data.BehaviorPattern
import com.jinisoft.jini.agent.data.NotificationLog
import com.jinisoft.jini.agent.data.PatternType
import kotlin.math.max
import kotlin.math.min

/** 패턴 탐지 결과. 데이터가 모자라면 빈 목록 + 이유를 돌려줍니다(추측 금지). */
data class PatternDetection(
    val patterns: List<BehaviorPattern>,
    val insufficientData: Boolean,
    val reason: String?
)

/**
 * 행동 패턴 탐지 엔진(자체 엔진).
 *
 * 원칙
 * - **최소 [MIN_REPETITIONS]회(5회) 이상** 반복된 것만 패턴으로 인정합니다.
 * - 하루치 기록만으로는 판단하지 않습니다([MIN_DISTINCT_DAYS]일 이상 필요).
 * - 같은 패턴은 dedupKey 하나로만 만들어집니다(중복 추천 방지의 출발점).
 * - 데이터가 모자라면 아무것도 만들지 않고 [PatternDetection.insufficientData] 로 알립니다.
 */
object PatternDetector {

    const val MIN_REPETITIONS = 5
    const val MIN_DISTINCT_DAYS = 2
    const val MIN_WEEKDAY_DISTINCT_DAYS = 3

    /** 앱을 A→B 로 잇는 흐름으로 볼 최대 간격(30분). */
    const val SEQUENCE_GAP_MS = 30L * 60 * 1000

    fun detect(
        usage: List<AppUsage>,
        notifications: List<NotificationLog>,
        now: Long,
        windowDays: Int
    ): PatternDetection {
        if (usage.isEmpty() && notifications.isEmpty()) {
            return PatternDetection(emptyList(), true, "아직 기록이 없습니다")
        }
        val distinctDays = (usage.map { it.date } + notifications.map { it.date }).distinct().size
        if (distinctDays < MIN_DISTINCT_DAYS) {
            return PatternDetection(
                emptyList(),
                true,
                "이틀 이상 기록이 쌓여야 반복 패턴을 판단할 수 있습니다"
            )
        }

        val patterns = ArrayList<BehaviorPattern>()

        // 1) 자주 쓰는 앱
        usage.groupBy { it.packageName }.forEach { (pkg, items) ->
            if (items.size >= MIN_REPETITIONS) {
                patterns.add(
                    base(
                        type = PatternType.FREQUENT_APP,
                        packageName = pkg,
                        appLabel = items.first().appLabel,
                        occurrences = items.size,
                        distinctDays = items.map { it.date }.distinct().size,
                        windowDays = windowDays,
                        now = now,
                        firstSeenAt = items.minOf { it.startAt },
                        lastSeenAt = items.maxOf { it.startAt },
                        hourSlot = null,
                        dayOfWeek = null,
                        dedupKey = "FREQUENT_APP|$pkg"
                    )
                )
            }
        }

        // 2) 시간대별 반복
        usage.groupBy { it.packageName to it.hourSlot }.forEach { (key, items) ->
            val (pkg, slot) = key
            val days = items.map { it.date }.distinct().size
            if (items.size >= MIN_REPETITIONS && days >= MIN_DISTINCT_DAYS) {
                patterns.add(
                    base(
                        type = PatternType.TIME_OF_DAY,
                        packageName = pkg,
                        appLabel = items.first().appLabel,
                        occurrences = items.size,
                        distinctDays = days,
                        windowDays = windowDays,
                        now = now,
                        firstSeenAt = items.minOf { it.startAt },
                        lastSeenAt = items.maxOf { it.startAt },
                        hourSlot = slot,
                        dayOfWeek = null,
                        dedupKey = "TIME_OF_DAY|$pkg|$slot"
                    )
                )
            }
        }

        // 3) 요일·시간대 반복
        usage.groupBy { Triple(it.packageName, it.dayOfWeek, it.hourSlot) }.forEach { (key, items) ->
            val (pkg, day, slot) = key
            val days = items.map { it.date }.distinct().size
            if (items.size >= MIN_REPETITIONS && days >= MIN_WEEKDAY_DISTINCT_DAYS) {
                patterns.add(
                    base(
                        type = PatternType.WEEKDAY_TIME,
                        packageName = pkg,
                        appLabel = items.first().appLabel,
                        occurrences = items.size,
                        distinctDays = days,
                        windowDays = windowDays,
                        now = now,
                        firstSeenAt = items.minOf { it.startAt },
                        lastSeenAt = items.maxOf { it.startAt },
                        hourSlot = slot,
                        dayOfWeek = day,
                        dedupKey = "WEEKDAY_TIME|$pkg|$day|$slot"
                    )
                )
            }
        }

        // 4) A 다음 B 로 이어지는 흐름
        val byDay = usage.sortedBy { it.startAt }.groupBy { it.date }
        val pairHits = LinkedHashMap<Pair<String, String>, Triple<Int, Int, MutableSet<String>>>()
        byDay.forEach { (date, items) ->
            items.zipWithNext().forEach { (first, second) ->
                val gap = second.startAt - first.endAt.coerceAtLeast(first.startAt)
                if (first.packageName == second.packageName) return@forEach
                if (gap < -SEQUENCE_GAP_MS || gap > SEQUENCE_GAP_MS) return@forEach
                val key = first.packageName to second.packageName
                val entry = pairHits.getOrPut(key) { Triple(0, 0, mutableSetOf()) }
                pairHits[key] = Triple(entry.first + 1, entry.second, entry.third.apply { add(date) })
            }
        }
        pairHits.forEach { (pair, hit) ->
            val (count, _, days) = hit
            if (count >= MIN_REPETITIONS && days.size >= MIN_DISTINCT_DAYS) {
                val (aPkg, bPkg) = pair
                val aLabel = usage.firstOrNull { it.packageName == aPkg }?.appLabel ?: aPkg
                val bLabel = usage.firstOrNull { it.packageName == bPkg }?.appLabel ?: bPkg
                val occurrences = usage.filter { it.packageName == aPkg || it.packageName == bPkg }
                patterns.add(
                    base(
                        type = PatternType.APP_SEQUENCE,
                        packageName = aPkg,
                        appLabel = aLabel,
                        secondaryPackage = bPkg,
                        secondaryLabel = bLabel,
                        occurrences = count,
                        distinctDays = days.size,
                        windowDays = windowDays,
                        now = now,
                        firstSeenAt = occurrences.minOfOrNull { it.startAt } ?: now,
                        lastSeenAt = occurrences.maxOfOrNull { it.startAt } ?: now,
                        hourSlot = null,
                        dayOfWeek = null,
                        dedupKey = "APP_SEQUENCE|$aPkg|$bPkg"
                    )
                )
            }
        }

        // 5) 알림이 잦은 앱
        notifications.groupBy { it.packageName }.forEach { (pkg, items) ->
            val days = items.map { it.date }.distinct().size
            if (items.size >= MIN_REPETITIONS && days >= MIN_DISTINCT_DAYS) {
                patterns.add(
                    base(
                        type = PatternType.NOTIFICATION_FREQUENCY,
                        packageName = pkg,
                        appLabel = items.first().appLabel,
                        occurrences = items.size,
                        distinctDays = days,
                        windowDays = windowDays,
                        now = now,
                        firstSeenAt = items.minOf { it.postedAt },
                        lastSeenAt = items.maxOf { it.postedAt },
                        hourSlot = null,
                        dayOfWeek = null,
                        dedupKey = "NOTIFICATION_FREQUENCY|$pkg"
                    )
                )
            }
        }

        val sorted = patterns.sortedWith(
            compareByDescending<BehaviorPattern> { it.confidence }.thenByDescending { it.occurrences }
        )
        val reason = if (sorted.isEmpty()) {
            "아직 ${MIN_REPETITIONS}회 이상 반복된 행동이 없습니다"
        } else {
            null
        }
        return PatternDetection(sorted, false, reason)
    }

    /**
     * 신뢰도(0~1).
     *
     * 기본 0.45 + 반복이 기준(5회)보다 많을수록 최대 +0.30 + 기록이 쌓인 날이 많을수록 최대 +0.20.
     * 같은 횟수라면 여러 날에 걸쳐 나타난 패턴을 더 믿습니다. 최대 0.95(100% 단정은 하지 않음).
     */
    fun confidence(occurrences: Int, distinctDays: Int, windowDays: Int): Double {
        val repetitionBonus = min(0.30, max(0, occurrences - MIN_REPETITIONS) * 0.03)
        val span = max(1, min(windowDays, 7))
        val coverageBonus = min(0.20, (distinctDays.toDouble() / span) * 0.20)
        val raw = 0.45 + repetitionBonus + coverageBonus
        val capped = min(0.95, raw)
        return Math.round(capped * 1000.0) / 1000.0
    }

    private fun base(
        type: PatternType,
        packageName: String,
        appLabel: String,
        occurrences: Int,
        distinctDays: Int,
        windowDays: Int,
        now: Long,
        firstSeenAt: Long,
        lastSeenAt: Long,
        hourSlot: Int?,
        dayOfWeek: Int?,
        dedupKey: String,
        secondaryPackage: String? = null,
        secondaryLabel: String? = null
    ) = BehaviorPattern(
        type = type,
        packageName = packageName,
        appLabel = appLabel,
        secondaryPackage = secondaryPackage,
        secondaryLabel = secondaryLabel,
        hourSlot = hourSlot,
        dayOfWeek = dayOfWeek,
        occurrences = occurrences,
        distinctDays = distinctDays,
        confidence = confidence(occurrences, distinctDays, windowDays),
        dedupKey = dedupKey,
        windowDays = windowDays,
        firstSeenAt = firstSeenAt,
        lastSeenAt = lastSeenAt,
        detectedAt = now
    )
}
