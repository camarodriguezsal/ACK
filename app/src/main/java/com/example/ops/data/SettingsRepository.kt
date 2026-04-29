package com.example.ops.data

import android.content.Context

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

    companion object {
        private const val PREFS_NAME = "ops_settings"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_RANDOM_MODE = "random_mode"
        private const val KEY_PROBABILITY = "probability"
    }
}
