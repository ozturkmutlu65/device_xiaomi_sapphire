/*
 * SPDX-FileCopyrightText: 2027 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.core

import android.content.Context
import android.provider.Settings.Global
import android.util.Log

/**
 * Makes the animations of the system faster, once. What the user chooses in the developer options,
 * before or after that, stays.
 */
object AnimationSpeed {
    private const val STOCK = 1f
    private const val FAST = 0.5f

    fun init(context: Context) {
        val prefs = context.getSharedPreferences("animations", Context.MODE_PRIVATE)
        if (prefs.getBoolean("done", false)) return
        runCatching {
            val resolver = context.contentResolver
            listOf(
                Global.WINDOW_ANIMATION_SCALE,
                Global.TRANSITION_ANIMATION_SCALE,
                Global.ANIMATOR_DURATION_SCALE,
            ).forEach {
                if (Global.getFloat(resolver, it, STOCK) == STOCK) {
                    Global.putFloat(resolver, it, FAST)
                }
            }
            prefs.edit().putBoolean("done", true).apply()
        }.onFailure { Log.w("Forge", "Can't set the animation speed", it) }
    }
}
