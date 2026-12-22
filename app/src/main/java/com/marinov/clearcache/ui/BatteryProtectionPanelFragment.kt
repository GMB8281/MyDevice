package com.marinov.clearcache.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.fragment.app.Fragment
import com.google.android.material.materialswitch.MaterialSwitch
import com.marinov.clearcache.R
import com.marinov.clearcache.logic.PrefsConstants
import com.marinov.clearcache.service.BatteryProtectionService
import com.marinov.clearcache.ui.quicktiles.QuickTileUpdater

/** Battery-protection controls hosted in the dashboard detail pane. */
class BatteryProtectionPanelFragment : Fragment() {

    private lateinit var protectionSwitch: MaterialSwitch
    private lateinit var stateText: TextView
    private lateinit var weakSpinner: Spinner
    private lateinit var criticalSpinner: Spinner
    private lateinit var reserveSpinner: Spinner

    private var weakLevel = 20
    private var criticalLevel = 10
    private var reserveLevel = 5
    private var updatingAdapters = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = WatchUi.inflate(inflater, requireContext(), R.layout.fragment_battery_protection_panel, container)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val context = requireContext()
        val prefs = context.getSharedPreferences(PrefsConstants.PREFS_NAME, android.content.Context.MODE_PRIVATE)

        protectionSwitch = view.findViewById(R.id.switch_protection)
        stateText = view.findViewById(R.id.text_switch_state)
        weakSpinner = view.findViewById(R.id.spinner_weak)
        criticalSpinner = view.findViewById(R.id.spinner_critical)
        reserveSpinner = view.findViewById(R.id.spinner_reserve)

        weakLevel = prefs.getInt(PrefsConstants.KEY_WEAK_BATTERY, 20).coerceIn(2, MAX_WEAK_LEVEL)
        criticalLevel = prefs.getInt(PrefsConstants.KEY_CRITICAL_BATTERY, 10).coerceIn(1, weakLevel - 1)
        reserveLevel = prefs.getInt(PrefsConstants.KEY_ENERGY_RESERVE, 5).coerceIn(0, criticalLevel - 1)
        prefs.edit {
            putInt(PrefsConstants.KEY_WEAK_BATTERY, weakLevel)
            putInt(PrefsConstants.KEY_CRITICAL_BATTERY, criticalLevel)
            putInt(PrefsConstants.KEY_ENERGY_RESERVE, reserveLevel)
        }

        protectionSwitch.isChecked = prefs.getBoolean(PrefsConstants.KEY_BATTERY_PROTECTION_ENABLED, false)
        updateUiState(protectionSwitch.isChecked)
        updateSpinnerAdapters()
        setupSpinnerListeners(prefs)

        protectionSwitch.setOnCheckedChangeListener { _, checked ->
            updateUiState(checked)
            prefs.edit { putBoolean(PrefsConstants.KEY_BATTERY_PROTECTION_ENABLED, checked) }
            val serviceIntent = Intent(context, BatteryProtectionService::class.java)
            if (checked) ContextCompat.startForegroundService(context, serviceIntent)
            else context.stopService(serviceIntent)
            QuickTileUpdater.refreshBatteryProtection(context)
        }
    }

    private fun setupSpinnerListeners(prefs: android.content.SharedPreferences) {
        reserveSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (updatingAdapters) return
                val value = selectedValue(parent) ?: return
                if (value == reserveLevel) return
                reserveLevel = value
                prefs.edit { putInt(PrefsConstants.KEY_ENERGY_RESERVE, reserveLevel) }
                if (criticalLevel <= reserveLevel) criticalLevel = reserveLevel + 1
                if (weakLevel <= criticalLevel) weakLevel = criticalLevel + 1
                prefs.edit {
                    putInt(PrefsConstants.KEY_CRITICAL_BATTERY, criticalLevel)
                    putInt(PrefsConstants.KEY_WEAK_BATTERY, weakLevel)
                }
                updateSpinnerAdapters()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        criticalSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (updatingAdapters) return
                val value = selectedValue(parent) ?: return
                if (value == criticalLevel) return
                criticalLevel = value
                if (weakLevel <= criticalLevel) weakLevel = criticalLevel + 1
                prefs.edit {
                    putInt(PrefsConstants.KEY_CRITICAL_BATTERY, criticalLevel)
                    putInt(PrefsConstants.KEY_WEAK_BATTERY, weakLevel)
                }
                updateSpinnerAdapters()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        weakSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (updatingAdapters) return
                val value = selectedValue(parent) ?: return
                if (value != weakLevel) {
                    weakLevel = value
                    prefs.edit { putInt(PrefsConstants.KEY_WEAK_BATTERY, weakLevel) }
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    private fun selectedValue(parent: AdapterView<*>?): Int? {
        val spinner = parent ?: return null
        return (spinner.getItemAtPosition(spinner.selectedItemPosition) as? String)
            ?.replace("%", "")?.toIntOrNull()
    }

    private fun updateSpinnerAdapters() {
        updatingAdapters = true
        val context = requireContext()
        val reserveValues = (0..MAX_RESERVE_LEVEL).toList()
        val criticalValues = ((reserveLevel + 1)..MAX_CRITICAL_LEVEL).toList()
        val weakValues = ((criticalLevel + 1)..MAX_WEAK_LEVEL).toList()

        fun setAdapter(spinner: Spinner, values: List<Int>, selected: Int) {
            val labels = values.map { context.getString(R.string.percent_format, it) }
            val adapter = ArrayAdapter(context, android.R.layout.simple_spinner_item, labels)
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            spinner.adapter = adapter
            spinner.setSelection(values.indexOf(selected).coerceAtLeast(0))
        }

        setAdapter(reserveSpinner, reserveValues, reserveLevel)
        setAdapter(criticalSpinner, criticalValues, criticalLevel)
        setAdapter(weakSpinner, weakValues, weakLevel)
        updatingAdapters = false
    }

    private fun updateUiState(enabled: Boolean) {
        stateText.text = getString(if (enabled) R.string.status_enabled else R.string.status_disabled)
        val alpha = if (enabled) 1f else 0.4f
        weakSpinner.isEnabled = enabled
        weakSpinner.alpha = alpha
        criticalSpinner.isEnabled = enabled
        criticalSpinner.alpha = alpha
        reserveSpinner.isEnabled = enabled
        reserveSpinner.alpha = alpha
        view?.findViewById<TextView>(R.id.label_weak)?.alpha = alpha
        view?.findViewById<TextView>(R.id.label_critical)?.alpha = alpha
        view?.findViewById<TextView>(R.id.label_reserve)?.alpha = alpha
    }

    companion object {
        private const val MAX_WEAK_LEVEL = 60
        private const val MAX_CRITICAL_LEVEL = MAX_WEAK_LEVEL - 1
        private const val MAX_RESERVE_LEVEL = MAX_CRITICAL_LEVEL - 1
    }
}
