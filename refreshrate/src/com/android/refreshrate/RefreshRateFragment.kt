/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.refreshrate

import android.database.ContentObserver
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.preference.PreferenceFragment
import com.android.settingslib.widget.FooterPreference
import com.android.settingslib.widget.SelectorWithWidgetPreference

class RefreshRateFragment : PreferenceFragment() {

    private val buttons = mutableMapOf<RefreshRateMode, SelectorWithWidgetPreference>()

    // The developer options change the same settings
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = update()
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        addPreferencesFromResource(R.xml.refresh_rate)
        val context = preferenceManager.context

        RefreshRateMode.values().forEach { mode ->
            val button = SelectorWithWidgetPreference(context)
            button.key = mode.name
            button.title = mode.title(context)
            button.setSummary(mode.summary)
            button.isPersistent = false
            button.setOnClickListener {
                mode.apply(context.contentResolver)
                update()
            }
            buttons[mode] = button
            preferenceScreen.addPreference(button)
        }

        val note = FooterPreference(context)
        note.setTitle(R.string.refresh_rate_note)
        preferenceScreen.addPreference(note)
    }

    override fun onStart() {
        super.onStart()
        val resolver = preferenceManager.context.contentResolver
        listOf(RefreshRateMode.MIN_REFRESH_RATE, RefreshRateMode.PEAK_REFRESH_RATE).forEach {
            resolver.registerContentObserver(Settings.System.getUriFor(it), false, observer)
        }
        update()
    }

    override fun onStop() {
        preferenceManager.context.contentResolver.unregisterContentObserver(observer)
        super.onStop()
    }

    private fun update() {
        val current = RefreshRateMode.current(preferenceManager.context.contentResolver)
        buttons.forEach { (mode, button) -> button.isChecked = mode == current }
    }
}
