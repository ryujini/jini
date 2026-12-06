package com.jinisoft.jini.agent.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.jinisoft.jini.agent.data.db.entity.BehaviorPatternEntity
import kotlinx.coroutines.flow.Flow

/** BEHAVIOR_PATTERN 조회·기록. */
@Dao
interface BehaviorPatternDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(item: BehaviorPatternEntity): Long

    @Update
    suspend fun update(item: BehaviorPatternEntity): Int

    @Query("SELECT * FROM BEHAVIOR_PATTERN WHERE dedupKey = :dedupKey LIMIT 1")
    suspend fun findByKey(dedupKey: String): BehaviorPatternEntity?

    @Query("SELECT * FROM BEHAVIOR_PATTERN ORDER BY confidence DESC, occurrences DESC")
    fun all(): Flow<List<BehaviorPatternEntity>>

    @Query("SELECT * FROM BEHAVIOR_PATTERN ORDER BY confidence DESC, occurrences DESC")
    suspend fun allOnce(): List<BehaviorPatternEntity>

    @Query("SELECT * FROM BEHAVIOR_PATTERN WHERE confidence >= :minConfidence ORDER BY confidence DESC LIMIT :limit")
    suspend fun topByConfidence(minConfidence: Double, limit: Int): List<BehaviorPatternEntity>

    @Query("SELECT COUNT(*) FROM BEHAVIOR_PATTERN WHERE detectedAt >= :since")
    suspend fun countDetectedSince(since: Long): Int

    @Query("DELETE FROM BEHAVIOR_PATTERN")
    suspend fun deleteAll(): Int
}
