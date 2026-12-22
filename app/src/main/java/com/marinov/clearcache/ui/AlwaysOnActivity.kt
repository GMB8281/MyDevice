package com.marinov.clearcache.ui

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import com.marinov.clearcache.R
import com.marinov.clearcache.data.AppInfo
import com.marinov.clearcache.logic.AlwaysOnHelper
import com.marinov.clearcache.logic.BatteryOptimizationHelper
import com.marinov.clearcache.logic.DefaultAppsHelper
import com.marinov.clearcache.logic.DeviceAdminHelper
import java.util.concurrent.Executors

/** Manages apps exempted from Android battery optimization. */
class AlwaysOnActivity : BaseAppListActivity() {

    // A single queue preserves the order of rapid checkbox changes.
    private val rootExecutor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Remove the legacy local record; the real system state is authoritative.
        AlwaysOnHelper.clearLegacyRecord(this)
        super.onCreate(savedInstanceState)
    }

    override fun getLayoutRes(): Int = R.layout.activity_always_on
    override fun getTitleRes(): Int = R.string.always_on_title
    override fun getSubtitleRes(): Int = R.string.always_on_subtitle

    /** Same strict user-installed-app filter used by the original screen. */
    override fun shouldIncludeApp(app: ApplicationInfo, pm: PackageManager): Boolean {
        return (app.flags and ApplicationInfo.FLAG_SYSTEM) == 0
    }

    override fun loadCheckedPackages(): Set<String> {
        // Live system scan on every screen opening; no local state is stored.
        return BatteryOptimizationHelper.getNotOptimizedPackages(this)
    }

    override fun loadLockedPackages(): Set<String> {
        // Android protects active device admins and the default dialer / SMS app.
        val locked = DeviceAdminHelper.getActiveAdminPackages(this).toMutableSet()
        DefaultAppsHelper.getDefaultDialerPackage(this)?.let(locked::add)
        DefaultAppsHelper.getDefaultSmsPackage(this)?.let(locked::add)
        return locked
    }

    override fun onAppToggled(app: AppInfo, checked: Boolean) {
        rootExecutor.execute {
            val result = AlwaysOnHelper.setNotOptimized(
                applicationContext,
                app.packageName,
                checked
            )
            if (result == AlwaysOnHelper.ApplyResult.SUCCESS) return@execute

            // On failure, restore the checkbox to the actual system state.
            val actual = BatteryOptimizationHelper.isNotOptimized(
                applicationContext,
                app.packageName
            )
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                app.isChecked = actual
                notifyListChanged()
                Toast.makeText(
                    this,
                    if (result == AlwaysOnHelper.ApplyResult.SYSTEM_PROTECTED) {
                        R.string.always_on_system_app_error
                    } else {
                        R.string.always_on_apply_error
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
