package com.stative.mailbloom.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.stative.mailbloom.ui.components.ButtonKind
import com.stative.mailbloom.ui.components.MailButton
import com.stative.mailbloom.ui.components.MailCard
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.MailSheet
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType
import com.stative.mailbloom.ui.theme.appStyle

/** Shows where a link really goes; dismiss, back and scrim never open it. */
@Composable
internal fun OpenEmailLinkSheet(target: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    val colors = MailTheme.colors
    MailSheet(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(MailIcons.Link, contentDescription = null, tint = colors.pri, modifier = Modifier.size(26.dp))
            Text(strings.openLinkTitle, style = appStyle(20f, FontWeight.Bold), color = colors.tx)
        }
        Text(strings.openLinkMessage, style = MailType.bodySmall, color = colors.mu)
        MailCard {
            SelectionContainer {
                Text(target, style = appStyle(14f, FontWeight.Bold), color = colors.tx)
            }
        }
        MailButton(strings.commonOpen, onConfirm, Modifier.fillMaxWidth(), icon = MailIcons.Link)
        MailButton(strings.commonCancel, onDismiss, Modifier.fillMaxWidth(), kind = ButtonKind.TEXT)
    }
}
