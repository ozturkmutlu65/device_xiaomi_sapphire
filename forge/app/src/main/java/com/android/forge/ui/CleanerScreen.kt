/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.forge.Forge
import com.android.forge.R
import com.android.forge.ui.components.Screen
import com.android.forge.ui.components.Section

@Composable
fun CleanerScreen(onBack: () -> Unit) {
    val progress by Forge.cleaner.progress.collectAsStateWithLifecycle()
    var blocked by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { Forge.cleaner.stop() } }

    Screen(title = stringResource(R.string.cleaner), onBack = onBack) {
        item(key = "cleaner") {
            Section(null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                ) {
                    Icon(
                        Icons.Rounded.WaterDrop,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(72.dp),
                    )
                    Text(
                        text = stringResource(R.string.cleaner_about),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                    progress?.let { now ->
                        LinearProgressIndicator(progress = { now }, Modifier.fillMaxWidth())
                    }
                    if (blocked && progress == null) {
                        Text(
                            text = stringResource(R.string.cleaner_headphones),
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Button(
                        onClick = {
                            blocked = !Forge.cleaner.canStart()
                            if (progress != null) Forge.cleaner.stop() else Forge.cleaner.start()
                        },
                    ) {
                        Text(
                            stringResource(
                                if (progress != null) R.string.stop else R.string.start,
                            ),
                        )
                    }
                }
            }
        }
    }
}
