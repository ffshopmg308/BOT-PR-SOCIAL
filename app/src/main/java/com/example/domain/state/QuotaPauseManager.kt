package com.example.domain.state

import com.example.domain.model.CounterMode
import com.example.domain.model.QuotaSnapshot

class QuotaPauseManager(
    private var maxTasksPerSession: Int = 50,
    private var cooldownDurationMs: Long = 30 * 60 * 1000L
) {
    private var completedCount: Int = 0
    private var cooldownEndsAtMs: Long? = null
    private var counterMode: CounterMode = CounterMode.SESSION

    fun configure(
        maxTasks: Int = maxTasksPerSession,
        cooldownMinutes: Int = (cooldownDurationMs / 60_000L).toInt(),
        mode: CounterMode = counterMode,
        initialPersistedCount: Int = completedCount
    ) {
        maxTasksPerSession = maxTasks.coerceIn(1, 500)
        cooldownDurationMs = (cooldownMinutes.coerceIn(1, 180)) * 60_000L
        counterMode = mode
        if (mode == CounterMode.PERSISTENT) {
            completedCount = initialPersistedCount.coerceAtLeast(0)
        }
    }

    fun recordConfirmedTask(nowMs: Long = System.currentTimeMillis()): QuotaSnapshot {
        refreshCooldown(nowMs)
        completedCount += 1
        if (completedCount >= maxTasksPerSession && cooldownEndsAtMs == null) {
            cooldownEndsAtMs = nowMs + cooldownDurationMs
        }
        return snapshot(nowMs)
    }

    fun onStop(nowMs: Long = System.currentTimeMillis()): QuotaSnapshot {
        if (counterMode == CounterMode.SESSION) {
            completedCount = 0
            cooldownEndsAtMs = null
        }
        return snapshot(nowMs)
    }

    fun resetCounter(): QuotaSnapshot {
        completedCount = 0
        cooldownEndsAtMs = null
        return snapshot()
    }

    fun refreshCooldown(nowMs: Long = System.currentTimeMillis()): Boolean {
        val ends = cooldownEndsAtMs ?: return false
        if (nowMs >= ends) {
            cooldownEndsAtMs = null
            if (counterMode == CounterMode.SESSION) {
                completedCount = 0
            }
            return false
        }
        return true
    }

    fun canAcceptMoreTasks(nowMs: Long = System.currentTimeMillis()): Boolean {
        return !refreshCooldown(nowMs) && completedCount < maxTasksPerSession
    }

    fun snapshot(nowMs: Long = System.currentTimeMillis()): QuotaSnapshot {
        val active = refreshCooldown(nowMs)
        val remaining = cooldownEndsAtMs?.let { (it - nowMs).coerceAtLeast(0L) } ?: 0L
        return QuotaSnapshot(
            completedCount = completedCount,
            maxTasks = maxTasksPerSession,
            isCooldownActive = active,
            cooldownRemainingMs = remaining,
            cooldownDurationMs = cooldownDurationMs
        )
    }
}
