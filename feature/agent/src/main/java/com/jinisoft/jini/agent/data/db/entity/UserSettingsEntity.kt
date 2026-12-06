package com.jinisoft.jini.agent.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * USER_SETTINGS — 설정 한 줄(id=1).
 *
 * 수집 동의·알림 본문 수집·추천·브리핑 시간·보관 기간·민감 앱 목록을 담습니다.
 * 이 표만은 '전체 초기화' 뒤에도 남겨, 사용자가 고른 보관 기간·민감 앱을 지우지 않습니다.
 */
@Entity(tableName = "USER_SETTINGS")
data class UserSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val collectionEnabled: Boolean,
    val notificationCollectionEnabled: Boolean,
    val includeNotificationText: Boolean,
    val recommendationEnabled: Boolean,
    val recommendationMinConfidence: Double,
    val morningBriefingEnabled: Boolean,
    val eveningReportEnabled: Boolean,
    val morningHour: Int,
    val morningMinute: Int,
    val eveningHour: Int,
    val eveningMinute: Int,
    val retentionDays: Int,
    val sensitivePackagesCsv: String,
    val weatherLatitude: Double,
    val weatherLongitude: Double,
    val useContacts: Boolean,
    val useLocation: Boolean,
    val consentAgreedAt: Long?,
    val updatedAt: Long
)
