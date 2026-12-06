package com.example.ops.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.ops.ui.theme.LocalOpsExtendedColors
import com.example.ops.ui.theme.OpsExtendedColors

private val SERVICE_NAME_REGEX = Regex("^P[1-5][:\\-\\s]+(.+)", RegexOption.IGNORE_CASE)

fun priorityFromTitle(title: String): String? = when {
    title.startsWith("P1", ignoreCase = true) -> "P1"
    title.startsWith("P2", ignoreCase = true) -> "P2"
    title.startsWith("P3", ignoreCase = true) -> "P3"
    title.startsWith("P4", ignoreCase = true) -> "P4"
    title.startsWith("P5", ignoreCase = true) -> "P5"
    else -> null
}

fun OpsExtendedColors.priorityColorFor(titleOrPriority: String): Color =
    when (priorityFromTitle(titleOrPriority)) {
        "P1" -> priorityP1
        "P2" -> priorityP2
        "P3" -> priorityP3
        "P4" -> priorityP4
        "P5" -> priorityP5
        else -> priorityP5
    }

@Composable
fun priorityColor(titleOrPriority: String): Color =
    LocalOpsExtendedColors.current.priorityColorFor(titleOrPriority)

fun serviceNameFromTitle(title: String): String {
    val match = SERVICE_NAME_REGEX.find(title)
    return (match?.groupValues?.get(1) ?: title).trim().take(30)
}
