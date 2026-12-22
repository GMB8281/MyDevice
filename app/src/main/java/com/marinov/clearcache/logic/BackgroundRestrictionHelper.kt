package com.marinov.clearcache.logic

import android.app.AppOpsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import java.io.DataOutputStream

/**
 * Reads and changes Android's native background-execution AppOps.
 *
 * Android 7.0–8.1 (API 24–27) only has RUN_IN_BACKGROUND. Android 9+ (API 28+)
 * uses RUN_ANY_IN_BACKGROUND, while pre-O apps on those newer systems can still
 * be governed by both operations. Reading requires no root; applying uses root.
 */
object BackgroundRestrictionHelper {

    private const val TAG = "BgRestrictionHelper"
    private const val OP = "android:run_any_in_background"
    private const val LEGACY_OP = "android:run_in_background"

    enum class ApplyResult {
        SUCCESS,
        ROOT_ERROR,
        SYSTEM_PROTECTED
    }

    /**
     * Returns true when Android reports a background restriction for this package.
     * On API 24–27, RUN_IN_BACKGROUND is the only available operation.
     * On API 28+, pre-O apps are checked against both operations.
     */
    @JvmStatic
    fun isRestricted(context: Context, packageName: String): Boolean {
        return try {
            val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            isRestricted(appInfo, appOps)
        } catch (e: PackageManager.NameNotFoundException) {
            Log.w(TAG, "Pacote não encontrado: $packageName", e)
            false
        } catch (e: Exception) {
            Log.e(TAG, "Não foi possível consultar a restrição de $packageName", e)
            false
        }
    }

    /**
     * Reads the restricted state of every installed application without root.
     * Must be called from a worker thread.
     */
    @JvmStatic
    fun getRestrictedPackages(context: Context): Set<String> {
        val result = mutableSetOf<String>()
        try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val installedApps = context.packageManager
                .getInstalledApplications(PackageManager.GET_META_DATA)

            for (app in installedApps) {
                try {
                    if (isRestricted(app, appOps)) {
                        result.add(app.packageName)
                    }
                } catch (e: Exception) {
                    // An unreadable package should not be falsely shown as restricted.
                    Log.w(TAG, "Falha ao consultar ${app.packageName}", e)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao listar apps restritos", e)
        }
        return result
    }

    private fun isRestricted(
        appInfo: ApplicationInfo,
        appOps: AppOpsManager
    ): Boolean {
        // RUN_ANY_IN_BACKGROUND só existe a partir do Android 9 (API 28).
        val primaryOperation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) OP else LEGACY_OP
        val primaryRestricted = checkBackgroundOp(
            appOps,
            appInfo.uid,
            primaryOperation,
            appInfo.packageName
        ) != AppOpsManager.MODE_ALLOWED

        // Em API 24–27 RUN_IN_BACKGROUND já é a operação principal para todos.
        // Em API 28+, apps que ainda miram versões pré-O podem estar sujeitos às duas.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P ||
            appInfo.targetSdkVersion >= Build.VERSION_CODES.O
        ) return primaryRestricted

        val legacyRestricted = checkBackgroundOp(
            appOps,
            appInfo.uid,
            LEGACY_OP,
            appInfo.packageName
        ) != AppOpsManager.MODE_ALLOWED
        return primaryRestricted || legacyRestricted
    }

    /** Uses the public string-based API (the integer overload is hidden from the SDK). */
    @Suppress("DEPRECATION")
    private fun checkBackgroundOp(
        appOps: AppOpsManager,
        uid: Int,
        operation: String,
        packageName: String
    ): Int {
        return appOps.checkOpNoThrow(operation, uid, packageName)
    }

    private fun hasDesiredState(
        appInfo: ApplicationInfo,
        appOps: AppOpsManager,
        restricted: Boolean
    ): Boolean {
        val primaryOperation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) OP else LEGACY_OP
        val primaryRestricted = checkBackgroundOp(
            appOps,
            appInfo.uid,
            primaryOperation,
            appInfo.packageName
        ) != AppOpsManager.MODE_ALLOWED
        if (primaryRestricted != restricted) return false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            appInfo.targetSdkVersion < Build.VERSION_CODES.O
        ) {
            val legacyRestricted = checkBackgroundOp(
                appOps,
                appInfo.uid,
                LEGACY_OP,
                appInfo.packageName
            ) != AppOpsManager.MODE_ALLOWED
            if (legacyRestricted != restricted) return false
        }
        return true
    }

    /**
     * Applies the requested state and immediately verifies it against AppOps.
     * Should be called off the main thread.
     */
    @JvmStatic
    fun setRestricted(context: Context, packageName: String, restricted: Boolean): ApplyResult {
        if (!packageName.matches(Regex("^[a-zA-Z0-9._-]+$"))) {
            return ApplyResult.ROOT_ERROR
        }

        return try {
            val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
            val isPreOApp = appInfo.targetSdkVersion < Build.VERSION_CODES.O
            val useModernBackgroundOp = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager

            // Avoid asking for root when every relevant AppOp is already correct.
            if (hasDesiredState(appInfo, appOps, restricted)) {
                return ApplyResult.SUCCESS
            }

            val process = Runtime.getRuntime().exec("su")
            val output = DataOutputStream(process.outputStream)
            val mode = if (restricted) "ignore" else "allow"

            if (useModernBackgroundOp) {
                // Android 9+: newer apps use RUN_ANY_IN_BACKGROUND.
                output.writeBytes("appops set $packageName RUN_ANY_IN_BACKGROUND $mode || exit 1\n")
                if (isPreOApp) {
                    // Older target apps may still be governed by the legacy operation too.
                    output.writeBytes("appops set $packageName RUN_IN_BACKGROUND $mode || exit 1\n")
                }
            } else {
                // Android 7.0–8.1: RUN_ANY_IN_BACKGROUND does not exist yet.
                output.writeBytes("appops set $packageName RUN_IN_BACKGROUND $mode || exit 1\n")
            }
            output.writeBytes("exit 0\n")
            output.flush()

            val exitCode = process.waitFor()
            when {
                exitCode != 0 -> {
                    Log.e(TAG, "appops set retornou $exitCode para $packageName")
                    ApplyResult.ROOT_ERROR
                }
                hasDesiredState(appInfo, appOps, restricted) -> ApplyResult.SUCCESS
                else -> ApplyResult.SYSTEM_PROTECTED
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao alterar restrição em segundo plano de $packageName", e)
            ApplyResult.ROOT_ERROR
        }
    }
}
