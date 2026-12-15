package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.repository.PrBotSettings
import com.example.domain.model.AuthorizedRunMode
import com.example.domain.model.BrowserAppOption
import com.example.domain.model.CounterMode
import com.example.domain.model.PerformanceMode

@Composable
fun SettingsScreen(
    settings: PrBotSettings,
    browsers: List<BrowserAppOption>,
    onSelectBrowser: (String) -> Unit,
    onSetPerformanceMode: (PerformanceMode) -> Unit,
    onSetCounterMode: (CounterMode) -> Unit,
    onSetQuotaConfig: (Int, Int) -> Unit,
    onSetOcrConfig: (Boolean, Float) -> Unit,
    onSetRunMode: (AuthorizedRunMode) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("Paramètres", style = MaterialTheme.typography.headlineSmall)
            }

            // Browser selector
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Navigateur cible (pr.social/tasks)", style = MaterialTheme.typography.titleMedium)
                        browsers.forEach { browser ->
                            val selected = settings.selectedBrowserPackage == browser.packageName
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectBrowser(browser.packageName) }
                                    .padding(vertical = 6.dp)
                                    .testTag("browser_option_${browser.packageName.ifBlank { "default" }}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { onSelectBrowser(browser.packageName) }
                                )
                                Column(modifier = Modifier.padding(start = 6.dp)) {
                                    Text(browser.displayName, style = MaterialTheme.typography.bodyLarge)
                                    if (browser.packageName.isNotBlank()) {
                                        Text(
                                            browser.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Performance Mode & OCR
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Mode de performance & OCR ML Kit", style = MaterialTheme.typography.titleMedium)
                        PerformanceMode.entries.forEach { mode ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSetPerformanceMode(mode) }
                                    .padding(vertical = 4.dp)
                                    .testTag("perf_mode_${mode.name}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = settings.performanceMode == mode,
                                    onClick = { onSetPerformanceMode(mode) }
                                )
                                Column(modifier = Modifier.padding(start = 6.dp)) {
                                    Text(mode.labelFr, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "Intervalle ${mode.scanIntervalMs} ms · Échelle OCR ${(mode.ocrResolutionScale * 100).toInt()}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Activer repli OCR (API 30+)", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = settings.ocrEnabled,
                                onCheckedChange = { onSetOcrConfig(it, settings.ocrConfidenceThreshold) },
                                modifier = Modifier.testTag("ocr_enabled_switch")
                            )
                        }

                        Text(
                            "Seuil de confiance OCR : ${(settings.ocrConfidenceThreshold * 100).toInt()}%",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Slider(
                            value = settings.ocrConfidenceThreshold,
                            onValueChange = { onSetOcrConfig(settings.ocrEnabled, it) },
                            valueRange = 0.50f..0.90f
                        )
                    }
                }
            }

            // Quota & Counter Mode
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Cadence & Compteur", style = MaterialTheme.typography.titleMedium)
                        CounterMode.entries.forEach { mode ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSetCounterMode(mode) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = settings.counterMode == mode,
                                    onClick = { onSetCounterMode(mode) }
                                )
                                Text(mode.labelFr, style = MaterialTheme.typography.bodyLarge)
                            }
                        }

                        Text(
                            "Plafond avant pause : ${settings.maxTasksPerSession} tâches",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Slider(
                            value = settings.maxTasksPerSession.toFloat(),
                            onValueChange = { onSetQuotaConfig(it.toInt(), settings.cooldownMinutes) },
                            valueRange = 10f..100f
                        )

                        Text(
                            "Durée de pause : ${settings.cooldownMinutes} minutes",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Slider(
                            value = settings.cooldownMinutes.toFloat(),
                            onValueChange = { onSetQuotaConfig(settings.maxTasksPerSession, it.toInt()) },
                            valueRange = 5f..60f
                        )
                    }
                }
            }

            // Authorized Run Mode + Theme
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Mode de fonctionnement", style = MaterialTheme.typography.titleMedium)
                        AuthorizedRunMode.entries.forEach { mode ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSetRunMode(mode) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = settings.authorizedRunMode == mode,
                                    onClick = { onSetRunMode(mode) }
                                )
                                Column(modifier = Modifier.padding(start = 6.dp)) {
                                    Text(mode.labelFr, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        mode.descriptionFr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Thème sombre télémétrie", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = settings.darkTheme,
                                onCheckedChange = onSetDarkTheme
                            )
                        }
                    }
                }
            }
        }
    }
}
