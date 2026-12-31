@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.stative.mailbloom.ui.inbox

import com.stative.mailbloom.ui.components.DeliverySheet
import com.stative.mailbloom.ui.components.laterLabel
import com.stative.mailbloom.ui.components.LaterSheet
import com.stative.mailbloom.core.model.LaterChoice
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import com.stative.mailbloom.ui.components.Spinner
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import com.stative.mailbloom.ui.components.LargeHeading
import java.time.LocalDate
import com.stative.mailbloom.ui.theme.appStyle
import com.stative.mailbloom.ui.i18n.toLocale
import com.stative.mailbloom.ui.i18n.LocalAppLanguage
import com.stative.mailbloom.ui.components.title
import com.stative.mailbloom.ui.components.mailSection
import com.stative.mailbloom.ui.components.mailCardRow
import com.stative.mailbloom.ui.components.NoticeBanner
import com.stative.mailbloom.ui.components.MailDateFormat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import com.stative.mailbloom.ui.components.Backdrop
import com.stative.mailbloom.ui.components.GlassButton
import com.stative.mailbloom.ui.components.glass
import com.stative.mailbloom.ui.components.backdropSource
import com.stative.mailbloom.ui.components.rememberBackdrop
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.stative.mailbloom.ui.components.CollapsingHeader
import com.stative.mailbloom.ui.components.SegmentedTabs
import com.stative.mailbloom.ui.components.fadeTopEdge
import com.stative.mailbloom.ui.components.rememberHeaderState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Icon
import com.stative.mailbloom.data.local.entity.FolderType
import com.stative.mailbloom.data.repository.MoveTarget
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stative.mailbloom.data.local.entity.SwipeAction as SwipeSetting
import com.stative.mailbloom.ui.components.Banner
import com.stative.mailbloom.ui.components.ButtonKind
import com.stative.mailbloom.ui.components.Chip
import com.stative.mailbloom.ui.components.ContentMaxWidth
import com.stative.mailbloom.ui.components.EmptyState
import com.stative.mailbloom.ui.components.IconAction
import com.stative.mailbloom.ui.components.MailButton
import com.stative.mailbloom.ui.components.MailDialog
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.MessageRow
import com.stative.mailbloom.ui.components.SkeletonRow
import com.stative.mailbloom.ui.components.SmallButton
import com.stative.mailbloom.ui.components.InboxToolbar
import com.stative.mailbloom.ui.components.SwipeAction
import com.stative.mailbloom.ui.components.SwipeRow
import com.stative.mailbloom.ui.components.groupPosition
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.model.MessageListItemUi
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType

/** How close to the top the list has to be to follow newly arrived mail. */
private const val NEW_MAIL_FOLLOW_ROWS = 4

private val SnoozeChoices = listOf(
    LaterChoice.IN_THREE_HOURS, LaterChoice.TONIGHT, LaterChoice.TOMORROW, LaterChoice.NEXT_MONDAY,
)

private val SnoozeColor = Color(0xFFFF9500)

/** The purple iPhone Mail files things away in. */
private val ArchiveColor = Color(0xFF5E5CE6)

/** How long one list takes to give way to another. */
private const val SwitchMillis = 260
private val SwitchEasing = CubicBezierEasing(.32f, .72f, 0f, 1f)

/** How far the list comes down to make room for the spinner. */
private val PullRoom = 56.dp

@Composable
fun InboxScreen(
    onOpenMessage: (messageId: String) -> Unit,
    onOpenDraft: (messageId: String) -> Unit,
    onSearch: () -> Unit,
    onCompose: () -> Unit,
    onSettings: () -> Unit,
    onAddAccount: () -> Unit,
    onMailboxes: () -> Unit,
    viewModel: InboxViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val askAboutDelivery by viewModel.askAboutDelivery.collectAsStateWithLifecycle()
    if (askAboutDelivery && state.accounts.isNotEmpty()) DeliverySheet(onDismiss = viewModel::dismissDeliveryPrompt)
    val strings = LocalStrings.current
    var showAccounts by rememberSaveable { mutableStateOf(false) }
    var confirmEmptyTrash by rememberSaveable { mutableStateOf(false) }
    var confirmDeleteSelection by rememberSaveable { mutableStateOf(false) }
    /** A swiped message waiting for a yes. */
    var confirmSwipeDelete by rememberSaveable { mutableStateOf<String?>(null) }
    /** A swiped message waiting for a time to be reminded at. */
    var snoozing by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(enabled = state.selecting) { viewModel.clearSelection() }
    BackHandler(enabled = !state.selecting && state.mailbox != Mailbox.Inbox) { viewModel.selectMailbox(Mailbox.Inbox) }

    val backdrop = rememberBackdrop()
    val account = state.accounts.firstOrNull { it.id == state.selectedAccountId } ?: state.accounts.singleOrNull()
    val title = when (val mailbox = state.mailbox) {
        Mailbox.Inbox -> strings.chipInbox
        Mailbox.Sent -> strings.chipSent
        Mailbox.Drafts -> strings.chipDrafts
        Mailbox.Trash -> strings.chipTrash
        is Mailbox.Category -> state.categories.firstOrNull { it.id == mailbox.id }?.name.orEmpty()
        is Mailbox.Folder -> if (mailbox.type == FolderType.ARCHIVE) strings.folderArchive else mailbox.name
        Mailbox.Snoozed -> strings.snoozedTitle
    }
    // With all accounts shown, the count is theirs together.
    val several = state.accounts.size > 1
    val who = account?.email ?: strings.allAccounts
    val unread = strings.unreadCount(account?.unread ?: state.accounts.sumOf { it.unread })
    val folder = state.mailbox as? Mailbox.Folder
    val subtitle = when {
        folder != null -> state.accounts.firstOrNull { it.id == folder.accountId }?.email.orEmpty()
        state.mailbox != Mailbox.Inbox -> if (several) who else account?.email.orEmpty()
        several -> "$who · $unread"
        else -> unread
    }

    val header = rememberHeaderState()
    // A newly opened list starts with its title showing; coming back to a list keeps it as it was.
    var headerFor by rememberSaveable { mutableStateOf(state.mailbox.toString()) }
    LaunchedEffect(state.mailbox) {
        if (headerFor != state.mailbox.toString()) {
            headerFor = state.mailbox.toString()
            header.expand()
        }
    }
    val shownTitle = if (state.selecting) strings.selectedCount(state.selectedIds.size) else title
    // A list opened from the Mailboxes screen gets its own segment.
    val opened: Mailbox? = folder ?: Mailbox.Snoozed.takeIf { state.mailbox == it }
    val tabs = remember(state.categories, opened, title, strings) {
        listOfNotNull<Chip<Mailbox>>(
            Chip(Mailbox.Inbox, strings.chipInbox),
            opened?.let { Chip(it, title) },
            Chip(Mailbox.Sent, strings.chipSent),
            Chip(Mailbox.Drafts, strings.chipDrafts),
            Chip(Mailbox.Trash, strings.chipTrash),
        ) + state.categories.map { Chip<Mailbox>(Mailbox.Category(it.id), it.name) }
    }
    val openMailboxes = onMailboxes.takeUnless { state.selecting }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .backdropSource(backdrop)
                .statusBarsPadding()
                .wrapContentWidth()
                .widthIn(max = ContentMaxWidth),
        ) {
            CollapsingHeader(
                header,
                large = {
                    LargeHeading(
                        shownTitle,
                        if (state.selecting) title else subtitle,
                        Modifier.padding(top = 12.dp),
                        onSubtitleClick = if (several && !state.selecting && folder == null) ({ showAccounts = true }) else null,
                        onTitleClick = openMailboxes,
                        titleClickLabel = strings.mailboxesTitle,
                    )
                },
                compact = {
                    Text(
                        shownTitle,
                        style = MailType.screenTitle,
                        color = MailTheme.colors.tx,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (openMailboxes == null) Modifier
                        else Modifier.clickable(role = Role.Button, onClickLabel = strings.mailboxesTitle, onClick = openMailboxes),
                    )
                },
            )
            SegmentedTabs(
                tabs,
                selected = state.mailbox,
                onSelect = viewModel::selectMailbox,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
            )
            AnimatedVisibility(state.syncFailed) {
                Banner(
                    MailIcons.Warn,
                    strings.syncFailed,
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    action = { SmallButton(strings.commonRetry, onClick = { viewModel.refresh() }) },
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val pull = rememberPullToRefreshState()
                PullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = { viewModel.refresh() },
                    state = pull,
                    modifier = Modifier.fillMaxSize(),
                    indicator = {
                        Spinner(
                            Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 16.dp)
                                .graphicsLayer { alpha = pull.distanceFraction.coerceIn(0f, 1f) },
                            diameter = 28.dp,
                            spinning = state.isRefreshing,
                            revealed = { pull.distanceFraction },
                        )
                    },
                ) {
                    Box(
                        Modifier
                            .graphicsLayer { translationY = pull.distanceFraction.coerceIn(0f, 1.5f) * PullRoom.toPx() }
                            // Inside the refresh box, so the title comes back before a pull starts.
                            .nestedScroll(header.connection)
                            .fadeTopEdge(),
                    ) {
                        AnimatedContent(
                            targetState = state,
                            // The outgoing list keeps the state it was last shown with, rows and all.
                            contentKey = { it.mailbox to it.isLoading },
                            transitionSpec = {
                                val from = tabs.indexOfFirst { it.value == initialState.mailbox }
                                val to = tabs.indexOfFirst { it.value == targetState.mailbox }
                                val side = if (from < 0 || to < 0 || from == to) 0 else if (to > from) 1 else -1
                                (slideInHorizontally(tween(SwitchMillis, easing = SwitchEasing)) { side * it / 6 } +
                                    fadeIn(tween(SwitchMillis, easing = SwitchEasing))) togetherWith
                                    (slideOutHorizontally(tween(SwitchMillis, easing = SwitchEasing)) { -side * it / 6 } +
                                        fadeOut(tween(SwitchMillis / 2))) using null
                            },
                            label = "mailbox",
                        ) { page ->
                            val listState = rememberLazyListState()
                            val current = page.mailbox == state.mailbox
                            when {
                                page.isLoading -> Skeleton()
                                page.messages.isEmpty() -> Empty(page.mailbox, onRefresh = { viewModel.refresh() })
                                else -> MessageList(
                                    state = page,
                                    listState = listState,
                                    onClick = { message ->
                                        when {
                                            page.selecting -> viewModel.toggleSelection(message.id)
                                            page.mailbox == Mailbox.Drafts -> onOpenDraft(message.id)
                                            else -> onOpenMessage(message.id)
                                        }
                                    },
                                    onLongClick = { viewModel.toggleSelection(it.id) },
                                    onSwipe = { id, action ->
                                        when {
                                            action == SwipeSetting.SNOOZE -> snoozing = id
                                            action == SwipeSetting.DELETE && page.confirmDelete -> confirmSwipeDelete = id
                                            else -> viewModel.applySwipeAction(id, action)
                                        }
                                    },
                                    onUnsnooze = viewModel::unsnooze,
                                    onRestore = viewModel::restore,
                                    onDeleteForever = {
                                        if (page.confirmDelete) confirmSwipeDelete = it
                                        else viewModel.deletePermanently(listOf(it))
                                    },
                                    onEmptyTrash = { confirmEmptyTrash = true },
                                    onLoadMore = { if (current) viewModel.loadMore() },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.selecting) {
            SelectionToolbar(
                enabled = state.selectedIds.isNotEmpty(),
                backdrop = backdrop,
                onClose = viewModel::clearSelection,
                onSelectAll = viewModel::selectAll,
                onToggleRead = viewModel::toggleReadOnSelection,
                onToggleStar = viewModel::toggleStarOnSelection,
                // Drafts and Trash live only on the phone, so there is nothing to file away.
                onArchive = viewModel::archiveSelection.takeUnless {
                    state.mailbox == Mailbox.Drafts || state.mailbox == Mailbox.Trash || state.mailbox == Mailbox.Snoozed
                },
                unarchive = archiveTarget(state.mailbox) == MoveTarget.INBOX,
                onDelete = {
                    if (state.mailbox == Mailbox.Trash || state.confirmDelete) confirmDeleteSelection = true
                    else viewModel.deleteSelection()
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .widthIn(max = ContentMaxWidth)
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
            )
        } else {
            InboxToolbar(
                backdrop = backdrop,
                searchLabel = strings.searchPlaceholder,
                composeLabel = strings.composeFab,
                settingsLabel = strings.settingsTitle,
                onSearch = onSearch,
                onCompose = onCompose,
                onSettings = onSettings,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .widthIn(max = ContentMaxWidth)
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
            )
        }

        AnimatedVisibility(
            visible = state.undoableTrash.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                // Just above the toolbar.
                .padding(start = 16.dp, end = 16.dp, bottom = 76.dp)
                .widthIn(max = ContentMaxWidth),
        ) {
            NoticeBanner(MailIcons.Trash, strings.movedToTrash, strings.commonUndo, viewModel::undoTrash, Modifier.padding(8.dp))
        }
    }

    if (showAccounts) {
        AccountSheet(
            accounts = state.accounts,
            selectedId = state.selectedAccountId,
            onSelect = viewModel::selectAccount,
            onAddAccount = onAddAccount,
            onDismiss = { showAccounts = false },
        )
    }

    if (confirmEmptyTrash) {
        ConfirmDelete(
            onConfirm = viewModel::emptyTrash,
            onDismiss = { confirmEmptyTrash = false },
        )
    }
    if (confirmDeleteSelection) {
        ConfirmDelete(
            onConfirm = viewModel::deleteSelection,
            onDismiss = { confirmDeleteSelection = false },
            forever = state.mailbox == Mailbox.Trash,
        )
    }
    snoozing?.let { id ->
        LaterSheet(
            title = strings.actionSnooze,
            choices = SnoozeChoices,
            onPick = {
                viewModel.snooze(id, it)
                snoozing = null
            },
            onDismiss = { snoozing = null },
        )
    }
    confirmSwipeDelete?.let { id ->
        val forever = state.mailbox == Mailbox.Trash
        ConfirmDelete(
            onConfirm = {
                if (forever) viewModel.deletePermanently(listOf(id))
                else viewModel.applySwipeAction(id, SwipeSetting.DELETE)
            },
            onDismiss = { confirmSwipeDelete = null },
            forever = forever,
        )
    }
}

@Composable
internal fun ConfirmDelete(onConfirm: () -> Unit, onDismiss: () -> Unit, forever: Boolean = true) {
    val strings = LocalStrings.current
    MailDialog(
        if (forever) strings.emptyTrashTitle else strings.confirmTrashTitle,
        if (forever) strings.emptyTrashMessage else strings.confirmTrashText,
        onDismiss,
    ) {
        MailButton(
            if (forever) strings.emptyTrashConfirm else strings.confirmTrashAction,
            onClick = { onConfirm(); onDismiss() },
            kind = ButtonKind.DANGER,
            modifier = Modifier.fillMaxWidth(),
        )
        MailButton(strings.commonCancel, onDismiss, kind = ButtonKind.GHOST, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun SelectionToolbar(
    enabled: Boolean,
    backdrop: Backdrop,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onToggleRead: () -> Unit,
    onToggleStar: () -> Unit,
    onArchive: (() -> Unit)?,
    unarchive: Boolean,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    BoxWithConstraints(modifier) {
        // On narrow phones four actions leave no room for the words.
        val wide = maxWidth >= 370.dp
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassButton(MailIcons.Close, strings.clearSelection, onClose, backdrop = backdrop, size = 52.dp)
            Box(
                Modifier
                    .weight(1f)
                    .height(52.dp)
                    .glass(CircleShape, backdrop)
                    .clickable(role = Role.Button, onClickLabel = strings.selectAll, onClick = onSelectAll)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (wide) {
                    Text(
                        strings.selectAll,
                        style = MailType.button,
                        color = MailTheme.colors.pri,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Icon(MailIcons.CheckBold, strings.selectAll, tint = MailTheme.colors.pri, modifier = Modifier.size(22.dp))
                }
            }
            Row(Modifier.glass(CircleShape, backdrop).padding(horizontal = 4.dp)) {
                val size = if (onArchive == null) 48.dp else 44.dp
                IconAction(MailIcons.Mail, strings.markRead, onToggleRead, size = size, enabled = enabled)
                IconAction(MailIcons.Star, strings.addStar, onToggleStar, size = size, enabled = enabled)
                if (onArchive != null) {
                    IconAction(
                        if (unarchive) MailIcons.Inbox else MailIcons.Archive,
                        if (unarchive) strings.actionUnarchive else strings.actionArchive,
                        onArchive,
                        size = size,
                        enabled = enabled,
                    )
                }
                IconAction(MailIcons.Trash, strings.commonDelete, onDelete, size = size, enabled = enabled)
            }
        }
    }
}

@Composable
private fun Skeleton() {
    LazyColumn(
        Modifier.fillMaxSize(),
        userScrollEnabled = false,
    ) {
        items(6) { SkeletonRow(it, groupPosition(it, 6)) }
    }
}

@Composable
private fun Empty(mailbox: Mailbox, onRefresh: () -> Unit) {
    val strings = LocalStrings.current
    // Scrollable so that pull-to-refresh works on an empty list too.
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 96.dp)) {
        when (mailbox) {
            Mailbox.Inbox -> EmptyState(MailIcons.Check, strings.allReadTitle, subtitle = strings.allReadText) {
                MailButton(strings.refresh, onRefresh, kind = ButtonKind.TONAL, icon = MailIcons.Sync)
            }
            Mailbox.Sent -> EmptyState(MailIcons.Send, strings.emptySent)
            Mailbox.Drafts -> EmptyState(MailIcons.Draft, strings.emptyDrafts)
            Mailbox.Trash -> EmptyState(MailIcons.Trash, strings.emptyTrashState)
            is Mailbox.Category -> EmptyState(MailIcons.Tag, strings.emptyCategory)
            is Mailbox.Folder -> EmptyState(MailIcons.Folder, strings.emptyFolder)
            Mailbox.Snoozed -> EmptyState(MailIcons.Clock, strings.emptySnoozed)
        }
    }
}

@Composable
private fun MessageList(
    state: InboxUiState,
    listState: LazyListState,
    onClick: (MessageListItemUi) -> Unit,
    onLongClick: (MessageListItemUi) -> Unit,
    onSwipe: (String, SwipeSetting) -> Unit,
    onUnsnooze: (String) -> Unit,
    onRestore: (String) -> Unit,
    onDeleteForever: (String) -> Unit,
    onEmptyTrash: () -> Unit,
    onLoadMore: () -> Unit,
) {
    val strings = LocalStrings.current
    val colors = MailTheme.colors
    val inTrash = state.mailbox == Mailbox.Trash

    LoadMoreEffect(listState, state.messages.size, onLoadMore)
    FollowNewMail(listState, state.messages.firstOrNull()?.id)

    fun action(setting: SwipeSetting, id: String): SwipeAction? = when (setting) {
        SwipeSetting.DELETE -> SwipeAction(strings.commonDelete, MailIcons.Trash, colors.err) { onSwipe(id, setting) }
        SwipeSetting.MARK_READ -> SwipeAction(strings.swipeRead, MailIcons.Check, colors.pri) { onSwipe(id, setting) }
        SwipeSetting.MARK_UNREAD -> SwipeAction(strings.swipeUnread, MailIcons.Mail, colors.pri) { onSwipe(id, setting) }
        SwipeSetting.ARCHIVE -> when {
            state.mailbox == Mailbox.Drafts -> null
            archiveTarget(state.mailbox) == MoveTarget.INBOX ->
                SwipeAction(strings.actionUnarchive, MailIcons.Inbox, ArchiveColor) { onSwipe(id, setting) }
            else -> SwipeAction(strings.actionArchive, MailIcons.Archive, ArchiveColor) { onSwipe(id, setting) }
        }
        // Sent mail and drafts are not hidden by a reminder, so none can be set on them.
        SwipeSetting.SNOOZE -> SwipeAction(strings.actionSnooze, MailIcons.Clock, SnoozeColor) { onSwipe(id, setting) }
            .takeUnless { state.mailbox == Mailbox.Sent || state.mailbox == Mailbox.Drafts }
        SwipeSetting.NONE -> null
    }

    val locale = LocalAppLanguage.current.toLocale()
    val today = LocalDate.now()
    val groups = remember(state.messages, today) {
        state.messages.groupBy { mailSection(MailDateFormat.localDate(it.sentAt), today) }.toList()
    }

    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        // Room for the floating toolbar, so the last row can scroll out from under it.
        contentPadding = PaddingValues(top = 6.dp, bottom = 100.dp + bottomInset),
    ) {
        if (inTrash) {
            item(key = "trash-header", contentType = "trash-header") {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        strings.messagesCount(state.messages.size),
                        style = MailType.groupLabel,
                        color = colors.mu,
                        modifier = Modifier.weight(1f),
                    )
                    SmallButton(strings.emptyTrashAction, onEmptyTrash)
                }
            }
        }
        groups.forEach { (section, messages) ->
            item(key = "section-$section", contentType = "section") {
                Text(
                    section.title(strings, locale, today),
                    style = appStyle(20f, FontWeight.Bold),
                    color = colors.tx,
                    modifier = Modifier
                        .animateItem()
                        .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp)
                        .semantics { heading() },
                )
            }
            itemsIndexed(messages, key = { _, message -> message.id }, contentType = { _, _ -> "mail" }) { index, message ->
                val position = groupPosition(index, messages.size)
                val swipeable = !state.selecting
                SwipeRow(
                    toRight = when {
                        !swipeable -> null
                        inTrash -> SwipeAction(strings.swipeRestore, MailIcons.Reply, colors.pri) { onRestore(message.id) }
                        state.mailbox == Mailbox.Snoozed ->
                            SwipeAction(strings.swipeRestore, MailIcons.Reply, colors.pri) { onUnsnooze(message.id) }
                        else -> action(state.swipeRight, message.id)
                    },
                    toLeft = when {
                        !swipeable -> null
                        inTrash -> SwipeAction(strings.commonDelete, MailIcons.Trash, colors.err) { onDeleteForever(message.id) }
                        else -> action(state.swipeLeft, message.id)
                    },
                    modifier = Modifier.animateItem().mailCardRow(position),
                ) {
                    MessageRow(
                        message = message,
                        position = position,
                        onClick = { onClick(message) },
                        onLongClick = { onLongClick(message) },
                        selecting = state.selecting,
                        selected = message.id in state.selectedIds,
                        draftLabel = state.mailbox == Mailbox.Drafts,
                        note = message.due?.let {
                            val at = laterLabel(it, strings, locale)
                            when (state.mailbox) {
                                Mailbox.Drafts -> strings.scheduledFor(at)
                                Mailbox.Snoozed -> strings.reminderAt(at)
                                else -> null
                            }
                        },
                    )
                }
            }
        }
        if (state.isLoadingMore) {
            item(key = "loading-more", contentType = "loading-more") {
                Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                    Spinner(diameter = 24.dp)
                }
            }
        }
    }
}

@Composable
private fun LoadMoreEffect(listState: LazyListState, messageCount: Int, onLoadMore: () -> Unit) {
    val nearEnd by remember(listState) {
        derivedStateOf {
            val layout = listState.layoutInfo
            (layout.visibleItemsInfo.lastOrNull()?.index ?: 0) >= layout.totalItemsCount - 5
        }
    }
    LaunchedEffect(nearEnd, messageCount) {
        if (nearEnd) onLoadMore()
    }
}

/**
 * LazyColumn keeps the first visible row in place when mail arrives above it, which would
 * leave the new message just off screen. Near the top, scroll up to show it.
 */
@Composable
private fun FollowNewMail(listState: LazyListState, newestId: String?) {
    LaunchedEffect(newestId) {
        withFrameNanos { }
        if (listState.firstVisibleItemIndex in 0 until NEW_MAIL_FOLLOW_ROWS && !listState.isScrollInProgress) {
            listState.animateScrollToItem(0)
        }
    }
}
