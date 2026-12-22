package com.marinov.clearcache.data

import android.graphics.drawable.Drawable

/** One app row in the shared app-selection screens. */
data class AppInfo(
    var appName: String = "",
    var packageName: String = "",
    var icon: Drawable? = null,
    var isChecked: Boolean = false,
    /** Locked apps remain checked and cannot be changed by the user. */
    var isLocked: Boolean = false
)
