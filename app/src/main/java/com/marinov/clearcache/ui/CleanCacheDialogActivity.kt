package com.marinov.clearcache.ui

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.marinov.clearcache.R
import com.marinov.clearcache.logic.CacheCleaner
import com.marinov.clearcache.logic.PrefsConstants
import com.marinov.clearcache.logic.RootHelper
import androidx.core.content.edit

class CleanCacheDialogActivity : AppCompatActivity() {

    private lateinit var excludeAppsLauncher: ActivityResultLauncher<Intent>
    private lateinit var prefs: SharedPreferences
    private var currentDialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawableResource(android.R.color.transparent)
        prefs = getSharedPreferences(PrefsConstants.PREFS_NAME, MODE_PRIVATE)

        excludeAppsLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) {
            if (!isFinishing) showConfirmationDialog()
        }

        if (savedInstanceState == null) {
            if (!prefs.getBoolean(PrefsConstants.KEY_EXCLUDE_CONFIGURED, false)) {
                showExcludeAppsDialog()
            } else {
                showConfirmationDialog()
            }
        }
    }

    override fun onDestroy() {
        currentDialog?.takeIf { it.isShowing }?.dismiss()
        super.onDestroy()
    }

    private fun showExcludeAppsDialog() {
        if (isFinishing || isDestroyed) return
        currentDialog?.takeIf { it.isShowing }?.dismiss()

        currentDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.exclude_dialog_title)
            .setMessage(R.string.exclude_dialog_message)
            .setPositiveButton(R.string.exclude_dialog_positive_button) { _, _ ->
                excludeAppsLauncher.launch(Intent(this, ExcludeAppsActivity::class.java))
            }
            .setNegativeButton(R.string.exclude_dialog_negative_button) { _, _ ->
                prefs.edit {
                    putBoolean(PrefsConstants.KEY_EXCLUDE_CONFIGURED, true)
                        .putStringSet(PrefsConstants.KEY_EXCLUDED_PACKAGES, hashSetOf())
                }
                showConfirmationDialog()
            }
            .setCancelable(false)
            .create()
            .also { it.setCanceledOnTouchOutside(false) }
        currentDialog?.show()
    }

    private fun showConfirmationDialog() {
        if (isFinishing || isDestroyed) return
        currentDialog?.takeIf { it.isShowing }?.dismiss()

        currentDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.confirm_dialog_title)
            .setMessage(R.string.confirm_dialog_message)
            .setPositiveButton(R.string.dialog_yes) { _, _ -> showProgressAndExecute() }
            .setNegativeButton(R.string.dialog_no) { _, _ -> finish() }
            .setNeutralButton(R.string.edit_ignored_apps) { _, _ ->
                excludeAppsLauncher.launch(Intent(this, ExcludeAppsActivity::class.java))
            }
            .setCancelable(false)
            .create()
            .also { it.setCanceledOnTouchOutside(false) }
        currentDialog?.show()
    }

    private fun showProgressAndExecute() {
        if (isFinishing || isDestroyed) return

        val progressView = WatchUi.inflate(
            LayoutInflater.from(this),
            this,
            R.layout.dialog_progress
        )
        progressView.findViewById<CircularProgressIndicator>(R.id.progress)?.apply {
            isIndeterminate = true
            show()
        }

        currentDialog?.takeIf { it.isShowing }?.dismiss()
        currentDialog = MaterialAlertDialogBuilder(this)
            .setView(progressView)
            .setCancelable(false)
            .create()
            .also { dialog ->
                dialog.setCanceledOnTouchOutside(false)
                dialog.setOnShowListener {
                    dialog.window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                }
            }
        currentDialog?.show()

        Thread {
            var exitCode = -1
            try {
                val su = Runtime.getRuntime().exec("su")
                val excludedPackages: Set<String> = prefs.getStringSet(
                    PrefsConstants.KEY_EXCLUDED_PACKAGES,
                    hashSetOf()
                )?.toSet() ?: emptySet()
                CacheCleaner.getDataOutputStream(
                    applicationContext,
                    su,
                    excludedPackages
                ).flush()
                exitCode = su.waitFor()
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao limpar cache", e)
            }

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                currentDialog?.takeIf { it.isShowing }?.dismiss()
                if (exitCode == 0) showRebootPrompt() else showRootDeniedDialog()
            }
        }.start()
    }

    private fun showRootDeniedDialog() {
        if (isFinishing || isDestroyed) return
        currentDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.root_denied_dialog_title)
            .setMessage(R.string.root_denied_dialog_message)
            .setPositiveButton(R.string.dialog_ok) { _, _ -> finish() }
            .setCancelable(false)
            .create()
        currentDialog?.show()
    }

    private fun showRebootPrompt() {
        if (isFinishing || isDestroyed) return
        currentDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.reboot_dialog_title)
            .setPositiveButton(R.string.dialog_yes) { _, _ -> RootHelper.rebootDevice() }
            .setNegativeButton(R.string.dialog_no) { _, _ -> finish() }
            .setCancelable(false)
            .create()
        currentDialog?.show()
        currentDialog?.window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
    }

    private companion object {
        const val TAG = "CleanCacheDialogActivity"
    }
}
