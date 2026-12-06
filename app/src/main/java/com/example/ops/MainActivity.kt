package com.example.ops

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ops.data.AppSettings
import com.example.ops.data.NotificationEntity
import com.example.ops.service.LocalNotificationManager
import com.example.ops.ui.AlertStats
import com.example.ops.ui.DateRangeFilter
import com.example.ops.ui.FilterState
import com.example.ops.ui.NotificationViewModel
import com.example.ops.ui.ReadFilter
import com.example.ops.ui.SearchAndFilterBar
import com.example.ops.ui.SettingsScreen
import com.example.ops.ui.StatsScreen
import com.example.ops.ui.theme.OpsTheme
import com.example.ops.util.priorityColor
import com.example.ops.util.priorityFromTitle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

enum class Screen { MAIN, SETTINGS, STATS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        LocalNotificationManager.createChannel(this)
        setContent {
            OpsTheme {
                val vm: NotificationViewModel = viewModel()
                val notifications by vm.notifications.collectAsStateWithLifecycle()
                val filteredNotifications by vm.filteredNotifications.collectAsStateWithLifecycle()
                val settings by vm.settings.collectAsStateWithLifecycle()
                val unreadCount by vm.unreadCount.collectAsStateWithLifecycle()
                val filterState by vm.filterState.collectAsStateWithLifecycle()
                val stats by vm.stats.collectAsStateWithLifecycle()
                val listenerConnected by vm.listenerConnected.collectAsStateWithLifecycle()
                val todayCount by vm.todayCount.collectAsStateWithLifecycle()
                var hasAccess by remember { mutableStateOf(vm.hasNotificationAccess()) }
                var showDisconnectedBanner by remember { mutableStateOf(false) }
                var currentScreen by remember { mutableStateOf(Screen.MAIN) }
                val lifecycleOwner = LocalLifecycleOwner.current
                val context = LocalContext.current

                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) {}

                LaunchedEffect(Unit) {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED
                    ) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        val pm = context.getSystemService(PowerManager::class.java)
                        if (!pm.isIgnoringBatteryOptimizations(context.packageName)) {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                            )
                        }
                    }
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

                val csvLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("text/csv")
                ) { uri ->
                    uri?.let {
                        val content = vm.buildCsvContent(notifications)
                        contentResolver.openOutputStream(it)?.use { out ->
                            out.write(content.toByteArray())
                        }
                    }
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            hasAccess = vm.hasNotificationAccess()
                            vm.tryRebindIfNeeded()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                when (currentScreen) {
                    Screen.MAIN -> OpsScreen(
                        hasAccess = hasAccess,
                        showServiceWarning = showDisconnectedBanner,
                        notifications = filteredNotifications,
                        settings = settings,
                        unreadCount = unreadCount,
                        todayCount = todayCount,
                        filterState = filterState,
                        onNavigateToSettings = { currentScreen = Screen.SETTINGS },
                        onNavigateToStats = { currentScreen = Screen.STATS },
                        onExportCsv = { csvLauncher.launch("ops_alertas.csv") },
                        onDeleteNotification = { vm.deleteNotification(it) },
                        onDeleteSelected = { vm.deleteSelected(it) },
                        onMarkAsRead = { vm.markAsRead(it) },
                        onToggleStar = { id, starred -> vm.toggleStar(id, starred) },
                        onStarSelected = { ids, starred -> vm.starSelected(ids, starred) },
                        onUpdateNote = { id, note -> vm.updateNote(id, note) },
                        onQueryChange = { vm.updateSearchQuery(it) },
                        onPriorityChange = { vm.updatePriorityFilter(it) },
                        onReadFilterChange = { vm.updateReadFilter(it) },
                        onDateRangeChange = { vm.updateDateRangeFilter(it) }
                    )
                    Screen.SETTINGS -> SettingsScreen(
                        settings = settings,
                        onBack = { currentScreen = Screen.MAIN },
                        onSetEnabled = { vm.setEnabled(it) },
                        onSetRandomMode = { vm.setRandomMode(it) },
                        onSetProbability = { vm.setRandomProbability(it) },
                        onSetScheduleEnabled = { vm.setScheduleEnabled(it) },
                        onSetScheduleStart = { vm.setScheduleStartHour(it) },
                        onSetScheduleEnd = { vm.setScheduleEndHour(it) },
                        onSetScheduleDays = { vm.setScheduleActiveDays(it) },
                        onSetDelayEnabled = { vm.setDelayEnabled(it) },
                        onSetDelaySeconds = { vm.setDelaySeconds(it) },
                        onSetRandomDelayEnabled = { vm.setRandomDelayEnabled(it) },
                        onSetRandomDelayMin = { vm.setRandomDelayMin(it) },
                        onSetRandomDelayMax = { vm.setRandomDelayMax(it) },
                        onDeleteAll = { vm.deleteAllNotifications() }
                    )
                    Screen.STATS -> StatsScreen(
                        stats = stats,
                        onBack = { currentScreen = Screen.MAIN }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpsScreen(
    hasAccess: Boolean,
    showServiceWarning: Boolean,
    notifications: List<NotificationEntity>,
    settings: AppSettings,
    unreadCount: Int,
    todayCount: Int,
    filterState: FilterState,
    onNavigateToSettings: () -> Unit,
    onNavigateToStats: () -> Unit,
    onExportCsv: () -> Unit,
    onDeleteNotification: (Long) -> Unit,
    onDeleteSelected: (Set<Long>) -> Unit,
    onMarkAsRead: (List<Long>) -> Unit,
    onToggleStar: (Long, Boolean) -> Unit,
    onStarSelected: (Set<Long>, Boolean) -> Unit,
    onUpdateNote: (Long, String) -> Unit,
    onQueryChange: (String) -> Unit,
    onPriorityChange: (String?) -> Unit,
    onReadFilterChange: (ReadFilter) -> Unit,
    onDateRangeChange: (DateRangeFilter) -> Unit,
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    val isSelectionMode = selectedIds.isNotEmpty()

    LaunchedEffect(listState.layoutInfo.visibleItemsInfo) {
        val visibleIds = listState.layoutInfo.visibleItemsInfo.mapNotNull { info ->
            notifications.getOrNull(info.index)?.takeIf { !it.isRead }?.id
        }
        onMarkAsRead(visibleIds)
    }

    Scaffold(
        bottomBar = {
            if (isSelectionMode) {
                NavigationBar {
                    NavigationBarItem(
                        selected = false,
                        onClick = {
                            val allStarred = notifications.filter { it.id in selectedIds }.all { it.isStarred }
                            onStarSelected(selectedIds, !allStarred)
                            selectedIds = emptySet()
                        },
                        icon = { Icon(Icons.Filled.Star, contentDescription = null) },
                        label = { Text(if (notifications.filter { it.id in selectedIds }.all { it.isStarred }) "Quitar fav." else "Favorito") }
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = {
                            onDeleteSelected(selectedIds)
                            selectedIds = emptySet()
                        },
                        icon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        label = { Text("${selectedIds.size} selec.", color = MaterialTheme.colorScheme.error) }
                    )
                }
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (isSelectionMode) "${selectedIds.size} seleccionadas" else "Ops - Alertas OpsGenie")
                        if (!settings.isEnabled) {
                            Text(
                                text = "Deshabilitada",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else if (showServiceWarning) {
                            Text(
                                text = "Servicio desconectado",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (isSelectionMode) {
                        IconButton(onClick = { selectedIds = emptySet() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancelar selección")
                        }
                    }
                },
                actions = {
                    if (!isSelectionMode) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) Badge { Text(unreadCount.toString()) }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = "$unreadCount sin leer"
                            )
                        }
                        if (notifications.isNotEmpty()) {
                            IconButton(onClick = onExportCsv) {
                                Icon(Icons.Filled.FileDownload, contentDescription = "Exportar CSV")
                            }
                        }
                        IconButton(onClick = onNavigateToStats) {
                            Icon(Icons.Filled.BarChart, contentDescription = "Estadísticas")
                        }
                        IconButton(onClick = onNavigateToSettings) {
                            Icon(Icons.Filled.Settings, contentDescription = "Configuraciones")
                        }
                    }
                }
            )
        }
    ) { padding ->
        when {
            !hasAccess -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Activa el acceso a notificaciones",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Para interceptar y hacer ACK automático de las alertas de OpsGenie, esta app necesita permiso de acceso a notificaciones.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }) {
                        Text("Activar acceso")
                    }
                }
            }

            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showServiceWarning) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Servicio desconectado",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "El listener no está activo. Desactivá y reactivá el acceso a notificaciones en ajustes.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                                    ) {
                                        Text("Ir a ajustes de notificaciones")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = todayCount.toString(),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "hoy",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = notifications.size.toString(),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "total",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    item {
                        SearchAndFilterBar(
                            filterState = filterState,
                            onQueryChange = onQueryChange,
                            onPriorityChange = onPriorityChange,
                            onReadFilterChange = onReadFilterChange,
                            onDateRangeChange = onDateRangeChange,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    if (notifications.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 64.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Sin alertas registradas aún.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(notifications, key = { it.id }) { notification ->
                            SwipeableAlertCard(
                                notification = notification,
                                isSelected = notification.id in selectedIds,
                                isSelectionMode = isSelectionMode,
                                onDelete = { onDeleteNotification(notification.id) },
                                onToggleStar = { onToggleStar(notification.id, notification.isStarred) },
                                onUpdateNote = { note -> onUpdateNote(notification.id, note) },
                                onLongPress = {
                                    selectedIds = selectedIds + notification.id
                                },
                                onTap = {
                                    if (isSelectionMode) {
                                        selectedIds = if (notification.id in selectedIds)
                                            selectedIds - notification.id
                                        else
                                            selectedIds + notification.id
                                    }
                                }
                            )
                        }
                    }

                    item { Spacer(Modifier.height(8.dp)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SwipeableAlertCard(
    notification: NotificationEntity,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onDelete: () -> Unit,
    onToggleStar: () -> Unit,
    onUpdateNote: (String) -> Unit,
    onLongPress: () -> Unit,
    onTap: () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        positionalThreshold = { totalDistance -> totalDistance * 0.85f },
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart && !isSelectionMode) {
                onDelete()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = !isSelectionMode,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CardDefaults.shape)
                    .background(MaterialTheme.colorScheme.error)
                    .padding(end = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(Icons.Filled.Delete, contentDescription = "Eliminar", tint = Color.White)
            }
        }
    ) {
        AlertCard(
            notification = notification,
            isSelected = isSelected,
            isSelectionMode = isSelectionMode,
            onToggleStar = onToggleStar,
            onUpdateNote = onUpdateNote,
            onLongPress = onLongPress,
            onTap = onTap,
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun AlertCard(
    notification: NotificationEntity,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onToggleStar: () -> Unit,
    onUpdateNote: (String) -> Unit,
    onLongPress: () -> Unit,
    onTap: () -> Unit,
) {
    val context = LocalContext.current
    val pColor = priorityColor(notification.title)
    val timeText = remember(notification.timestamp) {
        SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(notification.timestamp))
    }
    var showNoteDialog by rememberSaveable { mutableStateOf(false) }
    var noteText by rememberSaveable(notification.note) { mutableStateOf(notification.note) }

    val shareText = remember(notification) {
        val ack = if (notification.ackTriggered) "Sí" else "No"
        val priority = priorityFromTitle(notification.title) ?: "?"
        "[$timeText] ${notification.title}\n${notification.body}\nACK: $ack | Prioridad: $priority"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CardDefaults.shape) else Modifier)
            .combinedClickable(onLongClick = onLongPress, onClick = onTap),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isSelected -> MaterialTheme.colorScheme.primaryContainer
                !notification.isRead -> MaterialTheme.colorScheme.surface
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Card(
                    modifier = Modifier.size(12.dp),
                    colors = CardDefaults.cardColors(containerColor = pColor)
                ) {}
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = notification.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (!notification.isRead) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (notification.source.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (notification.occurrences > 1) {
                            "${notification.source} · repetida ×${notification.occurrences}"
                        } else {
                            notification.source
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (notification.body.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = notification.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (notification.note.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "📝 ${notification.note}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (notification.ackTriggered) "ACK ✓" else "ACK pendiente",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (notification.ackTriggered) Color(0xFF2E7D32) else Color(0xFFB71C1C)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, "Compartir alerta"))
                            },
                            modifier = Modifier.size(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Compartir",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        IconButton(
                            onClick = { showNoteDialog = true },
                            modifier = Modifier.size(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Editar nota",
                                tint = if (notification.note.isNotEmpty()) MaterialTheme.colorScheme.primary
                                       else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        IconButton(
                            onClick = onToggleStar,
                            modifier = Modifier.size(20.dp)
                        ) {
                            Icon(
                                imageVector = if (notification.isStarred) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = if (notification.isStarred) "Quitar destacado" else "Destacar",
                                tint = if (notification.isStarred) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNoteDialog) {
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("Nota") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    placeholder = { Text("Escribí una nota...") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 5
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateNote(noteText)
                    showNoteDialog = false
                }) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNoteDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}
