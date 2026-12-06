package com.example.ops.ui

import android.app.Application
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ops.data.AppSettings
import com.example.ops.data.NotificationDatabase
import com.example.ops.data.NotificationEntity
import com.example.ops.data.SettingsRepository
import com.example.ops.service.OpsNotificationListenerService
import com.example.ops.util.priorityFromTitle
import com.example.ops.util.serviceNameFromTitle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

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

class NotificationViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = NotificationDatabase.getInstance(application).notificationDao()
    private val settingsRepo = SettingsRepository(application)

    val notifications: StateFlow<List<NotificationEntity>> = dao
        .getAllOrderedByDate()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val unreadCount: StateFlow<Int> = dao
        .getUnreadCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _filterState = MutableStateFlow(FilterState())
    val filterState: StateFlow<FilterState> = _filterState.asStateFlow()

    val filteredNotifications: StateFlow<List<NotificationEntity>> = combine(
        notifications, filterState
    ) { list, filter ->
        val now = System.currentTimeMillis()
        val oneDayMs = 86_400_000L
        list.filter { notification ->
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
                DateRangeFilter.TODAY -> {
                    val cal = Calendar.getInstance()
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    notification.timestamp >= cal.timeInMillis
                }
                DateRangeFilter.WEEK -> notification.timestamp >= now - 7 * oneDayMs
                DateRangeFilter.MONTH -> notification.timestamp >= now - 30 * oneDayMs
            }
            matchesQuery && matchesPriority && matchesReadFilter && matchesDateRange
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val stats: StateFlow<AlertStats?> = notifications.map { list ->
        if (list.isEmpty()) return@map null

        val byPriority = mutableMapOf<String, Int>()
        val byHour = mutableMapOf<Int, Int>()
        val serviceCount = mutableMapOf<String, Int>()
        list.forEach { n ->
            val p = priorityFromTitle(n.title) ?: "Otro"
            byPriority[p] = (byPriority[p] ?: 0) + 1

            val cal = Calendar.getInstance().apply { timeInMillis = n.timestamp }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            byHour[hour] = (byHour[hour] ?: 0) + 1

            val service = serviceNameFromTitle(n.title)
            serviceCount[service] = (serviceCount[service] ?: 0) + 1
        }

        val ackedCount = list.count { it.ackTriggered }
        val unread = list.count { !it.isRead }

        val now = System.currentTimeMillis()
        val oneDayMs = 86_400_000L
        val thisWeekStart = now - 7 * oneDayMs
        val lastWeekStart = now - 14 * oneDayMs
        val thisWeekCount = list.count { it.timestamp >= thisWeekStart }
        val lastWeekCount = list.count { it.timestamp in lastWeekStart until thisWeekStart }

        val sorted = list.sortedBy { it.timestamp }
        val avgTimeBetweenAlertsMinutes = if (sorted.size < 2) null else {
            sorted.zipWithNext { a, b -> (b.timestamp - a.timestamp).toDouble() }
                .average() / 60_000.0
        }

        val byService = serviceCount.entries
            .sortedByDescending { it.value }
            .take(5)
            .associate { it.key to it.value }

        AlertStats(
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
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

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
        randomDelayMaxSeconds = settingsRepo.randomDelayMaxSeconds
    )

    fun setEnabled(value: Boolean) {
        settingsRepo.isEnabled = value
        _settings.value = loadSettings()
    }

    fun setRandomMode(value: Boolean) {
        settingsRepo.isRandomMode = value
        _settings.value = loadSettings()
    }

    fun setRandomProbability(value: Float) {
        settingsRepo.randomProbability = value
        _settings.value = loadSettings()
    }

    fun setScheduleEnabled(value: Boolean) {
        settingsRepo.scheduleEnabled = value
        _settings.value = loadSettings()
    }

    fun setScheduleStartHour(value: Int) {
        settingsRepo.scheduleStartHour = value
        _settings.value = loadSettings()
    }

    fun setScheduleEndHour(value: Int) {
        settingsRepo.scheduleEndHour = value
        _settings.value = loadSettings()
    }

    fun setScheduleActiveDays(value: Set<Int>) {
        settingsRepo.scheduleActiveDays = value
        _settings.value = loadSettings()
    }

    fun setDelayEnabled(value: Boolean) {
        settingsRepo.delayEnabled = value
        _settings.value = loadSettings()
    }

    fun setDelaySeconds(value: Int) {
        settingsRepo.delaySeconds = value
        _settings.value = loadSettings()
    }

    fun setRandomDelayEnabled(value: Boolean) {
        settingsRepo.randomDelayEnabled = value
        _settings.value = loadSettings()
    }

    fun setRandomDelayMin(value: Int) {
        settingsRepo.randomDelayMinSeconds = value
        _settings.value = loadSettings()
    }

    fun setRandomDelayMax(value: Int) {
        settingsRepo.randomDelayMaxSeconds = value
        _settings.value = loadSettings()
    }

    val todayCount: StateFlow<Int> = notifications.map { list ->
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        list.count { it.timestamp >= cal.timeInMillis }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val listenerConnected: StateFlow<Boolean> =
        OpsNotificationListenerService.connectionState
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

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

    fun deleteNotification(id: Long) = viewModelScope.launch { dao.deleteById(id) }

    fun deleteSelected(ids: Set<Long>) = viewModelScope.launch { dao.deleteByIds(ids.toList()) }

    fun starSelected(ids: Set<Long>, starred: Boolean) = viewModelScope.launch {
        dao.setStarredBatch(ids.toList(), starred)
    }

    fun deleteAllNotifications() = viewModelScope.launch { dao.deleteAll() }

    fun markAsRead(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch { dao.markAsRead(ids) }
    }

    fun toggleStar(id: Long, currentStarred: Boolean) = viewModelScope.launch {
        dao.setStarred(id, !currentStarred)
    }

    fun updateNote(id: Long, note: String) = viewModelScope.launch {
        dao.updateNote(id, note)
    }

    fun updateSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun updatePriorityFilter(priority: String?) {
        _filterState.value = _filterState.value.copy(selectedPriority = priority)
    }

    fun updateReadFilter(readFilter: ReadFilter) {
        _filterState.value = _filterState.value.copy(readFilter = readFilter)
    }

    fun updateDateRangeFilter(dateRangeFilter: DateRangeFilter) {
        _filterState.value = _filterState.value.copy(dateRangeFilter = dateRangeFilter)
    }

    fun buildCsvContent(items: List<NotificationEntity>): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val sb = StringBuilder("Fecha,Titulo,Descripcion,ACK,Leida,Destacada,Nota\n")
        items.forEach { n ->
            val date = sdf.format(Date(n.timestamp))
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
}
