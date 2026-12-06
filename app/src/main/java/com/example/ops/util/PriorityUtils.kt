package com.example.ops.util

import androidx.compose.ui.graphics.Color

fun priorityFromTitle(title: String): String? = when {
    title.startsWith("P1", ignoreCase = true) -> "P1"
    title.startsWith("P2", ignoreCase = true) -> "P2"
    title.startsWith("P3", ignoreCase = true) -> "P3"
    title.startsWith("P4", ignoreCase = true) -> "P4"
    title.startsWith("P5", ignoreCase = true) -> "P5"
    else -> null
}

fun priorityColor(title: String): Color = when (priorityFromTitle(title)) {
    "P1" -> Color(0xFFB71C1C)
    "P2" -> Color(0xFFF57F17)
    "P3" -> Color(0xFF1565C0)
    "P4" -> Color(0xFF2E7D32)
    "P5" -> Color(0xFF546E7A)
    else -> Color(0xFF546E7A)
}

fun serviceNameFromTitle(title: String): String {
    val match = Regex("^P[1-5][:\\-\\s]+(.+)", RegexOption.IGNORE_CASE).find(title)
    return (match?.groupValues?.get(1) ?: title).trim().take(30)
}
