package com.jinisoft.jini.agent.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.jinisoft.jini.agent.data.db.entity.DailyReportEntity
import kotlinx.coroutines.flow.Flow

/** DAILY_REPORT 조회·기록. */
@Dao
interface DailyReportDao {

    /** 같은 날 같은 종류는 덮어씁니다. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: DailyReportEntity): Long

    @Query("SELECT * FROM DAILY_REPORT WHERE date = :date AND kind = :kind LIMIT 1")
    suspend fun find(date: String, kind: String): DailyReportEntity?

    @Query("SELECT * FROM DAILY_REPORT ORDER BY generatedAt DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<DailyReportEntity>>

    @Query("SELECT * FROM DAILY_REPORT WHERE kind = :kind ORDER BY generatedAt DESC LIMIT 1")
    suspend fun latestOfKind(kind: String): DailyReportEntity?

    @Query("DELETE FROM DAILY_REPORT WHERE generatedAt < :cutoff")
    suspend fun deleteBefore(cutoff: Long): Int

    @Query("DELETE FROM DAILY_REPORT")
    suspend fun deleteAll(): Int
}
