package com.example.ops.data

import com.example.ops.ui.theme.ThemeMode

data class AppSettings(
    val isEnabled: Boolean,
    val isRandomMode: Boolean,
    val randomProbability: Float,
    val scheduleEnabled: Boolean,
    val scheduleStartHour: Int,
    val scheduleEndHour: Int,
    val scheduleActiveDays: Set<Int>,
    val delayEnabled: Boolean,
    val delaySeconds: Int,
    val randomDelayEnabled: Boolean,
    val randomDelayMinSeconds: Int,
    val randomDelayMaxSeconds: Int,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)
