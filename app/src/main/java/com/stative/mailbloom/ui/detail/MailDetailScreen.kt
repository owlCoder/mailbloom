package com.stative.mailbloom.ui.detail

import com.stative.mailbloom.ui.components.ListRow
import com.stative.mailbloom.ui.components.LaterSheet
import com.stative.mailbloom.data.local.dao.ThreadRow
import com.stative.mailbloom.core.model.LaterChoice
import com.stative.mailbloom.ui.inbox.ConfirmDelete
import com.stative.mailbloom.data.repository.MoveTarget
import com.stative.mailbloom.ui.components.MailCard
import com.stative.mailbloom.ui.components.GlassButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.shape.CircleShape
import com.stative.mailbloom.ui.components.glass
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stative.mailbloom.ui.components.AppBar
import com.stative.mailbloom.ui.components.Banner
import com.stative.mailbloom.ui.components.ButtonKind
import com.stative.mailbloom.ui.components.EmptyState
import com.stative.mailbloom.ui.components.GroupLabel
import com.stative.mailbloom.ui.components.IconAction
import com.stative.mailbloom.ui.components.ListGroup
import com.stative.mailbloom.ui.components.MailButton
import com.stative.mailbloom.ui.components.MailDateFormat
import com.stative.mailbloom.ui.components.MailDialog
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.components.SmallButton
import com.stative.mailbloom.ui.components.groupPosition
import com.stative.mailbloom.ui.components.Avatar
import com.stative.mailbloom.ui.i18n.LocalAppLanguage
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.i18n.toLocale
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType
import com.stative.mailbloom.ui.theme.appStyle

@Composable
fun MailDetailScreen(
    onReply: (messageId: String) -> Unit,
    onForward: (messageId: String) -> Unit,
    onBack: () -> Unit,
    viewModel: MailDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalStrings.current
    val context = LocalContext.current
    var pendingLink by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var snoozing by rememberSaveable { mutableStateOf(false) }

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    fun requestLink(raw: String) {
        val target = EmailLinks.normalize(raw)
        if (target != null) pendingLink = target else toast(strings.linkUnsupported)
    }

    val loaded = !state.isLoading && !state.notFound
    MailScreen(
        header = {
            AppBar(
                title = "",
                onBack = onBack,
                actions = {
                    if (loaded && state.canSnooze) {
                        IconAction(
                            MailIcons.Clock,
                            strings.actionSnooze,
                            { snoozing = true },
                            size = 44.dp,
                            tint = if (state.snoozedUntil != null) MailTheme.colors.pri else MailTheme.colors.tx,
                        )
                    }
                },
            )
        },
        // Every action sits under the thumb: delete and reply apart, the rest between.
        toolbar = if (!loaded) null else {
            { backdrop ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton(
                        MailIcons.Trash,
                        strings.commonDelete,
                        onClick = {
                            if (state.inTrash || state.confirmDelete) confirmDelete = true else viewModel.delete(onDeleted = onBack)
                        },
                        backdrop = backdrop,
                        size = 52.dp,
                    )
                    Row(
                        Modifier.weight(1f).glass(CircleShape, backdrop),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        IconAction(
                            icon = if (state.isStarred) MailIcons.StarFilled else MailIcons.Star,
                            label = if (state.isStarred) strings.removeStar else strings.addStar,
                            size = 52.dp,
                            onClick = viewModel::toggleStar,
                            tint = if (state.isStarred) MailTheme.colors.pri else MailTheme.colors.tx,
                        )
                        IconAction(MailIcons.Mail, strings.markUnread, { viewModel.markUnread(); onBack() }, size = 52.dp)
                        state.archiveTarget?.let { target ->
                            val back = target == MoveTarget.INBOX
                            IconAction(
                                if (back) MailIcons.Inbox else MailIcons.Archive,
                                if (back) strings.actionUnarchive else strings.actionArchive,
                                { viewModel.archive(onQueued = onBack) },
                                size = 52.dp,
                            )
                        }
                        IconAction(MailIcons.Forward, strings.detailForward, { onForward(viewModel.messageId) }, size = 52.dp)
                    }
                    GlassButton(MailIcons.Reply, strings.detailReply, { onReply(viewModel.messageId) }, backdrop = backdrop, size = 52.dp)
                }
            }
        },
        spacing = 12.dp,
    ) {
        if (state.notFound) {
            EmptyState(MailIcons.Mail, strings.detailMessageNotFound)
        }
        if (loaded) {
            SelectionContainer {
                Text(
                    state.subject.ifBlank { strings.detailNoSubject },
                    style = appStyle(26f, FontWeight.Bold, 1.2f),
                    color = MailTheme.colors.tx,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
            val html = state.bodyHtml
            if (state.blockRemoteImages && html != null && remember(html) { hasRemoteContent(html) }) {
                Banner(
                    MailIcons.Image,
                    strings.remoteImagesBlocked,
                    tone = MailTheme.colors.tint,
                    action = { SmallButton(strings.commonShow, viewModel::showRemoteImages) },
                )
            }
            val at = state.conversation.indexOfFirst { it.id == state.id }
            if (at > 0) ConversationCards(state.conversation.take(at), viewModel::show)
            // Keyed, so the web view and the opened details belong to one message only.
            key(state.id) {
                MailCard(spacing = 14.dp) {
                    SenderRow(state)
                    HorizontalDivider(color = MailTheme.colors.line)
                    MessageBody(state.bodyHtml, state.bodyPlain, state.blockRemoteImages, ::requestLink)
                }
            }
            if (state.attachments.isNotEmpty()) {
                Column {
                    GroupLabel(strings.detailAttachments(state.attachments.size))
                    ListGroup {
                        state.attachments.forEachIndexed { index, attachment ->
                            key(attachment.id) {
                                AttachmentRow(
                                    attachment = attachment,
                                    position = groupPosition(index, state.attachments.size),
                                    onDownload = { onReady ->
                                        viewModel.downloadAttachment(attachment.id, onReady) { toast(strings.downloadFailed) }
                                    },
                                )
                            }
                        }
                    }
                }
            }
            if (at >= 0) ConversationCards(state.conversation.drop(at + 1), viewModel::show)
        }
    }

    pendingLink?.let { link ->
        OpenEmailLinkSheet(
            target = link,
            onDismiss = { pendingLink = null },
            onConfirm = {
                pendingLink = null
                val target = EmailLinks.normalize(link) ?: return@OpenEmailLinkSheet
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)).addCategory(Intent.CATEGORY_BROWSABLE))
                } catch (_: ActivityNotFoundException) {
                    toast(strings.linkOpenFailed)
                } catch (_: SecurityException) {
                    toast(strings.linkOpenFailed)
                }
            },
        )
    }

    if (snoozing) {
        LaterSheet(
            title = strings.actionSnooze,
            choices = SnoozeChoices,
            onPick = {
                snoozing = false
                viewModel.snooze(it, onDone = onBack)
            },
            onDismiss = { snoozing = false },
            clearLabel = strings.removeReminder.takeIf { state.snoozedUntil != null },
            onClear = {
                snoozing = false
                viewModel.unsnooze()
            },
        )
    }

    if (confirmDelete) {
        ConfirmDelete(
            onConfirm = { viewModel.delete(onDeleted = onBack) },
            onDismiss = { confirmDelete = false },
            forever = state.inTrash,
        )
    }
}

private val SnoozeChoices = listOf(
    LaterChoice.IN_THREE_HOURS, LaterChoice.TONIGHT, LaterChoice.TOMORROW, LaterChoice.NEXT_MONDAY,
)

/** The other messages of the conversation, folded to two lines; a tap opens one. */
@Composable
private fun ConversationCards(messages: List<ThreadRow>, onOpen: (String) -> Unit) {
    if (messages.isEmpty()) return
    val colors = MailTheme.colors
    val locale = LocalAppLanguage.current.toLocale()
    ListGroup {
        messages.forEachIndexed { index, message ->
            val sender = message.fromName.ifBlank { message.fromAddress }
            ListRow(
                title = sender,
                subtitle = message.snippet.lineSequence().firstOrNull().orEmpty().take(80),
                leading = { Avatar(sender, size = 32.dp) },
                separatorInset = 60.dp,
                position = groupPosition(index, messages.size),
                onClick = { onOpen(message.id) },
                trailing = {
                    Text(
                        remember(message.sentAt, locale) { MailDateFormat.rowTimestamp(message.sentAt, locale) },
                        style = MailType.helper,
                        color = colors.mu,
                    )
                },
            )
        }
    }
}

/** Who sent it. Tapping shows the full date and every recipient. */
@Composable
private fun SenderRow(state: MailDetailUiState) {
    val colors = MailTheme.colors
    val strings = LocalStrings.current
    val locale = LocalAppLanguage.current.toLocale()
    var expanded by rememberSaveable { mutableStateOf(false) }

    val toMe = state.toAddresses.any { it.contains(state.ownAddress, ignoreCase = true) } && state.ownAddress.isNotEmpty()
    val recipient = when {
        state.toAddresses.isEmpty() -> null
        toMe -> strings.detailToMe
        else -> strings.detailTo(state.toAddresses.first())
    }
    val secondLine = listOfNotNull(
        state.fromAddress.takeIf { state.fromName.isNotBlank() && it.isNotBlank() },
        recipient,
    ).joinToString(" · ")

    Column(
        Modifier.fillMaxWidth().clickable { expanded = !expanded }.animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(state.fromName.ifBlank { state.fromAddress }, size = 44.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    state.fromName.ifBlank { state.fromAddress },
                    style = appStyle(17f, FontWeight.SemiBold),
                    color = colors.tx,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(secondLine, style = MailType.helper, color = colors.mu, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (state.sentAt > 0) {
                Text(
                    remember(state.sentAt, locale) { MailDateFormat.rowTimestamp(state.sentAt, locale) },
                    style = MailType.helper,
                    color = colors.mu,
                )
            }
        }
        if (expanded) {
            SelectionContainer {
                Column(Modifier.fillMaxWidth()) {
                    Text("${strings.composeFrom}: ${state.fromAddress}", style = MailType.helper, color = colors.mu)
                    Text("${strings.composeTo}: ${state.toAddresses.joinToString(", ")}", style = MailType.helper, color = colors.mu)
                    if (state.sentAt > 0) {
                        Text(MailDateFormat.fullTimestamp(state.sentAt, locale), style = MailType.helper, color = colors.mu)
                    }
                }
            }
        }
    }
}
