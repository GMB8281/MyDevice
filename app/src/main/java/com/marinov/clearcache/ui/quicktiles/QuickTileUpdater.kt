package com.marinov.clearcache.ui.quicktiles

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import android.util.Log

/** Requests an immediate state refresh for active service-control tiles. */
object QuickTileUpdater {

    fun refreshAutoReboot(context: Context) = requestRefresh(context, AutoRebootTileService::class.java)

    fun refreshAutoClean(context: Context) = requestRefresh(context, AutoCleanCacheTileService::class.java)

    fun refreshBatteryProtection(context: Context) =
        requestRefresh(context, BatteryProtectionTileService::class.java)

    fun refreshAll(context: Context) {
        refreshAutoReboot(context)
        refreshAutoClean(context)
        refreshBatteryProtection(context)
    }

    private fun requestRefresh(context: Context, serviceClass: Class<out TileService>) {
        try {
            TileService.requestListeningState(context, ComponentName(context, serviceClass))
        } catch (exception: Exception) {
            // A tile may not have been added yet, or the system may reject a
            // refresh request while changing users. It will read the persisted
            // state the next time it is added/listened to.
            Log.d(TAG, "Could not request tile refresh for ${serviceClass.simpleName}", exception)
        }
    }

    private const val TAG = "QuickTileUpdater"
}
