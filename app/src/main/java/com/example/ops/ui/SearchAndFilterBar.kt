package com.example.ops.ui

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ops.ui.theme.OpsTheme
import com.example.ops.ui.theme.ThemeMode
import com.example.ops.util.priorityColor

private val priorities = listOf("P1", "P2", "P3", "P4", "P5")

@Composable
fun SearchAndFilterBar(
    filterState: FilterState,
    onQueryChange: (String) -> Unit,
    onPriorityChange: (String?) -> Unit,
    onReadFilterChange: (ReadFilter) -> Unit,
    onDateRangeChange: (DateRangeFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = filterState.searchQuery,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            placeholder = { Text("Buscar alertas...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (filterState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Limpiar búsqueda")
                    }
                }
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(priorities, key = { it }) { priority ->
                val color = priorityColor(priority)
                val selected = filterState.selectedPriority == priority
                FilterChip(
                    selected = selected,
                    onClick = {
                        onPriorityChange(if (selected) null else priority)
                    },
                    label = { Text(priority) },
                    leadingIcon = {
                        Canvas(modifier = Modifier.size(8.dp)) { drawCircle(color) }
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = color.copy(alpha = 0.2f),
                        selectedLabelColor = color
                    )
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "read_all") {
                SelectableFilterChip(
                    selected = filterState.readFilter == ReadFilter.ALL,
                    label = "Todas",
                    onClick = { onReadFilterChange(ReadFilter.ALL) }
                )
            }
            item(key = "read_unread") {
                SelectableFilterChip(
                    selected = filterState.readFilter == ReadFilter.UNREAD,
                    label = "No leídas",
                    onClick = { onReadFilterChange(ReadFilter.UNREAD) }
                )
            }
            item(key = "read_starred") {
                SelectableFilterChip(
                    selected = filterState.readFilter == ReadFilter.STARRED,
                    label = "Destacadas",
                    onClick = { onReadFilterChange(ReadFilter.STARRED) }
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "date_all") {
                SelectableFilterChip(
                    selected = filterState.dateRangeFilter == DateRangeFilter.ALL,
                    label = "Siempre",
                    onClick = { onDateRangeChange(DateRangeFilter.ALL) }
                )
            }
            item(key = "date_today") {
                SelectableFilterChip(
                    selected = filterState.dateRangeFilter == DateRangeFilter.TODAY,
                    label = "Hoy",
                    onClick = { onDateRangeChange(DateRangeFilter.TODAY) }
                )
            }
            item(key = "date_week") {
                SelectableFilterChip(
                    selected = filterState.dateRangeFilter == DateRangeFilter.WEEK,
                    label = "Esta semana",
                    onClick = { onDateRangeChange(DateRangeFilter.WEEK) }
                )
            }
            item(key = "date_month") {
                SelectableFilterChip(
                    selected = filterState.dateRangeFilter == DateRangeFilter.MONTH,
                    label = "Este mes",
                    onClick = { onDateRangeChange(DateRangeFilter.MONTH) }
                )
            }
        }
    }
}

@Composable
private fun SelectableFilterChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        label = { Text(label) },
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize)
                )
            }
        } else {
            null
        }
    )
}

@Preview(name = "SearchAndFilterBar Light", showBackground = true)
@Preview(name = "SearchAndFilterBar Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun SearchAndFilterBarPreview() {
    OpsTheme(themeMode = ThemeMode.SYSTEM, dynamicColor = false) {
        SearchAndFilterBar(
            filterState = FilterState(
                searchQuery = "checkout",
                selectedPriority = "P1",
                readFilter = ReadFilter.UNREAD,
                dateRangeFilter = DateRangeFilter.TODAY
            ),
            onQueryChange = {},
            onPriorityChange = {},
            onReadFilterChange = {},
            onDateRangeChange = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
