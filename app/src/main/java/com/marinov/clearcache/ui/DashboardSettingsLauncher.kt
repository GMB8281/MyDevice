package com.marinov.clearcache.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings

/** Opens the appropriate Android Settings screen, with OEM/version fallbacks. */
internal object DashboardSettingsLauncher {

    fun launch(context: Context, option: String): Boolean {
        val intents = when (option) {
            DashboardOption.BATTERY -> listOf(
                Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
                Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
            )

            DashboardOption.STORAGE -> listOf(
                Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )

            else -> return false
        }

        for (intent in intents) {
            try {
                if (context !is Activity) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
                // Try the next system settings destination.
            } catch (_: SecurityException) {
                // Some OEM settings activities reject their specific action.
                // Try the generic fallback below.
            }
        }
        return false
    }
}
