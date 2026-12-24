package com.stative.mailbloom.ui.settings

import com.stative.mailbloom.ui.lock.canAuthenticate
import com.stative.mailbloom.ui.lock.authenticate
import com.stative.mailbloom.ui.components.GroupFooter
import com.stative.mailbloom.ui.components.SwitchRow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Column
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.LocalActivity
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.components.Avatar
import com.stative.mailbloom.core.model.ThemeMode
import com.stative.mailbloom.BuildConfig
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stative.mailbloom.ui.components.AppBar
import com.stative.mailbloom.ui.components.GroupPosition
import com.stative.mailbloom.ui.components.ListGroup
import com.stative.mailbloom.ui.components.ListRow
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.components.groupPosition
import com.stative.mailbloom.ui.i18n.LocalAppLanguage
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.model.providerName

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onEditAccount: (String) -> Unit,
    onAddAccount: () -> Unit,
    onMail: () -> Unit,
    onNotifications: () -> Unit,
    onStorage: () -> Unit,
    onAppearance: () -> Unit,
    onLanguage: () -> Unit,
    onPrivacy: () -> Unit,
    onAbout: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val strings = LocalStrings.current
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()

    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val colors = MailTheme.colors
    val appLock by viewModel.appLock.collectAsStateWithLifecycle()
    val activity = LocalActivity.current as FragmentActivity
    /** The phone has no screen lock, so there is nothing to lock the app with. */
    var lockUnavailable by rememberSaveable { mutableStateOf(false) }

    fun switchLock(enabled: Boolean) {
        lockUnavailable = !canAuthenticate(activity)
        when {
            !lockUnavailable -> authenticate(activity, strings.lockPrompt) { viewModel.setAppLock(enabled) }
            !enabled -> viewModel.setAppLock(false)
        }
    }

    val mode = when (appearance.mode) {
        ThemeMode.SYSTEM -> strings.themeAuto
        ThemeMode.LIGHT -> strings.themeLight
        ThemeMode.DARK -> strings.themeDark
    }

    MailScreen(header = { AppBar(strings.settingsTitle, onBack = onBack, large = true) }, spacing = 22.dp) {
        ListGroup {
            val count = accounts.size + 1
            accounts.forEachIndexed { index, account ->
                val name = account.displayName.ifBlank { account.emailAddress }
                ListRow(
                    title = name,
                    subtitle = if (name == account.emailAddress) providerName(account.imapHost) else account.emailAddress,
                    leading = { Avatar(name, size = 48.dp) },
                    separatorInset = 76.dp,
                    position = groupPosition(index, count),
                    onClick = { onEditAccount(account.id) },
                )
            }
            ListRow(
                strings.addAccount,
                titleColor = colors.pri,
                leading = {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(colors.tint), contentAlignment = Alignment.Center) {
                        Icon(MailIcons.Plus, contentDescription = null, tint = colors.pri, modifier = Modifier.size(22.dp))
                    }
                },
                separatorInset = 76.dp,
                position = groupPosition(count - 1, count),
                onClick = onAddAccount,
                trailing = {},
            )
        }

        ListGroup {
            ListRow(strings.settingsMail, icon = MailIcons.Mail, position = GroupPosition.FIRST, onClick = onMail)
            ListRow(strings.settingsNotifications, icon = MailIcons.Bell, position = GroupPosition.MIDDLE, onClick = onNotifications)
            ListRow(strings.storageTitle, icon = MailIcons.File, position = GroupPosition.LAST, onClick = onStorage)
        }

        ListGroup {
            ListRow(strings.settingsAppearance, value = mode, icon = MailIcons.Palette, position = GroupPosition.FIRST, onClick = onAppearance)
            ListRow(strings.settingsLanguage, value = LocalAppLanguage.current.nativeName, icon = MailIcons.Globe, position = GroupPosition.LAST, onClick = onLanguage)
        }

        Column {
            SwitchRow(strings.appLock, checked = appLock, onCheckedChange = ::switchLock, icon = MailIcons.Lock)
            GroupFooter(if (lockUnavailable) strings.appLockUnavailable else strings.appLockSub)
        }

        ListGroup {
            ListRow(strings.settingsPrivacy, icon = MailIcons.Shield, position = GroupPosition.FIRST, onClick = onPrivacy)
            ListRow(strings.settingsAbout, value = BuildConfig.VERSION_NAME, icon = MailIcons.Info, position = GroupPosition.LAST, onClick = onAbout)
        }
    }
}
