package com.example.domain.model

import com.example.domain.url.InstagramUrlInfo

enum class BotState(val labelFr: String, val isTerminalOrSafeStop: Boolean = false) {
    IDLE("En attente"),
    APP_OPENING("Ouverture de l'application"),
    BROWSER_OPENING("Ouverture du navigateur"),
    PAGE_LOADING("Chargement de la page"),
    LOGIN_REQUIRED("Connexion requise", true),
    TASK_LIST("Liste des tâches"),
    TASK_DETAILS("Détail de la tâche"),
    TASK_AVAILABLE("Tâche disponible"),
    TASK_RESERVED("Tâche réservée"),
    TASK_IN_PROGRESS("Tâche en cours"),
    ACTION_REQUIRES_CONFIRMATION("Validation humaine requise", true),
    ACTION_EXECUTED("Action envoyée"),
    ACTION_VERIFYING("Vérification du résultat"),
    ACTION_CONFIRMED("Résultat confirmé"),
    TASK_COMPLETED("Tâche confirmée"),
    TASK_ALREADY_DONE("Déjà effectuée"),
    TASK_EXPIRED("Tâche expirée"),
    TASK_UNAVAILABLE("Places épuisées"),
    NAVIGATION_ERROR("Erreur de navigation"),
    NETWORK_ERROR("Erreur réseau"),
    CAPTCHA_OR_SECURITY_CHECK("Contrôle de sécurité", true),
    SESSION_EXPIRED("Session expirée", true),
    PAUSED("En pause"),
    STOPPED("Arrêté", true),
    RECOVERY("Récupération")
}

enum class BotCommand(val code: String, val labelFr: String) {
    START("START", "Démarrer"),
    PAUSE("PAUSE", "Pause"),
    RESUME("RESUME", "Reprendre"),
    STOP("STOP", "Arrêt d'urgence"),
    RESTART_SESSION("RESTART_SESSION", "Réinitialiser la session"),
    OPEN_SETTINGS("OPEN_SETTINGS", "Ouvrir les paramètres"),
    SELECT_BROWSER("SELECT_BROWSER", "Choisir le navigateur"),
    CHECK_STATUS("CHECK_STATUS", "Vérifier l'état"),
    EXPORT_LOGS("EXPORT_LOGS", "Exporter les journaux"),
    CLEAR_SESSION_DATA("CLEAR_SESSION_DATA", "Effacer les données de session")
}

enum class PerformanceMode(
    val labelFr: String,
    val scanIntervalMs: Long,
    val ocrResolutionScale: Float,
    val maxParallelJobs: Int
) {
    ECONOMY("Économie", 1800L, 0.6f, 1),
    BALANCED("Équilibré", 1000L, 0.8f, 2),
    PERFORMANCE("Performance", 550L, 1.0f, 3)
}

enum class CounterMode(val labelFr: String) {
    SESSION("Mode session (RAZ après arrêt)"),
    PERSISTENT("Mode persistant")
}

enum class AuthorizedRunMode(val labelFr: String, val descriptionFr: String) {
    BROWSER_DIRECT_ASSIST(
        "Détection directe sur navigateur",
        "Ouvre pr.social/tasks dans le navigateur et démarre immédiatement la détection Accessibilité + OCR."
    ),
    AUTHORIZED_API_AUTO(
        "API officielle autorisée",
        "Mode automatique réservé aux endpoints/API officiellement autorisés."
    )
}

enum class ButtonShape {
    ROUNDED_RECT, PILL, RECTANGLE, BANNER, CARD, ROW, DIALOG, UNKNOWN
}

data class UiNodeSnapshot(
    val text: String = "",
    val contentDescription: String = "",
    val className: String = "",
    val viewId: String = "",
    val isClickable: Boolean = false,
    val isEnabled: Boolean = true,
    val isVisible: Boolean = true,
    val isPassword: Boolean = false,
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
    val dominantColorHex: String? = null,
    val shape: ButtonShape = ButtonShape.UNKNOWN,
    val sectionHint: String = ""
) {
    val combinedLabel: String
        get() = listOf(text, contentDescription).filter { it.isNotBlank() }.joinToString(" ").trim()

    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
}

data class OcrBlockSnapshot(
    val text: String,
    val confidence: Float,
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
    val dominantColorHex: String? = null
)

data class ScreenObservation(
    val domainUrl: String,
    val packageName: String,
    val nodes: List<UiNodeSnapshot> = emptyList(),
    val ocrBlocks: List<OcrBlockSnapshot> = emptyList(),
    val timestampMs: Long = System.currentTimeMillis(),
    val screenshotHash: String = ""
)

data class TaskSummary(
    val taskId: String,
    val title: String,
    val targetHandle: String,
    val rewardText: String = "",
    val remainingSpots: Int? = null,
    val statusBadge: String = "",
    val destinationUrl: String = ""
)

enum class RecognitionSource {
    ACCESSIBILITY_PLUS_CONTEXT,
    OCR_FALLBACK,
    HYBRID_FUSION,
    DOMAIN_HEURISTIC,
    NONE
}

data class RecognitionDecision(
    val detectedState: BotState,
    val matchedRuleName: String,
    val confidence: Float,
    val source: RecognitionSource,
    val targetLabel: String?,
    val targetNode: UiNodeSnapshot?,
    val requiresHumanConfirmation: Boolean,
    val explanation: String,
    val detectedUrlInfo: InstagramUrlInfo? = null,
    val extractedBalance: String? = null,
    val extractedTaskHandle: String? = null
)

enum class TaskOutcome(val labelFr: String) {
    CONFIRMED("Confirmée"),
    ALREADY_DONE("Déjà effectuée"),
    UNAVAILABLE("Places épuisées"),
    EXPIRED("Expirée"),
    STOPPED("Interrompue"),
    PENDING_CONFIRMATION("Validation requise")
}

data class BrowserAppOption(
    val packageName: String,
    val displayName: String,
    val isDefaultOption: Boolean = false
)

data class QuotaSnapshot(
    val completedCount: Int = 0,
    val maxTasks: Int = 50,
    val isCooldownActive: Boolean = false,
    val cooldownRemainingMs: Long = 0L,
    val cooldownDurationMs: Long = 30 * 60 * 1000L
) {
    val progressFraction: Float
        get() = if (maxTasks <= 0) 0f else (completedCount.toFloat() / maxTasks.toFloat()).coerceIn(0f, 1f)
}
