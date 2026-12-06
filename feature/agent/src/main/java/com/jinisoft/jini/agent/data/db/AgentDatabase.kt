package com.jinisoft.jini.agent.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.jinisoft.jini.agent.data.db.dao.AppUsageDao
import com.jinisoft.jini.agent.data.db.dao.BehaviorPatternDao
import com.jinisoft.jini.agent.data.db.dao.DailyReportDao
import com.jinisoft.jini.agent.data.db.dao.NotificationLogDao
import com.jinisoft.jini.agent.data.db.dao.RecommendationDao
import com.jinisoft.jini.agent.data.db.dao.UserSettingsDao
import com.jinisoft.jini.agent.data.db.entity.AppUsageEntity
import com.jinisoft.jini.agent.data.db.entity.BehaviorPatternEntity
import com.jinisoft.jini.agent.data.db.entity.DailyReportEntity
import com.jinisoft.jini.agent.data.db.entity.NotificationLogEntity
import com.jinisoft.jini.agent.data.db.entity.RecommendationEntity
import com.jinisoft.jini.agent.data.db.entity.UserSettingsEntity

/**
 * 지니 에이전트의 로컬 DB(Room SQLite).
 *
 * 표 6개: APP_USAGE · NOTIFICATION_LOG · BEHAVIOR_PATTERN · RECOMMENDATION ·
 * DAILY_REPORT · USER_SETTINGS.
 *
 * 이 파일은 기기 안 `databases/jini_agent.db` 에만 생기고, 어디로도 올리지 않습니다.
 * 스키마를 바꾸면 version 을 올립니다(지금은 v1).
 */
@Database(
    entities = [
        AppUsageEntity::class,
        NotificationLogEntity::class,
        BehaviorPatternEntity::class,
        RecommendationEntity::class,
        DailyReportEntity::class,
        UserSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AgentDatabase : RoomDatabase() {

    abstract fun appUsageDao(): AppUsageDao
    abstract fun notificationLogDao(): NotificationLogDao
    abstract fun behaviorPatternDao(): BehaviorPatternDao
    abstract fun recommendationDao(): RecommendationDao
    abstract fun dailyReportDao(): DailyReportDao
    abstract fun userSettingsDao(): UserSettingsDao

    companion object {
        const val NAME = "jini_agent.db"
    }
}
