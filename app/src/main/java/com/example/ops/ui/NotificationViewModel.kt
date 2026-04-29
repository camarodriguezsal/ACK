package com.example.ops.ui

import android.app.Application
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ops.data.NotificationDatabase
import com.example.ops.data.NotificationEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class NotificationViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = NotificationDatabase.getInstance(application).notificationDao()

    val notifications: StateFlow<List<NotificationEntity>> = dao
        .getAllOrderedByDate()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun hasNotificationAccess(): Boolean =
        NotificationManagerCompat
            .getEnabledListenerPackages(getApplication())
            .contains(getApplication<Application>().packageName)
}
