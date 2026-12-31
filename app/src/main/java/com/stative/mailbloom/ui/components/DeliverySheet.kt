package com.stative.mailbloom.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.stative.mailbloom.sync.BatteryOptimization
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme

/**
 * Asks for the two system settings without which background checks run hours late: exact
 * alarms, which Android leaves off for a new install, and unrestricted battery use. Each row
 * goes once its setting is made, and the sheet with the last one.
 */
@Composable
fun DeliverySheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    var alarms by remember { mutableStateOf(context.exactAlarmsAllowed()) }
    var battery by remember { mutableStateOf(BatteryOptimization.isIgnoringOptimizations(context)) }
    // Both are set in system settings, so look again on the way back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        alarms = context.exactAlarmsAllowed()
        battery = BatteryOptimization.isIgnoringOptimizations(context)
    }
    if (alarms && battery) return

    MailSheet(onDismiss = onDismiss) {
        SheetTitle(strings.lateMailTitle)
        if (!alarms) {
            Column {
                ListRow(
                    strings.exactAlarmsAction,
                    titleColor = MailTheme.colors.pri,
                    onClick = { context.openExactAlarmSettings() },
                    trailing = {},
                )
                GroupFooter(strings.exactAlarmsSub)
            }
        }
        if (!battery) {
            Column {
                ListRow(
                    strings.batteryAction,
                    titleColor = MailTheme.colors.pri,
                    onClick = { BatteryOptimization.openSettings(context) },
                    trailing = {},
                )
                GroupFooter(strings.batteryBanner)
            }
        }
        MailButton(strings.notifPermSkip, onDismiss, Modifier.fillMaxWidth(), kind = ButtonKind.TEXT)
    }
}
