package com.marinov.clearcache.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.util.DisplayMetrics
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager

/**
 * Detects very small Android displays and resolves their dedicated resources.
 *
 * This intentionally does not depend on Wear OS APIs: generic watches that ship
 * with a regular Android build are supported as well. The physical diagonal is
 * measured from the real display metrics; circular displays use their diameter
 * instead of the diagonal of the square bounding box.
 */
object WatchUi {

    const val MAX_DIAGONAL_INCHES = 3.2f

    fun isWatchSizedDevice(context: Context): Boolean {
        val metrics = DisplayMetrics()
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager

        try {
            @Suppress("DEPRECATION")
            windowManager?.defaultDisplay?.getRealMetrics(metrics)
        } catch (_: Exception) {
            // Use the Android screen-size classification below when metrics fail.
        }

        val xDpi = metrics.xdpi.takeIf { it.isFinite() && it > 0f }
        val yDpi = metrics.ydpi.takeIf { it.isFinite() && it > 0f }
        if (metrics.widthPixels > 0 && metrics.heightPixels > 0 && xDpi != null && yDpi != null) {
            val widthInches = metrics.widthPixels / xDpi
            val heightInches = metrics.heightPixels / yDpi
            val configuration = context.resources.configuration
            val diagonalInches = if (configuration.isScreenRound) {
                minOf(widthInches, heightInches)
            } else {
                kotlin.math.hypot(widthInches.toDouble(), heightInches.toDouble()).toFloat()
            }

            if (diagonalInches.isFinite() && diagonalInches > 0f && diagonalInches < 20f) {
                return diagonalInches < MAX_DIAGONAL_INCHES
            }
        }

        // Fallback for devices whose firmware does not expose usable xdpi/ydpi.
        val configuration = context.resources.configuration
        val size = configuration.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK
        return size == Configuration.SCREENLAYOUT_SIZE_SMALL ||
            configuration.smallestScreenWidthDp in 1..320
    }

    /** Inflates the normal resource ID with the small-screen resource set on watches. */
    fun inflate(
        inflater: LayoutInflater,
        context: Context,
        layoutRes: Int,
        parent: ViewGroup? = null,
        attachToRoot: Boolean = false
    ): View {
        val layoutContext = contextForLayout(context)
        val selectedInflater = if (layoutContext === context) inflater else inflater.cloneInContext(layoutContext)
        return selectedInflater.inflate(layoutRes, parent, attachToRoot)
    }

    /** Convenience wrapper for Activity content views. */
    fun setContentView(activity: Activity, layoutRes: Int) {
        val view = inflate(LayoutInflater.from(activity), activity, layoutRes)
        activity.setContentView(view)
    }

    private fun contextForLayout(context: Context): Context {
        if (!isWatchSizedDevice(context)) return context

        val configuration = Configuration(context.resources.configuration)
        configuration.screenLayout =
            (configuration.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK.inv()) or
                Configuration.SCREENLAYOUT_SIZE_SMALL
        if (configuration.smallestScreenWidthDp > 0) {
            configuration.smallestScreenWidthDp = configuration.smallestScreenWidthDp.coerceAtMost(599)
        }
        if (configuration.screenWidthDp > 0) {
            configuration.screenWidthDp = configuration.screenWidthDp.coerceAtMost(599)
        }

        // Preserve orientation, roundness, density, locale and night mode while
        // ensuring that layout-small / layout-small-land resources are selected.
        val configurationContext = context.createConfigurationContext(configuration)
        return object : ContextWrapper(context) {
            override fun getResources() = configurationContext.resources
            override fun getAssets() = configurationContext.assets

            // LayoutInflater.from(view.context) is used by RecyclerView adapters.
            // Return an inflater cloned with this context so row layouts also
            // resolve from layout-small instead of falling back to the phone UI.
            override fun getSystemService(name: String): Any? {
                val service = super.getSystemService(name)
                return if (name == LAYOUT_INFLATER_SERVICE && service is LayoutInflater) {
                    service.cloneInContext(this)
                } else {
                    service
                }
            }
        }
    }
}
