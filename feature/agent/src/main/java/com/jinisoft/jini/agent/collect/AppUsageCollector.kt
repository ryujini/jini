package com.jinisoft.jini.agent.collect

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import com.jinisoft.jini.agent.data.AppUsage

/** 패키지 이름을 사람이 읽는 앱 이름으로 바꿔 주고, 한 번 본 것은 기억합니다. */
class AppLabelResolver(private val context: Context) {

    private val cache = HashMap<String, String>()

    fun labelOf(packageName: String): String {
        cache[packageName]?.let { return it }
        val label = try {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(info).toString()
        } catch (t: Throwable) {
            packageName.substringAfterLast('.')
        }.ifBlank { packageName }
        cache[packageName] = label
        return label
    }
}

/**
 * UsageStatsManager 로 앱 사용 기록을 모읍니다.
 *
 * - [collect] 는 `UsageEvents` 의 실행(RESUMED/MOVE_TO_FOREGROUND)·종료(PAUSED/MOVE_TO_BACKGROUND)
 *   사건을 읽어 [UsageSessionBuilder] 로 세션을 만듭니다.
 * - 사용 권한(Usage Access)이 없으면 빈 목록을 돌려주고, 호출하는 쪽이 권한 안내를 띄웁니다.
 */
class AppUsageCollector(
    private val context: Context,
    private val labels: AppLabelResolver = AppLabelResolver(context)
) {

    fun collect(from: Long, to: Long): List<AppUsage> {
        val manager = context.getSystemService(UsageStatsManager::class.java) ?: return emptyList()
        val events = ArrayList<RawUsageEvent>()
        try {
            val iterator = manager.queryEvents(from, to)
            val event = UsageEvents.Event()
            while (iterator != null && iterator.hasNextEvent()) {
                if (!iterator.getNextEvent(event)) break
                val kind = when (event.eventType) {
                    UsageEvents.Event.MOVE_TO_FOREGROUND,
                    UsageEvents.Event.ACTIVITY_RESUMED -> RawUsageEvent.Kind.START

                    UsageEvents.Event.MOVE_TO_BACKGROUND,
                    UsageEvents.Event.ACTIVITY_PAUSED -> RawUsageEvent.Kind.STOP

                    else -> null
                } ?: continue
                events.add(RawUsageEvent(event.packageName ?: continue, kind, event.timeStamp))
            }
        } catch (t: Throwable) {
            // 권한이 회수됐거나 제조사 ROM 이 막은 경우: 이번 수집만 건너뜁니다.
            return emptyList()
        }
        return UsageSessionBuilder.build(
            events = events,
            endOfWindow = to,
            ownPackage = context.packageName,
            labelOf = labels::labelOf
        )
    }

    /**
     * 오늘 아직 닫히지 않은 세션의 시작 시각. 상시 알림에서 "지금 쓰는 앱"을 보여 줄 때 씁니다.
     * (UsageStats 의 마지막 사건을 보고 판단합니다.)
     */
    fun currentForegroundSince(now: Long): Pair<String, Long>? {
        val manager = context.getSystemService(UsageStatsManager::class.java) ?: return null
        return try {
            val iterator = manager.queryEvents(now - 6L * 60 * 60 * 1000, now)
            val event = UsageEvents.Event()
            var lastPackage: String? = null
            var lastAt = 0L
            var lastStart = false
            while (iterator != null && iterator.hasNextEvent()) {
                if (!iterator.getNextEvent(event)) break
                val isStart = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                val isStop = event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND ||
                    event.eventType == UsageEvents.Event.ACTIVITY_PAUSED
                if (!isStart && !isStop) continue
                lastPackage = event.packageName
                lastAt = event.timeStamp
                lastStart = isStart
            }
            val pkg = lastPackage
            if (pkg != null && lastStart && pkg != context.packageName) pkg to lastAt else null
        } catch (t: Throwable) {
            null
        }
    }
}
