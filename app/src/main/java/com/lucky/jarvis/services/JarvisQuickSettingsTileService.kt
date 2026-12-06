package com.lucky.jarvis.services

import android.app.PendingIntent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.lucky.jarvis.ui.overlay.AssistantPopupActivity

/**
 * Quick Settings Tile so the user can invoke the JARVIS voice popup directly from
 * the notification shade or lock screen quick settings.
 */
class JarvisQuickSettingsTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.let { tile ->
            tile.state = Tile.STATE_INACTIVE
            tile.label = "Lucky"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "Tap to speak"
            }
            tile.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = AssistantPopupActivity.createIntent(this, autoListen = true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(
                this,
                4012,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
