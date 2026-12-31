/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.ui

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.forge.Forge
import com.android.forge.R
import com.android.forge.data.Settings
import com.android.forge.ui.components.Screen
import com.android.forge.ui.components.Section
import com.android.forge.ui.components.SwitchRow
import com.android.forge.ui.theme.isDark

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val settings by Forge.settings.values.collectAsStateWithLifecycle()
    var resetting by remember { mutableStateOf(false) }

    Screen(title = stringResource(R.string.settings), onBack = onBack) {
        item(key = "boot") {
            Section(null) {
                SwitchRow(
                    title = stringResource(R.string.keep_after_boot),
                    summary = stringResource(R.string.keep_after_boot_summary),
                    checked = settings.keepAfterBoot,
                    onChange = { Forge.settings.update { copy(keepAfterBoot = it) } },
                )
            }
        }
        item(key = "look") {
            Section(stringResource(R.string.section_look)) {
                for (theme in Settings.ThemeMode.entries) {
                    Choice(
                        title = stringResource(
                            when (theme) {
                                Settings.ThemeMode.SYSTEM -> R.string.theme_system
                                Settings.ThemeMode.LIGHT -> R.string.theme_light
                                Settings.ThemeMode.DARK -> R.string.theme_dark
                            },
                        ),
                        summary = null,
                        selected = settings.themeMode == theme,
                    ) { Forge.settings.update { copy(themeMode = theme) } }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SwitchRow(
                        title = stringResource(R.string.dynamic_color),
                        summary = null,
                        checked = settings.dynamicColor,
                        onChange = { Forge.settings.update { copy(dynamicColor = it) } },
                    )
                }
                SwitchRow(
                    title = stringResource(R.string.pure_black),
                    summary = null,
                    checked = settings.pureBlack,
                    enabled = settings.isDark(),
                    onChange = { Forge.settings.update { copy(pureBlack = it) } },
                )
            }
        }
        item(key = "reset") {
            Section(null) {
                Text(
                    text = stringResource(R.string.reset_all),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { resetting = true }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }
    }

    if (resetting) {
        AlertDialog(
            onDismissRequest = { resetting = false },
            text = { Text(stringResource(R.string.reset_all_question)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        resetting = false
                        Forge.settings.update { Settings() }
                    },
                ) { Text(stringResource(R.string.reset_all)) }
            },
            dismissButton = {
                TextButton(onClick = { resetting = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
