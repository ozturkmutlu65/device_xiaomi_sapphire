/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Keeps [Settings] in the preferences.
 */
class SettingsStore(context: Context, scope: CoroutineScope) {
    private val prefs = context.getSharedPreferences("forge", Context.MODE_PRIVATE)

    private val _values = MutableStateFlow(load())
    val values: StateFlow<Settings> = _values.asStateFlow()

    init {
        // A slider changes them many times a second, only the last one is worth a write
        scope.launch {
            _values.drop(1).collectLatest { values ->
                delay(300)
                prefs.edit().putString(KEY, values.toJson().toString()).apply()
            }
        }
    }

    fun update(change: Settings.() -> Settings) = _values.update(change)

    private fun load(): Settings {
        val saved = prefs.getString(KEY, null) ?: return Settings()
        return runCatching { Settings.fromJson(JSONObject(saved)) }
            .onFailure { Log.e("Forge", "Can't read the settings", it) }
            .getOrDefault(Settings())
    }

    private companion object {
        const val KEY = "settings"
    }
}
