package com.marinov.clearcache.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.View
import androidx.fragment.app.Fragment
import com.google.android.material.appbar.CollapsingToolbarLayout
import com.google.android.material.appbar.MaterialToolbar
import com.marinov.clearcache.R

/** Detail pane that hosts the feature-specific configuration fragment. */
class DashboardDetailFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = WatchUi.inflate(inflater, requireContext(), R.layout.fragment_dashboard_detail, container)

    private val option: String
        get() = requireArguments().getString(ARG_OPTION, DashboardOption.NONE)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val toolbar = view.findViewById<MaterialToolbar>(R.id.detail_toolbar)
        val collapsingToolbar = view.findViewById<View>(R.id.detail_collapsing_toolbar) as? CollapsingToolbarLayout
        val appBar: View? = view.findViewById(R.id.detail_appbar)
        val navigation = activity as? DashboardNavigation
        val isDualPane = navigation?.isDashboardDualPane() == true
        val isAppList = option == DashboardOption.ALWAYS_ON || option == DashboardOption.RESTRICTED_APPS

        if (collapsingToolbar != null) {
            // Portrait layouts (including portrait tablets) use the expanded Material 3 title.
            // Tablet split view has a master pane, so its detail header does not need a back arrow.
            if (isAppList) {
                collapsingToolbar.title = ""
                collapsingToolbar.layoutParams?.let { params ->
                    // App-list screens already provide their own collapsing title below this bar.
                    params.height = toolbar.layoutParams.height
                    collapsingToolbar.layoutParams = params
                }
                toolbar.title = ""
                if (isDualPane) {
                    toolbar.navigationIcon = null
                } else {
                    toolbar.setNavigationOnClickListener { navigation?.onDashboardDetailBackRequested() }
                }
            } else if (option == DashboardOption.NONE) {
                appBar?.visibility = View.GONE
            } else {
                toolbar.title = ""
                if (isDualPane) toolbar.navigationIcon = null
                else toolbar.setNavigationOnClickListener { navigation?.onDashboardDetailBackRequested() }
                collapsingToolbar.title = titleFor(option)
            }
        } else {
            // Landscape keeps the compact titles that were already used in the detail pane.
            toolbar.title = if (option == DashboardOption.NONE) "" else titleFor(option)
            if (isDualPane) {
                toolbar.navigationIcon = null
                toolbar.visibility = if (isAppList || option == DashboardOption.NONE) View.GONE else View.VISIBLE
            } else {
                if (isAppList) toolbar.title = ""
                toolbar.setNavigationOnClickListener { navigation?.onDashboardDetailBackRequested() }
            }
        }

        if (childFragmentManager.findFragmentById(R.id.detail_content) == null) {
            val content = when (option) {
                DashboardOption.ALWAYS_ON -> AppListPanelFragment.newInstance(AppListPanelFragment.TYPE_ALWAYS_ON)
                DashboardOption.RESTRICTED_APPS -> AppListPanelFragment.newInstance(AppListPanelFragment.TYPE_RESTRICTED)
                DashboardOption.AUTO_REBOOT -> SchedulePanelFragment.newInstance(SchedulePanelFragment.TYPE_REBOOT)
                DashboardOption.AUTO_CLEAN -> SchedulePanelFragment.newInstance(SchedulePanelFragment.TYPE_CLEAN)
                DashboardOption.BATTERY_PROTECTION -> BatteryProtectionPanelFragment()
                else -> ActionPanelFragment.newInstance(option)
            }
            childFragmentManager.beginTransaction()
                .setReorderingAllowed(true)
                .replace(R.id.detail_content, content)
                .commitNow()
        }
    }


    private fun titleFor(option: String): CharSequence = when (option) {
        DashboardOption.BATTERY -> getString(R.string.item_battery)
        DashboardOption.ALWAYS_ON -> getString(R.string.always_on_title)
        DashboardOption.RESTRICTED_APPS -> getString(R.string.restricted_apps_title)
        DashboardOption.STORAGE -> getString(R.string.item_storage)
        DashboardOption.CLEAN_CACHE -> getString(R.string.item_clean_cache)
        DashboardOption.POWER_MODE -> getString(R.string.item_power_mode)
        DashboardOption.AUTO_REBOOT -> getString(R.string.title_auto_reboot)
        DashboardOption.AUTO_CLEAN -> getString(R.string.title_auto_clean)
        DashboardOption.BATTERY_PROTECTION -> getString(R.string.title_battery_protection)
        else -> getString(R.string.app_name)
    }

    companion object {
        private const val ARG_OPTION = "dashboard_option"

        fun newInstance(option: String) = DashboardDetailFragment().apply {
            arguments = Bundle().apply { putString(ARG_OPTION, option) }
        }
    }
}
