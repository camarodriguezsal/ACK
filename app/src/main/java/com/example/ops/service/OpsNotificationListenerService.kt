package com.example.ops.service

import android.app.Notification
import android.app.PendingIntent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.ops.data.NotificationDatabase
import com.example.ops.data.NotificationEntity
import com.example.ops.data.SettingsRepository
import com.example.ops.widget.OpsWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar
import kotlin.random.Random

class OpsNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dbMutex = Mutex()
    private val priorityRegex = Regex("^P[1-5].*", RegexOption.IGNORE_CASE)
    private val dao by lazy { NotificationDatabase.getInstance(applicationContext).notificationDao() }
    private lateinit var settings: SettingsRepository

    override fun onCreate() {
        super.onCreate()
        settings = SettingsRepository(applicationContext)
        LocalNotificationManager.createChannel(applicationContext)
        Log.d(TAG, "Service created")
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        _connectionState.value = true
        Log.d(TAG, "Listener connected")
        activeNotifications
            ?.filter { it.packageName == OPSGENIE_PACKAGE || it.packageName == JIRA_PACKAGE }
            ?.forEach { onNotificationPosted(it) }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _connectionState.value = false
        Log.w(TAG, "Listener disconnected")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val isOpsgenie = sbn.packageName == OPSGENIE_PACKAGE
        val isJira = sbn.packageName == JIRA_PACKAGE

        if (!isOpsgenie && !isJira) return

        val extras = sbn.notification.extras
        val title = extras.getString(Notification.EXTRA_TITLE).orEmpty()
        val body = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val source = if (isOpsgenie) "OpsGenie" else "Jira"

        Log.d(TAG, "$source notification received — title: \"$title\"")

        if (title.isBlank() && body.isBlank()) {
            Log.d(TAG, "Empty notification from $source — skipping")
            return
        }
        if (title.contains("already acknowledged", ignoreCase = true) ||
            body.contains("already acknowledged", ignoreCase = true)
        ) {
            Log.d(TAG, "Duplicate-ack notice from $source (\"$title\") — skipping")
            return
        }
        if (isOpsgenie && !title.matches(priorityRegex)) {
            Log.w(TAG, "Title \"$title\" does not match priority regex — skipping")
            return
        }
        if (!settings.isEnabled) {
            Log.d(TAG, "Service disabled — skipping")
            return
        }
        if (settings.isRandomMode && Random.nextFloat() > settings.randomProbability) {
            Log.d(TAG, "Random mode filtered out notification")
            return
        }
        if (settings.scheduleEnabled) {
            val cal = Calendar.getInstance()
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1
            val start = settings.scheduleStartHour
            val end = settings.scheduleEndHour
            val inRange = if (start <= end) hour in start until end
            else hour >= start || hour < end
            if (!inRange || dayOfWeek !in settings.scheduleActiveDays) {
                Log.d(TAG, "Outside guard schedule — skipping")
                return
            }
        }

        val ackAction = sbn.notification.actions?.firstOrNull { action ->
            val label = action.title?.toString()?.lowercase().orEmpty()
            label.contains("ack") || label.contains("acknowledge") ||
                label.contains("resolve") || label.contains("done")
        }.also { action ->
            if (action == null) {
                val actionLabels = sbn.notification.actions?.map { it.title } ?: emptyList()
                Log.w(TAG, "No ACK action found for \"$title\" — available actions: $actionLabels")
            }
        }

        val notifKey = sbn.key
        val postTime = sbn.postTime
        val packageName = sbn.packageName

        scope.launch {
            val unreadCountAfterInsert = dbMutex.withLock {
                val alreadyExists = dao.countByTimestampAndPackage(postTime, packageName) > 0
                if (!alreadyExists) {
                    val previous = dao.findRecentDuplicate(
                        packageName, title, body, postTime - DUPLICATE_WINDOW_MS
                    )
                    when {
                        previous == null -> dao.insert(
                            NotificationEntity(
                                title = title,
                                body = body,
                                packageName = packageName,
                                timestamp = postTime,
                                ackTriggered = false,
                                source = source
                            )
                        )
                        postTime > previous.timestamp -> {
                            Log.d(TAG, "Repeated alert \"$title\" — updating existing entry")
                            dao.updateAsRepeated(previous.id, postTime)
                        }
                        else -> Log.d(TAG, "Older copy of already tracked alert \"$title\" — ignoring")
                    }
                    dao.getUnreadCountOnce()
                } else {
                    Log.d(TAG, "Skipping duplicate notification: \"$title\"")
                    null
                }
            }

            if (unreadCountAfterInsert != null) {
                LocalNotificationManager.postUnreadBadge(applicationContext, unreadCountAfterInsert)
                OpsWidget.updateAll(applicationContext)
            }

            when {
                settings.randomDelayEnabled -> {
                    val min = settings.randomDelayMinSeconds
                    val max = settings.randomDelayMaxSeconds.coerceAtLeast(min + 1)
                    val wait = Random.nextInt(min, max)
                    Log.d(TAG, "Random delay ${wait}s (range ${min}-${max}s) before ACK for \"$title\"")
                    delay(wait * 1_000L)
                }
                settings.delayEnabled -> {
                    Log.d(TAG, "Waiting ${settings.delaySeconds}s before ACK for \"$title\"")
                    delay(settings.delaySeconds * 1_000L)
                }
            }

            if (ackAction != null) {
                try {
                    ackAction.actionIntent.send()
                    Log.d(TAG, "ACK triggered for \"$title\" ($source)")
                    dao.markAckTriggered(postTime, title)
                } catch (_: PendingIntent.CanceledException) {
                    Log.w(TAG, "ACK PendingIntent cancelled for \"$title\"")
                }
            } else {
                try {
                    cancelNotification(notifKey)
                    Log.d(TAG, "$source notification dismissed for \"$title\" (no ACK action available)")
                    dao.markAckTriggered(postTime, title)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Could not dismiss $source notification for \"$title\": ${e.message}")
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        _connectionState.value = false
        scope.cancel()
        Log.d(TAG, "Service destroyed")
    }

    companion object {
        const val OPSGENIE_PACKAGE = "com.ifountain.opsgenie"
        const val JIRA_PACKAGE = "com.atlassian.android.jira.core"
        private const val TAG = "OpsListener"
        private const val DUPLICATE_WINDOW_MS = 30 * 60 * 1000L

        private val _connectionState = MutableStateFlow(false)
        val connectionState: StateFlow<Boolean> = _connectionState.asStateFlow()
    }
}
