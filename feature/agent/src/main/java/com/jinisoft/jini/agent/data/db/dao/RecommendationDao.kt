package com.jinisoft.jini.agent.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.jinisoft.jini.agent.data.db.entity.RecommendationEntity
import kotlinx.coroutines.flow.Flow

/** RECOMMENDATION 조회·기록. */
@Dao
interface RecommendationDao {

    @Insert
    suspend fun insert(item: RecommendationEntity): Long

    @Query("SELECT * FROM RECOMMENDATION ORDER BY createdAt DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<RecommendationEntity>>

    @Query("SELECT * FROM RECOMMENDATION WHERE createdAt >= :since ORDER BY createdAt DESC")
    suspend fun since(since: Long): List<RecommendationEntity>

    @Query("SELECT * FROM RECOMMENDATION WHERE dedupKey = :dedupKey ORDER BY createdAt DESC LIMIT 1")
    suspend fun latestForKey(dedupKey: String): RecommendationEntity?

    @Query("SELECT COUNT(*) FROM RECOMMENDATION WHERE createdAt >= :since")
    suspend fun countSince(since: Long): Int

    @Query("UPDATE RECOMMENDATION SET shownAt = :at WHERE id = :id")
    suspend fun markShown(id: Long, at: Long): Int

    @Query("UPDATE RECOMMENDATION SET actedAt = :at WHERE id = :id")
    suspend fun markActed(id: Long, at: Long): Int

    @Query("UPDATE RECOMMENDATION SET dismissed = 1 WHERE id = :id")
    suspend fun markDismissed(id: Long): Int

    @Query("DELETE FROM RECOMMENDATION WHERE createdAt < :cutoff")
    suspend fun deleteBefore(cutoff: Long): Int

    @Query("DELETE FROM RECOMMENDATION")
    suspend fun deleteAll(): Int
}
