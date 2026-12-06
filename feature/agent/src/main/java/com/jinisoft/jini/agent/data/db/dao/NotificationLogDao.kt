package com.jinisoft.jini.agent.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.jinisoft.jini.agent.data.db.entity.NotificationLogEntity
import kotlinx.coroutines.flow.Flow

/** NOTIFICATION_LOG 조회·기록. */
@Dao
interface NotificationLogDao {

    @Insert
    suspend fun insertAll(items: List<NotificationLogEntity>): List<Long>

    @Query("SELECT * FROM NOTIFICATION_LOG WHERE postedAt >= :from AND postedAt < :to ORDER BY postedAt ASC")
    suspend fun between(from: Long, to: Long): List<NotificationLogEntity>

    @Query("SELECT * FROM NOTIFICATION_LOG ORDER BY postedAt DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<NotificationLogEntity>>

    @Query("SELECT COUNT(*) FROM NOTIFICATION_LOG WHERE postedAt >= :from AND postedAt < :to")
    suspend fun countBetween(from: Long, to: Long): Int

    @Query("SELECT packageName, appLabel, COUNT(*) AS total FROM NOTIFICATION_LOG WHERE postedAt >= :from AND postedAt < :to GROUP BY packageName ORDER BY total DESC LIMIT :limit")
    suspend fun topPackages(from: Long, to: Long, limit: Int): List<NotificationPackageCount>

    @Query("DELETE FROM NOTIFICATION_LOG WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM NOTIFICATION_LOG WHERE postedAt < :cutoff")
    suspend fun deleteBefore(cutoff: Long): Int

    @Query("DELETE FROM NOTIFICATION_LOG")
    suspend fun deleteAll(): Int
}

/** 알림 많은 앱 집계 결과. */
data class NotificationPackageCount(
    val packageName: String,
    val appLabel: String,
    val total: Int
)
