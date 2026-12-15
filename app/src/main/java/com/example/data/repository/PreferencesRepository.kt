package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AuthorizedRunMode
import com.example.domain.model.CounterMode
import com.example.domain.model.PerformanceMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.prBotDataStore: DataStore<Preferences> by preferencesDataStore(name = "prbot_prefs")

data class PrBotSettings(
    val performanceMode: PerformanceMode = PerformanceMode.BALANCED,
    val counterMode: CounterMode = CounterMode.SESSION,
    val persistedTaskCount: Int = 0,
    val maxTasksPerSession: Int = 50,
    val cooldownMinutes: Int = 30,
    val selectedBrowserPackage: String = "",
    val overlayEnabled: Boolean = true,
    val overlayX: Int = 24,
    val overlayY: Int = 140,
    val overlayCollapsed: Boolean = false,
    val ocrEnabled: Boolean = true,
    val ocrConfidenceThreshold: Float = 0.65f,
    val authorizedRunMode: AuthorizedRunMode = AuthorizedRunMode.BROWSER_DIRECT_ASSIST,
    val darkTheme: Boolean = true
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val PERFORMANCE_MODE = stringPreferencesKey("performance_mode")
        val COUNTER_MODE = stringPreferencesKey("counter_mode")
        val PERSISTED_TASK_COUNT = intPreferencesKey("persisted_task_count")
        val MAX_TASKS = intPreferencesKey("max_tasks")
        val COOLDOWN_MINUTES = intPreferencesKey("cooldown_minutes")
        val SELECTED_BROWSER = stringPreferencesKey("selected_browser")
        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val OVERLAY_X = intPreferencesKey("overlay_x")
        val OVERLAY_Y = intPreferencesKey("overlay_y")
        val OVERLAY_COLLAPSED = booleanPreferencesKey("overlay_collapsed")
        val OCR_ENABLED = booleanPreferencesKey("ocr_enabled")
        val OCR_THRESHOLD = floatPreferencesKey("ocr_threshold")
        val RUN_MODE = stringPreferencesKey("authorized_run_mode")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
    }

    val settings: Flow<PrBotSettings> = context.prBotDataStore.data.map { prefs ->
        PrBotSettings(
            performanceMode = prefs[Keys.PERFORMANCE_MODE]
                ?.let { runCatching { PerformanceMode.valueOf(it) }.getOrNull() }
                ?: PerformanceMode.BALANCED,
            counterMode = prefs[Keys.COUNTER_MODE]
                ?.let { runCatching { CounterMode.valueOf(it) }.getOrNull() }
                ?: CounterMode.SESSION,
            persistedTaskCount = prefs[Keys.PERSISTED_TASK_COUNT] ?: 0,
            maxTasksPerSession = (prefs[Keys.MAX_TASKS] ?: 50).coerceIn(1, 500),
            cooldownMinutes = (prefs[Keys.COOLDOWN_MINUTES] ?: 30).coerceIn(1, 180),
            selectedBrowserPackage = prefs[Keys.SELECTED_BROWSER] ?: "",
            overlayEnabled = prefs[Keys.OVERLAY_ENABLED] ?: true,
            overlayX = prefs[Keys.OVERLAY_X] ?: 24,
            overlayY = prefs[Keys.OVERLAY_Y] ?: 140,
            overlayCollapsed = prefs[Keys.OVERLAY_COLLAPSED] ?: false,
            ocrEnabled = prefs[Keys.OCR_ENABLED] ?: true,
            ocrConfidenceThreshold = prefs[Keys.OCR_THRESHOLD] ?: 0.65f,
            authorizedRunMode = prefs[Keys.RUN_MODE]
                ?.let { runCatching { AuthorizedRunMode.valueOf(it) }.getOrNull() }
                ?: AuthorizedRunMode.BROWSER_DIRECT_ASSIST,
            darkTheme = prefs[Keys.DARK_THEME] ?: true
        )
    }

    suspend fun setPerformanceMode(mode: PerformanceMode) {
        context.prBotDataStore.edit { it[Keys.PERFORMANCE_MODE] = mode.name }
    }

    suspend fun setCounterMode(mode: CounterMode) {
        context.prBotDataStore.edit { it[Keys.COUNTER_MODE] = mode.name }
    }

    suspend fun setPersistedTaskCount(count: Int) {
        context.prBotDataStore.edit { it[Keys.PERSISTED_TASK_COUNT] = count.coerceAtLeast(0) }
    }

    suspend fun setQuotaConfig(maxTasks: Int, cooldownMinutes: Int) {
        context.prBotDataStore.edit {
            it[Keys.MAX_TASKS] = maxTasks.coerceIn(1, 500)
            it[Keys.COOLDOWN_MINUTES] = cooldownMinutes.coerceIn(1, 180)
        }
    }

    suspend fun setSelectedBrowser(packageName: String) {
        context.prBotDataStore.edit { it[Keys.SELECTED_BROWSER] = packageName }
    }

    suspend fun setOverlayEnabled(enabled: Boolean) {
        context.prBotDataStore.edit { it[Keys.OVERLAY_ENABLED] = enabled }
    }

    suspend fun saveOverlayPosition(x: Int, y: Int, collapsed: Boolean) {
        context.prBotDataStore.edit {
            it[Keys.OVERLAY_X] = x
            it[Keys.OVERLAY_Y] = y
            it[Keys.OVERLAY_COLLAPSED] = collapsed
        }
    }

    suspend fun setOcrConfig(enabled: Boolean, threshold: Float) {
        context.prBotDataStore.edit {
            it[Keys.OCR_ENABLED] = enabled
            it[Keys.OCR_THRESHOLD] = threshold.coerceIn(0.4f, 0.95f)
        }
    }

    suspend fun setAuthorizedRunMode(mode: AuthorizedRunMode) {
        context.prBotDataStore.edit { it[Keys.RUN_MODE] = mode.name }
    }

    suspend fun setDarkTheme(dark: Boolean) {
        context.prBotDataStore.edit { it[Keys.DARK_THEME] = dark }
    }
}
