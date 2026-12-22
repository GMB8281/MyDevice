package com.marinov.clearcache.logic

/** SharedPreferences keys used throughout the application. */
object PrefsConstants {
    const val PREFS_NAME = "app_prefs"

    // Exclude Apps
    const val KEY_EXCLUDE_CONFIGURED = "exclude_list_configured"
    const val KEY_EXCLUDED_PACKAGES = "excluded_packages"

    // Auto Reboot
    const val KEY_AUTO_REBOOT_ENABLED = "auto_reboot_enabled"
    const val KEY_REBOOT_HOUR = "reboot_hour"
    const val KEY_REBOOT_MINUTE = "reboot_minute"
    const val KEY_REBOOT_DAY_PREFIX = "reboot_day_"
    const val KEY_REBOOT_SCHEDULE_TYPE = "reboot_schedule_type" // daily | weekly | monthly
    const val KEY_REBOOT_DAY_OF_MONTH = "reboot_day_of_month" // 1..31

    // Auto Clean
    const val KEY_AUTO_CLEAN_ENABLED = "auto_clean_enabled"
    const val KEY_CLEAN_HOUR = "clean_hour"
    const val KEY_CLEAN_MINUTE = "clean_minute"
    const val KEY_CLEAN_DAY_PREFIX = "clean_day_"
    const val KEY_CLEAN_SCHEDULE_TYPE = "clean_schedule_type" // daily | weekly | monthly
    const val KEY_CLEAN_DAY_OF_MONTH = "clean_day_of_month" // 1..31

    // Battery Protection
    const val KEY_BATTERY_PROTECTION_ENABLED = "battery_protection_enabled"
    const val KEY_WEAK_BATTERY = "weak_battery_level"
    const val KEY_CRITICAL_BATTERY = "critical_battery_level"
    const val KEY_ENERGY_RESERVE = "energy_reserve_level"
}
