package com.marinov.clearcache.ui

/** Stable identifiers for dashboard destinations hosted by MainActivity. */
object DashboardOption {
    const val BATTERY = "battery"
    const val ALWAYS_ON = "always_on"
    const val RESTRICTED_APPS = "restricted_apps"
    const val STORAGE = "storage"
    const val CLEAN_CACHE = "clean_cache"
    const val POWER_MODE = "power_mode"
    const val AUTO_REBOOT = "auto_reboot"
    const val AUTO_CLEAN = "auto_clean"
    const val BATTERY_PROTECTION = "battery_protection"
    const val NONE = "none"
}

interface DashboardNavigation {
    fun onDashboardOptionSelected(option: String)
    fun onDashboardDetailBackRequested()
    fun isDashboardDualPane(): Boolean
}
