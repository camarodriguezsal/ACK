package com.example.ops.ui

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ops.data.AppSettings
import com.example.ops.data.NotificationDatabase
import com.example.ops.data.NotificationEntity
import com.example.ops.data.SettingsRepository
import com.example.ops.service.OpsNotificationListenerService
import com.example.ops.ui.theme.ThemeMode
import com.example.ops.util.priorityFromTitle
import com.example.ops.util.serviceNameFromTitle
import com.example.ops.widget.OpsWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar

data class AlertStats(
    val total: Int,
    val byPriority: Map<String, Int>,
    val ackedCount: Int,
    val ackedRate: Float,
    val readCount: Int,
    val unreadCount: Int,
    val byHour: Map<Int, Int>,
    val thisWeekCount: Int,
    val lastWeekCount: Int,
    val avgTimeBetweenAlertsMinutes: Double?,
    val byService: Map<String, Int>
)

sealed interface UiEffect {
    data class ShowUndoDelete(val deleted: List<NotificationEntity>) : UiEffect
    data class ShowMessage(val message: String) : UiEffect
}

private const val ONE_DAY_MS = 86_400_000L
private val CSV_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

internal fun startOfTodayMillis(nowMillis: Long = System.currentTimeMillis()): Long =
    Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

internal fun filterNotifications(
    list: List<NotificationEntity>,
    filter: FilterState,
    nowMillis: Long = System.currentTimeMillis()
): List<NotificationEntity> {
    val todayStart = if (filter.dateRangeFilter == DateRangeFilter.TODAY) {
        startOfTodayMillis(nowMillis)
    } else {
        0L
    }
    val weekStart = nowMillis - 7 * ONE_DAY_MS
    val monthStart = nowMillis - 30 * ONE_DAY_MS

    return list.filter { notification ->
        val matchesQuery = filter.searchQuery.isBlank() ||
            notification.title.contains(filter.searchQuery, ignoreCase = true) ||
            notification.body.contains(filter.searchQuery, ignoreCase = true)
        val matchesPriority = filter.selectedPriority == null ||
            priorityFromTitle(notification.title) == filter.selectedPriority
        val matchesReadFilter = when (filter.readFilter) {
            ReadFilter.ALL -> true
            ReadFilter.UNREAD -> !notification.isRead
            ReadFilter.STARRED -> notification.isStarred
        }
        val matchesDateRange = when (filter.dateRangeFilter) {
            DateRangeFilter.ALL -> true
            DateRangeFilter.TODAY -> notification.timestamp >= todayStart
            DateRangeFilter.WEEK -> notification.timestamp >= weekStart
            DateRangeFilter.MONTH -> notification.timestamp >= monthStart
        }
        matchesQuery && matchesPriority && matchesReadFilter && matchesDateRange
    }
}

internal fun computeAlertStats(
    list: List<NotificationEntity>,
    nowMillis: Long = System.currentTimeMillis()
): AlertStats? {
    if (list.isEmpty()) return null

    val byPriority = mutableMapOf<String, Int>()
    val byHour = mutableMapOf<Int, Int>()
    val serviceCount = mutableMapOf<String, Int>()
    val calendar = Calendar.getInstance()

    var ackedCount = 0
    var unread = 0
    val thisWeekStart = nowMillis - 7 * ONE_DAY_MS
    val lastWeekStart = nowMillis - 14 * ONE_DAY_MS
    var thisWeekCount = 0
    var lastWeekCount = 0

    list.forEach { n ->
        val p = priorityFromTitle(n.title) ?: "Otro"
        byPriority[p] = (byPriority[p] ?: 0) + 1

        calendar.timeInMillis = n.timestamp
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        byHour[hour] = (byHour[hour] ?: 0) + 1

        val service = serviceNameFromTitle(n.title)
        serviceCount[service] = (serviceCount[service] ?: 0) + 1

        if (n.ackTriggered) ackedCount++
        if (!n.isRead) unread++
        if (n.timestamp >= thisWeekStart) {
            thisWeekCount++
        } else if (n.timestamp >= lastWeekStart) {
            lastWeekCount++
        }
    }

    val sorted = list.sortedBy { it.timestamp }
    val avgTimeBetweenAlertsMinutes = if (sorted.size < 2) null else {
        sorted.zipWithNext { a, b -> (b.timestamp - a.timestamp).toDouble() }
            .average() / 60_000.0
    }

    val byService = serviceCount.entries
        .sortedByDescending { it.value }
        .take(5)
        .associate { it.key to it.value }

    return AlertStats(
        total = list.size,
        byPriority = byPriority,
        ackedCount = ackedCount,
        ackedRate = ackedCount.toFloat() / list.size,
        readCount = list.size - unread,
        unreadCount = unread,
        byHour = byHour,
        thisWeekCount = thisWeekCount,
        lastWeekCount = lastWeekCount,
        avgTimeBetweenAlertsMinutes = avgTimeBetweenAlertsMinutes,
        byService = byService
    )
}

internal fun buildCsvContent(
    items: List<NotificationEntity>,
    zoneId: ZoneId = ZoneId.systemDefault()
): String {
    val sb = StringBuilder("Fecha,Titulo,Descripcion,ACK,Leida,Destacada,Nota\n")
    items.forEach { n ->
        val date = Instant.ofEpochMilli(n.timestamp).atZone(zoneId).format(CSV_DATE_FORMATTER)
        val title = "\"${n.title.replace("\"", "\"\"")}\""
        val body = "\"${n.body.replace("\"", "\"\"")}\""
        val note = "\"${n.note.replace("\"", "\"\"")}\""
        val ack = if (n.ackTriggered) "Si" else "No"
        val read = if (n.isRead) "Si" else "No"
        val starred = if (n.isStarred) "Si" else "No"
        sb.appendLine("$date,$title,$body,$ack,$read,$starred,$note")
    }
    return sb.toString()
}

class NotificationViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = NotificationDatabase.getInstance(application).notificationDao()
    private val settingsRepo = SettingsRepository(application)

    private val _effects = MutableSharedFlow<UiEffect>(extraBufferCapacity = 4)
    val effects: SharedFlow<UiEffect> = _effects.asSharedFlow()

    val notifications: StateFlow<List<NotificationEntity>> = dao
        .getAllOrderedByDate()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val unreadCount: StateFlow<Int> = dao
        .getUnreadCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _filterState = MutableStateFlow(FilterState())
    val filterState: StateFlow<FilterState> = _filterState.asStateFlow()

    @OptIn(FlowPreview::class)
    private val debouncedQuery = _filterState
        .map { it.searchQuery }
        .distinctUntilChanged()
        .debounce { query -> if (query.isBlank()) 0L else 200L }

    private val nonQueryFilters = _filterState
        .map { it.copy(searchQuery = "") }
        .distinctUntilChanged()

    val filteredNotifications: StateFlow<List<NotificationEntity>> = combine(
        notifications,
        debouncedQuery,
        nonQueryFilters
    ) { list, query, filters ->
        filterNotifications(list, filters.copy(searchQuery = query))
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val stats: StateFlow<AlertStats?> = notifications
        .map { list -> computeAlertStats(list) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val todayCount: StateFlow<Int> = notifications
        .map { list ->
            val todayStart = startOfTodayMillis()
            list.count { it.timestamp >= todayStart }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val listenerConnected: StateFlow<Boolean> = OpsNotificationListenerService.connectionState

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun loadSettings() = AppSettings(
        isEnabled = settingsRepo.isEnabled,
        isRandomMode = settingsRepo.isRandomMode,
        randomProbability = settingsRepo.randomProbability,
        scheduleEnabled = settingsRepo.scheduleEnabled,
        scheduleStartHour = settingsRepo.scheduleStartHour,
        scheduleEndHour = settingsRepo.scheduleEndHour,
        scheduleActiveDays = settingsRepo.scheduleActiveDays,
        delayEnabled = settingsRepo.delayEnabled,
        delaySeconds = settingsRepo.delaySeconds,
        randomDelayEnabled = settingsRepo.randomDelayEnabled,
        randomDelayMinSeconds = settingsRepo.randomDelayMinSeconds,
        randomDelayMaxSeconds = settingsRepo.randomDelayMaxSeconds,
        themeMode = settingsRepo.themeMode
    )

    fun setEnabled(value: Boolean) {
        settingsRepo.isEnabled = value
        _settings.update { it.copy(isEnabled = value) }
    }

    fun setRandomMode(value: Boolean) {
        settingsRepo.isRandomMode = value
        _settings.update { it.copy(isRandomMode = value) }
    }

    fun setRandomProbability(value: Float) {
        settingsRepo.randomProbability = value
        _settings.update { it.copy(randomProbability = value) }
    }

    fun setScheduleEnabled(value: Boolean) {
        settingsRepo.scheduleEnabled = value
        _settings.update { it.copy(scheduleEnabled = value) }
    }

    fun setScheduleStartHour(value: Int) {
        settingsRepo.scheduleStartHour = value
        _settings.update { it.copy(scheduleStartHour = value) }
    }

    fun setScheduleEndHour(value: Int) {
        settingsRepo.scheduleEndHour = value
        _settings.update { it.copy(scheduleEndHour = value) }
    }

    fun setScheduleActiveDays(value: Set<Int>) {
        settingsRepo.scheduleActiveDays = value
        _settings.update { it.copy(scheduleActiveDays = value) }
    }

    fun setDelayEnabled(value: Boolean) {
        settingsRepo.delayEnabled = value
        _settings.update { it.copy(delayEnabled = value) }
    }

    fun setDelaySeconds(value: Int) {
        settingsRepo.delaySeconds = value
        _settings.update { it.copy(delaySeconds = value) }
    }

    fun setRandomDelayEnabled(value: Boolean) {
        settingsRepo.randomDelayEnabled = value
        _settings.update { it.copy(randomDelayEnabled = value) }
    }

    fun setRandomDelayMin(value: Int) {
        settingsRepo.randomDelayMinSeconds = value
        _settings.update { it.copy(randomDelayMinSeconds = value) }
    }

    fun setRandomDelayMax(value: Int) {
        settingsRepo.randomDelayMaxSeconds = value
        _settings.update { it.copy(randomDelayMaxSeconds = value) }
    }

    fun setThemeMode(value: ThemeMode) {
        settingsRepo.themeMode = value
        _settings.update { it.copy(themeMode = value) }
    }

    fun hasNotificationAccess(): Boolean =
        NotificationManagerCompat
            .getEnabledListenerPackages(getApplication())
            .contains(getApplication<Application>().packageName)

    fun tryRebindIfNeeded() {
        if (hasNotificationAccess() && !OpsNotificationListenerService.connectionState.value) {
            NotificationListenerService.requestRebind(
                ComponentName(getApplication(), OpsNotificationListenerService::class.java)
            )
        }
    }

    fun deleteNotification(entity: NotificationEntity) {
        viewModelScope.launch {
            dao.deleteById(entity.id)
            OpsWidget.updateAll(getApplication())
            _effects.emit(UiEffect.ShowUndoDelete(listOf(entity)))
        }
    }

    fun deleteSelected(entities: List<NotificationEntity>) {
        if (entities.isEmpty()) return
        viewModelScope.launch {
            dao.deleteByIds(entities.map { it.id })
            OpsWidget.updateAll(getApplication())
            _effects.emit(UiEffect.ShowUndoDelete(entities))
        }
    }

    fun restoreNotifications(entities: List<NotificationEntity>) {
        if (entities.isEmpty()) return
        viewModelScope.launch {
            dao.insertAll(entities)
            OpsWidget.updateAll(getApplication())
        }
    }

    fun starSelected(ids: Set<Long>, starred: Boolean) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            dao.setStarredBatch(ids.toList(), starred)
        }
    }

    fun deleteAllNotifications() {
        viewModelScope.launch {
            dao.deleteAll()
            OpsWidget.updateAll(getApplication())
            _effects.emit(UiEffect.ShowMessage("Historial eliminado"))
        }
    }

    fun markAsRead(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            dao.markAsRead(ids)
            OpsWidget.updateAll(getApplication())
        }
    }

    fun toggleStar(id: Long, currentStarred: Boolean) {
        viewModelScope.launch {
            dao.setStarred(id, !currentStarred)
        }
    }

    fun updateNote(id: Long, note: String) {
        viewModelScope.launch {
            dao.updateNote(id, note)
        }
    }

    fun updateSearchQuery(query: String) {
        _filterState.update { it.copy(searchQuery = query) }
    }

    fun updatePriorityFilter(priority: String?) {
        _filterState.update { it.copy(selectedPriority = priority) }
    }

    fun updateReadFilter(readFilter: ReadFilter) {
        _filterState.update { it.copy(readFilter = readFilter) }
    }

    fun updateDateRangeFilter(dateRangeFilter: DateRangeFilter) {
        _filterState.update { it.copy(dateRangeFilter = dateRangeFilter) }
    }

    fun exportCsv(uri: Uri) {
        val snapshot = notifications.value
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val content = buildCsvContent(snapshot)
                val resolver = getApplication<Application>().contentResolver
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray())
                } ?: error("No se pudo abrir el destino")
                _effects.emit(UiEffect.ShowMessage("CSV exportado (${snapshot.size} alertas)"))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _effects.emit(UiEffect.ShowMessage("Error al exportar CSV"))
            }
        }
    }
}
