package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.PrBotSettings
import com.example.domain.model.BotState
import com.example.engine.BotLiveUiState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonStop
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.PrOrangeBright
import java.util.Locale

@Composable
fun HomeScreen(
    liveState: BotLiveUiState,
    settings: PrBotSettings,
    selectedBrowserName: String,
    onStartBrowser: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onEmergencyStop: () -> Unit,
    onRestartSession: () -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenExtractedIg: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val pulseTransition = rememberInfiniteTransition(label = "detection_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val statusColor by animateColorAsState(
        targetValue = when {
            liveState.isDetectionActive -> EmeraldGreen
            liveState.botState == BotState.PAUSED -> AmberWarning
            liveState.botState == BotState.STOPPED -> CrimsonStop
            else -> ElectricBlue
        },
        label = "status_color"
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Header Card
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        statusColor.copy(alpha = 0.14f),
                                        MaterialTheme.colorScheme.surface
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_prbot_logo_1797297889927),
                                    contentDescription = "Logo PR BOT",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "PR BOT",
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(99.dp),
                                            color = statusColor.copy(alpha = 0.18f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .alpha(if (liveState.isDetectionActive) pulseAlpha else 1f)
                                                        .background(statusColor)
                                                )
                                                Text(
                                                    text = if (liveState.isDetectionActive) "DÉTECTION ACTIVE" else liveState.botState.labelFr.uppercase(Locale.ROOT),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = statusColor,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "Mode direct navigateur · $selectedBrowserName",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Live state banner
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "État : ${liveState.botState.labelFr}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = liveState.statusBannerMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!liveState.currentTaskHandle.isNullOrBlank() || !liveState.currentBalance.isNullOrBlank()) {
                                        Row(
                                            modifier = Modifier.padding(top = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            liveState.currentTaskHandle?.let { handle ->
                                                Text(
                                                    text = "Cible : @$handle",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = ElectricBlue
                                                )
                                            }
                                            liveState.currentBalance?.let { bal ->
                                                Text(
                                                    text = "Solde : $bal",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = PrOrangeBright
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Primary Browser Start / Pause / Stop Controls
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val isRunning = liveState.isDetectionActive
                                Button(
                                    onClick = {
                                        onRequestNotificationPermission()
                                        when {
                                            isRunning -> onPause()
                                            liveState.botState == BotState.PAUSED -> onResume()
                                            else -> onStartBrowser()
                                        }
                                    },
                                    enabled = !liveState.quota.isCooldownActive,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isRunning) AmberWarning else PrOrangeBright
                                    ),
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .height(52.dp)
                                        .testTag("start_browser_button")
                                ) {
                                    Icon(
                                        imageVector = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = null
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = when {
                                            isRunning -> "PAUSE"
                                            liveState.botState == BotState.PAUSED -> "REPRENDRE"
                                            else -> "DÉMARRER SUR NAVIGATEUR"
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Button(
                                    onClick = onEmergencyStop,
                                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonStop),
                                    modifier = Modifier
                                        .weight(0.8f)
                                        .height(52.dp)
                                        .testTag("emergency_stop_button")
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = "Arrêt d'urgence")
                                    Spacer(Modifier.width(4.dp))
                                    Text("STOP")
                                }
                            }

                            // Quick secondary actions: Open Instagram link if detected + Reset session
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onRestartSession,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("reset_session_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Réinitialiser")
                                }

                                AnimatedVisibility(
                                    visible = !liveState.currentInstagramUrl.isNullOrBlank(),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    FilledTonalButton(
                                        onClick = onOpenExtractedIg,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("open_instagram_target_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Ouvrir IG")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quota 0/50 & Cooldown Card
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Quota de session",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${liveState.quota.completedCount} / ${liveState.quota.maxTasks}",
                                style = MaterialTheme.typography.titleLarge,
                                color = PrOrangeBright
                            )
                        }
                        LinearProgressIndicator(
                            progress = { liveState.quota.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = if (liveState.quota.isCooldownActive) AmberWarning else PrOrangeBright,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = settings.counterMode.labelFr,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (liveState.quota.isCooldownActive) {
                                val mins = (liveState.quota.cooldownRemainingMs / 60_000L).toInt()
                                val secs = ((liveState.quota.cooldownRemainingMs % 60_000L) / 1000L).toInt()
                                Text(
                                    text = String.format(Locale.ROOT, "Pause %02d:%02d", mins, secs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AmberWarning
                                )
                            } else {
                                Text(
                                    text = "Dernière : ${liveState.lastConfirmedAction}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldGreen,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Permissions & Live Overlay readiness (Non-blocking!)
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Préparation navigateur & panneau flottant",
                            style = MaterialTheme.typography.titleMedium
                        )

                        // Accessibility status row
                        PermissionRow(
                            icon = Icons.Default.AccessibilityNew,
                            title = "Service d'accessibilité PR BOT",
                            subtitle = if (liveState.accessibilityConnected) {
                                "Actif : prêt à analyser pr.social/tasks et instagram.com dans le navigateur."
                            } else {
                                "Requis pour démarrer la détection automatique dans votre navigateur."
                            },
                            isGranted = liveState.accessibilityConnected,
                            actionLabel = if (liveState.accessibilityConnected) "Actif" else "Activer",
                            onAction = onOpenAccessibilitySettings,
                            testTag = "enable_accessibility_button"
                        )

                        // Floating overlay permission + toggle
                        PermissionRow(
                            icon = Icons.Default.Layers,
                            title = "Panneau flottant déplaçable",
                            subtitle = if (liveState.overlayPermissionGranted) {
                                "Autorisé : contrôlez le bot par-dessus le navigateur."
                            } else {
                                "Optionnel : autorisez « Afficher par-dessus les autres applications »."
                            },
                            isGranted = liveState.overlayPermissionGranted,
                            actionLabel = if (liveState.overlayPermissionGranted) "Autorisé" else "Autoriser",
                            onAction = onOpenOverlaySettings,
                            testTag = "enable_overlay_button"
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Public,
                                    contentDescription = null,
                                    tint = ElectricBlue
                                )
                                Column {
                                    Text(
                                        text = "Afficher le panneau flottant",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = if (liveState.overlayServiceRunning) "Superposition active" else "Superposition arrêtée",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = settings.overlayEnabled,
                                onCheckedChange = {
                                    onRequestNotificationPermission()
                                    onToggleOverlay(it)
                                },
                                modifier = Modifier.testTag("overlay_toggle_switch")
                            )
                        }
                    }
                }
            }

            // Security Reminder Footer
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = EmeraldGreen
                        )
                        Text(
                            text = "Zéro collecte de mot de passe : arrêt automatique sur écran de connexion, CAPTCHA ou domaine non autorisé.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    isGranted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (isGranted) Icons.Default.CheckCircle else icon,
            contentDescription = null,
            tint = if (isGranted) EmeraldGreen else AmberWarning
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        OutlinedButton(
            onClick = onAction,
            modifier = Modifier
                .height(48.dp)
                .testTag(testTag)
        ) {
            if (!isGranted) {
                Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp), tint = AmberWarning)
                Spacer(Modifier.width(4.dp))
            }
            Text(actionLabel)
        }
    }
}
