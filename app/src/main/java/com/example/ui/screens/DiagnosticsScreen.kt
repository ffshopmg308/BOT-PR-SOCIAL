package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.BotLiveUiState
import com.example.engine.DeviceDiagnosticsSnapshot
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.PrOrangeBright

@Composable
fun DiagnosticsScreen(
    diagnostics: DeviceDiagnosticsSnapshot,
    liveState: BotLiveUiState,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Diagnostic système", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("refresh_diagnostics_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Actualiser")
                    }
                }
            }

            item {
                DiagnosticMetricCard(
                    icon = Icons.Default.Memory,
                    title = "Mémoire vive (RAM)",
                    value = "${diagnostics.freeRamMb} Mo libres / ${diagnostics.totalRamMb} Mo total",
                    accent = ElectricBlue
                )
            }
            item {
                DiagnosticMetricCard(
                    icon = Icons.Default.BatteryChargingFull,
                    title = "Batterie & Alimentation",
                    value = "${diagnostics.batteryPercent}% · ${if (diagnostics.isCharging) "En charge" else "Sur batterie"}",
                    accent = EmeraldGreen
                )
            }
            item {
                DiagnosticMetricCard(
                    icon = Icons.Default.Thermostat,
                    title = "État thermique",
                    value = diagnostics.thermalStatusLabel,
                    accent = PrOrangeBright
                )
            }
            item {
                DiagnosticMetricCard(
                    icon = Icons.Default.NetworkCheck,
                    title = "Réseau actif",
                    value = diagnostics.networkLabel,
                    accent = ElectricBlue
                )
            }
            item {
                DiagnosticMetricCard(
                    icon = Icons.Default.Speed,
                    title = "Moteur hybride & OCR ML Kit",
                    value = "Latence moyenne OCR : ${diagnostics.averageOcrMs} ms · Dernière règle : ${liveState.lastRuleName}",
                    accent = EmeraldGreen
                )
            }
        }
    }
}

@Composable
private fun DiagnosticMetricCard(
    icon: ImageVector,
    title: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
