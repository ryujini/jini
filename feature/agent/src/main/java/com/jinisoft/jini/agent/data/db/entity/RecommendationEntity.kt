package com.jinisoft.jini.agent.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * RECOMMENDATION — 사용자에게 보여 준 추천.
 *
 * dedupKey 로 같은 추천을 3일 안에 다시 만들지 않습니다(중복 추천 방지).
 * 사용자가 확인(actedAt)·닫기(dismissed)를 누른 기록도 여기 남습니다.
 */
@Entity(
    tableName = "RECOMMENDATION",
    indices = [
        Index(value = ["dedupKey"]),
        Index(value = ["createdAt"]),
        Index(value = ["type", "createdAt"])
    ]
)
data class RecommendationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val title: String,
    val body: String,
    val packageName: String?,
    val dedupKey: String,
    val confidence: Double,
    val dueHour: Int?,
    val createdAt: Long,
    val shownAt: Long?,
    val actedAt: Long?,
    val dismissed: Boolean
)
