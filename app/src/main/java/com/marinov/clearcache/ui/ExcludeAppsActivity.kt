package com.marinov.clearcache.ui

import java.util.HashSet
import com.marinov.clearcache.R
import com.marinov.clearcache.logic.BatteryOptimizationHelper
import com.marinov.clearcache.logic.DefaultAppsHelper
import com.marinov.clearcache.logic.PrefsConstants
import androidx.core.content.edit

class ExcludeAppsActivity : BaseAppListActivity() {

    override fun getLayoutRes(): Int = R.layout.activity_exclude_apps
    override fun getTitleRes(): Int = R.string.exclude_apps_title
    override fun getSubtitleRes(): Int = R.string.exclude_apps_subtitle
    override fun getSaveButtonRes(): Int = R.string.exclude_apps_save_button

    override fun loadCheckedPackages(): Set<String> {
        return prefs.getStringSet(PrefsConstants.KEY_EXCLUDED_PACKAGES, emptySet())
            ?.toSet() ?: emptySet()
    }

    override fun loadLockedPackages(): Set<String> {
        // Mandatory exclusions: this app, SystemUI, default apps and all apps
        // exempted from battery optimization (including Always-on selections).
        val locked = DefaultAppsHelper.getMandatoryExcludedPackages(this).toMutableSet()
        locked.addAll(BatteryOptimizationHelper.getNotOptimizedPackages(this))
        return locked
    }

    override fun saveSelection(selectedPackages: Set<String>) {
        // Locked packages are intentionally not persisted; they are re-injected dynamically.
        prefs.edit {
            putStringSet(PrefsConstants.KEY_EXCLUDED_PACKAGES, HashSet(selectedPackages))
                .putBoolean(PrefsConstants.KEY_EXCLUDE_CONFIGURED, true)
        }
        finish()
    }
}
