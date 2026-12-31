/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.forge.Forge
import com.android.forge.R
import com.android.forge.core.Profile
import com.android.forge.hardware.Abilities
import com.android.forge.hardware.Block
import com.android.forge.hardware.Heat
import com.android.forge.hardware.Limits
import com.android.forge.ui.components.History
import com.android.forge.ui.components.Screen
import com.android.forge.ui.components.Section
import com.android.forge.ui.components.SliderRow
import com.android.forge.ui.components.SwitchRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SECONDS = 60

/**
 * The frequencies and the governor of a part of the chip, in the custom profile.
 */
@Composable
fun BlockScreen(block: Block, onBack: () -> Unit) {
    val settings by Forge.settings.values.collectAsStateWithLifecycle()
    val able = abilities()?.get(block)
    val now by produceState<Limits?>(null, block) {
        value = withContext(Dispatchers.IO) { Forge.chip.current(block) }
    }

    Screen(title = block.label(), onBack = onBack) {
        if (able == null) {
            item(key = "missing") { Text(stringResource(R.string.missing), Modifier.padding(8.dp)) }
            return@Screen
        }
        val limits = settings.custom[block]
        val change = { new: Limits -> Forge.settings.update { customize(block, new) } }

        item(key = "history") { Now(block, able) }
        item(key = "profile") {
            Text(
                text = stringResource(
                    when (settings.profile) {
                        Profile.CUSTOM -> R.string.custom_in_use
                        else -> R.string.custom_not_in_use
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
        item(key = "frequencies") {
            Section(stringResource(R.string.frequencies)) {
                val steps = able.frequencies
                val lowest = able.nearest(limits.min ?: steps.first())
                val highest = able.nearest(limits.max ?: steps.last())
                SliderRow(
                    title = stringResource(R.string.highest),
                    value = steps.indexOf(highest),
                    range = steps.indices,
                    text = if (limits.max == null) stringResource(R.string.stock) else mhz(highest),
                ) { i ->
                    val max = steps[i]
                    change(limits.copy(max = max, min = limits.min?.coerceAtMost(max)))
                }
                SliderRow(
                    title = stringResource(R.string.lowest),
                    value = steps.indexOf(lowest),
                    range = steps.indices,
                    text = if (limits.min == null) stringResource(R.string.stock) else mhz(lowest),
                ) { i ->
                    val min = steps[i]
                    change(limits.copy(min = min, max = limits.max?.coerceAtLeast(min)))
                }
            }
        }
        item(key = "governor") {
            Section(stringResource(R.string.governor)) {
                Choice(
                    title = stringResource(R.string.stock),
                    summary = null,
                    selected = limits.governor == null,
                ) { change(limits.copy(governor = null)) }
                for (name in able.governors) {
                    Choice(
                        title = name,
                        summary = governorAbout(name),
                        selected = limits.governor == name,
                    ) { change(limits.copy(governor = name)) }
                }
            }
        }
        item(key = "heat") {
            Section(null) {
                SwitchRow(
                    title = stringResource(R.string.game_heat),
                    summary = stringResource(R.string.game_heat_summary),
                    checked = settings.custom.heat == Heat.GAME,
                    onChange = {
                        Forge.settings.update {
                            val heat = if (it) Heat.GAME else Heat.NORMAL
                            copy(profile = Profile.CUSTOM, custom = custom.copy(heat = heat))
                        }
                    },
                )
            }
        }
        item(key = "reset") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            ) {
                Text(
                    text = now?.governor?.let { stringResource(R.string.kernel_now, it) }.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(enabled = !limits.isStock, onClick = { change(Limits()) }) {
                    Text(stringResource(R.string.back_to_stock))
                }
            }
        }
    }
}

@Composable
private fun Now(block: Block, able: Abilities) {
    val history = remember { mutableStateListOf<Int>() }
    LaunchedEffect(block) {
        Forge.monitor.readings.collect { reading ->
            reading.frequency(block)?.let { history.add(it) }
            if (history.size > SECONDS) history.removeAt(0)
        }
    }
    Section(null) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(mhz(history.lastOrNull()), style = MaterialTheme.typography.displaySmall)
            History(
                values = history.map { it.toFloat() / able.frequencies.last() },
                room = SECONDS,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
fun Choice(title: String, summary: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.padding(start = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (summary != null) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
