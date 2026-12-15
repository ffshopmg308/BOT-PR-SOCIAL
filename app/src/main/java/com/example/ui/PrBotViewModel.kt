package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PrBotApplication
import com.example.data.local.BotLogEntity
import com.example.data.local.ProfileVerificationEntity
import com.example.data.local.TaskHistoryEntity
import com.example.data.repository.PrBotSettings
import com.example.domain.model.AuthorizedRunMode
import com.example.domain.model.BrowserAppOption
import com.example.domain.model.CounterMode
import com.example.domain.model.PerformanceMode
import com.example.engine.BotLiveUiState
import com.example.engine.DeviceDiagnosticsSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PrBotViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as PrBotApplication
    private val coordinator = app.coordinator
    private val prefsRepo = app.preferencesRepository
    private val historyRepo = app.historyRepository

    val liveState: StateFlow<BotLiveUiState> = coordinator.liveState

    val settings: StateFlow<PrBotSettings> = prefsRepo.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PrBotSettings()
    )

    val recentTasks: StateFlow<List<TaskHistoryEntity>> = historyRepo.recentTasks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val recentLogs: StateFlow<List<BotLogEntity>> = historyRepo.recentLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val verifiedProfiles: StateFlow<List<ProfileVerificationEntity>> = historyRepo.verifiedProfiles.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _installedBrowsers = MutableStateFlow<List<BrowserAppOption>>(emptyList())
    val installedBrowsers: StateFlow<List<BrowserAppOption>> = _installedBrowsers.asStateFlow()

    private val _diagnostics = MutableStateFlow(
        DeviceDiagnosticsSnapshot(0, 0, 100, false, "Normal", "—", false, false, 0)
    )
    val diagnostics: StateFlow<DeviceDiagnosticsSnapshot> = _diagnostics.asStateFlow()

    private val _exportedLogsJson = MutableStateFlow<String?>(null)
    val exportedLogsJson: StateFlow<String?> = _exportedLogsJson.asStateFlow()

    init {
        refreshEnvironment()
    }

    fun refreshEnvironment() {
        coordinator.refreshPermissionsAndOverlayStatus()
        _installedBrowsers.value = coordinator.browserManager.getInstalledBrowsers(app)
        _diagnostics.value = coordinator.performanceMonitor.collect(app)
    }

    fun startOnBrowser(context: Context) {
        coordinator.startOnBrowser(context)
    }

    fun pauseBot() {
        coordinator.pauseBot()
    }

    fun resumeBot(context: Context) {
        coordinator.resumeBot(context)
    }

    fun emergencyStop(context: Context) {
        coordinator.emergencyStop(context)
    }

    fun restartSession(context: Context) {
        coordinator.restartSession(context)
    }

    fun openExtractedInstagramUrl(context: Context) {
        coordinator.openExtractedInstagramUrl(context)
    }

    fun returnToPrSocialBrowser(context: Context) {
        coordinator.returnToPrSocialBrowser(context)
    }

    fun toggleFloatingOverlay(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setOverlayEnabled(enabled)
            if (enabled && Settings.canDrawOverlays(context)) {
                coordinator.startOverlayService(context)
            } else {
                coordinator.stopOverlayService(context)
            }
        }
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openOverlayPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun selectBrowser(packageName: String) {
        viewModelScope.launch { prefsRepo.setSelectedBrowser(packageName) }
    }

    fun setPerformanceMode(mode: PerformanceMode) {
        viewModelScope.launch { prefsRepo.setPerformanceMode(mode) }
    }

    fun setCounterMode(mode: CounterMode) {
        viewModelScope.launch { prefsRepo.setCounterMode(mode) }
    }

    fun setQuotaConfig(maxTasks: Int, cooldownMinutes: Int) {
        viewModelScope.launch { prefsRepo.setQuotaConfig(maxTasks, cooldownMinutes) }
    }

    fun setOcrConfig(enabled: Boolean, threshold: Float) {
        viewModelScope.launch { prefsRepo.setOcrConfig(enabled, threshold) }
    }

    fun setAuthorizedRunMode(mode: AuthorizedRunMode) {
        viewModelScope.launch { prefsRepo.setAuthorizedRunMode(mode) }
    }

    fun setDarkTheme(dark: Boolean) {
        viewModelScope.launch { prefsRepo.setDarkTheme(dark) }
    }

    fun exportLogs() {
        viewModelScope.launch {
            _exportedLogsJson.value = historyRepo.exportLogsAsJson()
        }
    }

    fun dismissExportedLogs() {
        _exportedLogsJson.value = null
    }

    fun clearSessionLogs() {
        viewModelScope.launch { historyRepo.clearSessionData() }
    }

    fun clearAllHistory() {
        viewModelScope.launch { historyRepo.clearAllHistory() }
    }
}
