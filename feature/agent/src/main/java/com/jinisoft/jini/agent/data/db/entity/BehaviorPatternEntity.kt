package com.jinisoft.jini.agent.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * BEHAVIOR_PATTERN — 분석 엔진이 찾아낸 반복 패턴.
 *
 * dedupKey 는 "종류|앱|부가키" 로 만든 열쇠이고 unique 입니다.
 * 같은 패턴을 다시 찾으면 새 행을 만들지 않고 횟수·신뢰도만 갱신합니다(중복 방지).
 */
@Entity(
    tableName = "BEHAVIOR_PATTERN",
    indices = [
        Index(value = ["dedupKey"], unique = true),
        Index(value = ["type", "confidence"]),
        Index(value = ["lastSeenAt"])
    ]
)
data class BehaviorPatternEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val packageName: String,
    val appLabel: String,
    val secondaryPackage: String?,
    val secondaryLabel: String?,
    val hourSlot: Int?,
    val dayOfWeek: Int?,
    val occurrences: Int,
    val distinctDays: Int,
    val confidence: Double,
    val dedupKey: String,
    val windowDays: Int,
    val firstSeenAt: Long,
    val lastSeenAt: Long,
    val detectedAt: Long
)
