package com.example.ops.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ops.data.AppSettings
import com.example.ops.ui.theme.OpsTheme
import com.example.ops.ui.theme.ThemeMode

private val DAY_LABELS = listOf("Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb")
private val THEME_OPTIONS = listOf(
    ThemeMode.SYSTEM to "Sistema",
    ThemeMode.LIGHT to "Claro",
    ThemeMode.DARK to "Oscuro"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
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
    onSetThemeMode: (ThemeMode) -> Unit,
    onDeleteAll: () -> Unit,
    modifier: Modifier = Modifier,
    navigationBar: @Composable () -> Unit = {}
) {
    var showConfirmDialog by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        bottomBar = navigationBar,
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                title = { Text("Ajustes") }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = innerPadding.calculateBottomPadding() + 24.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SettingsSectionCard(title = "Apariencia") {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        THEME_OPTIONS.forEachIndexed { index, (mode, label) ->
                            SegmentedButton(
                                selected = settings.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = THEME_OPTIONS.size
                                )
                            ) {
                                Text(label)
                            }
                        }
                    }
                }

                SettingsSectionCard(title = "General y filtrado") {
                    SettingsSwitchRow(
                        title = "App habilitada",
                        subtitle = "Interceptar y procesar notificaciones de OpsGenie y Jira",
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = settings.randomProbability,
                            onValueChange = onSetProbability
                        )
                    }
                }

                SettingsSectionCard(title = "Horario de guardia") {
                    SettingsSwitchRow(
                        title = "Activar horario",
                        subtitle = "Solo procesar alertas dentro de un rango horario",
                        checked = settings.scheduleEnabled,
                        onCheckedChange = onSetScheduleEnabled
                    )

                    if (settings.scheduleEnabled) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Inicio: %02d:00".format(settings.scheduleStartHour),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = settings.scheduleStartHour.toFloat(),
                            onValueChange = { onSetScheduleStart(it.toInt()) },
                            valueRange = 0f..23f,
                            steps = 22
                        )
                        Text(
                            text = "Fin: %02d:00".format(settings.scheduleEndHour),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = settings.scheduleEndHour.toFloat(),
                            onValueChange = { onSetScheduleEnd(it.toInt()) },
                            valueRange = 0f..23f,
                            steps = 22
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Días activos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(DAY_LABELS.size, key = { it }) { dayIndex ->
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
                    }
                }

                SettingsSectionCard(title = "Retraso de ACK") {
                    SettingsSwitchRow(
                        title = "ACK con espera fija",
                        subtitle = "Esperar unos segundos antes de hacer ACK automático",
                        checked = settings.delayEnabled,
                        onCheckedChange = onSetDelayEnabled
                    )

                    if (settings.delayEnabled) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Espera: ${settings.delaySeconds}s",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = settings.delaySeconds.toFloat(),
                            onValueChange = { onSetDelaySeconds(it.toInt()) },
                            valueRange = 1f..60f,
                            steps = 58
                        )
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = min.toFloat(),
                            onValueChange = { onSetRandomDelayMin(it.toInt().coerceAtMost(max - 1)) },
                            valueRange = 1f..59f,
                            steps = 57
                        )
                        Text(
                            text = "Máximo: ${max}s",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = max.toFloat(),
                            onValueChange = { onSetRandomDelayMax(it.toInt().coerceAtLeast(min + 1)) },
                            valueRange = 2f..60f,
                            steps = 57
                        )
                    }
                }

                SettingsSectionCard(title = "Datos") {
                    Button(
                        onClick = { showConfirmDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Eliminar todas las notificaciones")
                    }
                }
            }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("¿Eliminar todo?") },
            text = { Text("Se borrarán todas las notificaciones guardadas. Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteAll()
                        showConfirmDialog = false
                    }
                ) {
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
private fun SettingsSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), content = content)
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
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

@Preview(name = "Settings Light", showBackground = true)
@Preview(name = "Settings Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    OpsTheme(themeMode = ThemeMode.SYSTEM, dynamicColor = false) {
        SettingsScreen(
            settings = AppSettings(
                isEnabled = true,
                isRandomMode = false,
                randomProbability = 0.5f,
                scheduleEnabled = true,
                scheduleStartHour = 9,
                scheduleEndHour = 18,
                scheduleActiveDays = setOf(1, 2, 3, 4, 5),
                delayEnabled = true,
                delaySeconds = 10,
                randomDelayEnabled = false,
                randomDelayMinSeconds = 5,
                randomDelayMaxSeconds = 30,
                themeMode = ThemeMode.SYSTEM
            ),
            onSetEnabled = {},
            onSetRandomMode = {},
            onSetProbability = {},
            onSetScheduleEnabled = {},
            onSetScheduleStart = {},
            onSetScheduleEnd = {},
            onSetScheduleDays = {},
            onSetDelayEnabled = {},
            onSetDelaySeconds = {},
            onSetRandomDelayEnabled = {},
            onSetRandomDelayMin = {},
            onSetRandomDelayMax = {},
            onSetThemeMode = {},
            onDeleteAll = {}
        )
    }
}
