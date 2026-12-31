/*
 * SPDX-FileCopyrightText: 2026 Mutlu
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.forge

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.android.forge.core.Profile
import com.android.forge.ui.label

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Forge.onBootCompleted()
}

/**
 * Goes through the profiles.
 */
class ForgeTileService : TileService() {
    override fun onStartListening() = refresh()

    override fun onClick() {
        Forge.settings.update { copy(profile = profile.next()) }
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val profile = Forge.active.value.profile
        tile.state = if (profile == Profile.BALANCED) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.label = getString(R.string.app_name)
        tile.subtitle = profile.label(this)
        tile.updateTile()
    }
}
