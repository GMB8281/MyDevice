package com.marinov.clearcache.ui.quicktiles

import com.marinov.clearcache.R
import com.marinov.clearcache.logic.AlarmScheduler
import com.marinov.clearcache.logic.PrefsConstants

class AutoRebootTileService : ServiceControlTileService() {
    override val tileLabelRes = R.string.qs_tile_auto_reboot_label
    override val tileIconRes = R.drawable.ic_qs_tile_auto_reboot
    override val preferenceKey = PrefsConstants.KEY_AUTO_REBOOT_ENABLED
    override val defaultEnabled = true

    override fun applyServiceState(enabled: Boolean) {
        // Reads the preference above, starts/stops the foreground service and
        // creates/cancels the scheduled reboot alarm accordingly.
        AlarmScheduler.scheduleReboot(this)
    }
}
