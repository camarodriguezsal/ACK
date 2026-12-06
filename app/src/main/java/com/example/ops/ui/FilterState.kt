package com.example.ops.ui

data class FilterState(
    val searchQuery: String = "",
    val selectedPriority: String? = null,
    val readFilter: ReadFilter = ReadFilter.ALL,
    val dateRangeFilter: DateRangeFilter = DateRangeFilter.ALL
)

enum class ReadFilter { ALL, UNREAD, STARRED }

enum class DateRangeFilter { ALL, TODAY, WEEK, MONTH }
