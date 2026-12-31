/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.android.forge.R
import com.android.forge.core.Profile
import com.android.forge.hardware.Block

private val Profile.title: Int
    @StringRes get() = when (this) {
        Profile.BALANCED -> R.string.profile_balanced
        Profile.BATTERY -> R.string.profile_battery
        Profile.PERFORMANCE -> R.string.profile_performance
        Profile.CUSTOM -> R.string.profile_custom
    }

fun Profile.label(context: Context): String = context.getString(title)

@Composable
fun Profile.label(): String = stringResource(title)

@Composable
fun Profile.about(): String = stringResource(
    when (this) {
        Profile.BALANCED -> R.string.profile_balanced_about
        Profile.BATTERY -> R.string.profile_battery_about
        Profile.PERFORMANCE -> R.string.profile_performance_about
        Profile.CUSTOM -> R.string.profile_custom_about
    },
)

val Profile.icon: ImageVector
    get() = when (this) {
        Profile.BALANCED -> Icons.Rounded.Balance
        Profile.BATTERY -> Icons.Rounded.BatterySaver
        Profile.PERFORMANCE -> Icons.Rounded.Bolt
        Profile.CUSTOM -> Icons.Rounded.Tune
    }

@Composable
fun Block.label(): String = stringResource(
    when (this) {
        Block.LITTLE -> R.string.cpu_little
        Block.BIG -> R.string.cpu_big
        Block.GPU -> R.string.gpu
    },
)

/** What a governor does, or null for one that isn't known. */
@Composable
fun governorAbout(name: String): String? = when (name) {
    "walt", "schedutil" -> R.string.governor_load
    "msm-adreno-tz" -> R.string.governor_load
    "performance" -> R.string.governor_performance
    "powersave" -> R.string.governor_powersave
    "conservative" -> R.string.governor_conservative
    "ondemand" -> R.string.governor_ondemand
    else -> null
}?.let { stringResource(it) }

@Composable
fun mhz(frequency: Int?): String = when (frequency) {
    null -> "–"
    else -> stringResource(R.string.mhz, frequency / 1000)
}
