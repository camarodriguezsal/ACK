package com.example.ops.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ops.data.AppSettings
import com.example.ops.data.NotificationEntity
import com.example.ops.ui.components.SwipeableAlertCard
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val LongSetSaver = listSaver<Set<Long>, Long>(
    save = { it.toList() },
    restore = { it.toSet() }
)

private val HEADER_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())

private fun formatDateHeader(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Hoy"
    today.minusDays(1) -> "Ayer"
    else -> date.format(HEADER_DATE_FORMATTER)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun OpsScreen(
    hasAccess: Boolean,
    showServiceWarning: Boolean,
    showNotificationPermissionBanner: Boolean,
    showBatteryOptimizationBanner: Boolean,
    notifications: List<NotificationEntity>,
    settings: AppSettings,
    unreadCount: Int,
    todayCount: Int,
    filterState: FilterState,
    snackbarHostState: SnackbarHostState,
    onExportCsv: () -> Unit,
    onDeleteNotification: (NotificationEntity) -> Unit,
    onDeleteSelected: (List<NotificationEntity>) -> Unit,
    onMarkAsRead: (List<Long>) -> Unit,
    onToggleStar: (Long, Boolean) -> Unit,
    onStarSelected: (Set<Long>, Boolean) -> Unit,
    onUpdateNote: (Long, String) -> Unit,
    onQueryChange: (String) -> Unit,
    onPriorityChange: (String?) -> Unit,
    onReadFilterChange: (ReadFilter) -> Unit,
    onDateRangeChange: (DateRangeFilter) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onDismissNotificationBanner: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    onDismissBatteryBanner: () -> Unit,
    modifier: Modifier = Modifier,
    navigationBar: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var selectedIds by rememberSaveable(stateSaver = LongSetSaver) { mutableStateOf(emptySet()) }
    val isSelectionMode = selectedIds.isNotEmpty()

    val allSelectedStarred by remember(notifications, selectedIds) {
        derivedStateOf {
            val selected = notifications.filter { it.id in selectedIds }
            selected.isNotEmpty() && selected.all { it.isStarred }
        }
    }

    val groupedByDate = remember(notifications) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        notifications.groupBy { entity ->
            val date = Instant.ofEpochMilli(entity.timestamp).atZone(zone).toLocalDate()
            formatDateHeader(date, today)
        }
    }

    BackHandler(enabled = isSelectionMode) {
        selectedIds = emptySet()
    }

    LaunchedEffect(listState, notifications) {
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? Long }.toSet()
        }
            .distinctUntilChanged()
            .collect { visibleKeys ->
                val unreadVisibleIds = notifications
                    .asSequence()
                    .filter { !it.isRead && it.id in visibleKeys }
                    .map { it.id }
                    .toList()
                if (unreadVisibleIds.isNotEmpty()) {
                    onMarkAsRead(unreadVisibleIds)
                }
            }
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (isSelectionMode) {
                BottomAppBar {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                onStarSelected(selectedIds, !allSelectedStarred)
                                selectedIds = emptySet()
                            }
                        ) {
                            Icon(Icons.Filled.Star, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (allSelectedStarred) "Quitar fav." else "Favorito")
                        }
                        TextButton(
                            onClick = {
                                val toDelete = notifications.filter { it.id in selectedIds }
                                onDeleteSelected(toDelete)
                                selectedIds = emptySet()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Eliminar (${selectedIds.size})",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            } else {
                navigationBar()
            }
        },
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                title = {
                    Column {
                        Text(if (isSelectionMode) "${selectedIds.size} seleccionadas" else "Ops")
                        if (!settings.isEnabled) {
                            Text(
                                text = "Interceptación deshabilitada",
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
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Cancelar selección"
                            )
                        }
                    }
                },
                actions = {
                    if (!isSelectionMode) {
                        IconButton(
                            onClick = {
                                onReadFilterChange(
                                    if (filterState.readFilter == ReadFilter.UNREAD) ReadFilter.ALL
                                    else ReadFilter.UNREAD
                                )
                            }
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadCount > 0) Badge { Text(unreadCount.toString()) }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Notifications,
                                    contentDescription = "Filtrar alertas sin leer ($unreadCount)",
                                    tint = if (filterState.readFilter == ReadFilter.UNREAD) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                        if (notifications.isNotEmpty()) {
                            IconButton(onClick = onExportCsv) {
                                Icon(Icons.Filled.FileDownload, contentDescription = "Exportar CSV")
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!hasAccess) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "Activa el acceso a notificaciones",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Para interceptar y hacer ACK automático de las alertas de OpsGenie y Jira, esta app necesita permiso de acceso a notificaciones.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        }
                    ) {
                        Text("Activar acceso")
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 840.dp)
                        .consumeWindowInsets(innerPadding)
                        .imePadding(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 4.dp,
                        bottom = innerPadding.calculateBottomPadding() + 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showServiceWarning) {
                        item(key = "service_warning") {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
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
                                    Spacer(Modifier.height(12.dp))
                                    Button(
                                        onClick = {
                                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                        }
                                    ) {
                                        Text("Ir a ajustes de notificaciones")
                                    }
                                }
                            }
                        }
                    }

                    if (showNotificationPermissionBanner) {
                        item(key = "notif_permission_banner") {
                            PermissionRationaleCard(
                                title = "Permitir notificaciones locales",
                                description = "Permite mostrar el contador de alertas sin revisar en la barra de estado.",
                                actionLabel = "Permitir",
                                onAction = onRequestNotificationPermission,
                                onDismiss = onDismissNotificationBanner
                            )
                        }
                    }

                    if (showBatteryOptimizationBanner) {
                        item(key = "battery_opt_banner") {
                            PermissionRationaleCard(
                                title = "Mantener el servicio activo en segundo plano",
                                description = "Excluir a Ops de la optimización de batería evita que Android detenga el ACK automático.",
                                actionLabel = "Configurar",
                                onAction = onRequestBatteryOptimization,
                                onDismiss = onDismissBatteryBanner
                            )
                        }
                    }

                    item(key = "summary_row") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics(mergeDescendants = true) {}
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = todayCount.toString(),
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Hoy",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics(mergeDescendants = true) {}
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = notifications.size.toString(),
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Mostradas",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    item(key = "search_filter_bar") {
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
                        item(key = "empty_state") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp, horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.NotificationsNone,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                Spacer(Modifier.height(16.dp))
                                Text(
                                    text = "Sin alertas para mostrar",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Las alertas interceptadas de OpsGenie y Jira aparecerán aquí agrupadas por fecha.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        groupedByDate.forEach { (dateLabel, groupItems) ->
                            stickyHeader(key = "header_$dateLabel") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(vertical = 6.dp)
                                ) {
                                    Text(
                                        text = dateLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            items(groupItems, key = { it.id }) { notification ->
                                SwipeableAlertCard(
                                    notification = notification,
                                    isSelected = notification.id in selectedIds,
                                    isSelectionMode = isSelectionMode,
                                    onDelete = { onDeleteNotification(notification) },
                                    onToggleStar = { onToggleStar(notification.id, notification.isStarred) },
                                    onUpdateNote = { note -> onUpdateNote(notification.id, note) },
                                    onLongPress = { selectedIds = selectedIds + notification.id },
                                    onTap = {
                                        if (isSelectionMode) {
                                            selectedIds = if (notification.id in selectedIds) {
                                                selectedIds - notification.id
                                            } else {
                                                selectedIds + notification.id
                                            }
                                        }
                                    }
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
private fun PermissionRationaleCard(
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                OutlinedButton(onClick = onDismiss) {
                    Text("Ahora no")
                }
                FilledTonalButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}
