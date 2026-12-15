package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "task_history")
data class TaskHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val taskId: String,
    val targetHandle: String,
    val destinationUrl: String,
    val destinationType: String,
    val rewardText: String,
    val outcome: String,
    val stateReached: String,
    val reason: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "profile_verifications")
data class ProfileVerificationEntity(
    @PrimaryKey val normalizedKey: String,
    val targetHandle: String,
    val normalizedUrl: String,
    val status: String,
    val verifiedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "bot_logs")
data class BotLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val level: String,
    val stateName: String,
    val source: String,
    val message: String,
    val confidence: Float = 0f,
    val timestampMs: Long = System.currentTimeMillis()
)
