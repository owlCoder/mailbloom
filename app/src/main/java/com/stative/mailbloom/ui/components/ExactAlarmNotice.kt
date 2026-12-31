package com.stative.mailbloom.ui.components

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme

internal fun Context.exactAlarmsAllowed(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() != false

internal fun Context.openExactAlarmSettings() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    runCatching {
        startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
    }
}

/**
 * A row that leads to the system's "Alarms & reminders" switch, with why below it. Shows
 * nothing once exact alarms are allowed; until then whatever waits for a time may be late.
 */
@Composable
fun ExactAlarmNotice() {
    val context = LocalContext.current
    val strings = LocalStrings.current
    var allowed by remember { mutableStateOf(context.exactAlarmsAllowed()) }
    // The switch is in system settings, so look again on the way back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = context.exactAlarmsAllowed() }
    if (allowed) return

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
