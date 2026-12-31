/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.forge.Forge
import com.android.forge.R
import com.android.forge.core.Profile
import com.android.forge.core.Rule
import com.android.forge.ui.components.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class App(val id: String, val name: String)

private fun installedApps(context: Context): List<App> {
    val packages = context.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return packages.queryIntentActivities(launcher, 0)
        .map { it.activityInfo.applicationInfo }
        .distinctBy { it.packageName }
        .filter { it.packageName != context.packageName }
        .map { App(it.packageName, it.loadLabel(packages).toString()) }
        .sortedBy { it.name.lowercase() }
}

/**
 * Picks what an app gets while it is open.
 */
@Composable
fun AppsScreen(onBack: () -> Unit) {
    val settings by Forge.settings.values.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val apps by produceState<List<App>?>(null) {
        value = withContext(Dispatchers.IO) { installedApps(context) }
    }
    var query by rememberSaveable { mutableStateOf("") }

    // Those with a rule go first, but don't jump there while the screen is open
    val first = remember { settings.rules.keys }
    val shown = remember(apps, query) {
        apps?.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
            ?.sortedBy { it.id !in first }
    }

    var choosing by remember { mutableStateOf<App?>(null) }

    Screen(title = stringResource(R.string.apps), onBack = onBack) {
        item(key = "about") {
            Text(
                text = stringResource(R.string.apps_about),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        item(key = "search") {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.app_search)) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (shown == null) {
            item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
        items(shown.orEmpty(), key = { it.id }) { app ->
            AppRow(app, settings.rules[app.id]) { choosing = app }
        }
    }

    choosing?.let { app ->
        RuleDialog(app.name, settings.rules[app.id] ?: Rule(), onDismiss = { choosing = null }) {
            Forge.settings.update { with(app.id, it) }
        }
    }
}

@Composable
private fun AppRow(app: App, rule: Rule?, onClick: () -> Unit) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, app.id) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.packageManager.getApplicationIcon(app.id).toBitmap(120, 120).asImageBitmap()
            }.getOrNull()
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Box(Modifier.size(40.dp)) {
            icon?.let { Image(it, null, Modifier.size(40.dp)) }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(app.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Text(
                text = when (rule) {
                    null -> stringResource(R.string.app_default)
                    else -> listOfNotNull(
                        rule.profile?.label(),
                        rule.refreshRate?.let { stringResource(R.string.hz, it) },
                        if (rule.gameTouch) stringResource(R.string.touch) else null,
                    ).joinToString(" · ")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = when (rule) {
                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.primary
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleDialog(name: String, rule: Rule, onDismiss: () -> Unit, onChange: (Rule) -> Unit) {
    val rates = remember { Forge.refreshRate.supported() }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) }
        },
        dismissButton = {
            TextButton(enabled = !rule.isEmpty, onClick = { onChange(Rule()) }) {
                Text(stringResource(R.string.back_to_stock))
            }
        },
        title = { Text(name) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                Text(stringResource(R.string.profile), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(stringResource(R.string.app_default), rule.profile == null) {
                        onChange(rule.copy(profile = null))
                    }
                    for (profile in Profile.entries) {
                        Chip(profile.label(), rule.profile == profile) {
                            onChange(rule.copy(profile = profile))
                        }
                    }
                }
                if (rates.size > 1) {
                    Text(
                        text = stringResource(R.string.refresh_rate),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip(stringResource(R.string.app_default), rule.refreshRate == null) {
                            onChange(rule.copy(refreshRate = null))
                        }
                        for (rate in rates) {
                            Chip(stringResource(R.string.hz, rate), rule.refreshRate == rate) {
                                onChange(rule.copy(refreshRate = rate))
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(rule.gameTouch, role = Role.Switch) {
                            onChange(rule.copy(gameTouch = it))
                        }
                        .padding(vertical = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.touch),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = rule.gameTouch, onCheckedChange = null)
                }
            }
        },
    )
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) =
    FilterChip(selected = selected, onClick = onClick, label = { Text(text) })
