package com.example.engine

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import com.example.service.PrBotAccessibilityService

data class DeviceDiagnosticsSnapshot(
    val freeRamMb: Long,
    val totalRamMb: Long,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val thermalStatusLabel: String,
    val networkLabel: String,
    val isAccessibilityEnabled: Boolean,
    val isOverlayGranted: Boolean,
    val averageOcrMs: Long
)

class PerformanceMonitor(private val ocrAnalyzer: OcrAnalyzer) {

    fun collect(context: Context): DeviceDiagnosticsSnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val freeMb = memInfo.availMem / (1024L * 1024L)
        val totalMb = memInfo.totalMem / (1024L * 1024L)

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val batteryPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it >= 0 } ?: 100
        val isCharging = bm?.isCharging ?: false

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val thermalLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pm != null) {
            when (pm.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Normal"
                PowerManager.THERMAL_STATUS_LIGHT -> "Tiède"
                PowerManager.THERMAL_STATUS_MODERATE -> "Modéré"
                PowerManager.THERMAL_STATUS_SEVERE -> "Élevé"
                PowerManager.THERMAL_STATUS_CRITICAL,
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Critique"
                else -> "Normal"
            }
        } else {
            "Standard"
        }

        val networkLabel = resolveNetworkLabel(context)
        val a11yEnabled = isAccessibilityServiceEnabled(context)
        val overlayGranted = Settings.canDrawOverlays(context)

        return DeviceDiagnosticsSnapshot(
            freeRamMb = freeMb,
            totalRamMb = totalMb,
            batteryPercent = batteryPct,
            isCharging = isCharging,
            thermalStatusLabel = thermalLabel,
            networkLabel = networkLabel,
            isAccessibilityEnabled = a11yEnabled,
            isOverlayGranted = overlayGranted,
            averageOcrMs = ocrAnalyzer.lastAverageDurationMs()
        )
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val expected = ComponentName(context, PrBotAccessibilityService::class.java).flattenToString()
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    private fun resolveNetworkLabel(context: Context): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return "Inconnu"
        val network = cm.activeNetwork ?: return "Hors ligne"
        val caps = cm.getNetworkCapabilities(network) ?: return "Hors ligne"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi actif"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Données mobiles"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connecté"
        }
    }
}
