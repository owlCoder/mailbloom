package com.stative.mailbloom.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.components.Blob
import com.stative.mailbloom.ui.components.ButtonKind
import com.stative.mailbloom.ui.components.MailButton
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType

/** Shown once, after the first account. Either answer leads to the inbox. */
@Composable
fun NotificationPermissionScreen(onAnswer: (allow: Boolean) -> Unit) {
    val strings = LocalStrings.current
    val colors = MailTheme.colors
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onAnswer(granted)
    }
    MailScreen(
        bottom = {
            MailButton(
                strings.notifPermAllow,
                {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onAnswer(true)
                    }
                },
                Modifier.fillMaxWidth(),
                icon = MailIcons.Bell,
            )
            MailButton(strings.notifPermSkip, { onAnswer(false) }, Modifier.fillMaxWidth(), kind = ButtonKind.TEXT)
        },
        spacing = 18.dp,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(130.dp))
        Blob(MailIcons.Bell, 140, tint = colors.pri)
        Text(
            strings.notifPermTitle,
            style = MailType.largeTitle,
            color = colors.tx,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
        )
        Text(
            strings.notifPermSubtext,
            style = MailType.body,
            color = colors.mu,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}
