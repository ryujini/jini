package com.jinisoft.jini.agent.collect

import com.jinisoft.jini.agent.data.AppUsage

/** UsageStatsManager 가 준 사건 하나(실행/종료). */
data class RawUsageEvent(
    val packageName: String,
    val kind: Kind,
    val at: Long
) {
    enum class Kind { START, STOP }
}

/**
 * 앱 실행 사건들을 "세션"(켜 둔 한 번의 구간)으로 묶습니다.
 *
 * 안드로이드는 앱을 전환하면 이전 앱의 종료 사건을 주지 않을 때가 있어서,
 * 다른 앱이 앞으로 나오는 순간 이전 세션을 닫는 방식으로 계산합니다.
 * 화면이 꺼진 채 남은 세션이 하루를 덮지 않도록 최대 길이도 자릅니다.
 *
 * 안드로이드 API 와 상관없는 순수 함수라 단위 테스트로 그대로 검증합니다.
 */
object UsageSessionBuilder {

    /** 한 번의 세션으로 인정하는 최대 길이(3시간). */
    const val MAX_SESSION_MS: Long = 3L * 60 * 60 * 1000

    /** 사용자 기록으로 남기지 않는 패키지(우리 앱·시스템 화면). */
    val IGNORED_PACKAGES = setOf(
        "android",
        "com.android.systemui"
    )

    fun build(
        events: List<RawUsageEvent>,
        endOfWindow: Long,
        ownPackage: String,
        labelOf: (String) -> String,
        ignored: Set<String> = IGNORED_PACKAGES
    ): List<AppUsage> {
        if (events.isEmpty()) return emptyList()
        val sorted = events.sortedBy { it.at }
        val sessions = ArrayList<AppUsage>()
        var openPackage: String? = null
        var openAt: Long = 0

        fun close(at: Long) {
            val pkg = openPackage ?: return
            if (pkg == ownPackage || pkg in ignored) {
                openPackage = null
                return
            }
            val end = at.coerceAtMost(openAt + MAX_SESSION_MS)
            val duration = end - openAt
            if (duration >= 1_000L) {
                sessions.add(
                    AppUsage(
                        packageName = pkg,
                        appLabel = labelOf(pkg),
                        date = AgentTime.dateKey(openAt),
                        startAt = openAt,
                        endAt = end,
                        durationMs = duration,
                        hourSlot = AgentTime.hourSlot(AgentTime.hourOf(openAt)),
                        dayOfWeek = AgentTime.dayOfWeek(openAt)
                    )
                )
            }
            openPackage = null
        }

        for (event in sorted) {
            when (event.kind) {
                RawUsageEvent.Kind.START -> {
                    if (openPackage != null && openPackage != event.packageName) close(event.at)
                    if (openPackage == null) {
                        openPackage = event.packageName
                        openAt = event.at
                    }
                }

                RawUsageEvent.Kind.STOP -> {
                    if (openPackage == event.packageName) close(event.at)
                }
            }
        }
        close(endOfWindow)
        return sessions
    }

    /** 같은 앱·같은 시작 시각의 세션이 두 번 기록되지 않게 걸러 냅니다(수집 창이 겹칠 때). */
    fun dropDuplicates(existingKeys: Set<String>, sessions: List<AppUsage>): List<AppUsage> =
        sessions.filter { "${it.packageName}@${it.startAt}" !in existingKeys }
}
