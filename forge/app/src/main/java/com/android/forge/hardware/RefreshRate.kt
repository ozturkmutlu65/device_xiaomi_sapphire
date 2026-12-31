/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.hardware

import android.content.Context
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.util.Log
import android.view.Display
import kotlin.math.roundToInt

/**
 * Holds the display at a refresh rate for a while. What the user chose in Settings is kept on the
 * disk meanwhile, so that it comes back even if the process dies in between.
 */
class RefreshRate(private val context: Context) {
    private val prefs = context.getSharedPreferences("refresh", Context.MODE_PRIVATE)

    fun supported(): List<Int> {
        val display = context.getSystemService(DisplayManager::class.java)
            .getDisplay(Display.DEFAULT_DISPLAY) ?: return listOf()
        val now = display.mode
        return display.supportedModes
            .filter {
                it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight
            }
            .map { it.refreshRate.roundToInt() }
            .distinct()
            .sorted()
    }

    /** @param rate Null for what the user chose in Settings */
    fun apply(rate: Int?) = runCatching {
        val resolver = context.contentResolver
        if (rate != null) {
            if (!prefs.getBoolean(HELD, false)) {
                prefs.edit()
                    .putBoolean(HELD, true)
                    .putString(MIN, Settings.System.getString(resolver, MIN))
                    .putString(PEAK, Settings.System.getString(resolver, PEAK))
                    .commit()
            }
            Settings.System.putFloat(resolver, PEAK, rate.toFloat())
            Settings.System.putFloat(resolver, MIN, rate.toFloat())
        } else if (prefs.getBoolean(HELD, false)) {
            Settings.System.putString(resolver, MIN, prefs.getString(MIN, null))
            Settings.System.putString(resolver, PEAK, prefs.getString(PEAK, null))
            prefs.edit().clear().commit()
        }
    }.onFailure { Log.w("Forge", "Can't set the refresh rate", it) }.isSuccess

    private companion object {
        const val HELD = "held"
        const val MIN = "min_refresh_rate"
        const val PEAK = "peak_refresh_rate"
    }
}
