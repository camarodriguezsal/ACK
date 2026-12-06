package com.example.ops.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ops.util.priorityColor

private val priorities = listOf("P1", "P2", "P3", "P4", "P5")

@OptIn(ExperimentalMaterial3Api::class)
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
            placeholder = { Text("Buscar alertas...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (filterState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Limpiar")
                    }
                }
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(priorities) { priority ->
                val color = priorityColor("$priority ")
                FilterChip(
                    selected = filterState.selectedPriority == priority,
                    onClick = {
                        onPriorityChange(if (filterState.selectedPriority == priority) null else priority)
                    },
                    label = { Text(priority) },
                    leadingIcon = {
                        androidx.compose.foundation.Canvas(
                            modifier = Modifier.size(8.dp)
                        ) { drawCircle(color) }
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = color.copy(alpha = 0.2f),
                        selectedLabelColor = color
                    )
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = filterState.readFilter == ReadFilter.ALL,
                    onClick = { onReadFilterChange(ReadFilter.ALL) },
                    label = { Text("Todas") }
                )
            }
            item {
                FilterChip(
                    selected = filterState.readFilter == ReadFilter.UNREAD,
                    onClick = { onReadFilterChange(ReadFilter.UNREAD) },
                    label = { Text("No leídas") }
                )
            }
            item {
                FilterChip(
                    selected = filterState.readFilter == ReadFilter.STARRED,
                    onClick = { onReadFilterChange(ReadFilter.STARRED) },
                    label = { Text("Destacadas") }
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = filterState.dateRangeFilter == DateRangeFilter.ALL,
                    onClick = { onDateRangeChange(DateRangeFilter.ALL) },
                    label = { Text("Siempre") }
                )
            }
            item {
                FilterChip(
                    selected = filterState.dateRangeFilter == DateRangeFilter.TODAY,
                    onClick = { onDateRangeChange(DateRangeFilter.TODAY) },
                    label = { Text("Hoy") }
                )
            }
            item {
                FilterChip(
                    selected = filterState.dateRangeFilter == DateRangeFilter.WEEK,
                    onClick = { onDateRangeChange(DateRangeFilter.WEEK) },
                    label = { Text("Esta semana") }
                )
            }
            item {
                FilterChip(
                    selected = filterState.dateRangeFilter == DateRangeFilter.MONTH,
                    onClick = { onDateRangeChange(DateRangeFilter.MONTH) },
                    label = { Text("Este mes") }
                )
            }
        }
    }
}
