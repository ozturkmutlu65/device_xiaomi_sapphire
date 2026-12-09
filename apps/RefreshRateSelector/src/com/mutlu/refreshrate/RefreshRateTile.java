package com.mutlu.refreshrate;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Quick Settings tile that cycles 60 -> 90 -> 120 Hz. */
public class RefreshRateTile extends TileService {
    @Override
    public void onStartListening() {
        update();
    }

    @Override
    public void onClick() {
        RefreshRate.set(this, RefreshRate.next(RefreshRate.get(this)));
        update();
    }

    private void update() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        int hz = RefreshRate.get(this);
        tile.setLabel(getString(R.string.tile_label, hz));
        tile.setState(hz == 60 ? Tile.STATE_INACTIVE : Tile.STATE_ACTIVE);
        tile.updateTile();
    }
}
