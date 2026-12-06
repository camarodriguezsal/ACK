package com.example.ops.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ops.ui.theme.OpsTheme
import com.example.ops.ui.theme.ThemeMode
import com.example.ops.util.priorityColor
import kotlin.math.roundToInt

private val ORDERED_PRIORITIES = listOf("P1", "P2", "P3", "P4", "P5", "Otro")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    stats: AlertStats?,
    modifier: Modifier = Modifier,
    navigationBar: @Composable () -> Unit = {}
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        bottomBar = navigationBar,
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                title = { Text("Estadísticas") }
            )
        }
    ) { innerPadding ->
        if (stats == null || stats.total == 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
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
                            imageVector = Icons.Outlined.BarChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Sin estadísticas aún",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Cuando lleguen alertas, aquí verás métricas de ACK, prioridades y horarios pico.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
            return@Scaffold
        }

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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        label = "Total alertas",
                        value = stats.total.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        label = "Tasa ACK",
                        value = "${(stats.ackedRate * 100).roundToInt()}%",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        label = "Leídas",
                        value = stats.readCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        label = "Sin leer",
                        value = stats.unreadCount.toString(),
                        modifier = Modifier.weight(1f),
                        highlight = stats.unreadCount > 0
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        label = "Esta semana",
                        value = stats.thisWeekCount.toString(),
                        modifier = Modifier.weight(1f),
                        highlight = stats.thisWeekCount > stats.lastWeekCount
                    )
                    StatCard(
                        label = "Semana anterior",
                        value = stats.lastWeekCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                }

                stats.avgTimeBetweenAlertsMinutes?.let { avg ->
                    val formatted = if (avg < 60) {
                        "${avg.roundToInt()}m"
                    } else {
                        "${(avg / 60).toInt()}h ${(avg % 60).roundToInt()}m"
                    }
                    StatCard(
                        label = "Tiempo promedio entre alertas",
                        value = formatted,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Por prioridad",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                val maxPriorityCount = (stats.byPriority.values.maxOrNull() ?: 1).coerceAtLeast(1)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ORDERED_PRIORITIES.forEach { priority ->
                            val count = stats.byPriority[priority] ?: 0
                            if (count == 0) return@forEach
                            MetricBarRow(
                                label = priority,
                                count = count,
                                fraction = count.toFloat() / maxPriorityCount,
                                barColor = priorityColor(priority),
                                barHeight = 8.dp
                            )
                        }
                    }
                }

                if (stats.byHour.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Alertas por hora del día",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val maxHourCount = (stats.byHour.values.maxOrNull() ?: 1).coerceAtLeast(1)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            (0..23).forEach { hour ->
                                val count = stats.byHour[hour] ?: 0
                                if (count == 0) return@forEach
                                MetricBarRow(
                                    label = "%02d:00".format(hour),
                                    count = count,
                                    fraction = count.toFloat() / maxHourCount,
                                    barColor = MaterialTheme.colorScheme.tertiary,
                                    barHeight = 6.dp
                                )
                            }
                        }
                    }
                }

                if (stats.byService.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Top servicios",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val maxServiceCount = (stats.byService.values.maxOrNull() ?: 1).coerceAtLeast(1)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            stats.byService.entries.forEach { (service, count) ->
                                MetricBarRow(
                                    label = service,
                                    count = count,
                                    fraction = count.toFloat() / maxServiceCount,
                                    barColor = MaterialTheme.colorScheme.primary,
                                    barHeight = 6.dp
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
private fun MetricBarRow(
    label: String,
    count: Int,
    fraction: Float,
    barColor: Color,
    barHeight: Dp
) {
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(barHeight / 2))
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(barHeight)
                    .clip(RoundedCornerShape(barHeight / 2))
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.semantics(mergeDescendants = true) {},
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = if (highlight) MaterialTheme.colorScheme.onErrorContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (highlight) MaterialTheme.colorScheme.onErrorContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(name = "Stats Light", showBackground = true)
@Preview(name = "Stats Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun StatsScreenPreview() {
    OpsTheme(themeMode = ThemeMode.SYSTEM, dynamicColor = false) {
        StatsScreen(
            stats = AlertStats(
                total = 24,
                byPriority = mapOf("P1" to 4, "P2" to 10, "P3" to 7, "Otro" to 3),
                ackedCount = 21,
                ackedRate = 0.875f,
                readCount = 20,
                unreadCount = 4,
                byHour = mapOf(9 to 5, 14 to 9, 22 to 3),
                thisWeekCount = 15,
                lastWeekCount = 9,
                avgTimeBetweenAlertsMinutes = 75.0,
                byService = mapOf("Checkout API" to 8, "Auth Service" to 5)
            )
        )
    }
}
