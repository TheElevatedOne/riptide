package red.elevated.fng.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import red.elevated.fng.MainActivity
import red.elevated.fng.R
import red.elevated.fng.data.Prefs
import red.elevated.fng.service.GestureService

/** Quick settings tile: gestures on or off. */
class GestureTile : TileService() {
    override fun onStartListening() = show()

    override fun onClick() {
        if (!GestureService.enabledInSettings(this)) {
            val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
            } else {
                @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
                startActivityAndCollapse(intent)
            }
            return
        }
        Prefs.update { it.copy(enabled = !it.enabled) }
        show()
    }

    private fun show() {
        val tile = qsTile ?: return
        val on = Prefs.config.value.enabled && GestureService.enabledInSettings(this)
        tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        tile.subtitle = getString(if (on) R.string.tile_on else R.string.tile_off)
        tile.updateTile()
    }
}
