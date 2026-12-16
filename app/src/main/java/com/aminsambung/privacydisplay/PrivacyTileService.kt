package com.aminsambung.privacydisplay

import android.content.Intent
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class PrivacyTileService : TileService() {

    override fun onStartListening() {
        update()
    }

    @Suppress("DEPRECATION")
    override fun onClick() {
        val p = Prefs(this)
        if (!Settings.canDrawOverlays(this) && PrivacyAccessibilityService.instance == null) {
            startActivityAndCollapse(
                Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        p.manualOn = !p.manualOn
        if (p.manualOn && !p.protection) {
            p.protection = true
            PrivacyOverlayService.start(this)
        }
        PrivacyOverlayService.refresh()
        update()
    }

    private fun update() {
        val t = qsTile ?: return
        val on = Prefs(this).manualOn
        t.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = "Privacy Display"
        t.updateTile()
    }
}
