package com.marinov.clearcache.ui

import android.annotation.SuppressLint
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Parcelable
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.marinov.clearcache.R
import com.marinov.clearcache.data.AppInfo
import com.marinov.clearcache.logic.PrefsConstants
import java.util.Locale

/**
 * Base shared by the app-selection screens (cleanup exclusions, always-on and
 * background-restricted apps).
 *
 * Screens with a save button collect changes and save them when the FAB is
 * pressed. Screens without one apply each checkbox change immediately.
 *
 * Selected apps are sorted first, then alphabetically. Locked apps remain
 * checked and disabled. Search matches both the app label and package name.
 */
abstract class BaseAppListActivity : AppCompatActivity() {

    protected lateinit var prefs: SharedPreferences
        private set

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: AppListAdapter
    private lateinit var progressBar: ProgressBar
    private lateinit var saveButton: ExtendedFloatingActionButton
    private lateinit var searchBar: EditText

    private val allAppsList = mutableListOf<AppInfo>()
    private val displayList = mutableListOf<AppInfo>()
    private var restoredSelectionOverride: Set<String>? = null
    private var restoredSearchText: String = ""
    private var restoredLayoutState: Parcelable? = null
    private var appsLoaded: Boolean = false

    protected abstract fun getLayoutRes(): Int
    protected abstract fun getTitleRes(): Int
    protected abstract fun getSubtitleRes(): Int
    protected abstract fun loadCheckedPackages(): Set<String>
    protected abstract fun loadLockedPackages(): Set<String>

    /** Allows a feature screen to opt out on Android versions it does not support. */
    protected open fun isScreenSupported(): Boolean = true

    /** Packages excluded from this screen because another system state takes priority. */
    protected open fun loadExcludedPackages(): Set<String> = emptySet()

    /** 0 hides the FAB and enables automatic saving through [onAppToggled]. */
    protected open fun getSaveButtonRes(): Int = 0

    /** Called when the save button is pressed. */
    protected open fun saveSelection(selectedPackages: Set<String>) = Unit

    /** Called after each checkbox change in auto-save screens. */
    protected open fun onAppToggled(app: AppInfo, checked: Boolean) = Unit

    /** Default filter: launchable apps and system apps (cleanup-exclusion screen). */
    protected open fun shouldIncludeApp(app: ApplicationInfo, pm: PackageManager): Boolean {
        return pm.getLaunchIntentForPackage(app.packageName) != null ||
            (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
    }

    /** Refreshes visible rows, for example when an operation fails and is reverted. */
    @SuppressLint("NotifyDataSetChanged")
    protected fun notifyListChanged() {
        if (::adapter.isInitialized) adapter.notifyDataSetChanged()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        restoredSelectionOverride = savedInstanceState?.getStringArrayList(STATE_SELECTION)?.toSet()
        restoredSearchText = savedInstanceState?.getString(STATE_SEARCH).orEmpty()
        restoredLayoutState = savedInstanceState?.getParcelable(STATE_LAYOUT)
        if (!isScreenSupported()) {
            finish()
            return
        }
        WatchUi.setContentView(this, getLayoutRes())

        prefs = getSharedPreferences(PrefsConstants.PREFS_NAME, MODE_PRIVATE)
        recyclerView = findViewById(R.id.apps_recycler_view)
        progressBar = findViewById(R.id.progress_bar)
        saveButton = findViewById(R.id.save_button)
        searchBar = findViewById(R.id.search_bar)
        if (restoredSearchText.isNotEmpty()) searchBar.setText(restoredSearchText)

        findViewById<TextView>(R.id.title_text).setText(getTitleRes())
        findViewById<TextView>(R.id.subtitle_text).setText(getSubtitleRes())

        recyclerView.layoutManager = LinearLayoutManager(this)
        adapter = AppListAdapter(displayList) { app, checked -> onAppToggled(app, checked) }
        recyclerView.adapter = adapter

        val saveButtonRes = getSaveButtonRes()
        if (saveButtonRes != 0) {
            saveButton.setText(saveButtonRes)
            saveButton.setOnClickListener { collectSelectionAndSave() }
            recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    if (dy > 0 && saveButton.isExtended) {
                        saveButton.shrink()
                    } else if (dy < 0 && !saveButton.isExtended) {
                        saveButton.extend()
                    }
                }
            })
        } else {
            // Auto-save mode: hide the FAB and reclaim its reserved bottom space.
            saveButton.visibility = View.GONE
            val bottomPadding = (16 * resources.displayMetrics.density).toInt()
            recyclerView.setPadding(
                recyclerView.paddingLeft,
                recyclerView.paddingTop,
                recyclerView.paddingRight,
                bottomPadding
            )
        }

        setupSearch()
        setupBackPress()
        loadApps()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (getSaveButtonRes() != 0) {
            when {
                appsLoaded -> {
                    val selected = ArrayList(allAppsList.asSequence()
                        .filter { it.isChecked && !it.isLocked }
                        .map { it.packageName }
                        .toList())
                    outState.putStringArrayList(STATE_SELECTION, selected)
                }
                restoredSelectionOverride != null ->
                    outState.putStringArrayList(STATE_SELECTION, ArrayList(restoredSelectionOverride!!))
            }
        }
        outState.putString(STATE_SEARCH, if (::searchBar.isInitialized) searchBar.text.toString() else restoredSearchText)
        if (::recyclerView.isInitialized) {
            outState.putParcelable(STATE_LAYOUT, recyclerView.layoutManager?.onSaveInstanceState())
        }
        super.onSaveInstanceState(outState)
    }

    private fun collectSelectionAndSave() {
        val selected = allAppsList
            .filter { it.isChecked && !it.isLocked }
            .mapTo(mutableSetOf()) { it.packageName }
        saveSelection(selected)
    }

    private fun setupSearch() {
        searchBar.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterApps(s?.toString().orEmpty())
            }

            override fun afterTextChanged(s: Editable?) = Unit
        })
    }

    private fun setupBackPress() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (searchBar.text.isNotEmpty()) {
                    searchBar.setText("")
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun filterApps(query: String) {
        val normalizedQuery = query.trim().lowercase(Locale.ROOT)
        val filtered = if (normalizedQuery.isEmpty()) {
            allAppsList.toList()
        } else {
            allAppsList.filter { app ->
                app.appName.lowercase(Locale.ROOT).contains(normalizedQuery) ||
                    app.packageName.lowercase(Locale.ROOT).contains(normalizedQuery)
            }
        }
        adapter.updateList(filtered)
    }

    private fun loadApps() {
        progressBar.visibility = View.VISIBLE
        recyclerView.visibility = View.GONE
        saveButton.isEnabled = false

        Thread {
            val pm = packageManager
            val installedApps: List<ApplicationInfo> = try {
                pm.getInstalledApplications(PackageManager.GET_META_DATA)
            } catch (_: Exception) {
                emptyList()
            }

            val loadedCheckedPackages = loadCheckedPackages()
            val checkedPackages = if (getSaveButtonRes() != 0 && restoredSelectionOverride != null) {
                restoredSelectionOverride!!
            } else {
                loadedCheckedPackages
            }
            val lockedPackages = loadLockedPackages()
            val excludedPackages = loadExcludedPackages()
            val loadedApps = mutableListOf<AppInfo>()

            for (app in installedApps) {
                if (app.packageName in excludedPackages) continue
                if (!shouldIncludeApp(app, pm)) continue
                try {
                    val locked = app.packageName in lockedPackages
                    loadedApps += AppInfo(
                        appName = pm.getApplicationLabel(app).toString(),
                        packageName = app.packageName,
                        icon = pm.getApplicationIcon(app),
                        isChecked = locked || app.packageName in checkedPackages,
                        isLocked = locked
                    )
                } catch (_: Exception) {
                    // Skip apps removed while the package list was being read.
                }
            }

            loadedApps.sortWith(
                compareBy({ if (it.isChecked) 0 else 1 }, { it.appName.lowercase(Locale.ROOT) })
            )

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                allAppsList.clear()
                allAppsList.addAll(loadedApps)
                appsLoaded = true
                filterApps(searchBar.text.toString())
                progressBar.visibility = View.GONE
                recyclerView.visibility = View.VISIBLE
                saveButton.isEnabled = true
                restoredLayoutState?.let { recyclerView.layoutManager?.onRestoreInstanceState(it) }
                restoredLayoutState = null
                restoredSelectionOverride = null
            }
        }.start()
    }

    private companion object {
        const val STATE_SELECTION = "base_app_list_selection"
        const val STATE_SEARCH = "base_app_list_search"
        const val STATE_LAYOUT = "base_app_list_layout"
    }
}
