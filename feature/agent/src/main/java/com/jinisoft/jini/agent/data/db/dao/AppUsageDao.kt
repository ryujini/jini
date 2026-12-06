package com.jinisoft.jini.agent.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.jinisoft.jini.agent.data.db.entity.AppUsageEntity
import kotlinx.coroutines.flow.Flow

/** APP_USAGE 조회·기록. */
@Dao
interface AppUsageDao {

    @Insert
    suspend fun insertAll(items: List<AppUsageEntity>): List<Long>

    @Query("SELECT * FROM APP_USAGE WHERE startAt >= :from AND startAt < :to ORDER BY startAt ASC")
    suspend fun between(from: Long, to: Long): List<AppUsageEntity>

    @Query("SELECT * FROM APP_USAGE WHERE startAt >= :from AND startAt < :to ORDER BY startAt ASC")
    fun betweenFlow(from: Long, to: Long): Flow<List<AppUsageEntity>>

    @Query("SELECT * FROM APP_USAGE ORDER BY startAt DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<AppUsageEntity>>

    @Query("SELECT * FROM APP_USAGE ORDER BY startAt DESC LIMIT :limit")
    suspend fun recentOnce(limit: Int): List<AppUsageEntity>

    @Query("SELECT COUNT(*) FROM APP_USAGE")
    suspend fun count(): Int

    @Query("SELECT MAX(startAt) FROM APP_USAGE")
    suspend fun latestStartAt(): Long?

    @Query("SELECT DISTINCT date FROM APP_USAGE WHERE startAt >= :from")
    suspend fun distinctDays(from: Long): List<String>

    @Query("DELETE FROM APP_USAGE WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM APP_USAGE WHERE startAt < :cutoff")
    suspend fun deleteBefore(cutoff: Long): Int

    @Query("DELETE FROM APP_USAGE")
    suspend fun deleteAll(): Int
}
