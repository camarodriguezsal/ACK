package com.example.ops.ui.components

import android.content.Intent
import android.content.res.Configuration
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ops.data.NotificationEntity
import com.example.ops.ui.theme.LocalOpsExtendedColors
import com.example.ops.ui.theme.OpsTheme
import com.example.ops.ui.theme.ThemeMode
import com.example.ops.util.priorityColor
import com.example.ops.util.priorityFromTitle
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val ALERT_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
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
    modifier: Modifier = Modifier
) {
    val dismissState = rememberSwipeToDismissBoxState(
        positionalThreshold = { totalDistance -> totalDistance * 0.65f },
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart && !isSelectionMode) {
                onDelete()
                true
            } else {
                false
            }
        }
    )

    val a11yActions = remember(notification.isStarred, isSelectionMode) {
        buildList {
            if (!isSelectionMode) {
                add(
                    CustomAccessibilityAction("Eliminar alerta") {
                        onDelete()
                        true
                    }
                )
            }
            add(
                CustomAccessibilityAction(
                    if (notification.isStarred) "Quitar destacado" else "Destacar alerta"
                ) {
                    onToggleStar()
                    true
                }
            )
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier.semantics { customActions = a11yActions },
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = !isSelectionMode,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.error)
                    .padding(end = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Eliminar",
                    tint = MaterialTheme.colorScheme.onError
                )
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
            onTap = onTap
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlertCard(
    notification: NotificationEntity,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onToggleStar: () -> Unit,
    onUpdateNote: (String) -> Unit,
    onLongPress: () -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val extendedColors = LocalOpsExtendedColors.current
    val pColor = priorityColor(notification.title)
    val priorityLabel = remember(notification.title) { priorityFromTitle(notification.title) }
    val timeText = remember(notification.timestamp) {
        Instant.ofEpochMilli(notification.timestamp)
            .atZone(ZoneId.systemDefault())
            .format(ALERT_TIME_FORMATTER)
    }
    var showNoteDialog by rememberSaveable { mutableStateOf(false) }
    var noteText by rememberSaveable(notification.note) { mutableStateOf(notification.note) }

    val shareText = remember(notification, timeText, priorityLabel) {
        val ack = if (notification.ackTriggered) "Sí" else "No"
        val priority = priorityLabel ?: "?"
        "[$timeText] ${notification.title}\n${notification.body}\nACK: $ack | Prioridad: $priority"
    }

    val cardShape = RoundedCornerShape(16.dp)

    Card(
        shape = cardShape,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isSelected) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, cardShape)
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                },
                onClick = onTap
            ),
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
                .padding(start = 12.dp, top = 12.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (isSelectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                    contentDescription = if (isSelected) "Seleccionada" else "No seleccionada",
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(22.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(pColor.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = priorityLabel ?: "•",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = pColor
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp),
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
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
                if (notification.body.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = notification.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
                if (notification.note.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Nota: ${notification.note}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (notification.ackTriggered) "ACK ✓" else "ACK pendiente",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = if (notification.ackTriggered) extendedColors.ackSuccess else extendedColors.ackPending
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, "Compartir alerta"))
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Compartir alerta",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { showNoteDialog = true }) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Editar nota",
                                tint = if (notification.note.isNotEmpty()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onToggleStar) {
                            Icon(
                                imageVector = if (notification.isStarred) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = if (notification.isStarred) "Quitar destacado" else "Destacar alerta",
                                tint = if (notification.isStarred) extendedColors.starred else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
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
                TextButton(
                    onClick = {
                        onUpdateNote(noteText)
                        showNoteDialog = false
                    }
                ) {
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

@Preview(name = "AlertCard Light", showBackground = true)
@Preview(name = "AlertCard Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun AlertCardPreview() {
    OpsTheme(themeMode = ThemeMode.SYSTEM, dynamicColor = false) {
        AlertCard(
            notification = NotificationEntity(
                id = 1L,
                title = "P1: Checkout API 5xx spike",
                body = "Error rate exceeded 5% in us-east-1 cluster",
                packageName = "com.ifountain.opsgenie",
                timestamp = 1_760_000_000_000L,
                ackTriggered = true,
                isRead = false,
                isStarred = true,
                note = "Revisando rollback con equipo SRE",
                source = "OpsGenie",
                occurrences = 3
            ),
            isSelected = false,
            isSelectionMode = false,
            onToggleStar = {},
            onUpdateNote = {},
            onLongPress = {},
            onTap = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
