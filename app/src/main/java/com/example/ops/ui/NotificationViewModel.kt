package com.example.ops.ui

import android.app.Application
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ops.data.AppSettings
import com.example.ops.data.NotificationDatabase
import com.example.ops.data.NotificationEntity
import com.example.ops.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NotificationViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = NotificationDatabase.getInstance(application).notificationDao()
    private val settingsRepo = SettingsRepository(application)

    val notifications: StateFlow<List<NotificationEntity>> = dao
        .getAllOrderedByDate()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun loadSettings() = AppSettings(
        isEnabled = settingsRepo.isEnabled,
        isRandomMode = settingsRepo.isRandomMode,
        randomProbability = settingsRepo.randomProbability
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

    fun hasNotificationAccess(): Boolean =
        NotificationManagerCompat
            .getEnabledListenerPackages(getApplication())
            .contains(getApplication<Application>().packageName)

    fun deleteNotification(id: Long) = viewModelScope.launch { dao.deleteById(id) }

    fun deleteAllNotifications() = viewModelScope.launch { dao.deleteAll() }

    fun buildCsvContent(items: List<NotificationEntity>): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val sb = StringBuilder("Fecha,Titulo,Descripcion,ACK\n")
        items.forEach { n ->
            val date = sdf.format(Date(n.timestamp))
            val title = "\"${n.title.replace("\"", "\"\"")}\""
            val body = "\"${n.body.replace("\"", "\"\"")}\""
            val ack = if (n.ackTriggered) "Si" else "No"
            sb.appendLine("$date,$title,$body,$ack")
        }
        return sb.toString()
    }
}
