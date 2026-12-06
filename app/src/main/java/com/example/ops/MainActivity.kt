package com.example.ops

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ops.service.LocalNotificationManager
import com.example.ops.ui.NotificationViewModel
import com.example.ops.ui.OpsScreen
import com.example.ops.ui.SettingsScreen
import com.example.ops.ui.StatsScreen
import com.example.ops.ui.UiEffect
import com.example.ops.ui.theme.OpsTheme
import kotlinx.coroutines.delay

enum class Screen(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    MAIN("Alertas", Icons.Filled.Notifications, Icons.Outlined.Notifications),
    STATS("Estadísticas", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    SETTINGS("Ajustes", Icons.Filled.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        window.isNavigationBarContrastEnforced = false
        LocalNotificationManager.createChannel(this)

        setContent {
            val vm: NotificationViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()

            OpsTheme(themeMode = settings.themeMode) {
                val filteredNotifications by vm.filteredNotifications.collectAsStateWithLifecycle()
                val unreadCount by vm.unreadCount.collectAsStateWithLifecycle()
                val filterState by vm.filterState.collectAsStateWithLifecycle()
                val stats by vm.stats.collectAsStateWithLifecycle()
                val listenerConnected by vm.listenerConnected.collectAsStateWithLifecycle()
                val todayCount by vm.todayCount.collectAsStateWithLifecycle()

                val lifecycleOwner = LocalLifecycleOwner.current
                val context = LocalContext.current
                val snackbarHostState = remember { SnackbarHostState() }

                var hasAccess by remember { mutableStateOf(vm.hasNotificationAccess()) }
                var hasPostNotifPermission by remember {
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                    )
                }
                var isIgnoringBatteryOpt by remember {
                    mutableStateOf(
                        context.getSystemService(PowerManager::class.java)
                            ?.isIgnoringBatteryOptimizations(context.packageName) ?: true
                    )
                }
                var dismissedNotifBanner by rememberSaveable { mutableStateOf(false) }
                var dismissedBatteryBanner by rememberSaveable { mutableStateOf(false) }
                var showDisconnectedBanner by remember { mutableStateOf(false) }
                var currentScreen by rememberSaveable { mutableStateOf(Screen.MAIN) }

                BackHandler(enabled = currentScreen != Screen.MAIN) {
                    currentScreen = Screen.MAIN
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    hasPostNotifPermission = granted
                }

                val csvLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("text/csv")
                ) { uri ->
                    uri?.let(vm::exportCsv)
                }

                LaunchedEffect(unreadCount) {
                    if (unreadCount == 0) {
                        LocalNotificationManager.cancelUnreadBadge(context)
                    }
                }

                LaunchedEffect(hasAccess, listenerConnected) {
                    if (hasAccess && !listenerConnected) {
                        delay(4_000)
                        showDisconnectedBanner = !listenerConnected
                    } else {
                        showDisconnectedBanner = false
                    }
                }

                LaunchedEffect(vm, snackbarHostState) {
                    vm.effects.collect { effect ->
                        when (effect) {
                            is UiEffect.ShowUndoDelete -> {
                                val count = effect.deleted.size
                                val message = if (count == 1) {
                                    "Alerta eliminada"
                                } else {
                                    "$count alertas eliminadas"
                                }
                                val result = snackbarHostState.showSnackbar(
                                    message = message,
                                    actionLabel = "Deshacer",
                                    duration = SnackbarDuration.Short
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    vm.restoreNotifications(effect.deleted)
                                }
                            }
                            is UiEffect.ShowMessage -> {
                                snackbarHostState.showSnackbar(
                                    message = effect.message,
                                    duration = SnackbarDuration.Short
                                )
                            }
                        }
                    }
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            hasAccess = vm.hasNotificationAccess()
                            hasPostNotifPermission = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            isIgnoringBatteryOpt = context.getSystemService(PowerManager::class.java)
                                ?.isIgnoringBatteryOptimizations(context.packageName) ?: true
                            vm.tryRebindIfNeeded()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    val bottomNavBar: @Composable () -> Unit = {
                        if (!useNavRail) {
                            OpsNavigationBar(
                                currentScreen = currentScreen,
                                unreadCount = unreadCount,
                                onSelectScreen = { currentScreen = it }
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useNavRail) {
                            OpsNavigationRail(
                                currentScreen = currentScreen,
                                unreadCount = unreadCount,
                                onSelectScreen = { currentScreen = it }
                            )
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            when (currentScreen) {
                                Screen.MAIN -> OpsScreen(
                                    hasAccess = hasAccess,
                                    showServiceWarning = showDisconnectedBanner,
                                    showNotificationPermissionBanner = !hasPostNotifPermission && !dismissedNotifBanner,
                                    showBatteryOptimizationBanner = !isIgnoringBatteryOpt && !dismissedBatteryBanner,
                                    notifications = filteredNotifications,
                                    settings = settings,
                                    unreadCount = unreadCount,
                                    todayCount = todayCount,
                                    filterState = filterState,
                                    snackbarHostState = snackbarHostState,
                                    navigationBar = bottomNavBar,
                                    onExportCsv = { csvLauncher.launch("ops_alertas.csv") },
                                    onDeleteNotification = vm::deleteNotification,
                                    onDeleteSelected = vm::deleteSelected,
                                    onMarkAsRead = vm::markAsRead,
                                    onToggleStar = vm::toggleStar,
                                    onStarSelected = vm::starSelected,
                                    onUpdateNote = vm::updateNote,
                                    onQueryChange = vm::updateSearchQuery,
                                    onPriorityChange = vm::updatePriorityFilter,
                                    onReadFilterChange = vm::updateReadFilter,
                                    onDateRangeChange = vm::updateDateRangeFilter,
                                    onRequestNotificationPermission = {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    },
                                    onDismissNotificationBanner = { dismissedNotifBanner = true },
                                    onRequestBatteryOptimization = {
                                        context.startActivity(
                                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            }
                                        )
                                    },
                                    onDismissBatteryBanner = { dismissedBatteryBanner = true }
                                )
                                Screen.STATS -> StatsScreen(
                                    stats = stats,
                                    navigationBar = bottomNavBar
                                )
                                Screen.SETTINGS -> SettingsScreen(
                                    settings = settings,
                                    navigationBar = bottomNavBar,
                                    onSetEnabled = vm::setEnabled,
                                    onSetRandomMode = vm::setRandomMode,
                                    onSetProbability = vm::setRandomProbability,
                                    onSetScheduleEnabled = vm::setScheduleEnabled,
                                    onSetScheduleStart = vm::setScheduleStartHour,
                                    onSetScheduleEnd = vm::setScheduleEndHour,
                                    onSetScheduleDays = vm::setScheduleActiveDays,
                                    onSetDelayEnabled = vm::setDelayEnabled,
                                    onSetDelaySeconds = vm::setDelaySeconds,
                                    onSetRandomDelayEnabled = vm::setRandomDelayEnabled,
                                    onSetRandomDelayMin = vm::setRandomDelayMin,
                                    onSetRandomDelayMax = vm::setRandomDelayMax,
                                    onSetThemeMode = vm::setThemeMode,
                                    onDeleteAll = vm::deleteAllNotifications
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OpsNavigationBar(
    currentScreen: Screen,
    unreadCount: Int,
    onSelectScreen: (Screen) -> Unit
) {
    NavigationBar {
        Screen.entries.forEach { screen ->
            val selected = currentScreen == screen
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectScreen(screen) },
                icon = {
                    DestinationIcon(
                        screen = screen,
                        selected = selected,
                        unreadCount = unreadCount
                    )
                },
                label = { Text(screen.label) }
            )
        }
    }
}

@Composable
private fun OpsNavigationRail(
    currentScreen: Screen,
    unreadCount: Int,
    onSelectScreen: (Screen) -> Unit
) {
    NavigationRail {
        Screen.entries.forEach { screen ->
            val selected = currentScreen == screen
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectScreen(screen) },
                icon = {
                    DestinationIcon(
                        screen = screen,
                        selected = selected,
                        unreadCount = unreadCount
                    )
                },
                label = { Text(screen.label) }
            )
        }
    }
}

@Composable
private fun DestinationIcon(
    screen: Screen,
    selected: Boolean,
    unreadCount: Int
) {
    val icon = if (selected) screen.selectedIcon else screen.unselectedIcon
    if (screen == Screen.MAIN && unreadCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(if (unreadCount > 99) "99+" else unreadCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = null)
        }
    } else {
        Icon(imageVector = icon, contentDescription = null)
    }
}
