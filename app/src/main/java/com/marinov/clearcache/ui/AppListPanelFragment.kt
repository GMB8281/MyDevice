package com.marinov.clearcache.ui

import android.annotation.SuppressLint
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Parcelable
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.marinov.clearcache.R
import com.marinov.clearcache.data.AppInfo
import com.marinov.clearcache.logic.AlwaysOnHelper
import com.marinov.clearcache.logic.BackgroundRestrictionHelper
import com.marinov.clearcache.logic.BatteryOptimizationHelper
import com.marinov.clearcache.logic.DefaultAppsHelper
import com.marinov.clearcache.logic.PrefsConstants
import java.util.HashSet
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import androidx.core.content.edit

/**
 * App list displayed inside the dashboard detail pane. The system-backed screens
 * apply changes immediately; the exclusion-style selection keeps a draft until Save.
 * Draft selections, search text and scroll position are saved across configuration
 * changes so switching between single- and dual-pane layouts does not lose work.
 */
class AppListPanelFragment : Fragment() {

    private var screenType: String = TYPE_ALWAYS_ON
    private val loader: ExecutorService = Executors.newSingleThreadExecutor()
    private val rootExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private val allApps = mutableListOf<AppInfo>()
    private val visibleApps = mutableListOf<AppInfo>()
    private var adapter: AppListAdapter? = null
    private var recyclerView: RecyclerView? = null
    private var progressBar: ProgressBar? = null
    private var saveButton: ExtendedFloatingActionButton? = null
    private var searchBar: EditText? = null
    private var pendingDraft: Set<String>? = null
    private var appsLoaded: Boolean = false
    private var savedSearchText: String = ""
    private var savedLayoutState: Parcelable? = null
    private var backCallback: OnBackPressedCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        screenType = requireArguments().getString(ARG_TYPE, TYPE_ALWAYS_ON)
        pendingDraft = savedInstanceState?.getStringArrayList(STATE_DRAFT)?.toSet()
        savedSearchText = savedInstanceState?.getString(STATE_SEARCH).orEmpty()
        savedLayoutState = savedInstanceState?.getParcelable(STATE_LAYOUT)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = WatchUi.inflate(inflater, requireContext(), layoutForScreen(), container)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val recycler = view.findViewById<RecyclerView>(R.id.apps_recycler_view)
        val progress = view.findViewById<ProgressBar>(R.id.progress_bar)
        val button = view.findViewById<ExtendedFloatingActionButton>(R.id.save_button)
        val search = view.findViewById<EditText>(R.id.search_bar)

        recyclerView = recycler
        progressBar = progress
        saveButton = button
        searchBar = search

        view.findViewById<android.widget.TextView>(R.id.title_text).setText(titleForScreen())
        view.findViewById<android.widget.TextView>(R.id.subtitle_text).setText(subtitleForScreen())

        recycler.layoutManager = LinearLayoutManager(requireContext())
        adapter = AppListAdapter(visibleApps) { app, checked -> onAppToggled(app, checked) }
        recycler.adapter = adapter

        if (screenType == TYPE_EXCLUDE) {
            button.setText(R.string.exclude_apps_save_button)
            button.visibility = View.VISIBLE
            button.setOnClickListener { saveDraftSelection() }
        } else {
            button.visibility = View.GONE
            recycler.setPadding(
                recycler.paddingLeft,
                recycler.paddingTop,
                recycler.paddingRight,
                (16 * resources.displayMetrics.density).toInt()
            )
        }

        if (savedSearchText.isNotEmpty()) search.setText(savedSearchText)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterApps(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        backCallback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val currentSearch = searchBar
                if (currentSearch != null && currentSearch.text.isNotEmpty()) {
                    currentSearch.setText("")
                } else {
                    isEnabled = false
                    requireActivity().onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        }.also { requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, it) }

        if (screenType == TYPE_ALWAYS_ON) {
            AlwaysOnHelper.clearLegacyRecord(requireContext().applicationContext)
        }
        loadApps()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (appsLoaded || pendingDraft != null) {
            val draft = if (!appsLoaded && pendingDraft != null) {
                ArrayList(pendingDraft!!)
            } else {
                allApps.asSequence()
                    .filter { it.isChecked && !it.isLocked }
                    .map { it.packageName }
                    .toCollection(ArrayList())
            }
            outState.putStringArrayList(STATE_DRAFT, draft)
        }
        outState.putString(STATE_SEARCH, searchBar?.text?.toString().orEmpty())
        outState.putParcelable(STATE_LAYOUT, recyclerView?.layoutManager?.onSaveInstanceState())
    }

    override fun onDestroy() {
        loader.shutdownNow()
        rootExecutor.shutdown()
        super.onDestroy()
    }

    override fun onDestroyView() {
        backCallback?.remove()
        backCallback = null
        recyclerView = null
        progressBar = null
        saveButton = null
        searchBar = null
        adapter = null
        super.onDestroyView()
    }

    private fun layoutForScreen(): Int = when (screenType) {
        TYPE_RESTRICTED -> R.layout.activity_restricted_apps
        TYPE_EXCLUDE -> R.layout.activity_exclude_apps
        else -> R.layout.activity_always_on
    }

    private fun titleForScreen(): Int = when (screenType) {
        TYPE_RESTRICTED -> R.string.restricted_apps_title
        TYPE_EXCLUDE -> R.string.exclude_apps_title
        else -> R.string.always_on_title
    }

    private fun subtitleForScreen(): Int = when (screenType) {
        TYPE_RESTRICTED -> R.string.restricted_apps_subtitle
        TYPE_EXCLUDE -> R.string.exclude_apps_subtitle
        else -> R.string.always_on_subtitle
    }

    private fun loadApps() {
        val progress = progressBar ?: return
        val recycler = recyclerView ?: return
        val button = saveButton ?: return
        progress.visibility = View.VISIBLE
        recycler.visibility = View.GONE
        button.isEnabled = false

        val appContext = requireContext().applicationContext
        loader.execute {
            val packageManager = appContext.packageManager
            val installedApps = try {
                packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            } catch (_: Exception) {
                emptyList()
            }

            val checkedPackages = loadCheckedPackages(appContext)
            val lockedPackages = loadLockedPackages(appContext)
            val excludedPackages = loadExcludedPackages(appContext)
            val draft = if (screenType == TYPE_EXCLUDE) pendingDraft else null
            val loaded = mutableListOf<AppInfo>()

            for (app in installedApps) {
                if (app.packageName in excludedPackages) continue
                if (!shouldIncludeApp(app, packageManager)) continue
                try {
                    val locked = app.packageName in lockedPackages
                    val checked = locked || app.packageName in (draft ?: checkedPackages)
                    loaded += AppInfo(
                        appName = packageManager.getApplicationLabel(app).toString(),
                        packageName = app.packageName,
                        icon = packageManager.getApplicationIcon(app),
                        isChecked = checked,
                        isLocked = locked
                    )
                } catch (_: Exception) {
                    // The app may have been uninstalled while the list was loading.
                }
            }
            loaded.sortWith(
                compareBy({ if (it.isChecked) 0 else 1 }, { it.appName.lowercase(Locale.ROOT) })
            )

            activity?.runOnUiThread {
                if (!isAdded || view == null) return@runOnUiThread
                allApps.clear()
                allApps.addAll(loaded)
                appsLoaded = true
                filterApps(searchBar?.text?.toString().orEmpty())
                progressBar?.visibility = View.GONE
                recyclerView?.visibility = View.VISIBLE
                saveButton?.isEnabled = true
                savedLayoutState?.let { recyclerView?.layoutManager?.onRestoreInstanceState(it) }
                savedLayoutState = null
                pendingDraft = null
            }
        }
    }

    private fun loadCheckedPackages(context: android.content.Context): Set<String> = when (screenType) {
        TYPE_RESTRICTED -> BackgroundRestrictionHelper.getRestrictedPackages(context)
        TYPE_EXCLUDE -> context.getSharedPreferences(PrefsConstants.PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .getStringSet(PrefsConstants.KEY_EXCLUDED_PACKAGES, emptySet())?.toSet() ?: emptySet()
        else -> BatteryOptimizationHelper.getNotOptimizedPackages(context)
    }

    private fun loadLockedPackages(context: android.content.Context): Set<String> = when (screenType) {
        TYPE_ALWAYS_ON -> AlwaysOnHelper.getMandatoryPackages(context)
        TYPE_EXCLUDE -> {
            val locked = DefaultAppsHelper.getMandatoryExcludedPackages(context).toMutableSet()
            locked.addAll(BatteryOptimizationHelper.getNotOptimizedPackages(context))
            locked
        }
        else -> emptySet()
    }

    private fun loadExcludedPackages(context: android.content.Context): Set<String> = when (screenType) {
        // A restricted app belongs to the Restricted screen, not the Always-on candidates.
        TYPE_ALWAYS_ON -> BackgroundRestrictionHelper.getRestrictedPackages(context)
        // Never expose mandatory Always-on apps or battery-optimization exemptions as
        // candidates for background restriction.
        TYPE_RESTRICTED -> BatteryOptimizationHelper.getNotOptimizedPackages(context) +
            AlwaysOnHelper.getMandatoryPackages(context)
        else -> emptySet()
    }

    private fun shouldIncludeApp(app: ApplicationInfo, pm: PackageManager): Boolean = when (screenType) {
        TYPE_ALWAYS_ON, TYPE_RESTRICTED -> (app.flags and ApplicationInfo.FLAG_SYSTEM) == 0
        else -> pm.getLaunchIntentForPackage(app.packageName) != null ||
            (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
    }

    private fun filterApps(query: String) {
        val normalized = query.trim().lowercase(Locale.ROOT)
        val filtered = if (normalized.isEmpty()) allApps.toList() else allApps.filter { app ->
            app.appName.lowercase(Locale.ROOT).contains(normalized) ||
                app.packageName.lowercase(Locale.ROOT).contains(normalized)
        }
        adapter?.updateList(filtered)
    }

    private fun onAppToggled(app: AppInfo, checked: Boolean) {
        if (screenType == TYPE_EXCLUDE) return
        val appContext = requireContext().applicationContext
        rootExecutor.execute {
            when (screenType) {
                TYPE_ALWAYS_ON -> {
                    val result = AlwaysOnHelper.setNotOptimized(appContext, app.packageName, checked)
                    if (result == AlwaysOnHelper.ApplyResult.SUCCESS) return@execute
                    val actual = BatteryOptimizationHelper.isNotOptimized(appContext, app.packageName)
                    showApplyFailure(app, actual,
                        if (result == AlwaysOnHelper.ApplyResult.SYSTEM_PROTECTED) R.string.always_on_system_app_error
                        else R.string.always_on_apply_error)
                }
                TYPE_RESTRICTED -> {
                    val result = BackgroundRestrictionHelper.setRestricted(appContext, app.packageName, checked)
                    if (result == BackgroundRestrictionHelper.ApplyResult.SUCCESS) return@execute
                    val actual = BackgroundRestrictionHelper.isRestricted(appContext, app.packageName)
                    showApplyFailure(app, actual,
                        if (result == BackgroundRestrictionHelper.ApplyResult.SYSTEM_PROTECTED) R.string.restricted_apps_system_error
                        else R.string.restricted_apps_apply_error)
                }
                else -> Unit
            }
        }
    }

    @SuppressLint("NotifyDataSetChanged")
    private fun showApplyFailure(app: AppInfo, actual: Boolean, messageRes: Int) {
        activity?.runOnUiThread {
            if (!isAdded || view == null) return@runOnUiThread
            app.isChecked = actual
            adapter?.notifyDataSetChanged()
            Toast.makeText(requireContext(), messageRes, Toast.LENGTH_LONG).show()
        }
    }

    private fun saveDraftSelection() {
        val selected = allApps.asSequence()
            .filter { it.isChecked && !it.isLocked }
            .mapTo(mutableSetOf()) { it.packageName }
        requireContext().getSharedPreferences(
            PrefsConstants.PREFS_NAME,
            android.content.Context.MODE_PRIVATE
        )
            .edit {
                putStringSet(PrefsConstants.KEY_EXCLUDED_PACKAGES, HashSet(selected))
                    .putBoolean(PrefsConstants.KEY_EXCLUDE_CONFIGURED, true)
            }
        pendingDraft = selected
        Toast.makeText(requireContext(), R.string.dashboard_selection_saved, Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val TYPE_ALWAYS_ON = "always_on"
        const val TYPE_RESTRICTED = "restricted"
        const val TYPE_EXCLUDE = "exclude"

        private const val ARG_TYPE = "app_list_type"
        private const val STATE_DRAFT = "app_list_draft"
        private const val STATE_SEARCH = "app_list_search"
        private const val STATE_LAYOUT = "app_list_layout"

        fun newInstance(type: String) = AppListPanelFragment().apply {
            arguments = Bundle().apply { putString(ARG_TYPE, type) }
        }
    }
}
