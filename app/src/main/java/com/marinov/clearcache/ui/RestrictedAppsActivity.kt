package com.marinov.clearcache.ui

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import com.marinov.clearcache.R
import com.marinov.clearcache.data.AppInfo
import com.marinov.clearcache.logic.BackgroundRestrictionHelper
import com.marinov.clearcache.logic.BatteryOptimizationHelper
import com.marinov.clearcache.logic.AlwaysOnHelper
import java.util.concurrent.Executors

/** Manages apps restricted by Android from running in the background. */
class RestrictedAppsActivity : BaseAppListActivity() {

    private val rootExecutor = Executors.newSingleThreadExecutor()

    // This AppOps-based feature is exposed only from Android 9 (API 28).
    override fun isScreenSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    override fun getLayoutRes(): Int = R.layout.activity_restricted_apps
    override fun getTitleRes(): Int = R.string.restricted_apps_title
    override fun getSubtitleRes(): Int = R.string.restricted_apps_subtitle

    /** Mirrors Always-on: display only apps not included in the system image. */
    override fun shouldIncludeApp(app: ApplicationInfo, pm: PackageManager): Boolean {
        return (app.flags and ApplicationInfo.FLAG_SYSTEM) == 0
    }

    override fun loadCheckedPackages(): Set<String> {
        // AppOpsManager reads this state without root.
        return BackgroundRestrictionHelper.getRestrictedPackages(this)
    }

    override fun loadLockedPackages(): Set<String> = emptySet()

    /**
     * Apps that are mandatory in Always-on (active device admins/default dialer/SMS),
     * plus apps already exempted from battery optimization, cannot be restricted here.
     */
    override fun loadExcludedPackages(): Set<String> {
        return BatteryOptimizationHelper.getNotOptimizedPackages(this) +
            AlwaysOnHelper.getMandatoryPackages(this)
    }

    override fun onAppToggled(app: AppInfo, checked: Boolean) {
        rootExecutor.execute {
            val result = BackgroundRestrictionHelper.setRestricted(
                applicationContext,
                app.packageName,
                checked
            )
            if (result == BackgroundRestrictionHelper.ApplyResult.SUCCESS) return@execute

            // The UI always converges back to the state actually reported by Android.
            val actual = BackgroundRestrictionHelper.isRestricted(
                applicationContext,
                app.packageName
            )
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                app.isChecked = actual
                notifyListChanged()
                Toast.makeText(
                    this,
                    if (result == BackgroundRestrictionHelper.ApplyResult.SYSTEM_PROTECTED) {
                        R.string.restricted_apps_system_error
                    } else {
                        R.string.restricted_apps_apply_error
                    },
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onDestroy() {
        rootExecutor.shutdown()
        super.onDestroy()
    }
}
