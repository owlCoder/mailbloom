package com.stative.mailbloom.ui.inbox

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stative.mailbloom.data.local.entity.FolderType
import com.stative.mailbloom.ui.components.AppBar
import com.stative.mailbloom.ui.components.GroupLabel
import com.stative.mailbloom.ui.components.ListGroup
import com.stative.mailbloom.ui.components.ListRow
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.components.groupPosition
import com.stative.mailbloom.ui.i18n.LocalStrings

private class Entry(val icon: ImageVector, val title: String, val count: Int, val open: () -> Unit)

/** Every mailbox of every account, the way iPhone Mail lists them. */
@Composable
fun MailboxesScreen(onBack: () -> Unit, viewModel: InboxViewModel) {
    val accounts by viewModel.mailboxes.collectAsStateWithLifecycle()
    val strings = LocalStrings.current

    fun open(accountId: String?, mailbox: Mailbox) {
        viewModel.selectAccount(accountId)
        viewModel.selectMailbox(mailbox)
        onBack()
    }

    MailScreen(header = { AppBar(strings.mailboxesTitle, onBack = onBack, large = true) }) {
        if (accounts.size > 1) {
            EntryGroup(
                listOf(Entry(MailIcons.Inbox, strings.allInboxes, accounts.sumOf { it.inboxUnread }) {
                    open(null, Mailbox.Inbox)
                }),
            )
        }
        accounts.forEach { account ->
            Column {
                GroupLabel(account.email)
                EntryGroup(
                    buildList {
                        add(Entry(MailIcons.Inbox, strings.chipInbox, account.inboxUnread) { open(account.id, Mailbox.Inbox) })
                        add(Entry(MailIcons.Draft, strings.chipDrafts, account.drafts) { open(account.id, Mailbox.Drafts) })
                        add(Entry(MailIcons.Send, strings.chipSent, 0) { open(account.id, Mailbox.Sent) })
                        if (account.snoozed > 0) {
                            add(Entry(MailIcons.Clock, strings.snoozedTitle, account.snoozed) { open(account.id, Mailbox.Snoozed) })
                        }
                        add(Entry(MailIcons.Trash, strings.chipTrash, 0) { open(account.id, Mailbox.Trash) })
                        account.folders.forEach { folder ->
                            val archive = folder.type == FolderType.ARCHIVE
                            val title = if (archive) strings.folderArchive else folder.name
                            val icon = if (archive) MailIcons.Archive else MailIcons.Folder
                            add(Entry(icon, title, folder.unread) {
                                open(account.id, Mailbox.Folder(folder.id, account.id, folder.type, folder.name))
                            })
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun EntryGroup(entries: List<Entry>) {
    ListGroup {
        entries.forEachIndexed { index, entry ->
            ListRow(
                entry.title,
                icon = entry.icon,
                value = entry.count.takeIf { it > 0 }?.toString(),
                position = groupPosition(index, entries.size),
                onClick = entry.open,
            )
        }
    }
}
