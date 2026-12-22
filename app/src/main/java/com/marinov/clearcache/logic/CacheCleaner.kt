package com.marinov.clearcache.logic

import android.content.Context
import android.util.Log
import java.io.DataOutputStream
import java.io.IOException
import java.util.TreeSet

object CacheCleaner {

    private const val TAG = "CacheCleaner"

    /**
     * All packages protected from force-stop: manual exclusions, mandatory
     * system/default apps and apps exempted from battery optimization.
     * Must be called off the main thread.
     */
    @JvmStatic
    fun getProtectedPackages(context: Context, excludedPackages: Set<String>?): Set<String> {
        val protectedPackages = TreeSet<String>()
        excludedPackages?.filterNotNull()?.let(protectedPackages::addAll)
        protectedPackages.addAll(DefaultAppsHelper.getMandatoryExcludedPackages(context))
        protectedPackages.addAll(BatteryOptimizationHelper.getNotOptimizedPackages(context))
        return protectedPackages
    }

    @JvmStatic
    @Throws(IOException::class)
    fun getDataOutputStream(
        context: Context,
        su: Process,
        excludedPackages: Set<String>?
    ): DataOutputStream {
        val protectedPackages = getProtectedPackages(context, excludedPackages)

        // Package names are validated, so '.', '_' and '-' remain literal in this shell pattern.
        val skipPattern = protectedPackages
            .filter { it.matches(Regex("^[a-zA-Z0-9._-]+$")) }
            .joinToString("|")

        return DataOutputStream(su.outputStream).apply {
            writeBytes("for pkg in $(pm list packages | sed 's/^package://'); do\n")
            writeBytes("  case \"\$pkg\" in\n")
            if (skipPattern.isNotEmpty()) {
                writeBytes("    $skipPattern) ;;\n")
            }
            writeBytes("    *) am force-stop \"\$pkg\" ;;\n")
            writeBytes("  esac\n")
            writeBytes("done\n")
            writeBytes("pm trim-caches 9999999999999\n")
            writeBytes("rm -rf /storage/emulated/0/Movies/.thumbnails\n")
            writeBytes("rm -rf /storage/emulated/0/Music/.thumbnails\n")
            writeBytes("rm -rf /storage/emulated/0/Pictures/.thumbnails\n")
            writeBytes("exit\n")
        }
    }

    @JvmStatic
    fun executeCleanCacheSilent(context: Context) {
        val prefs = context.getSharedPreferences(PrefsConstants.PREFS_NAME, Context.MODE_PRIVATE)
        val excludedPackages: Set<String> = prefs
            .getStringSet(PrefsConstants.KEY_EXCLUDED_PACKAGES, emptySet<String>())
            ?.toSet() ?: emptySet()

        Thread {
            try {
                val su = Runtime.getRuntime().exec("su")
                getDataOutputStream(context, su, excludedPackages).flush()
                su.waitFor()
            } catch (e: Exception) {
                Log.e(TAG, "Erro na limpeza silenciosa", e)
            }
        }.start()
    }
}
