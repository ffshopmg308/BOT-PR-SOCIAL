package com.example.domain.state

import com.example.domain.model.BotState
import com.example.domain.model.RecognitionDecision
import kotlin.math.min

data class StateTransitionResult(
    val previousState: BotState,
    val newState: BotState,
    val accepted: Boolean,
    val retryCount: Int,
    val reason: String,
    val shouldIncrementQuota: Boolean = false
)

class TaskStateMachine(
    private val maxRetries: Int = 2,
    private val stateTimeoutMs: Long = 12_000L
) {
    private var currentState: BotState = BotState.IDLE
    private var lastTransitionAtMs: Long = System.currentTimeMillis()
    private var currentRetryCount: Int = 0
    private var actionExecutedSeen: Boolean = false

    fun state(): BotState = currentState

    fun retryCount(): Int = currentRetryCount

    fun resetToIdle(nowMs: Long = System.currentTimeMillis()): StateTransitionResult {
        val prev = currentState
        currentState = BotState.IDLE
        lastTransitionAtMs = nowMs
        currentRetryCount = 0
        actionExecutedSeen = false
        return StateTransitionResult(prev, BotState.IDLE, true, 0, "Session réinitialisée vers IDLE.")
    }

    fun startBrowserFlow(nowMs: Long = System.currentTimeMillis()): StateTransitionResult {
        val prev = currentState
        currentState = BotState.BROWSER_OPENING
        lastTransitionAtMs = nowMs
        currentRetryCount = 0
        actionExecutedSeen = false
        return StateTransitionResult(
            prev,
            BotState.BROWSER_OPENING,
            true,
            0,
            "Ouverture directe du navigateur vers pr.social/tasks."
        )
    }

    fun pause(nowMs: Long = System.currentTimeMillis()): StateTransitionResult {
        val prev = currentState
        currentState = BotState.PAUSED
        lastTransitionAtMs = nowMs
        return StateTransitionResult(prev, BotState.PAUSED, true, currentRetryCount, "Bot mis en pause.")
    }

    fun resume(nowMs: Long = System.currentTimeMillis()): StateTransitionResult {
        val prev = currentState
        val target = if (prev == BotState.PAUSED || prev == BotState.STOPPED) BotState.BROWSER_OPENING else prev
        currentState = target
        lastTransitionAtMs = nowMs
        currentRetryCount = 0
        return StateTransitionResult(prev, target, true, 0, "Reprise de la détection sur navigateur.")
    }

    fun emergencyStop(reason: String = "Arrêt d'urgence demandé", nowMs: Long = System.currentTimeMillis()): StateTransitionResult {
        val prev = currentState
        currentState = BotState.STOPPED
        lastTransitionAtMs = nowMs
        currentRetryCount = 0
        actionExecutedSeen = false
        return StateTransitionResult(prev, BotState.STOPPED, true, 0, reason)
    }

    fun markActionExecuted(nowMs: Long = System.currentTimeMillis()): StateTransitionResult {
        val prev = currentState
        actionExecutedSeen = true
        currentState = BotState.ACTION_EXECUTED
        lastTransitionAtMs = nowMs
        return StateTransitionResult(
            prev,
            BotState.ACTION_EXECUTED,
            true,
            currentRetryCount,
            "Action envoyée ; en attente de preuve visuelle dans ACTION_VERIFYING."
        )
    }

    fun checkTimeout(nowMs: Long = System.currentTimeMillis()): StateTransitionResult? {
        if (currentState == BotState.IDLE || currentState == BotState.PAUSED || currentState == BotState.STOPPED) {
            return null
        }
        if (nowMs - lastTransitionAtMs <= stateTimeoutMs) return null

        val prev = currentState
        return if (currentRetryCount < maxRetries) {
            currentRetryCount++
            currentState = BotState.RECOVERY
            lastTransitionAtMs = nowMs
            StateTransitionResult(
                prev,
                BotState.RECOVERY,
                true,
                currentRetryCount,
                "Délai dépassé (${stateTimeoutMs}ms) : tentative de récupération $currentRetryCount/$maxRetries."
            )
        } else {
            currentState = BotState.PAUSED
            lastTransitionAtMs = nowMs
            StateTransitionResult(
                prev,
                BotState.PAUSED,
                true,
                currentRetryCount,
                "Limite de tentatives ($maxRetries) atteinte : mise en pause sécuritaire."
            )
        }
    }

    fun applyDecision(
        decision: RecognitionDecision,
        nowMs: Long = System.currentTimeMillis()
    ): StateTransitionResult {
        val prev = currentState
        if (prev == BotState.STOPPED || prev == BotState.PAUSED) {
            return StateTransitionResult(prev, prev, false, currentRetryCount, "Machine en état $prev : observation ignorée.")
        }

        val target = decision.detectedState

        // Immediate safety stops
        if (target == BotState.LOGIN_REQUIRED ||
            target == BotState.CAPTCHA_OR_SECURITY_CHECK ||
            target == BotState.SESSION_EXPIRED
        ) {
            currentState = BotState.STOPPED
            lastTransitionAtMs = nowMs
            actionExecutedSeen = false
            return StateTransitionResult(
                prev,
                BotState.STOPPED,
                true,
                currentRetryCount,
                "Arrêt sûr immédiat ($target) : ${decision.explanation}"
            )
        }

        // Strict proof-of-success guard: ACTION_EXECUTED cannot jump straight to TASK_COMPLETED
        if (prev == BotState.ACTION_EXECUTED && target == BotState.TASK_COMPLETED) {
            currentState = BotState.ACTION_VERIFYING
            lastTransitionAtMs = nowMs
            return StateTransitionResult(
                prev,
                BotState.ACTION_VERIFYING,
                false,
                currentRetryCount,
                "Transition directe refusée : vérification obligatoire avant comptabilisation."
            )
        }

        val shouldIncrementQuota = target == BotState.TASK_COMPLETED &&
            (prev == BotState.ACTION_VERIFYING || prev == BotState.TASK_IN_PROGRESS)

        if (target == BotState.NETWORK_ERROR || target == BotState.NAVIGATION_ERROR) {
            currentRetryCount = min(currentRetryCount + 1, maxRetries + 1)
            return if (currentRetryCount > maxRetries) {
                currentState = BotState.PAUSED
                lastTransitionAtMs = nowMs
                StateTransitionResult(
                    prev,
                    BotState.PAUSED,
                    true,
                    currentRetryCount,
                    "Erreurs répétées ($target) : pause automatique."
                )
            } else {
                currentState = target
                lastTransitionAtMs = nowMs
                StateTransitionResult(prev, target, true, currentRetryCount, decision.explanation)
            }
        }

        // Valid state advance resets retry counter
        if (target != prev) {
            currentRetryCount = 0
            lastTransitionAtMs = nowMs
            currentState = target
            if (target == BotState.TASK_COMPLETED || target == BotState.TASK_LIST) {
                actionExecutedSeen = false
            }
        }

        return StateTransitionResult(
            previousState = prev,
            newState = currentState,
            accepted = true,
            retryCount = currentRetryCount,
            reason = decision.explanation,
            shouldIncrementQuota = shouldIncrementQuota
        )
    }
}
