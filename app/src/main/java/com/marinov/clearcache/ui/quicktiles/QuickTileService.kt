package com.marinov.clearcache.ui.quicktiles

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.marinov.clearcache.R
import com.marinov.clearcache.ui.CleanCacheDialogActivity

class QuickTileService : TileService() {

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        val intent = Intent(this, CleanCacheDialogActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // A partir do Android 14, TileService exige a sobrecarga com PendingIntent.
            // FLAG_ONE_SHOT é apenas uma proteção contra disparos duplicados do mesmo toque.
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE or
                PendingIntent.FLAG_ONE_SHOT
            val pendingIntent = PendingIntent.getActivity(this, 0, intent, flags)
            startActivityAndCollapse(pendingIntent)
        } else {
            // Esta sobrecarga está disponível desde API 24 e foi removida do fluxo no API 34+.
            try {
                startActivityAndCollapse(intent)
            } catch (_: UnsupportedOperationException) {
                startActivity(intent)
            }
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.let { tile ->
            tile.label = getString(R.string.qs_tile_label)
            tile.icon = Icon.createWithResource(this, R.drawable.ic_clear_cache)
            tile.state = Tile.STATE_INACTIVE
            tile.updateTile()
        }
    }

}
