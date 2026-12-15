package com.example.engine

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.example.data.local.TaskHistoryEntity
import com.example.data.repository.BotHistoryRepository
import com.example.data.repository.PrBotSettings
import com.example.data.repository.PreferencesRepository
import com.example.data.repository.RulesLoader
import com.example.domain.model.BotCommand
import com.example.domain.model.BotState
import com.example.domain.model.CounterMode
import com.example.domain.model.QuotaSnapshot
import com.example.domain.model.RecognitionDecision
import com.example.domain.model.RecognitionSource
import com.example.domain.model.ScreenObservation
import com.example.domain.model.TaskOutcome
import com.example.domain.recognition.RecognitionEngine
import com.example.domain.state.CommandEngine
import com.example.domain.state.QuotaPauseManager
import com.example.domain.state.TaskStateMachine
import com.example.domain.url.InstagramUrlAnalyzer
import com.example.service.FloatingOverlayService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BotLiveUiState(
    val botState: BotState = BotState.IDLE,
    val isDetectionActive: Boolean = false,
    val currentDomain: String = "",
    val currentPackage: String = "",
    val currentTaskHandle: String? = null,
    val currentInstagramUrl: String? = null,
    val currentBalance: String? = null,
    val lastConfirmedAction: String = "Aucune tâche confirmée pour l'instant",
    val statusBannerMessage: String = "Appuyez sur DÉMARRER pour ouvrir pr.social/tasks dans votre navigateur et lancer la détection.",
    val activeSource: RecognitionSource = RecognitionSource.NONE,
    val lastConfidence: Float = 0f,
    val lastRuleName: String = "IDLE",
    val quota: QuotaSnapshot = QuotaSnapshot(),
    val accessibilityConnected: Boolean = false,
    val overlayPermissionGranted: Boolean = false,
    val overlayServiceRunning: Boolean = false,
    val lastOcrDurationMs: Long = 0L
)

class BotCoordinator(
    private val appContext: Context,
    private val preferencesRepository: PreferencesRepository,
    private val historyRepository: BotHistoryRepository,
    private val rulesLoader: RulesLoader,
    val browserManager: BrowserManager,
    val ocrAnalyzer: OcrAnalyzer,
    val performanceMonitor: PerformanceMonitor
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val recognitionEngine by lazy { RecognitionEngine(rulesLoader.loadFromAssets()) }
    private val stateMachine = TaskStateMachine()
    private val quotaManager = QuotaPauseManager()
    private val commandEngine = CommandEngine()

    private val _liveState = MutableStateFlow(BotLiveUiState())
    val liveState: StateFlow<BotLiveUiState> = _liveState.asStateFlow()

    private var lastRecordedUnavailableKey: String? = null
    private var lastObservationProcessedAtMs: Long = 0L
    private var lastAutoOpenedIgUrl: String? = null

    init {
        scope.launch {
            preferencesRepository.settings.collect { settings ->
                quotaManager.configure(
                    maxTasks = settings.maxTasksPerSession,
                    cooldownMinutes = settings.cooldownMinutes,
                    mode = settings.counterMode,
                    initialPersistedCount = settings.persistedTaskCount
                )
                _liveState.update { it.copy(quota = quotaManager.snapshot()) }
            }
        }
        scope.launch {
            while (true) {
                delay(1_000L)
                tickTimers()
            }
        }
    }

    fun refreshPermissionsAndOverlayStatus() {
        val a11y = performanceMonitor.isAccessibilityServiceEnabled(appContext)
        val overlay = Settings.canDrawOverlays(appContext)
        _liveState.update {
            it.copy(
                accessibilityConnected = a11y,
                overlayPermissionGranted = overlay
            )
        }
    }

    fun setAccessibilityConnected(connected: Boolean) {
        _liveState.update { it.copy(accessibilityConnected = connected) }
    }

    fun setOverlayRunning(running: Boolean) {
        _liveState.update { it.copy(overlayServiceRunning = running) }
    }

    fun startOnBrowser(context: Context = appContext) {
        scope.launch {
            val settings = preferencesRepository.settings.first()
            val quota = quotaManager.snapshot()
            val cmdRecord = commandEngine.validate(
                command = BotCommand.START,
                currentState = stateMachine.state(),
                isCooldownActive = quota.isCooldownActive
            )
            historyRepository.appendLog(
                level = if (cmdRecord.allowed) "INFO" else "WARN",
                stateName = stateMachine.state().name,
                source = "COMMAND",
                message = cmdRecord.message
            )

            if (!cmdRecord.allowed) {
                _liveState.update {
                    it.copy(
                        botState = BotState.PAUSED,
                        isDetectionActive = false,
                        statusBannerMessage = cmdRecord.message,
                        quota = quota
                    )
                }
                return@launch
            }

            stateMachine.startBrowserFlow()
            _liveState.update {
                it.copy(
                    botState = BotState.BROWSER_OPENING,
                    isDetectionActive = true,
                    statusBannerMessage = "Navigateur ouvert sur pr.social/tasks — détections Accessibilité & OCR actives.",
                    quota = quotaManager.snapshot()
                )
            }

            if (settings.overlayEnabled && Settings.canDrawOverlays(context)) {
                startOverlayService(context)
            }

            val opened = browserManager.openUrlInBrowser(
                context = context,
                url = InstagramUrlAnalyzer.PR_SOCIAL_TASKS_URL,
                preferredPackageName = settings.selectedBrowserPackage,
                force = true
            )

            historyRepository.appendLog(
                level = if (opened) "INFO" else "ERROR",
                stateName = BotState.BROWSER_OPENING.name,
                source = "BROWSER",
                message = if (opened) {
                    "Navigateur lancé directement vers ${InstagramUrlAnalyzer.PR_SOCIAL_TASKS_URL}. Détection démarrée."
                } else {
                    "Aucun navigateur compatible n'a pu être ouvert automatiquement."
                }
            )
        }
    }

    fun pauseBot() {
        scope.launch {
            val cmd = commandEngine.validate(
                command = BotCommand.PAUSE,
                currentState = stateMachine.state(),
                isCooldownActive = quotaManager.snapshot().isCooldownActive
            )
            if (cmd.allowed) {
                val transition = stateMachine.pause()
                _liveState.update {
                    it.copy(
                        botState = transition.newState,
                        isDetectionActive = false,
                        statusBannerMessage = transition.reason
                    )
                }
            }
            historyRepository.appendLog("INFO", stateMachine.state().name, "COMMAND", cmd.message)
        }
    }

    fun resumeBot(context: Context = appContext) {
        scope.launch {
            val quota = quotaManager.snapshot()
            val cmd = commandEngine.validate(
                command = BotCommand.RESUME,
                currentState = stateMachine.state(),
                isCooldownActive = quota.isCooldownActive
            )
            if (cmd.allowed) {
                val settings = preferencesRepository.settings.first()
                val transition = stateMachine.resume()
                _liveState.update {
                    it.copy(
                        botState = transition.newState,
                        isDetectionActive = true,
                        statusBannerMessage = "Détection reprise sur le navigateur.",
                        quota = quota
                    )
                }
                if (settings.overlayEnabled && Settings.canDrawOverlays(context)) {
                    startOverlayService(context)
                }
                browserManager.openUrlInBrowser(
                    context = context,
                    url = InstagramUrlAnalyzer.PR_SOCIAL_TASKS_URL,
                    preferredPackageName = settings.selectedBrowserPackage,
                    force = false
                )
            } else {
                _liveState.update { it.copy(statusBannerMessage = cmd.message, quota = quota) }
            }
            historyRepository.appendLog("INFO", stateMachine.state().name, "COMMAND", cmd.message)
        }
    }

    fun emergencyStop(context: Context = appContext, reason: String = "Arrêt d'urgence activé par l'utilisateur.") {
        scope.launch {
            commandEngine.validate(
                command = BotCommand.STOP,
                currentState = stateMachine.state(),
                isCooldownActive = quotaManager.snapshot().isCooldownActive
            )
            val transition = stateMachine.emergencyStop(reason)
            val quotaAfterStop = quotaManager.onStop()
            val settings = preferencesRepository.settings.first()
            if (settings.counterMode == CounterMode.SESSION) {
                preferencesRepository.setPersistedTaskCount(0)
            }
            _liveState.update {
                it.copy(
                    botState = transition.newState,
                    isDetectionActive = false,
                    statusBannerMessage = reason,
                    quota = quotaAfterStop
                )
            }
            historyRepository.appendLog("WARN", BotState.STOPPED.name, "COMMAND", reason)
        }
    }

    fun restartSession(context: Context = appContext) {
        scope.launch {
            stateMachine.resetToIdle()
            val resetQuota = quotaManager.resetCounter()
            preferencesRepository.setPersistedTaskCount(0)
            lastRecordedUnavailableKey = null
            lastAutoOpenedIgUrl = null
            _liveState.update {
                it.copy(
                    botState = BotState.IDLE,
                    isDetectionActive = false,
                    currentTaskHandle = null,
                    currentInstagramUrl = null,
                    statusBannerMessage = "Session réinitialisée (0/${resetQuota.maxTasks}). Prêt pour le navigateur.",
                    quota = resetQuota
                )
            }
            historyRepository.appendLog("INFO", BotState.IDLE.name, "COMMAND", "Session et compteur réinitialisés.")
        }
    }

    fun openExtractedInstagramUrl(context: Context = appContext) {
        scope.launch {
            val url = _liveState.value.currentInstagramUrl ?: return@launch
            val settings = preferencesRepository.settings.first()
            browserManager.openUrlInBrowser(
                context = context,
                url = url,
                preferredPackageName = settings.selectedBrowserPackage,
                force = true
            )
            historyRepository.appendLog("INFO", stateMachine.state().name, "BROWSER", "Ouverture du profil cible : $url")
        }
    }

    fun returnToPrSocialBrowser(context: Context = appContext) {
        scope.launch {
            val settings = preferencesRepository.settings.first()
            browserManager.openUrlInBrowser(
                context = context,
                url = InstagramUrlAnalyzer.PR_SOCIAL_TASKS_URL,
                preferredPackageName = settings.selectedBrowserPackage,
                force = true
            )
            historyRepository.appendLog("INFO", stateMachine.state().name, "BROWSER", "Retour vers pr.social/tasks dans le navigateur.")
        }
    }

    fun startOverlayService(context: Context = appContext) {
        if (!Settings.canDrawOverlays(context)) return
        val intent = Intent(context, FloatingOverlayService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    fun stopOverlayService(context: Context = appContext) {
        context.stopService(Intent(context, FloatingOverlayService::class.java))
        _liveState.update { it.copy(overlayServiceRunning = false) }
    }

    suspend fun onScreenObservation(observation: ScreenObservation, ocrDurationMs: Long = 0L) {
        val currentLive = _liveState.value
        if (!currentLive.isDetectionActive) return
        if (observation.packageName == appContext.packageName) return

        val settings = preferencesRepository.settings.first()
        val now = System.currentTimeMillis()
        if (now - lastObservationProcessedAtMs < settings.performanceMode.scanIntervalMs) {
            return
        }
        lastObservationProcessedAtMs = now

        val confirmedUrls = historyRepository.getConfirmedUrls()
        val confirmedHandles = historyRepository.getConfirmedHandles()

        val decision = recognitionEngine.analyze(
            observation = observation,
            currentState = stateMachine.state(),
            expectedTaskHandle = currentLive.currentTaskHandle,
            previousBalance = currentLive.currentBalance,
            confirmedUrls = confirmedUrls,
            confirmedHandles = confirmedHandles
        )

        val transition = stateMachine.applyDecision(decision, now)

        val newHandle = decision.extractedTaskHandle ?: currentLive.currentTaskHandle
        val newBalance = decision.extractedBalance ?: currentLive.currentBalance
        val newIgUrl = decision.detectedUrlInfo?.normalizedUrl ?: currentLive.currentInstagramUrl

        var updatedQuota = quotaManager.snapshot(now)
        var lastConfirmedText = currentLive.lastConfirmedAction

        if (transition.shouldIncrementQuota) {
            updatedQuota = quotaManager.recordConfirmedTask(now)
            if (settings.counterMode == CounterMode.PERSISTENT) {
                preferencesRepository.setPersistedTaskCount(updatedQuota.completedCount)
            }
            val handleLabel = newHandle?.let { "@$it" } ?: "@profil"
            lastConfirmedText = "Tâche confirmée ($handleLabel) · ${updatedQuota.completedCount}/${updatedQuota.maxTasks}"
            historyRepository.recordTask(
                TaskHistoryEntity(
                    taskId = "task_${now}",
                    targetHandle = handleLabel,
                    destinationUrl = newIgUrl ?: InstagramUrlAnalyzer.PR_SOCIAL_TASKS_URL,
                    destinationType = decision.detectedUrlInfo?.destinationType?.name ?: "PROFILE",
                    rewardText = newBalance ?: "$0.002",
                    outcome = TaskOutcome.CONFIRMED.name,
                    stateReached = BotState.TASK_COMPLETED.name,
                    reason = decision.explanation,
                    timestampMs = now
                )
            )
            if (newHandle != null || newIgUrl != null) {
                historyRepository.recordVerifiedProfile(
                    handle = newHandle ?: "",
                    normalizedUrl = newIgUrl ?: "",
                    status = "CONFIRMED"
                )
            }
            if (updatedQuota.isCooldownActive) {
                stateMachine.pause(now)
            }
        } else if (transition.newState == BotState.TASK_UNAVAILABLE) {
            val key = "${newHandle ?: "unknown"}_${observation.domainUrl}"
            if (key != lastRecordedUnavailableKey) {
                lastRecordedUnavailableKey = key
                historyRepository.recordTask(
                    TaskHistoryEntity(
                        taskId = "unavail_${now}",
                        targetHandle = newHandle?.let { "@$it" } ?: "N/A",
                        destinationUrl = newIgUrl ?: observation.domainUrl,
                        destinationType = "PROFILE",
                        rewardText = "—",
                        outcome = TaskOutcome.UNAVAILABLE.name,
                        stateReached = BotState.TASK_UNAVAILABLE.name,
                        reason = decision.explanation,
                        timestampMs = now
                    )
                )
            }
        }

        val finalState = if (updatedQuota.isCooldownActive) BotState.PAUSED else transition.newState
        val isStillDetecting = !finalState.isTerminalOrSafeStop && finalState != BotState.PAUSED

        _liveState.update {
            it.copy(
                botState = finalState,
                isDetectionActive = isStillDetecting,
                currentDomain = observation.domainUrl,
                currentPackage = observation.packageName,
                currentTaskHandle = newHandle,
                currentInstagramUrl = newIgUrl,
                currentBalance = newBalance,
                lastConfirmedAction = lastConfirmedText,
                statusBannerMessage = decision.explanation,
                activeSource = decision.source,
                lastConfidence = decision.confidence,
                lastRuleName = decision.matchedRuleName,
                quota = updatedQuota,
                lastOcrDurationMs = if (ocrDurationMs > 0L) ocrDurationMs else it.lastOcrDurationMs
            )
        }

        if (transition.previousState != transition.newState || decision.requiresHumanConfirmation) {
            historyRepository.appendLog(
                level = if (finalState == BotState.STOPPED) "WARN" else "INFO",
                stateName = finalState.name,
                source = decision.source.name,
                message = "${decision.matchedRuleName}: ${decision.explanation}",
                confidence = decision.confidence
            )
        }
    }

    private suspend fun tickTimers() {
        val current = _liveState.value
        val quotaSnap = quotaManager.snapshot()
        if (quotaSnap != current.quota) {
            _liveState.update { it.copy(quota = quotaSnap) }
        }
        if (current.isDetectionActive) {
            val timeoutTransition = stateMachine.checkTimeout()
            if (timeoutTransition != null) {
                _liveState.update {
                    it.copy(
                        botState = timeoutTransition.newState,
                        isDetectionActive = timeoutTransition.newState != BotState.PAUSED && !timeoutTransition.newState.isTerminalOrSafeStop,
                        statusBannerMessage = timeoutTransition.reason
                    )
                }
                historyRepository.appendLog(
                    level = "WARN",
                    stateName = timeoutTransition.newState.name,
                    source = "STATE_MACHINE",
                    message = timeoutTransition.reason
                )
            }
        }
    }
}
