/*
 * Copyright (C) 2023-24 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package co.aospa.dolby.xiaomi

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.preference.PreferenceManager

private const val TAG = "DolbyTileService"

class DolbyTileService : TileService() {

    private val dolbyController by lazy { DolbyController.getInstance(applicationContext) }

    override fun onStartListening() {
        qsTile.apply {
            state = when {
                !dolbyController.available -> Tile.STATE_UNAVAILABLE
                dolbyController.dsOn -> Tile.STATE_ACTIVE
                else -> Tile.STATE_INACTIVE
            }
            subtitle = dolbyController.getProfileName() ?: getString(R.string.dolby_unknown)
            updateTile()
        }
        super.onStartListening()
    }

    override fun onClick() {
        val isDsOn = dolbyController.dsOn
        dolbyController.dsOn = !isDsOn
        // Same key as the switch in the settings, so that it survives a reboot
        PreferenceManager.getDefaultSharedPreferences(applicationContext).edit()
                .putBoolean(DolbyConstants.PREF_ENABLE, !isDsOn).apply()
        qsTile.apply {
            state = if (isDsOn) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
            updateTile()
        }
        super.onClick()
    }
}
