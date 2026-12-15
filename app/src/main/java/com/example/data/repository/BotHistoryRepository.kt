package com.example.data.repository

import com.example.data.local.BotLogDao
import com.example.data.local.BotLogEntity
import com.example.data.local.ProfileVerificationDao
import com.example.data.local.ProfileVerificationEntity
import com.example.data.local.TaskHistoryDao
import com.example.data.local.TaskHistoryEntity
import com.example.domain.security.LogSanitizer
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class BotHistoryRepository(
    private val taskDao: TaskHistoryDao,
    private val profileDao: ProfileVerificationDao,
    private val logDao: BotLogDao
) {
    val recentTasks: Flow<List<TaskHistoryEntity>> = taskDao.observeRecentTasks()
    val confirmedTaskTotal: Flow<Int> = taskDao.observeConfirmedCount()
    val verifiedProfiles: Flow<List<ProfileVerificationEntity>> = profileDao.observeAll()
    val recentLogs: Flow<List<BotLogEntity>> = logDao.observeLogs()

    suspend fun recordTask(entry: TaskHistoryEntity) {
        taskDao.insertTask(entry.copy(reason = LogSanitizer.sanitize(entry.reason)))
    }

    suspend fun recordVerifiedProfile(
        handle: String,
        normalizedUrl: String,
        status: String
    ) {
        val cleanHandle = handle.trim().removePrefix("@").lowercase()
        val key = if (cleanHandle.isNotBlank()) cleanHandle else normalizedUrl.lowercase()
        profileDao.upsert(
            ProfileVerificationEntity(
                normalizedKey = key,
                targetHandle = cleanHandle,
                normalizedUrl = normalizedUrl,
                status = status
            )
        )
    }

    suspend fun getConfirmedUrls(): Set<String> = profileDao.getConfirmedUrls().toSet()

    suspend fun getConfirmedHandles(): Set<String> = profileDao.getConfirmedHandles().toSet()

    suspend fun appendLog(
        level: String,
        stateName: String,
        source: String,
        message: String,
        confidence: Float = 0f
    ) {
        logDao.insertLog(
            BotLogEntity(
                level = level,
                stateName = stateName,
                source = source,
                message = LogSanitizer.sanitize(message),
                confidence = confidence
            )
        )
    }

    suspend fun exportLogsAsJson(): String {
        val logs = logDao.getLogsSnapshot()
        val array = JSONArray()
        logs.forEach { log ->
            array.put(
                JSONObject().apply {
                    put("id", log.id)
                    put("level", log.level)
                    put("state", log.stateName)
                    put("source", log.source)
                    put("confidence", log.confidence.toDouble())
                    put("message", LogSanitizer.sanitize(log.message))
                    put("timestampMs", log.timestampMs)
                }
            )
        }
        return JSONObject().apply {
            put("app", "PR BOT")
            put("exportedAtMs", System.currentTimeMillis())
            put("count", logs.size)
            put("logs", array)
        }.toString(2)
    }

    suspend fun clearSessionData() {
        logDao.clearAll()
    }

    suspend fun clearAllHistory() {
        taskDao.clearAll()
        profileDao.clearAll()
        logDao.clearAll()
    }
}
