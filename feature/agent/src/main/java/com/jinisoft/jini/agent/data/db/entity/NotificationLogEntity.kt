package com.jinisoft.jini.agent.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * NOTIFICATION_LOG — 알림 한 건.
 *
 * 사용자가 "알림 본문 저장"을 켜지 않으면 title/body 는 null 로 남습니다(최소 수집).
 * 민감 앱 필터에 걸린 알림은 행 자체를 만들지 않습니다.
 */
@Entity(
    tableName = "NOTIFICATION_LOG",
    indices = [
        Index(value = ["postedAt"]),
        Index(value = ["packageName", "postedAt"])
    ]
)
data class NotificationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    val postedAt: Long,
    val date: String,
    val hourSlot: Int,
    val dayOfWeek: Int,
    val category: String?,
    val senderName: String?,
    val title: String?,
    val body: String?,
    val sensitive: Boolean,
    val createdAt: Long
)
