package com.example.ops.service

import android.app.Notification
import android.app.PendingIntent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.ops.data.NotificationDatabase
import com.example.ops.data.NotificationEntity
import com.example.ops.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.random.Random

class OpsNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val priorityRegex = Regex("^P[1-5].*", RegexOption.IGNORE_CASE)
    private lateinit var settings: SettingsRepository

    override fun onCreate() {
        super.onCreate()
        settings = SettingsRepository(applicationContext)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != OPSGENIE_PACKAGE) return

        val extras = sbn.notification.extras
        val title = extras.getString(Notification.EXTRA_TITLE).orEmpty()
        val body = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

        if (!title.matches(priorityRegex)) return
        if (!settings.isEnabled) return
        if (settings.isRandomMode && Random.nextFloat() > settings.randomProbability) return

        var ackTriggered = false
        sbn.notification.actions?.forEach { action ->
            val label = action.title?.toString()?.lowercase().orEmpty()
            if (label.contains("ack") || label.contains("acknowledge")) {
                try {
                    action.actionIntent.send()
                    ackTriggered = true
                } catch (_: PendingIntent.CanceledException) {}
                return@forEach
            }
        }

        scope.launch {
            NotificationDatabase.getInstance(applicationContext)
                .notificationDao()
                .insert(
                    NotificationEntity(
                        title = title,
                        body = body,
                        packageName = sbn.packageName,
                        timestamp = sbn.postTime,
                        ackTriggered = ackTriggered
                    )
                )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    companion object {
        const val OPSGENIE_PACKAGE = "com.ifountain.opsgenie"
    }
}
