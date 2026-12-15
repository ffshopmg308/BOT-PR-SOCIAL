package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskHistoryDao {
    @Query("SELECT * FROM task_history ORDER BY timestampMs DESC LIMIT 200")
    fun observeRecentTasks(): Flow<List<TaskHistoryEntity>>

    @Query("SELECT COUNT(*) FROM task_history WHERE outcome = 'CONFIRMED'")
    fun observeConfirmedCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskHistoryEntity)

    @Query("DELETE FROM task_history")
    suspend fun clearAll()
}

@Dao
interface ProfileVerificationDao {
    @Query("SELECT * FROM profile_verifications ORDER BY verifiedAtMs DESC")
    fun observeAll(): Flow<List<ProfileVerificationEntity>>

    @Query("SELECT normalizedUrl FROM profile_verifications WHERE status = 'CONFIRMED'")
    suspend fun getConfirmedUrls(): List<String>

    @Query("SELECT targetHandle FROM profile_verifications WHERE status = 'CONFIRMED'")
    suspend fun getConfirmedHandles(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ProfileVerificationEntity)

    @Query("DELETE FROM profile_verifications")
    suspend fun clearAll()
}

@Dao
interface BotLogDao {
    @Query("SELECT * FROM bot_logs ORDER BY timestampMs DESC LIMIT 250")
    fun observeLogs(): Flow<List<BotLogEntity>>

    @Query("SELECT * FROM bot_logs ORDER BY timestampMs DESC LIMIT 250")
    suspend fun getLogsSnapshot(): List<BotLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: BotLogEntity)

    @Query("DELETE FROM bot_logs")
    suspend fun clearAll()
}
