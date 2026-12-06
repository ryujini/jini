package com.jinisoft.jini.agent.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * DAILY_REPORT — 아침 브리핑(MORNING)/저녁 보고서(EVENING) 한 건.
 *
 * 같은 날 같은 종류는 하나만 남깁니다(다시 만들면 덮어씀).
 */
@Entity(
    tableName = "DAILY_REPORT",
    indices = [
        Index(value = ["date", "kind"], unique = true),
        Index(value = ["generatedAt"])
    ]
)
data class DailyReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val kind: String,
    val generatedAt: Long,
    val title: String,
    val summary: String,
    val topAppsCsv: String,
    val newPatternCount: Int,
    val recommendationCount: Int
)
