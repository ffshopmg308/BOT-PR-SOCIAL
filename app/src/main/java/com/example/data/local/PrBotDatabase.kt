package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TaskHistoryEntity::class,
        ProfileVerificationEntity::class,
        BotLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PrBotDatabase : RoomDatabase() {
    abstract fun taskHistoryDao(): TaskHistoryDao
    abstract fun profileVerificationDao(): ProfileVerificationDao
    abstract fun botLogDao(): BotLogDao

    companion object {
        @Volatile
        private var instance: PrBotDatabase? = null

        fun getInstance(context: Context): PrBotDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PrBotDatabase::class.java,
                    "prbot_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { instance = it }
            }
        }
    }
}
