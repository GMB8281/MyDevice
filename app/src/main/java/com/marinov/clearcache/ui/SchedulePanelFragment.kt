package com.marinov.clearcache.ui

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.TimePicker
import androidx.fragment.app.Fragment
import com.google.android.material.materialswitch.MaterialSwitch
import com.marinov.clearcache.R
import com.marinov.clearcache.logic.AlarmScheduler
import com.marinov.clearcache.logic.PrefsConstants
import com.marinov.clearcache.logic.ScheduleType
import androidx.core.content.edit

/** Reuses the existing automatic-clean/reboot form inside the dashboard detail pane. */
class SchedulePanelFragment : Fragment() {

    private var type: String = TYPE_CLEAN
    private lateinit var prefs: SharedPreferences
    private lateinit var serviceSwitch: MaterialSwitch
    private lateinit var stateText: TextView
    private lateinit var timePicker: TimePicker
    private lateinit var scheduleSection: ScheduleSection

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        type = requireArguments().getString(ARG_TYPE, TYPE_CLEAN)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = WatchUi.inflate(
        inflater,
        requireContext(),
        if (type == TYPE_REBOOT) R.layout.fragment_schedule_reboot_panel
        else R.layout.fragment_schedule_clean_panel,
        container
    )

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = requireContext().getSharedPreferences(PrefsConstants.PREFS_NAME, Context.MODE_PRIVATE)
        val isReboot = type == TYPE_REBOOT
        serviceSwitch = view.findViewById(if (isReboot) R.id.switch_reboot else R.id.switch_clean)
        stateText = view.findViewById(R.id.text_switch_state)
        timePicker = view.findViewById(R.id.time_picker)
        timePicker.setIs24HourView(true)

        scheduleSection = ScheduleSection(
            root = view,
            prefs = prefs,
            config = ScheduleSection.Config(
                typeKey = if (isReboot) PrefsConstants.KEY_REBOOT_SCHEDULE_TYPE else PrefsConstants.KEY_CLEAN_SCHEDULE_TYPE,
                defaultType = if (isReboot) ScheduleType.WEEKLY else ScheduleType.DAILY,
                dayPrefix = if (isReboot) PrefsConstants.KEY_REBOOT_DAY_PREFIX else PrefsConstants.KEY_CLEAN_DAY_PREFIX,
                dayOfMonthKey = if (isReboot) PrefsConstants.KEY_REBOOT_DAY_OF_MONTH else PrefsConstants.KEY_CLEAN_DAY_OF_MONTH
            ),
            onChanged = {
                if (serviceSwitch.isChecked) {
                    if (isReboot) AlarmScheduler.scheduleReboot(requireContext())
                    else AlarmScheduler.scheduleClean(requireContext())
                }
            },
            onNoDaySelected = { serviceSwitch.isChecked = false }
        )

        loadPreferences(isReboot)

        serviceSwitch.setOnCheckedChangeListener { _, isChecked ->
            updateUiState(isChecked)
            prefs.edit {
                putBoolean(
                    if (isReboot) PrefsConstants.KEY_AUTO_REBOOT_ENABLED else PrefsConstants.KEY_AUTO_CLEAN_ENABLED,
                    isChecked
                )
            }
            if (isChecked) scheduleSection.ensureDayForWeekly()
            if (isReboot) AlarmScheduler.scheduleReboot(requireContext())
            else AlarmScheduler.scheduleClean(requireContext())
        }

        timePicker.setOnTimeChangedListener { _, hour, minute ->
            prefs.edit {
                putInt(
                    if (isReboot) PrefsConstants.KEY_REBOOT_HOUR else PrefsConstants.KEY_CLEAN_HOUR,
                    hour
                )
                    .putInt(if (isReboot) PrefsConstants.KEY_REBOOT_MINUTE else PrefsConstants.KEY_CLEAN_MINUTE, minute)
                }
            if (serviceSwitch.isChecked) {
                if (isReboot) AlarmScheduler.scheduleReboot(requireContext())
                else AlarmScheduler.scheduleClean(requireContext())
            }
        }
    }

    private fun loadPreferences(isReboot: Boolean) {
        val enabled = prefs.getBoolean(
            if (isReboot) PrefsConstants.KEY_AUTO_REBOOT_ENABLED else PrefsConstants.KEY_AUTO_CLEAN_ENABLED,
            true
        )
        serviceSwitch.isChecked = enabled
        updateUiState(enabled)
        timePicker.hour = prefs.getInt(
            if (isReboot) PrefsConstants.KEY_REBOOT_HOUR else PrefsConstants.KEY_CLEAN_HOUR,
            3
        )
        timePicker.minute = prefs.getInt(
            if (isReboot) PrefsConstants.KEY_REBOOT_MINUTE else PrefsConstants.KEY_CLEAN_MINUTE,
            0
        )
    }

    private fun updateUiState(enabled: Boolean) {
        stateText.text = getString(if (enabled) R.string.status_enabled else R.string.status_disabled)
        timePicker.isEnabled = enabled
        timePicker.alpha = if (enabled) 1f else 0.4f
        scheduleSection.setEnabledState(enabled)
    }

    companion object {
        const val TYPE_CLEAN = "clean"
        const val TYPE_REBOOT = "reboot"
        private const val ARG_TYPE = "schedule_panel_type"

        fun newInstance(type: String) = SchedulePanelFragment().apply {
            arguments = Bundle().apply { putString(ARG_TYPE, type) }
        }
    }
}
