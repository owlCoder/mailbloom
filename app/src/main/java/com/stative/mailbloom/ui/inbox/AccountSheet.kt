package com.stative.mailbloom.ui.inbox

import com.stative.mailbloom.ui.components.SheetTitle
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.stative.mailbloom.ui.components.ButtonKind
import com.stative.mailbloom.ui.components.ChoiceRow
import com.stative.mailbloom.ui.components.ListGroup
import com.stative.mailbloom.ui.components.MailButton
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.MailSheet
import com.stative.mailbloom.ui.components.groupPosition
import com.stative.mailbloom.ui.i18n.LocalStrings

@Composable
fun AccountSheet(
    accounts: List<InboxAccount>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    onAddAccount: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalStrings.current
    MailSheet(onDismiss) {
        SheetTitle(strings.accountsTitle)
        ListGroup {
            val count = accounts.size + 1
            ChoiceRow(
                title = strings.allAccounts,
                subtitle = "${strings.accountsCount(accounts.size)} · ${strings.unreadCount(accounts.sumOf { it.unread })}",
                icon = MailIcons.Inbox,
                selected = selectedId == null,
                onSelect = { onSelect(null); onDismiss() },
                position = groupPosition(0, count),
            )
            accounts.forEachIndexed { index, account ->
                ChoiceRow(
                    title = account.email,
                    subtitle = "${account.provider} · ${strings.unreadCount(account.unread)}",
                    icon = MailIcons.Mail,
                    selected = selectedId == account.id,
                    onSelect = { onSelect(account.id); onDismiss() },
                    position = groupPosition(index + 1, count),
                )
            }
        }
        MailButton(
            text = strings.addAccount,
            onClick = { onDismiss(); onAddAccount() },
            kind = ButtonKind.TONAL,
            icon = MailIcons.Plus,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
