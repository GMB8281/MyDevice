package com.marinov.clearcache.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButton
import com.marinov.clearcache.R

/** Detail panel for dashboard items that hand off to Android settings or another workflow. */
class ActionPanelFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = WatchUi.inflate(inflater, requireContext(), R.layout.fragment_action_detail, container)

    private val option: String
        get() = requireArguments().getString(ARG_OPTION, DashboardOption.NONE)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val title = view.findViewById<TextView>(R.id.action_title)
        val description = view.findViewById<TextView>(R.id.action_description)
        val button = view.findViewById<MaterialButton>(R.id.action_button)

        if (option == DashboardOption.NONE) {
            title.setText(R.string.dashboard_choose_option_title)
            description.setText(R.string.dashboard_choose_option_description)
            button.visibility = View.GONE
            return
        }

        val metadata = metadataFor(option)
        title.visibility = View.GONE
        title.setText(metadata.first)
        description.setText(metadata.second)
        button.setText(metadata.third)
        button.setOnClickListener { performAction() }

        if (option == DashboardOption.POWER_MODE) {
            val available = requireContext().packageManager
                .getLaunchIntentForPackage(POWER_MODE_PACKAGE) != null
            button.isEnabled = available
            if (!available) description.setText(R.string.dashboard_power_mode_unavailable)
        }
    }

    private fun metadataFor(option: String): Triple<Int, Int, Int> = when (option) {
        DashboardOption.BATTERY -> Triple(R.string.item_battery, R.string.item_battery_desc, R.string.dashboard_open_action)
        DashboardOption.STORAGE -> Triple(R.string.item_storage, R.string.item_storage_desc, R.string.dashboard_open_action)
        DashboardOption.CLEAN_CACHE -> Triple(R.string.item_clean_cache, R.string.item_clean_cache_desc, R.string.dashboard_start_action)
        DashboardOption.POWER_MODE -> Triple(R.string.item_power_mode, R.string.item_power_mode_desc, R.string.dashboard_open_action)
        else -> Triple(R.string.dashboard_choose_option_title, R.string.dashboard_choose_option_description, R.string.dashboard_open_action)
    }

    private fun performAction() {
        when (option) {
            DashboardOption.BATTERY, DashboardOption.STORAGE -> {
                DashboardSettingsLauncher.launch(requireContext(), option)
            }
            DashboardOption.CLEAN_CACHE -> startActivity(Intent(requireContext(), CleanCacheDialogActivity::class.java))
            DashboardOption.POWER_MODE -> {
                requireContext().packageManager.getLaunchIntentForPackage(POWER_MODE_PACKAGE)?.let { startActivity(it) }
            }
        }
    }

    companion object {
        private const val ARG_OPTION = "dashboard_option"
        private const val POWER_MODE_PACKAGE = "com.marinov.powermanagement"

        fun newInstance(option: String) = ActionPanelFragment().apply {
            arguments = Bundle().apply { putString(ARG_OPTION, option) }
        }
    }
}
