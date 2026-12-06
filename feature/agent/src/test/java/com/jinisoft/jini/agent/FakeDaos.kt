package com.jinisoft.jini.agent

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * 단위 테스트용 인메모리 DAO.
 *
 * 실제 Room DB 는 안드로이드 기기(또는 Robolectric)가 필요하므로,
 * DAO 인터페이스를 메모리 목록으로 구현해 저장소 로직(중복 방지·병합·정리)을 검사합니다.
 */
class FakeAppUsageDao : AppUsageDao {
    val rows = mutableListOf<AppUsageEntity>()
    private var nextId = 1L
    private val flow = MutableStateFlow(0)

    private fun bump() {
        flow.value = flow.value + 1
    }

    override suspend fun insertAll(items: List<AppUsageEntity>): List<Long> {
        val ids = items.map { row ->
            val id = nextId++
            rows.add(row.copy(id = id))
            id
        }
        bump()
        return ids
    }

    override suspend fun between(from: Long, to: Long): List<AppUsageEntity> =
        rows.filter { it.startAt >= from && it.startAt < to }.sortedBy { it.startAt }

    override fun betweenFlow(from: Long, to: Long): Flow<List<AppUsageEntity>> =
        flow.map { rows.filter { it.startAt >= from && it.startAt < to }.sortedBy { it.startAt } }

    override fun recent(limit: Int): Flow<List<AppUsageEntity>> =
        flow.map { rows.sortedByDescending { it.startAt }.take(limit) }

    override suspend fun recentOnce(limit: Int): List<AppUsageEntity> =
        rows.sortedByDescending { it.startAt }.take(limit)

    override suspend fun count(): Int = rows.size

    override suspend fun latestStartAt(): Long? = rows.maxOfOrNull { it.startAt }

    override suspend fun distinctDays(from: Long): List<String> =
        rows.filter { it.startAt >= from }.map { it.date }.distinct()

    override suspend fun deleteById(id: Long): Int {
        val removed = rows.removeAll { it.id == id }
        if (removed) bump()
        return if (removed) 1 else 0
    }

    override suspend fun deleteBefore(cutoff: Long): Int {
        val before = rows.size
        rows.removeAll { it.startAt < cutoff }
        val removed = before - rows.size
        if (removed > 0) bump()
        return removed
    }

    override suspend fun deleteAll(): Int {
        val size = rows.size
        rows.clear()
        bump()
        return size
    }
}

class FakeNotificationDao : NotificationLogDao {
    val rows = mutableListOf<NotificationLogEntity>()
    private var nextId = 1L
    private val flow = MutableStateFlow(0)

    override suspend fun insertAll(items: List<NotificationLogEntity>): List<Long> {
        val ids = items.map { row ->
            val id = nextId++
            rows.add(row.copy(id = id))
            id
        }
        flow.value += 1
        return ids
    }

    override suspend fun between(from: Long, to: Long): List<NotificationLogEntity> =
        rows.filter { it.postedAt >= from && it.postedAt < to }.sortedBy { it.postedAt }

    override fun recent(limit: Int): Flow<List<NotificationLogEntity>> =
        flow.map { rows.sortedByDescending { it.postedAt }.take(limit) }

    override suspend fun countBetween(from: Long, to: Long): Int =
        rows.count { it.postedAt >= from && it.postedAt < to }

    override suspend fun topPackages(from: Long, to: Long, limit: Int): List<com.jinisoft.jini.agent.data.db.dao.NotificationPackageCount> =
        rows.filter { it.postedAt >= from && it.postedAt < to }
            .groupBy { it.packageName }
            .map { (pkg, list) ->
                com.jinisoft.jini.agent.data.db.dao.NotificationPackageCount(pkg, list.first().appLabel, list.size)
            }
            .sortedByDescending { it.total }
            .take(limit)

    override suspend fun deleteById(id: Long): Int {
        val removed = rows.removeAll { it.id == id }
        if (removed) flow.value += 1
        return if (removed) 1 else 0
    }

    override suspend fun deleteBefore(cutoff: Long): Int {
        val before = rows.size
        rows.removeAll { it.postedAt < cutoff }
        val removed = before - rows.size
        if (removed > 0) flow.value += 1
        return removed
    }

    override suspend fun deleteAll(): Int {
        val size = rows.size
        rows.clear()
        flow.value += 1
        return size
    }
}

class FakeBehaviorPatternDao : BehaviorPatternDao {
    val rows = mutableListOf<BehaviorPatternEntity>()
    private var nextId = 1L

    override suspend fun insert(item: BehaviorPatternEntity): Long {
        if (rows.any { it.dedupKey == item.dedupKey }) return -1
        val id = nextId++
        rows.add(item.copy(id = id))
        return id
    }

    override suspend fun update(item: BehaviorPatternEntity): Int {
        val index = rows.indexOfFirst { it.id == item.id }
        if (index < 0) return 0
        rows[index] = item
        return 1
    }

    override suspend fun findByKey(dedupKey: String): BehaviorPatternEntity? =
        rows.firstOrNull { it.dedupKey == dedupKey }

    override fun all(): Flow<List<BehaviorPatternEntity>> =
        MutableStateFlow(rows.sortedByDescending { it.confidence })

    override suspend fun allOnce(): List<BehaviorPatternEntity> =
        rows.sortedByDescending { it.confidence }

    override suspend fun topByConfidence(minConfidence: Double, limit: Int): List<BehaviorPatternEntity> =
        rows.filter { it.confidence >= minConfidence }.sortedByDescending { it.confidence }.take(limit)

    override suspend fun countDetectedSince(since: Long): Int =
        rows.count { it.detectedAt >= since }

    override suspend fun deleteAll(): Int {
        val size = rows.size
        rows.clear()
        return size
    }
}

class FakeRecommendationDao : RecommendationDao {
    val rows = mutableListOf<RecommendationEntity>()
    private var nextId = 1L
    private val flow = MutableStateFlow(0)

    override suspend fun insert(item: RecommendationEntity): Long {
        val id = nextId++
        rows.add(item.copy(id = id))
        flow.value += 1
        return id
    }

    override fun recent(limit: Int): Flow<List<RecommendationEntity>> =
        flow.map { rows.sortedByDescending { it.createdAt }.take(limit) }

    override suspend fun since(since: Long): List<RecommendationEntity> =
        rows.filter { it.createdAt >= since }.sortedByDescending { it.createdAt }

    override suspend fun latestForKey(dedupKey: String): RecommendationEntity? =
        rows.filter { it.dedupKey == dedupKey }.maxByOrNull { it.createdAt }

    override suspend fun countSince(since: Long): Int = rows.count { it.createdAt >= since }

    override suspend fun markShown(id: Long, at: Long): Int {
        val index = rows.indexOfFirst { it.id == id }
        if (index < 0) return 0
        rows[index] = rows[index].copy(shownAt = at)
        flow.value += 1
        return 1
    }

    override suspend fun markActed(id: Long, at: Long): Int {
        val index = rows.indexOfFirst { it.id == id }
        if (index < 0) return 0
        rows[index] = rows[index].copy(actedAt = at)
        flow.value += 1
        return 1
    }

    override suspend fun markDismissed(id: Long): Int {
        val index = rows.indexOfFirst { it.id == id }
        if (index < 0) return 0
        rows[index] = rows[index].copy(dismissed = true)
        flow.value += 1
        return 1
    }

    override suspend fun deleteBefore(cutoff: Long): Int {
        val before = rows.size
        rows.removeAll { it.createdAt < cutoff }
        val removed = before - rows.size
        if (removed > 0) flow.value += 1
        return removed
    }

    override suspend fun deleteAll(): Int {
        val size = rows.size
        rows.clear()
        flow.value += 1
        return size
    }
}

class FakeDailyReportDao : DailyReportDao {
    val rows = mutableListOf<DailyReportEntity>()
    private var nextId = 1L

    override suspend fun upsert(item: DailyReportEntity): Long {
        val index = rows.indexOfFirst { it.date == item.date && it.kind == item.kind }
        if (index >= 0) {
            rows[index] = item.copy(id = rows[index].id)
            return rows[index].id
        }
        val id = nextId++
        rows.add(item.copy(id = id))
        return id
    }

    override suspend fun find(date: String, kind: String): DailyReportEntity? =
        rows.firstOrNull { it.date == date && it.kind == kind }

    override fun recent(limit: Int): Flow<List<DailyReportEntity>> =
        MutableStateFlow(rows.sortedByDescending { it.generatedAt }.take(limit))

    override suspend fun latestOfKind(kind: String): DailyReportEntity? =
        rows.filter { it.kind == kind }.maxByOrNull { it.generatedAt }

    override suspend fun deleteBefore(cutoff: Long): Int {
        val before = rows.size
        rows.removeAll { it.generatedAt < cutoff }
        return before - rows.size
    }

    override suspend fun deleteAll(): Int {
        val size = rows.size
        rows.clear()
        return size
    }
}

class FakeSettingsDao : UserSettingsDao {
    var row: UserSettingsEntity? = null

    override suspend fun get(): UserSettingsEntity? = row

    override fun flow(): Flow<UserSettingsEntity?> = MutableStateFlow(row)

    override suspend fun put(item: UserSettingsEntity) {
        row = item
    }
}
