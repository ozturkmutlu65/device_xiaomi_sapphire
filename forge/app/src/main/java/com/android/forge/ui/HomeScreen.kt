/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.forge.Forge
import com.android.forge.R
import com.android.forge.core.Profile
import com.android.forge.hardware.Abilities
import com.android.forge.hardware.Block
import com.android.forge.hardware.Reading
import com.android.forge.ui.components.CardShape
import com.android.forge.ui.components.Gauge
import com.android.forge.ui.components.LinkCard
import com.android.forge.ui.components.Screen
import com.android.forge.ui.components.Section
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What each part of the chip can do, null until it's read. */
@Composable
fun abilities(): Map<Block, Abilities?>? {
    val abilities by produceState<Map<Block, Abilities?>?>(null) {
        value = withContext(Dispatchers.IO) {
            Block.entries.associateWith { Forge.chip.abilities(it) }
        }
    }
    return abilities
}

@Composable
fun HomeScreen(onBack: () -> Unit, onOpen: (Page) -> Unit) {
    val settings by Forge.settings.values.collectAsStateWithLifecycle()
    val active by Forge.active.collectAsStateWithLifecycle()
    val refused by Forge.refused.collectAsStateWithLifecycle()
    val reading by Forge.monitor.readings.collectAsStateWithLifecycle(Reading())
    val abilities = abilities()

    Screen(
        title = stringResource(R.string.app_name),
        onBack = onBack,
        actions = {
            IconButton(onClick = { onOpen(Page.SETTINGS) }) {
                Icon(Icons.Rounded.Settings, stringResource(R.string.settings))
            }
        },
    ) {
        if (refused) {
            item(key = "refused") {
                Card(
                    shape = CardShape,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                    ),
                ) {
                    Text(stringResource(R.string.refused), Modifier.fillMaxWidth().padding(20.dp))
                }
            }
        }

        item(key = "now") {
            Section(null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                ) {
                    for (block in Block.entries) {
                        val now = reading.frequency(block)
                        val top = abilities?.get(block)?.frequencies?.last()
                        Gauge(
                            title = block.label(),
                            value = now?.let { "${it / 1000}" } ?: "–",
                            unit = stringResource(R.string.mhz_unit),
                            part = if (now != null && top != null) now.toFloat() / top else 0f,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Text(
                    text = listOfNotNull(
                        reading.gpuLoad?.let { stringResource(R.string.gpu_load, it) },
                        reading.heat?.let { stringResource(R.string.heat_now, it) },
                    ).joinToString("  ·  "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 12.dp),
                )
            }
        }

        for (pair in Profile.entries.chunked(2)) {
            item(key = pair.first().name) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.height(IntrinsicSize.Max),
                ) {
                    for (profile in pair) {
                        ProfileCard(
                            profile = profile,
                            selected = profile == settings.profile,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) { Forge.settings.update { copy(profile = profile) } }
                    }
                }
            }
        }

        if (active.byApp) {
            item(key = "by_app") {
                Text(
                    text = stringResource(R.string.by_app, active.profile.label()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }

        for (block in Block.entries) {
            item(key = "block_${block.name}") {
                val custom = settings.custom[block]
                val able = abilities?.get(block)
                LinkCard(
                    icon = when (block) {
                        Block.LITTLE -> Icons.Rounded.Memory
                        Block.BIG -> Icons.Rounded.DeveloperBoard
                        Block.GPU -> Icons.Rounded.VideogameAsset
                    },
                    title = block.label(),
                    summary = when {
                        custom.isStock || able == null -> stringResource(R.string.block_stock)
                        else -> listOfNotNull(
                            custom.max?.let { stringResource(R.string.up_to, mhz(it)) },
                            custom.min?.let { stringResource(R.string.at_least, mhz(it)) },
                            custom.governor,
                        ).joinToString(" · ")
                    },
                ) {
                    onOpen(
                        when (block) {
                            Block.LITTLE -> Page.LITTLE
                            Block.BIG -> Page.BIG
                            Block.GPU -> Page.GPU
                        },
                    )
                }
            }
        }

        item(key = "apps") {
            LinkCard(
                icon = Icons.Rounded.Apps,
                title = stringResource(R.string.apps),
                summary = when (val count = settings.rules.size) {
                    0 -> stringResource(R.string.apps_none)
                    else -> pluralStringResource(R.plurals.apps_count, count, count)
                },
            ) { onOpen(Page.APPS) }
        }
        item(key = "touch") {
            LinkCard(
                icon = Icons.Rounded.TouchApp,
                title = stringResource(R.string.touch),
                summary = stringResource(R.string.touch_summary),
            ) { onOpen(Page.TOUCH) }
        }
        item(key = "cleaner") {
            LinkCard(
                icon = Icons.Rounded.WaterDrop,
                title = stringResource(R.string.cleaner),
                summary = stringResource(R.string.cleaner_summary),
            ) { onOpen(Page.CLEANER) }
        }
    }
}

@Composable
private fun ProfileCard(
    profile: Profile,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        shape = CardShape,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) colors.primaryContainer else colors.surfaceContainer,
            contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        ),
        border = if (selected) BorderStroke(2.dp, colors.primary) else null,
        modifier = modifier.semantics {
            role = Role.RadioButton
            this.selected = selected
        },
    ) {
        Column(Modifier.padding(16.dp)) {
            Icon(
                imageVector = profile.icon,
                contentDescription = null,
                tint = if (selected) colors.onPrimaryContainer else colors.primary,
            )
            Spacer(Modifier.height(10.dp))
            Text(profile.label(), style = MaterialTheme.typography.titleMedium)
            Text(profile.about(), style = MaterialTheme.typography.bodySmall)
        }
    }
}
