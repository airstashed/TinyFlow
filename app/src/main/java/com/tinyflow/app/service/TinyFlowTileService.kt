package com.tinyflow.app.service

import android.content.Intent
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast

/**
 * Android Quick Settings tile allowing 1-tap toggle of the TinyFlow floating overlay
 * directly from the notification shade. Play Protect–safe.
 */
class TinyFlowTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (OverlayService.isRunning) {
            OverlayService.stop(this)
        } else {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Grant overlay permission in TinyFlow first", Toast.LENGTH_SHORT).show()
                startActivityAndCollapse(
                    Intent(this, com.tinyflow.app.MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                return
            }
            OverlayService.start(this)
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val active = OverlayService.isRunning
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (active) "TinyFlow On" else "TinyFlow"
        tile.updateTile()
    }
}
