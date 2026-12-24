package com.stative.mailbloom.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings

/**
 * Battery-optimization exemption helper. OEM skins (MIUI/HyperOS, etc.) only
 * let background sync run reliably once the app is exempt from battery
 * optimization — this leads to the page where that is set.
 */
object BatteryOptimization {

    fun isIgnoringOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    /**
     * Opens the app's own system page, where the user can set battery use to unrestricted.
     * The one-tap system dialog needs a permission Google Play keeps from mail apps.
     */
    fun openSettings(context: Context) {
        val page = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(page) }
    }
}
