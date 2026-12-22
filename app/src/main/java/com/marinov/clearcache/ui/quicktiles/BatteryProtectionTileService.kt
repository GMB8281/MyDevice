package com.marinov.clearcache.ui.quicktiles

import android.content.Intent
import androidx.core.content.ContextCompat
import com.marinov.clearcache.R
import com.marinov.clearcache.logic.PrefsConstants
import com.marinov.clearcache.service.BatteryProtectionService

class BatteryProtectionTileService : ServiceControlTileService() {
    override val tileLabelRes = R.string.qs_tile_battery_protection_label
    override val tileIconRes = R.drawable.ic_qs_tile_battery_protection
    override val preferenceKey = PrefsConstants.KEY_BATTERY_PROTECTION_ENABLED
    override val defaultEnabled = false

    override fun applyServiceState(enabled: Boolean) {
        val serviceIntent = Intent(this, BatteryProtectionService::class.java)
        if (enabled) {
            ContextCompat.startForegroundService(this, serviceIntent)
        } else {
            stopService(serviceIntent)
        }
    }
}
