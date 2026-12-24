package com.stative.mailbloom.core.local

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.stative.mailbloom.core.model.AppIcon

/** Puts the chosen icon on the home screen by enabling its launcher alias and no other. */
object AppIconSwitcher {

    /**
     * Returns whether anything changed. Call once the app has left the screen: some systems close
     * the task when the alias it was launched through is disabled.
     */
    fun apply(context: Context, chosen: AppIcon): Boolean {
        val packageManager = context.packageManager
        // The new alias goes first: with none enabled the app would drop out of the launcher.
        val changes = (listOf(chosen) + (AppIcon.entries - chosen))
            .map { it to ComponentName(context.packageName, "com.stative.mailbloom.icon.${it.label}") }
            .filter { (icon, alias) -> packageManager.isEnabled(icon, alias) != (icon == chosen) }
        changes.forEach { (icon, alias) ->
            val state = if (icon == chosen) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            packageManager.setComponentEnabledSetting(alias, state, PackageManager.DONT_KILL_APP)
        }
        return changes.isNotEmpty()
    }

    private fun PackageManager.isEnabled(icon: AppIcon, alias: ComponentName) =
        when (getComponentEnabledSetting(alias)) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            // Untouched: as declared in the manifest, where only the first is enabled.
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == AppIcon.entries.first()
            else -> false
        }
}
