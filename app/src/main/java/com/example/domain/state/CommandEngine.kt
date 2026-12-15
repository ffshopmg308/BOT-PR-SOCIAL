package com.example.domain.state

import com.example.domain.model.BotCommand
import com.example.domain.model.BotState
import com.example.domain.security.LogSanitizer

data class CommandExecutionRecord(
    val command: BotCommand,
    val allowed: Boolean,
    val stateBefore: BotState,
    val message: String,
    val timestampMs: Long
)

class CommandEngine {

    fun validate(
        command: BotCommand,
        currentState: BotState,
        isCooldownActive: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): CommandExecutionRecord {
        val allowed: Boolean
        val message: String

        when (command) {
            BotCommand.START -> {
                if (isCooldownActive) {
                    allowed = false
                    message = "Pause obligatoire de quota active : démarrage différé."
                } else {
                    allowed = true
                    message = "Démarrage direct sur le navigateur et activation immédiate des détections."
                }
            }
            BotCommand.PAUSE -> {
                allowed = currentState != BotState.IDLE && currentState != BotState.STOPPED && currentState != BotState.PAUSED
                message = if (allowed) "Supervision mise en pause." else "Déjà en pause ou à l'arrêt."
            }
            BotCommand.RESUME -> {
                if (isCooldownActive) {
                    allowed = false
                    message = "Impossible de reprendre pendant le temps de pause obligatoire."
                } else {
                    allowed = currentState == BotState.PAUSED || currentState == BotState.STOPPED
                    message = if (allowed) "Reprise de l'analyse navigateur." else "Le bot est déjà actif."
                }
            }
            BotCommand.STOP -> {
                allowed = true
                message = "Arrêt d'urgence exécuté immédiatement."
            }
            BotCommand.RESTART_SESSION,
            BotCommand.OPEN_SETTINGS,
            BotCommand.SELECT_BROWSER,
            BotCommand.CHECK_STATUS,
            BotCommand.EXPORT_LOGS,
            BotCommand.CLEAR_SESSION_DATA -> {
                allowed = true
                message = "Commande ${command.code} validée."
            }
        }

        return CommandExecutionRecord(
            command = command,
            allowed = allowed,
            stateBefore = currentState,
            message = LogSanitizer.sanitize(message),
            timestampMs = nowMs
        )
    }
}
