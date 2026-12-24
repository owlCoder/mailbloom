package com.stative.mailbloom.ui.settings

import com.stative.mailbloom.ui.components.groupPosition
import com.stative.mailbloom.ui.components.SheetTitle
import com.stative.mailbloom.ui.components.MailSheet
import com.stative.mailbloom.ui.components.MailButton
import com.stative.mailbloom.ui.components.GroupLabel
import androidx.compose.ui.Modifier
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.fillMaxWidth
import java.util.Locale
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.components.ListRow
import com.stative.mailbloom.ui.components.GroupFooter
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import com.stative.mailbloom.ui.components.ClockWheels
import com.stative.mailbloom.ui.components.ExactAlarmNotice
import com.stative.mailbloom.ui.components.WheelGroup
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stative.mailbloom.sync.BatteryOptimization
import com.stative.mailbloom.ui.components.AppBar
import com.stative.mailbloom.ui.components.GroupPosition
import com.stative.mailbloom.ui.components.ListGroup
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.components.SwitchRow
import com.stative.mailbloom.ui.i18n.LocalStrings

private fun Context.openNotificationSettings() {
    runCatching {
        startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
    }
}

@Composable
fun NotificationsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val enabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val sound by viewModel.notificationSound.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val muted by viewModel.mutedAccounts.collectAsStateWithLifecycle()
    val quiet by viewModel.quietHours.collectAsStateWithLifecycle()
    /** True while picking when quiet hours start, false for the end, null when closed. */
    var pickingStart by rememberSaveable { mutableStateOf<Boolean?>(null) }

    var allowedBySystem by remember { mutableStateOf(true) }
    var batteryExempt by remember { mutableStateOf(true) }
    // Both can change in system settings while the app is in the background.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        allowedBySystem = NotificationManagerCompat.from(context).areNotificationsEnabled()
        batteryExempt = BatteryOptimization.isIgnoringOptimizations(context)
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowedBySystem = granted
    }

    fun setEnabled(value: Boolean) {
        viewModel.setNotificationsEnabled(value)
        if (value && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    MailScreen(header = { AppBar(strings.settingsNotifications, onBack = onBack) }, spacing = 22.dp) {
        Column {
            ListGroup {
                SwitchRow(strings.newMail, checked = enabled, onCheckedChange = ::setEnabled, position = GroupPosition.FIRST)
                SwitchRow(
                    strings.sound,
                    checked = sound,
                    onCheckedChange = viewModel::setNotificationSound,
                    position = GroupPosition.LAST,
                    enabled = enabled,
                )
            }
            GroupFooter(strings.newMailSub)
        }
        if (enabled) {
            // One account needs no list: the switch above already is its switch.
            if (accounts.size > 1) {
                Column {
                    GroupLabel(strings.accountsTitle)
                    ListGroup {
                        accounts.forEachIndexed { index, account ->
                            SwitchRow(
                                account.emailAddress,
                                checked = account.id !in muted,
                                onCheckedChange = { viewModel.setAccountMuted(account.id, !it) },
                                position = groupPosition(index, accounts.size),
                            )
                        }
                    }
                }
            }
            Column {
                ListGroup {
                    SwitchRow(
                        strings.quietHours,
                        checked = quiet.enabled,
                        onCheckedChange = { viewModel.setQuietHours(quiet.copy(enabled = it)) },
                        position = if (quiet.enabled) GroupPosition.FIRST else GroupPosition.ONLY,
                    )
                    if (quiet.enabled) {
                        ListRow(strings.quietFrom, value = clock(quiet.startMinute), position = GroupPosition.MIDDLE, onClick = { pickingStart = true })
                        ListRow(strings.quietTo, value = clock(quiet.endMinute), position = GroupPosition.LAST, onClick = { pickingStart = false })
                    }
                }
                GroupFooter(strings.quietHoursSub)
            }
        }
        if (enabled && !allowedBySystem) {
            Fix(strings.commonOpen, strings.notificationsBlocked) { context.openNotificationSettings() }
        }
        if (!batteryExempt) {
            Fix(strings.commonOpen, strings.batteryBanner) { BatteryOptimization.openSettings(context) }
        }
        ExactAlarmNotice()
    }

    val editingStart = pickingStart
    if (editingStart != null) {
        val minute = if (editingStart) quiet.startMinute else quiet.endMinute
        var picked by remember(editingStart) { mutableIntStateOf(minute) }
        MailSheet(onDismiss = { pickingStart = null }) {
            SheetTitle(if (editingStart) strings.quietFrom else strings.quietTo)
            WheelGroup { ClockWheels(minute) { picked = it } }
            MailButton(
                strings.commonSave,
                onClick = {
                    viewModel.setQuietHours(
                        if (editingStart) quiet.copy(startMinute = picked) else quiet.copy(endMinute = picked),
                    )
                    pickingStart = null
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun clock(minute: Int): String = "%02d:%02d".format(Locale.ROOT, minute / 60, minute % 60)

/** Something the system is holding back: a blue row that fixes it, and why below. */
@Composable
private fun Fix(action: String, reason: String, onClick: () -> Unit) {
    Column {
        ListRow(action, titleColor = MailTheme.colors.pri, onClick = onClick, trailing = {})
        GroupFooter(reason)
    }
}
