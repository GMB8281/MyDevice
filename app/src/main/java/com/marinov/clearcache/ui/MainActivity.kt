package com.marinov.clearcache.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.marinov.clearcache.R
import com.marinov.clearcache.logic.AlarmScheduler
import com.marinov.clearcache.logic.RootHelper
import com.marinov.clearcache.ui.quicktiles.QuickTileUpdater

/** Main dashboard host. It switches between single-pane and master/detail layouts. */
class MainActivity : AppCompatActivity(), DashboardNavigation {

    private var selectedDetail: String? = null
    private lateinit var masterContainer: FrameLayout
    private lateinit var detailContainer: FrameLayout
    private lateinit var backCallback: OnBackPressedCallback

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WatchUi.setContentView(this, R.layout.activity_main)

        masterContainer = findViewById(R.id.master_container)
        detailContainer = findViewById(R.id.detail_container)
        selectedDetail = savedInstanceState?.getString(STATE_SELECTED_DETAIL)

        // These flows can launch system UI. Do not relaunch them when Android
        // recreates the Activity after rotation or a resizable-window change.
        if (savedInstanceState == null) {
            RootHelper.requestRootPermission()
            requestBatteryOptimizationAndNotifications()
        }

        if (supportFragmentManager.findFragmentById(R.id.master_container) == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.master_container, DashboardMenuFragment())
                .commitNow()
        }

        if (isDashboardDualPane()) {
            masterContainer.visibility = View.VISIBLE
            detailContainer.visibility = View.VISIBLE
            if (supportFragmentManager.findFragmentById(R.id.detail_container) == null) {
                showDetailFragment(selectedDetail ?: DashboardOption.NONE)
            }
        } else if (selectedDetail != null) {
            masterContainer.visibility = View.GONE
            detailContainer.visibility = View.VISIBLE
            if (supportFragmentManager.findFragmentById(R.id.detail_container) == null) {
                showDetailFragment(selectedDetail!!)
            }
        } else {
            masterContainer.visibility = View.VISIBLE
            detailContainer.visibility = View.GONE
        }

        backCallback = object : OnBackPressedCallback(selectedDetail != null) {
            override fun handleOnBackPressed() {
                onDashboardDetailBackRequested()
            }
        }
        onBackPressedDispatcher.addCallback(this, backCallback)
    }

    override fun onResume() {
        super.onResume()
        AlarmScheduler.scheduleAllAggressively(this)
        QuickTileUpdater.refreshBatteryProtection(this)
        (supportFragmentManager.findFragmentById(R.id.master_container) as? DashboardMenuFragment)
            ?.refreshPowerModeItem()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(STATE_SELECTED_DETAIL, selectedDetail)
        super.onSaveInstanceState(outState)
    }

    override fun onDashboardOptionSelected(option: String) {
        if (option == DashboardOption.RESTRICTED_APPS && Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        if (supportFragmentManager.isStateSaved) return

        // On a phone in portrait, these two dashboard entries are shortcuts to
        // Android Settings rather than an intermediate in-app detail screen.
        // Tablets keep the master/detail flow even when held vertically.
        if (shouldOpenSystemSettingsDirectly(option) &&
            DashboardSettingsLauncher.launch(this, option)
        ) {
            return
        }
        selectedDetail = option
        backCallback.isEnabled = true

        masterContainer.visibility = if (isDashboardDualPane()) View.VISIBLE else View.GONE
        detailContainer.visibility = View.VISIBLE
        showDetailFragment(option)
    }

    override fun onDashboardDetailBackRequested() {
        if (isDashboardDualPane()) {
            selectedDetail = null
            showDetailFragment(DashboardOption.NONE)
            backCallback.isEnabled = false
        } else {
            selectedDetail = null
            detailContainer.visibility = View.GONE
            masterContainer.visibility = View.VISIBLE
            supportFragmentManager.findFragmentById(R.id.detail_container)?.let { fragment ->
                supportFragmentManager.beginTransaction().remove(fragment).commitNow()
            }
            backCallback.isEnabled = false
        }
    }

    override fun isDashboardDualPane(): Boolean =
        !WatchUi.isWatchSizedDevice(this) && resources.getBoolean(R.bool.is_dual_pane)

    private fun shouldOpenSystemSettingsDirectly(option: String): Boolean {
        if (WatchUi.isWatchSizedDevice(this)) return false
        if (option != DashboardOption.STORAGE && option != DashboardOption.BATTERY) return false
        val configuration = resources.configuration
        val isTablet = configuration.smallestScreenWidthDp >= TABLET_MIN_SMALLEST_WIDTH_DP
        val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        return !isTablet && isPortrait
    }

    private fun showDetailFragment(option: String) {
        if (supportFragmentManager.isStateSaved) return
        supportFragmentManager.beginTransaction()
            .setReorderingAllowed(true)
            .replace(R.id.detail_container, DashboardDetailFragment.newInstance(option))
            .commitNow()
    }

    @SuppressLint("BatteryLife")
    private fun requestBatteryOptimizationAndNotifications() {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
        intent.data = "package:$packageName".toUri()
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        if (!powerManager.isIgnoringBatteryOptimizations(packageName)) {
            try {
                startActivity(intent)
            } catch (e: Exception) {
                Log.e("Main", "Erro ao pedir isenção de otimização de bateria", e)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }
    }

    companion object {
        private const val STATE_SELECTED_DETAIL = "selected_dashboard_detail"
        private const val TABLET_MIN_SMALLEST_WIDTH_DP = 600
    }
}
