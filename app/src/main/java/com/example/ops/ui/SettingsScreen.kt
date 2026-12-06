package com.example.ops.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ops.data.AppSettings

private val DAY_LABELS = listOf("Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onSetRandomMode: (Boolean) -> Unit,
    onSetProbability: (Float) -> Unit,
    onSetScheduleEnabled: (Boolean) -> Unit,
    onSetScheduleStart: (Int) -> Unit,
    onSetScheduleEnd: (Int) -> Unit,
    onSetScheduleDays: (Set<Int>) -> Unit,
    onSetDelayEnabled: (Boolean) -> Unit,
    onSetDelaySeconds: (Int) -> Unit,
    onSetRandomDelayEnabled: (Boolean) -> Unit,
    onSetRandomDelayMin: (Int) -> Unit,
    onSetRandomDelayMax: (Int) -> Unit,
    onDeleteAll: () -> Unit
) {
    var showConfirmDialog by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configuraciones") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(Modifier.height(8.dp))

            SettingsSwitchRow(
                title = "App habilitada",
                subtitle = "Interceptar y procesar notificaciones de OpsGenie",
                checked = settings.isEnabled,
                onCheckedChange = onSetEnabled
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            SettingsSwitchRow(
                title = "Modo aleatorio",
                subtitle = "Procesar solo algunas alertas aleatoriamente",
                checked = settings.isRandomMode,
                onCheckedChange = onSetRandomMode
            )

            if (settings.isRandomMode) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Probabilidad de atender: ${(settings.randomProbability * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Slider(
                    value = settings.randomProbability,
                    onValueChange = onSetProbability,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Spacer(Modifier.height(4.dp))
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            SettingsSwitchRow(
                title = "Horario de guardia",
                subtitle = "Solo procesar alertas dentro de un horario definido",
                checked = settings.scheduleEnabled,
                onCheckedChange = onSetScheduleEnabled
            )

            if (settings.scheduleEnabled) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Inicio: %02d:00".format(settings.scheduleStartHour),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Slider(
                    value = settings.scheduleStartHour.toFloat(),
                    onValueChange = { onSetScheduleStart(it.toInt()) },
                    valueRange = 0f..23f,
                    steps = 22,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Fin: %02d:00".format(settings.scheduleEndHour),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Slider(
                    value = settings.scheduleEndHour.toFloat(),
                    onValueChange = { onSetScheduleEnd(it.toInt()) },
                    valueRange = 0f..23f,
                    steps = 22,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Días activos",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    items(DAY_LABELS.size) { dayIndex ->
                        FilterChip(
                            selected = dayIndex in settings.scheduleActiveDays,
                            onClick = {
                                val updated = settings.scheduleActiveDays.toMutableSet()
                                if (dayIndex in updated) updated.remove(dayIndex) else updated.add(dayIndex)
                                onSetScheduleDays(updated)
                            },
                            label = { Text(DAY_LABELS[dayIndex]) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            SettingsSwitchRow(
                title = "ACK con espera",
                subtitle = "Esperar unos segundos antes de hacer ACK automático",
                checked = settings.delayEnabled,
                onCheckedChange = onSetDelayEnabled
            )

            if (settings.delayEnabled) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Espera: ${settings.delaySeconds}s",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Slider(
                    value = settings.delaySeconds.toFloat(),
                    onValueChange = { onSetDelaySeconds(it.toInt()) },
                    valueRange = 1f..60f,
                    steps = 58,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Spacer(Modifier.height(4.dp))
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            SettingsSwitchRow(
                title = "ACK con espera aleatoria",
                subtitle = "Esperar un tiempo aleatorio dentro de un rango antes de hacer ACK",
                checked = settings.randomDelayEnabled,
                onCheckedChange = onSetRandomDelayEnabled
            )

            if (settings.randomDelayEnabled) {
                Spacer(Modifier.height(4.dp))
                val min = settings.randomDelayMinSeconds
                val max = settings.randomDelayMaxSeconds.coerceAtLeast(min + 1)
                Text(
                    text = "Mínimo: ${min}s",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Slider(
                    value = min.toFloat(),
                    onValueChange = { onSetRandomDelayMin(it.toInt().coerceAtMost(max - 1)) },
                    valueRange = 1f..59f,
                    steps = 57,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Text(
                    text = "Máximo: ${max}s",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Slider(
                    value = max.toFloat(),
                    onValueChange = { onSetRandomDelayMax(it.toInt().coerceAtLeast(min + 1)) },
                    valueRange = 2f..60f,
                    steps = 57,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Spacer(Modifier.height(4.dp))
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = { showConfirmDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Eliminar todas las notificaciones")
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("¿Eliminar todo?") },
            text = { Text("Se borrarán todas las notificaciones guardadas. Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteAll()
                    showConfirmDialog = false
                }) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
