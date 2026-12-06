package com.jinisoft.jini.agent.data

import android.content.Context
import androidx.room.Room
import com.jinisoft.jini.agent.data.db.AgentDatabase
import com.jinisoft.jini.agent.data.db.dao.AppUsageDao
import com.jinisoft.jini.agent.data.db.dao.BehaviorPatternDao
import com.jinisoft.jini.agent.data.db.dao.DailyReportDao
import com.jinisoft.jini.agent.data.db.dao.NotificationLogDao
import com.jinisoft.jini.agent.data.db.dao.RecommendationDao
import com.jinisoft.jini.agent.data.db.dao.UserSettingsDao
import com.jinisoft.jini.agent.data.db.entity.AppUsageEntity
import com.jinisoft.jini.agent.data.db.entity.BehaviorPatternEntity
import com.jinisoft.jini.agent.data.db.entity.DailyReportEntity
import com.jinisoft.jini.agent.data.db.entity.NotificationLogEntity
import com.jinisoft.jini.agent.data.db.entity.RecommendationEntity
import com.jinisoft.jini.agent.data.db.entity.UserSettingsEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 지니 에이전트가 쓰는 저장소의 약속.
 *
 * 화면·서비스·분석 엔진은 모두 이 인터페이스만 봅니다. 그래서 단위 테스트에서는
 * 가짜 저장소(메모리)로 바꿔 끼울 수 있고, 실제 앱에서는 [RoomAgentRepository] 가
 * 기기 안 Room DB 에 붙습니다.
 */
interface AgentRepository {

    // ── 앱 사용 ─────────────────────────────────────────────
    suspend fun addUsage(items: List<AppUsage>)
    suspend fun usageBetween(from: Long, to: Long): List<AppUsage>
    fun recentUsage(limit: Int): Flow<List<AppUsage>>
    suspend fun recentUsageOnce(limit: Int): List<AppUsage>
    suspend fun usageCount(): Int
    suspend fun latestUsageAt(): Long?
    suspend fun distinctUsageDays(from: Long): Int
    suspend fun deleteUsage(id: Long): Boolean

    // ── 알림 ────────────────────────────────────────────────
    suspend fun addNotifications(items: List<NotificationLog>)
    suspend fun notificationsBetween(from: Long, to: Long): List<NotificationLog>
    fun recentNotifications(limit: Int): Flow<List<NotificationLog>>
    suspend fun notificationCount(from: Long, to: Long): Int
    suspend fun deleteNotification(id: Long): Boolean

    // ── 패턴 ────────────────────────────────────────────────
    /** 같은 dedupKey 는 새로 넣지 않고 횟수·신뢰도·마지막 발견 시각만 갱신합니다. */
    suspend fun savePatterns(items: List<BehaviorPattern>): List<BehaviorPattern>
    fun patterns(): Flow<List<BehaviorPattern>>
    suspend fun patternsOnce(): List<BehaviorPattern>
    suspend fun newPatternsSince(since: Long): Int

    // ── 추천 ────────────────────────────────────────────────
    /** 같은 dedupKey 가 최근 [RecommendationPolicy.cooldownMs] 안에 있으면 건너뜁니다. */
    suspend fun addRecommendations(items: List<Recommendation>, now: Long): List<Recommendation>
    fun recentRecommendations(limit: Int): Flow<List<Recommendation>>
    suspend fun recommendationsSince(since: Long): List<Recommendation>
    suspend fun markRecommendationShown(id: Long, at: Long)
    suspend fun markRecommendationActed(id: Long, at: Long)
    suspend fun dismissRecommendation(id: Long)

    // ── 보고서 ──────────────────────────────────────────────
    suspend fun saveReport(report: DailyReport): DailyReport
    fun recentReports(limit: Int): Flow<List<DailyReport>>
    suspend fun reportOf(date: String, kind: ReportKind): DailyReport?
    suspend fun latestReport(kind: ReportKind): DailyReport?

    // ── 설정 ────────────────────────────────────────────────
    suspend fun settings(): AgentSettings
    fun settingsFlow(): Flow<AgentSettings>
    suspend fun saveSettings(settings: AgentSettings)

    // ── 삭제·정리 ───────────────────────────────────────────
    /** 사용자가 고른 보관 기간보다 오래된 기록을 지웁니다. 설정은 남깁니다. */
    suspend fun purgeOlderThan(cutoff: Long): Int

    /** 전체 데이터 초기화. 기록은 모두 지우고 설정은 기본값으로 되돌립니다. */
    suspend fun clearAllData()
}

/** 추천 중복 방지 규칙(저장소·엔진이 함께 봅니다). */
object RecommendationPolicy {
    /** 같은 추천을 이 기간 안에 다시 만들지 않습니다. */
    const val cooldownMs: Long = 3L * 24 * 60 * 60 * 1000
}

/**
 * Room DB 에 붙은 저장소.
 *
 * DAO 만 받아 쓰기 때문에 단위 테스트에서는 DAO 를 가짜로 바꿔 끼울 수 있습니다.
 */
class RoomAgentRepository(
    private val usageDao: AppUsageDao,
    private val notificationDao: NotificationLogDao,
    private val patternDao: BehaviorPatternDao,
    private val recommendationDao: RecommendationDao,
    private val reportDao: DailyReportDao,
    private val settingsDao: UserSettingsDao,
    private val clock: () -> Long = System::currentTimeMillis
) : AgentRepository {

    override suspend fun addUsage(items: List<AppUsage>) {
        if (items.isEmpty()) return
        usageDao.insertAll(items.map { it.toEntity(clock()) })
    }

    override suspend fun usageBetween(from: Long, to: Long): List<AppUsage> =
        usageDao.between(from, to).map { it.toModel() }

    override fun recentUsage(limit: Int): Flow<List<AppUsage>> =
        usageDao.recent(limit).map { list -> list.map { it.toModel() } }

    override suspend fun recentUsageOnce(limit: Int): List<AppUsage> =
        usageDao.recentOnce(limit).map { it.toModel() }

    override suspend fun usageCount(): Int = usageDao.count()

    override suspend fun latestUsageAt(): Long? = usageDao.latestStartAt()

    override suspend fun distinctUsageDays(from: Long): Int = usageDao.distinctDays(from).size

    override suspend fun deleteUsage(id: Long): Boolean = usageDao.deleteById(id) > 0

    override suspend fun addNotifications(items: List<NotificationLog>) {
        if (items.isEmpty()) return
        notificationDao.insertAll(items.map { it.toEntity(clock()) })
    }

    override suspend fun notificationsBetween(from: Long, to: Long): List<NotificationLog> =
        notificationDao.between(from, to).map { it.toModel() }

    override fun recentNotifications(limit: Int): Flow<List<NotificationLog>> =
        notificationDao.recent(limit).map { list -> list.map { it.toModel() } }

    override suspend fun notificationCount(from: Long, to: Long): Int =
        notificationDao.countBetween(from, to)

    override suspend fun deleteNotification(id: Long): Boolean =
        notificationDao.deleteById(id) > 0

    override suspend fun savePatterns(items: List<BehaviorPattern>): List<BehaviorPattern> {
        val stored = ArrayList<BehaviorPattern>(items.size)
        for (item in items) {
            val existing = patternDao.findByKey(item.dedupKey)
            if (existing == null) {
                val id = patternDao.insert(item.toEntity())
                stored.add(item.copy(id = if (id > 0) id else 0))
            } else {
                // 이미 아는 패턴: 횟수와 신뢰도만 앞으로 나아가게 갱신합니다(중복 행 방지).
                val merged = existing.toModel().copy(
                    occurrences = maxOf(existing.occurrences, item.occurrences),
                    distinctDays = maxOf(existing.distinctDays, item.distinctDays),
                    confidence = maxOf(existing.confidence, item.confidence),
                    lastSeenAt = maxOf(existing.lastSeenAt, item.lastSeenAt),
                    detectedAt = maxOf(existing.detectedAt, item.detectedAt)
                )
                patternDao.update(merged.toEntity())
                stored.add(merged)
            }
        }
        return stored
    }

    override fun patterns(): Flow<List<BehaviorPattern>> =
        patternDao.all().map { list -> list.map { it.toModel() } }

    override suspend fun patternsOnce(): List<BehaviorPattern> =
        patternDao.allOnce().map { it.toModel() }

    override suspend fun newPatternsSince(since: Long): Int = patternDao.countDetectedSince(since)

    override suspend fun addRecommendations(
        items: List<Recommendation>,
        now: Long
    ): List<Recommendation> {
        val stored = ArrayList<Recommendation>(items.size)
        for (item in items) {
            val recent = recommendationDao.latestForKey(item.dedupKey)
            if (recent != null && now - recent.createdAt < RecommendationPolicy.cooldownMs) {
                // 같은 추천을 3일 안에 또 만들지 않습니다.
                continue
            }
            val id = recommendationDao.insert(item.copy(createdAt = now).toEntity())
            stored.add(item.copy(id = id, createdAt = now))
        }
        return stored
    }

    override fun recentRecommendations(limit: Int): Flow<List<Recommendation>> =
        recommendationDao.recent(limit).map { list -> list.map { it.toModel() } }

    override suspend fun recommendationsSince(since: Long): List<Recommendation> =
        recommendationDao.since(since).map { it.toModel() }

    override suspend fun markRecommendationShown(id: Long, at: Long) {
        recommendationDao.markShown(id, at)
    }

    override suspend fun markRecommendationActed(id: Long, at: Long) {
        recommendationDao.markActed(id, at)
    }

    override suspend fun dismissRecommendation(id: Long) {
        recommendationDao.markDismissed(id)
    }

    override suspend fun saveReport(report: DailyReport): DailyReport {
        val existing = reportDao.find(report.date, report.kind.name)
        val id = reportDao.upsert(report.copy(id = existing?.id ?: 0).toEntity())
        return report.copy(id = if (id > 0) id else (existing?.id ?: 0))
    }

    override fun recentReports(limit: Int): Flow<List<DailyReport>> =
        reportDao.recent(limit).map { list -> list.map { it.toModel() } }

    override suspend fun reportOf(date: String, kind: ReportKind): DailyReport? =
        reportDao.find(date, kind.name)?.toModel()

    override suspend fun latestReport(kind: ReportKind): DailyReport? =
        reportDao.latestOfKind(kind.name)?.toModel()

    override suspend fun settings(): AgentSettings {
        val stored = settingsDao.get() ?: return persistDefaults()
        return stored.toModel()
    }

    override fun settingsFlow(): Flow<AgentSettings> =
        settingsDao.flow().map { it?.toModel() ?: AgentSettings() }

    override suspend fun saveSettings(settings: AgentSettings) {
        settingsDao.put(settings.toEntity(clock()))
    }

    override suspend fun purgeOlderThan(cutoff: Long): Int {
        val removed = usageDao.deleteBefore(cutoff) +
            notificationDao.deleteBefore(cutoff) +
            recommendationDao.deleteBefore(cutoff) +
            reportDao.deleteBefore(cutoff)
        return removed
    }

    override suspend fun clearAllData() {
        usageDao.deleteAll()
        notificationDao.deleteAll()
        patternDao.deleteAll()
        recommendationDao.deleteAll()
        reportDao.deleteAll()
        // 설정은 기본값으로 되돌리되, '동의'는 지워 다시 켤 때 확인을 받게 합니다.
        settingsDao.put(AgentSettings().toEntity(clock()))
    }

    private suspend fun persistDefaults(): AgentSettings {
        val defaults = AgentSettings()
        settingsDao.put(defaults.toEntity(clock()))
        return defaults
    }
}

// ── 변환(모델 ↔ 표) ─────────────────────────────────────────

internal fun AppUsage.toEntity(createdAt: Long) = AppUsageEntity(
    id = id,
    packageName = packageName,
    appLabel = appLabel,
    date = date,
    startAt = startAt,
    endAt = endAt,
    durationMs = durationMs,
    hourSlot = hourSlot,
    dayOfWeek = dayOfWeek,
    createdAt = createdAt
)

internal fun AppUsageEntity.toModel() = AppUsage(
    id = id,
    packageName = packageName,
    appLabel = appLabel,
    date = date,
    startAt = startAt,
    endAt = endAt,
    durationMs = durationMs,
    hourSlot = hourSlot,
    dayOfWeek = dayOfWeek
)

internal fun NotificationLog.toEntity(createdAt: Long) = NotificationLogEntity(
    id = id,
    packageName = packageName,
    appLabel = appLabel,
    postedAt = postedAt,
    date = date,
    hourSlot = hourSlot,
    dayOfWeek = dayOfWeek,
    category = category,
    senderName = senderName,
    title = title,
    body = body,
    sensitive = sensitive,
    createdAt = if (createdAt == 0L) this.createdAt else createdAt
)

internal fun NotificationLogEntity.toModel() = NotificationLog(
    id = id,
    packageName = packageName,
    appLabel = appLabel,
    postedAt = postedAt,
    date = date,
    hourSlot = hourSlot,
    dayOfWeek = dayOfWeek,
    category = category,
    senderName = senderName,
    title = title,
    body = body,
    sensitive = sensitive,
    createdAt = createdAt
)

internal fun BehaviorPattern.toEntity() = BehaviorPatternEntity(
    id = id,
    type = type.name,
    packageName = packageName,
    appLabel = appLabel,
    secondaryPackage = secondaryPackage,
    secondaryLabel = secondaryLabel,
    hourSlot = hourSlot,
    dayOfWeek = dayOfWeek,
    occurrences = occurrences,
    distinctDays = distinctDays,
    confidence = confidence,
    dedupKey = dedupKey,
    windowDays = windowDays,
    firstSeenAt = firstSeenAt,
    lastSeenAt = lastSeenAt,
    detectedAt = detectedAt
)

internal fun BehaviorPatternEntity.toModel() = BehaviorPattern(
    id = id,
    type = PatternType.from(type),
    packageName = packageName,
    appLabel = appLabel,
    secondaryPackage = secondaryPackage,
    secondaryLabel = secondaryLabel,
    hourSlot = hourSlot,
    dayOfWeek = dayOfWeek,
    occurrences = occurrences,
    distinctDays = distinctDays,
    confidence = confidence,
    dedupKey = dedupKey,
    windowDays = windowDays,
    firstSeenAt = firstSeenAt,
    lastSeenAt = lastSeenAt,
    detectedAt = detectedAt
)

internal fun Recommendation.toEntity() = RecommendationEntity(
    id = id,
    type = type.name,
    title = title,
    body = body,
    packageName = packageName,
    dedupKey = dedupKey,
    confidence = confidence,
    dueHour = dueHour,
    createdAt = createdAt,
    shownAt = shownAt,
    actedAt = actedAt,
    dismissed = dismissed
)

internal fun RecommendationEntity.toModel() = Recommendation(
    id = id,
    type = RecommendationType.from(type),
    title = title,
    body = body,
    packageName = packageName,
    dedupKey = dedupKey,
    confidence = confidence,
    dueHour = dueHour,
    createdAt = createdAt,
    shownAt = shownAt,
    actedAt = actedAt,
    dismissed = dismissed
)

internal fun DailyReport.toEntity() = DailyReportEntity(
    id = id,
    date = date,
    kind = kind.name,
    generatedAt = generatedAt,
    title = title,
    summary = summary,
    topAppsCsv = topAppsCsv,
    newPatternCount = newPatternCount,
    recommendationCount = recommendationCount
)

internal fun DailyReportEntity.toModel() = DailyReport(
    id = id,
    date = date,
    kind = ReportKind.from(kind),
    generatedAt = generatedAt,
    title = title,
    summary = summary,
    topAppsCsv = topAppsCsv,
    newPatternCount = newPatternCount,
    recommendationCount = recommendationCount
)

internal fun AgentSettings.toEntity(updatedAt: Long) = UserSettingsEntity(
    id = 1,
    collectionEnabled = collectionEnabled,
    notificationCollectionEnabled = notificationCollectionEnabled,
    includeNotificationText = includeNotificationText,
    recommendationEnabled = recommendationEnabled,
    recommendationMinConfidence = recommendationMinConfidence,
    morningBriefingEnabled = morningBriefingEnabled,
    eveningReportEnabled = eveningReportEnabled,
    morningHour = morningHour,
    morningMinute = morningMinute,
    eveningHour = eveningHour,
    eveningMinute = eveningMinute,
    retentionDays = retentionDays,
    sensitivePackagesCsv = sensitivePackagesCsv,
    weatherLatitude = weatherLatitude,
    weatherLongitude = weatherLongitude,
    useContacts = useContacts,
    useLocation = useLocation,
    consentAgreedAt = consentAgreedAt,
    updatedAt = updatedAt
)

internal fun UserSettingsEntity.toModel() = AgentSettings(
    collectionEnabled = collectionEnabled,
    notificationCollectionEnabled = notificationCollectionEnabled,
    includeNotificationText = includeNotificationText,
    recommendationEnabled = recommendationEnabled,
    recommendationMinConfidence = recommendationMinConfidence,
    morningBriefingEnabled = morningBriefingEnabled,
    eveningReportEnabled = eveningReportEnabled,
    morningHour = morningHour,
    morningMinute = morningMinute,
    eveningHour = eveningHour,
    eveningMinute = eveningMinute,
    retentionDays = retentionDays,
    sensitivePackagesCsv = sensitivePackagesCsv,
    weatherLatitude = weatherLatitude,
    weatherLongitude = weatherLongitude,
    useContacts = useContacts,
    useLocation = useLocation,
    consentAgreedAt = consentAgreedAt
)

/**
 * 앱 전체가 함께 쓰는 DB·저장소 한 벌.
 *
 * 서비스(알림 리스너·포그라운드)와 화면이 같은 인스턴스를 봐야 기록이 엇갈리지 않습니다.
 */
object AgentStore {

    @Volatile
    private var database: AgentDatabase? = null

    @Volatile
    private var repository: AgentRepository? = null

    fun repository(context: Context): AgentRepository {
        repository?.let { return it }
        return synchronized(this) {
            repository ?: build(context.applicationContext).also { repository = it }
        }
    }

    private fun build(context: Context): AgentRepository {
        val db = database ?: Room.databaseBuilder(context, AgentDatabase::class.java, AgentDatabase.NAME)
            .fallbackToDestructiveMigration()
            .build()
            .also { database = it }
        return RoomAgentRepository(
            usageDao = db.appUsageDao(),
            notificationDao = db.notificationLogDao(),
            patternDao = db.behaviorPatternDao(),
            recommendationDao = db.recommendationDao(),
            reportDao = db.dailyReportDao(),
            settingsDao = db.userSettingsDao()
        )
    }
}
