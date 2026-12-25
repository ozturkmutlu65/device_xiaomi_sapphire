/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.refreshrate

import android.content.ContentResolver
import android.content.Context
import android.provider.Settings
import androidx.annotation.StringRes
import kotlin.math.roundToInt

/**
 * The system keeps the display between [min] and [peak]. With both at 120 it can't go lower for
 * still content either.
 */
enum class RefreshRateMode(
    val min: Int,
    val peak: Int,
    @StringRes private val title: Int,
    @StringRes val summary: Int,
) {
    HZ_60(60, 60, R.string.refresh_rate_hz, R.string.refresh_rate_60_summary),
    HZ_90(60, 90, R.string.refresh_rate_hz, R.string.refresh_rate_90_summary),
    HZ_120(60, 120, R.string.refresh_rate_hz, R.string.refresh_rate_120_summary),
    EXTREME(120, 120, R.string.refresh_rate_extreme, R.string.refresh_rate_extreme_summary);

    fun title(context: Context): String = context.getString(title, peak)

    fun apply(resolver: ContentResolver) {
        Settings.System.putFloat(resolver, MIN_REFRESH_RATE, min.toFloat())
        Settings.System.putFloat(resolver, PEAK_REFRESH_RATE, peak.toFloat())
    }

    companion object {
        // Settings.System.MIN_REFRESH_RATE and PEAK_REFRESH_RATE
        const val MIN_REFRESH_RATE = "min_refresh_rate"
        const val PEAK_REFRESH_RATE = "peak_refresh_rate"

        fun current(resolver: ContentResolver): RefreshRateMode {
            // Never set after a clean flash, the display then goes up to 120 Hz
            val min = Settings.System.getFloat(resolver, MIN_REFRESH_RATE, 60f)
            val peak = Settings.System.getFloat(resolver, PEAK_REFRESH_RATE, 120f)
            return when {
                // Also infinity, from "Force peak refresh rate" in the developer options
                min > 119f -> EXTREME
                peak.isInfinite() || peak == 0f -> HZ_120
                else -> values().lastOrNull { it != EXTREME && it.peak <= peak.roundToInt() }
                        ?: HZ_60
            }
        }
    }
}
