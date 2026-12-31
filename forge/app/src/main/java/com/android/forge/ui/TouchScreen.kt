/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.forge.Forge
import com.android.forge.R
import com.android.forge.hardware.TouchTuning
import com.android.forge.ui.components.Screen
import com.android.forge.ui.components.Section
import com.android.forge.ui.components.SliderRow

@Composable
fun TouchScreen(onBack: () -> Unit) {
    val settings by Forge.settings.values.collectAsStateWithLifecycle()
    val touch = settings.touch
    val change = { new: TouchTuning -> Forge.settings.update { copy(touch = new) } }

    Screen(title = stringResource(R.string.touch), onBack = onBack) {
        item(key = "about") {
            Text(
                text = stringResource(R.string.touch_about),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
        item(key = "tuning") {
            Section(null) {
                SliderRow(
                    title = stringResource(R.string.touch_sensitivity),
                    value = touch.sensitivity,
                    range = TouchTuning.SENSITIVITY,
                    text = "${touch.sensitivity}",
                ) { change(touch.copy(sensitivity = it)) }
                SliderRow(
                    title = stringResource(R.string.touch_following),
                    value = touch.following,
                    range = TouchTuning.FOLLOWING,
                    text = "${touch.following}",
                ) { change(touch.copy(following = it)) }
                SliderRow(
                    title = stringResource(R.string.touch_edges),
                    value = touch.edges,
                    range = TouchTuning.EDGES,
                    text = "${touch.edges}",
                ) { change(touch.copy(edges = it)) }
            }
        }
    }
}
