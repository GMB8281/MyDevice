package com.marinov.clearcache.ui.quicktiles

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.marinov.clearcache.logic.PrefsConstants

/** Base implementation for Quick Settings tiles that enable/disable an app service. */
abstract class ServiceControlTileService : TileService() {

    @get:StringRes
    protected abstract val tileLabelRes: Int

    @get:DrawableRes
    protected abstract val tileIconRes: Int

    protected abstract val preferenceKey: String
    protected abstract val defaultEnabled: Boolean

    /** Applies the persisted state to the actual Android service and its scheduling. */
    protected abstract fun applyServiceState(enabled: Boolean)

    private val preferences by lazy {
        getSharedPreferences(PrefsConstants.PREFS_NAME, Context.MODE_PRIVATE)
    }

    protected fun isFeatureEnabled(): Boolean =
        preferences.getBoolean(preferenceKey, defaultEnabled)

    override fun onStartListening() {
        super.onStartListening()
        refreshTileFromPreferences()
    }

    override fun onTileAdded() {
        super.onTileAdded()
        // Active tiles are only updated inside the listening lifecycle. Ask
        // System UI to bind us for an initial state refresh after the user adds it.
        try {
            TileService.requestListeningState(this, ComponentName(this, javaClass))
        } catch (exception: Exception) {
            Log.w(TAG, "Could not request the initial tile refresh", exception)
        }
    }

    override fun onClick() {
        super.onClick()

        val oldValue = isFeatureEnabled()
        val newValue = !oldValue

        try {
            check(preferences.edit().putBoolean(preferenceKey, newValue).commit()) {
                "Could not persist Quick Settings tile state"
            }
            applyServiceState(newValue)
            updateTileState(newValue)
        } catch (exception: Exception) {
            Log.e(TAG, "Could not change service state from Quick Settings", exception)

            // Keep the preference and visual state aligned if starting/stopping failed.
            preferences.edit().putBoolean(preferenceKey, oldValue).commit()
            try {
                applyServiceState(oldValue)
            } catch (rollbackException: Exception) {
                Log.e(TAG, "Could not restore previous service state", rollbackException)
            }
            updateTileState(oldValue)
        }
    }

    private fun refreshTileFromPreferences() {
        updateTileState(isFeatureEnabled())
    }

    private fun updateTileState(enabled: Boolean) {
        val tile = qsTile ?: return
        tile.label = getString(tileLabelRes)
        tile.icon = Icon.createWithResource(this, tileIconRes)
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    companion object {
        private const val TAG = "ServiceControlTile"
    }
}
