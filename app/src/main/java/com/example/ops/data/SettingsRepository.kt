package com.example.ops.data

import android.content.Context
import com.example.ops.ui.theme.ThemeMode

class SettingsRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var isEnabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, true)
        set(value) { prefs.edit().putBoolean(KEY_ENABLED, value).apply() }

    var isRandomMode: Boolean
        get() = prefs.getBoolean(KEY_RANDOM_MODE, false)
        set(value) { prefs.edit().putBoolean(KEY_RANDOM_MODE, value).apply() }

    var randomProbability: Float
        get() = prefs.getFloat(KEY_PROBABILITY, 0.5f)
        set(value) { prefs.edit().putFloat(KEY_PROBABILITY, value).apply() }

    var scheduleEnabled: Boolean
        get() = prefs.getBoolean(KEY_SCHEDULE_ENABLED, false)
        set(value) { prefs.edit().putBoolean(KEY_SCHEDULE_ENABLED, value).apply() }

    var scheduleStartHour: Int
        get() = prefs.getInt(KEY_SCHEDULE_START, 9)
        set(value) { prefs.edit().putInt(KEY_SCHEDULE_START, value).apply() }

    var scheduleEndHour: Int
        get() = prefs.getInt(KEY_SCHEDULE_END, 18)
        set(value) { prefs.edit().putInt(KEY_SCHEDULE_END, value).apply() }

    var scheduleActiveDays: Set<Int>
        get() {
            val raw = prefs.getString(KEY_SCHEDULE_DAYS, "1,2,3,4,5") ?: "1,2,3,4,5"
            return raw.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
        }
        set(value) {
            prefs.edit().putString(KEY_SCHEDULE_DAYS, value.joinToString(",")).apply()
        }

    var delayEnabled: Boolean
        get() = prefs.getBoolean(KEY_DELAY_ENABLED, false)
        set(value) { prefs.edit().putBoolean(KEY_DELAY_ENABLED, value).apply() }

    var delaySeconds: Int
        get() = prefs.getInt(KEY_DELAY_SECONDS, 10)
        set(value) { prefs.edit().putInt(KEY_DELAY_SECONDS, value).apply() }

    var randomDelayEnabled: Boolean
        get() = prefs.getBoolean(KEY_RANDOM_DELAY_ENABLED, false)
        set(value) { prefs.edit().putBoolean(KEY_RANDOM_DELAY_ENABLED, value).apply() }

    var randomDelayMinSeconds: Int
        get() = prefs.getInt(KEY_RANDOM_DELAY_MIN, 5)
        set(value) { prefs.edit().putInt(KEY_RANDOM_DELAY_MIN, value).apply() }

    var randomDelayMaxSeconds: Int
        get() = prefs.getInt(KEY_RANDOM_DELAY_MAX, 30)
        set(value) { prefs.edit().putInt(KEY_RANDOM_DELAY_MAX, value).apply() }

    var themeMode: ThemeMode
        get() {
            val raw = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
            return ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
        }
        set(value) { prefs.edit().putString(KEY_THEME_MODE, value.name).apply() }

    companion object {
        private const val PREFS_NAME = "ops_settings"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_RANDOM_MODE = "random_mode"
        private const val KEY_PROBABILITY = "probability"
        private const val KEY_SCHEDULE_ENABLED = "schedule_enabled"
        private const val KEY_SCHEDULE_START = "schedule_start"
        private const val KEY_SCHEDULE_END = "schedule_end"
        private const val KEY_SCHEDULE_DAYS = "schedule_days"
        private const val KEY_DELAY_ENABLED = "delay_enabled"
        private const val KEY_DELAY_SECONDS = "delay_seconds"
        private const val KEY_RANDOM_DELAY_ENABLED = "random_delay_enabled"
        private const val KEY_RANDOM_DELAY_MIN = "random_delay_min"
        private const val KEY_RANDOM_DELAY_MAX = "random_delay_max"
        private const val KEY_THEME_MODE = "theme_mode"
    }
}
