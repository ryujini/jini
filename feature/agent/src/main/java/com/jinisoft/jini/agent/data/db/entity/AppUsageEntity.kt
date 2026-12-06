package com.jinisoft.jini.agent.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * APP_USAGE — 앱 사용 세션 한 건.
 *
 * UsageStatsManager 의 실행/전환/종료 사건을 세션으로 묶어 저장합니다.
 * 화면 시간·실행 횟수·시간대·요일을 모두 여기서 나눠 셉니다.
 */
@Entity(
    tableName = "APP_USAGE",
    indices = [
        Index(value = ["startAt"]),
        Index(value = ["packageName", "startAt"]),
        Index(value = ["date"])
    ]
)
data class AppUsageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    val date: String,
    val startAt: Long,
    val endAt: Long,
    val durationMs: Long,
    val hourSlot: Int,
    val dayOfWeek: Int,
    val createdAt: Long
)
