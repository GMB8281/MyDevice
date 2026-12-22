package com.marinov.clearcache.ui

import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.marinov.clearcache.R

/** Master pane: the same dashboard options shown by the original MainActivity. */
class DashboardMenuFragment : Fragment() {

    private var powerModeItem: View? = null
    private var useWatchLabels = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = WatchUi.inflate(inflater, requireContext(), R.layout.fragment_dashboard_menu, container)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        useWatchLabels = WatchUi.isWatchSizedDevice(requireContext())

        setDashboardItem(view, R.id.btn_battery, R.drawable.ic_battery,
            R.string.item_battery, R.string.item_battery_desc, DashboardOption.BATTERY)
        setDashboardItem(view, R.id.btn_always_on, R.drawable.ic_always_on,
            R.string.item_always_on, R.string.item_always_on_desc, DashboardOption.ALWAYS_ON)

        val restricted = view.findViewById<View>(R.id.btn_restricted_apps)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            setDashboardItem(view, R.id.btn_restricted_apps, R.drawable.ic_restricted_apps,
                R.string.item_restricted_apps, R.string.item_restricted_apps_desc,
                DashboardOption.RESTRICTED_APPS)
            restricted.visibility = View.VISIBLE
        } else {
            restricted.visibility = View.GONE
        }

        setDashboardItem(view, R.id.btn_storage, R.drawable.ic_storage,
            R.string.item_storage, R.string.item_storage_desc, DashboardOption.STORAGE)
        setDashboardItem(view, R.id.btn_clean_cache, android.R.drawable.ic_menu_delete,
            R.string.item_clean_cache, R.string.item_clean_cache_desc, DashboardOption.CLEAN_CACHE)
        powerModeItem = view.findViewById(R.id.btn_power_mode)
        setDashboardItem(view, R.id.btn_power_mode, R.drawable.ic_performance,
            R.string.item_power_mode, R.string.item_power_mode_desc, DashboardOption.POWER_MODE)
        setDashboardItem(view, R.id.btn_auto_reboot, R.drawable.ic_reboot,
            R.string.item_auto_reboot, R.string.item_auto_reboot_desc, DashboardOption.AUTO_REBOOT)
        setDashboardItem(view, R.id.btn_auto_clean, R.drawable.ic_auto_clean,
            R.string.item_auto_clean, R.string.item_auto_clean_desc, DashboardOption.AUTO_CLEAN)
        setDashboardItem(view, R.id.btn_battery_protection, R.drawable.ic_battery_protection,
            R.string.item_battery_protection, R.string.item_battery_protection_desc,
            DashboardOption.BATTERY_PROTECTION)

        refreshPowerModeItem()
    }

    fun refreshPowerModeItem() {
        val item = powerModeItem ?: return
        if (!isAdded) return
        val available = requireContext().packageManager
            .getLaunchIntentForPackage(POWER_MODE_PACKAGE) != null
        item.alpha = if (available) 1f else 0.5f
        item.isEnabled = available
        item.setOnClickListener(
            if (available) View.OnClickListener {
                (activity as? DashboardNavigation)?.onDashboardOptionSelected(DashboardOption.POWER_MODE)
            } else null
        )
    }

    private fun setDashboardItem(
        root: View,
        layoutId: Int,
        iconRes: Int,
        titleRes: Int,
        subtitleRes: Int,
        option: String
    ) {
        val container = root.findViewById<View>(layoutId)
        container.findViewById<ImageView>(R.id.item_icon).setImageResource(iconRes)
        val displayedTitle = if (useWatchLabels) watchTitleFor(option) ?: titleRes else titleRes
        container.findViewById<TextView>(R.id.item_title).setText(displayedTitle)
        container.findViewById<TextView>(R.id.item_subtitle).setText(subtitleRes)
        container.setOnClickListener {
            (activity as? DashboardNavigation)?.onDashboardOptionSelected(option)
        }
    }

    private fun watchTitleFor(option: String): Int? = when (option) {
        DashboardOption.BATTERY -> R.string.watch_item_battery
        DashboardOption.ALWAYS_ON -> R.string.watch_item_always_on
        DashboardOption.RESTRICTED_APPS -> R.string.watch_item_restricted_apps
        DashboardOption.STORAGE -> R.string.watch_item_storage
        DashboardOption.CLEAN_CACHE -> R.string.watch_item_clean_cache
        DashboardOption.POWER_MODE -> R.string.watch_item_power_mode
        DashboardOption.AUTO_REBOOT -> R.string.watch_item_auto_reboot
        DashboardOption.AUTO_CLEAN -> R.string.watch_item_auto_clean
        DashboardOption.BATTERY_PROTECTION -> R.string.watch_item_battery_protection
        else -> null
    }

    companion object {
        private const val POWER_MODE_PACKAGE = "com.marinov.powermanagement"
    }
}
