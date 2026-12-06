package com.example.ops.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)

val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)

@Immutable
data class OpsExtendedColors(
    val priorityP1: Color,
    val priorityP2: Color,
    val priorityP3: Color,
    val priorityP4: Color,
    val priorityP5: Color,
    val ackSuccess: Color,
    val ackPending: Color,
    val starred: Color
)

val LightOpsExtendedColors = OpsExtendedColors(
    priorityP1 = Color(0xFFB71C1C),
    priorityP2 = Color(0xFFC15800),
    priorityP3 = Color(0xFF1565C0),
    priorityP4 = Color(0xFF2E7D32),
    priorityP5 = Color(0xFF455A64),
    ackSuccess = Color(0xFF2E7D32),
    ackPending = Color(0xFFB71C1C),
    starred = Color(0xFFE69500)
)

val DarkOpsExtendedColors = OpsExtendedColors(
    priorityP1 = Color(0xFFEF9A9A),
    priorityP2 = Color(0xFFFFCC80),
    priorityP3 = Color(0xFF90CAF9),
    priorityP4 = Color(0xFFA5D6A7),
    priorityP5 = Color(0xFFB0BEC5),
    ackSuccess = Color(0xFF81C784),
    ackPending = Color(0xFFEF9A9A),
    starred = Color(0xFFFFD54F)
)
