package com.jinisoft.jini.agent.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.jinisoft.jini.agent.data.db.entity.UserSettingsEntity
import kotlinx.coroutines.flow.Flow

/** USER_SETTINGS(한 줄). */
@Dao
interface UserSettingsDao {

    @Query("SELECT * FROM USER_SETTINGS WHERE id = 1 LIMIT 1")
    suspend fun get(): UserSettingsEntity?

    @Query("SELECT * FROM USER_SETTINGS WHERE id = 1 LIMIT 1")
    fun flow(): Flow<UserSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(item: UserSettingsEntity)
}
