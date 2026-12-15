package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.PrBotViewModel
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.PrBotTheme

private enum class PrBotDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Accueil", Icons.Filled.Home, Icons.Outlined.Home),
    ACTIVITY("activity", "Activité", Icons.Filled.Terminal, Icons.Outlined.Terminal),
    HISTORY("history", "Historique", Icons.Filled.History, Icons.Outlined.History),
    SETTINGS("settings", "Paramètres", Icons.Filled.Settings, Icons.Outlined.Settings),
    DIAGNOSTICS("diagnostics", "Diagnostic", Icons.Filled.Build, Icons.Outlined.Build)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: PrBotViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()

            PrBotTheme(darkTheme = settings.darkTheme) {
                PrBotRootApp(vm = vm)
            }
        }
    }
}

@Composable
private fun PrBotRootApp(vm: PrBotViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: PrBotDestination.HOME.route

    val liveState by vm.liveState.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val browsers by vm.installedBrowsers.collectAsStateWithLifecycle()
    val recentTasks by vm.recentTasks.collectAsStateWithLifecycle()
    val recentLogs by vm.recentLogs.collectAsStateWithLifecycle()
    val verifiedProfiles by vm.verifiedProfiles.collectAsStateWithLifecycle()
    val diagnostics by vm.diagnostics.collectAsStateWithLifecycle()
    val exportedJson by vm.exportedLogsJson.collectAsStateWithLifecycle()

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val requestNotificationsIfNeeded = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshEnvironment()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val selectedBrowserName = browsers
        .firstOrNull { it.packageName == settings.selectedBrowserPackage }
        ?.displayName
        ?: "Navigateur par défaut"

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        PrBotDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(PrBotDestination.HOME.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail {
                        PrBotDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(PrBotDestination.HOME.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = PrBotDestination.HOME.route,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(PrBotDestination.HOME.route) {
                        HomeScreen(
                            liveState = liveState,
                            settings = settings,
                            selectedBrowserName = selectedBrowserName,
                            onStartBrowser = { vm.startOnBrowser(context) },
                            onPause = { vm.pauseBot() },
                            onResume = { vm.resumeBot(context) },
                            onEmergencyStop = { vm.emergencyStop(context) },
                            onRestartSession = { vm.restartSession(context) },
                            onToggleOverlay = { vm.toggleFloatingOverlay(context, it) },
                            onOpenAccessibilitySettings = { vm.openAccessibilitySettings(context) },
                            onOpenOverlaySettings = { vm.openOverlayPermissionSettings(context) },
                            onOpenExtractedIg = { vm.openExtractedInstagramUrl(context) },
                            onRequestNotificationPermission = requestNotificationsIfNeeded
                        )
                    }
                    composable(PrBotDestination.ACTIVITY.route) {
                        ActivityScreen(
                            liveState = liveState,
                            logs = recentLogs,
                            exportedJson = exportedJson,
                            onExportLogs = { vm.exportLogs() },
                            onClearLogs = { vm.clearSessionLogs() },
                            onDismissExport = { vm.dismissExportedLogs() }
                        )
                    }
                    composable(PrBotDestination.HISTORY.route) {
                        HistoryScreen(
                            tasks = recentTasks,
                            verifiedProfiles = verifiedProfiles,
                            onClearAll = { vm.clearAllHistory() }
                        )
                    }
                    composable(PrBotDestination.SETTINGS.route) {
                        SettingsScreen(
                            settings = settings,
                            browsers = browsers,
                            onSelectBrowser = { vm.selectBrowser(it) },
                            onSetPerformanceMode = { vm.setPerformanceMode(it) },
                            onSetCounterMode = { vm.setCounterMode(it) },
                            onSetQuotaConfig = { max, cd -> vm.setQuotaConfig(max, cd) },
                            onSetOcrConfig = { enabled, thr -> vm.setOcrConfig(enabled, thr) },
                            onSetRunMode = { vm.setAuthorizedRunMode(it) },
                            onSetDarkTheme = { vm.setDarkTheme(it) }
                        )
                    }
                    composable(PrBotDestination.DIAGNOSTICS.route) {
                        DiagnosticsScreen(
                            diagnostics = diagnostics,
                            liveState = liveState,
                            onRefresh = { vm.refreshEnvironment() }
                        )
                    }
                }
            }
        }
    }
}
