package com.stative.mailbloom.ui.inbox

import com.stative.mailbloom.ui.model.toConversationUi
import com.stative.mailbloom.data.repository.conversations
import com.stative.mailbloom.data.repository.LaterActions
import com.stative.mailbloom.core.local.PrefsStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stative.mailbloom.data.local.entity.AccountEntity
import com.stative.mailbloom.data.local.entity.CategoryEntity
import com.stative.mailbloom.data.local.entity.FolderType
import com.stative.mailbloom.data.local.entity.SwipeAction
import com.stative.mailbloom.data.repository.AccountRepository
import com.stative.mailbloom.data.repository.MailRepository
import com.stative.mailbloom.data.repository.MailSyncGateway
import com.stative.mailbloom.data.repository.MoveQueue
import com.stative.mailbloom.data.repository.MoveTarget
import com.stative.mailbloom.ui.model.MessageListItemUi
import com.stative.mailbloom.ui.model.providerName
import com.stative.mailbloom.ui.model.toListItemUi
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The list being shown: one of the fixed mailboxes or a user category. */
sealed interface Mailbox {
    data object Inbox : Mailbox
    data object Sent : Mailbox
    data object Drafts : Mailbox
    data object Trash : Mailbox
    /** Mail the user asked to be reminded of. */
    data object Snoozed : Mailbox
    data class Category(val id: String) : Mailbox
    /** Any other server folder, opened from the Mailboxes screen. */
    data class Folder(val id: String, val accountId: String, val type: FolderType, val name: String) : Mailbox
}

data class InboxAccount(val id: String, val email: String, val provider: String, val unread: Int)

data class InboxCategory(val id: String, val name: String)

/** A folder row on the Mailboxes screen. */
data class MailboxFolder(val id: String, val type: FolderType, val name: String, val unread: Int)

/** One account on the Mailboxes screen. */
data class MailboxAccount(
    val id: String,
    val email: String,
    val inboxUnread: Int,
    val drafts: Int,
    val snoozed: Int,
    /** Archive first, then the user's own folders by name. */
    val folders: List<MailboxFolder>,
)

data class InboxUiState(
    val isLoading: Boolean = true,
    val accounts: List<InboxAccount> = emptyList(),
    /** `null` means all accounts. */
    val selectedAccountId: String? = null,
    val categories: List<InboxCategory> = emptyList(),
    val mailbox: Mailbox = Mailbox.Inbox,
    val messages: List<MessageListItemUi> = emptyList(),
    val swipeLeft: SwipeAction = SwipeAction.DELETE,
    val swipeRight: SwipeAction = SwipeAction.MARK_READ,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    /** The last refresh the user asked for failed; cached mail stays usable. */
    val syncFailed: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    /** The list is in selection mode, possibly with nothing chosen yet. */
    val selectMode: Boolean = false,
    /** Deleting asks first. */
    val confirmDelete: Boolean = false,
    /** Messages just moved to Trash, while that can still be undone from here. */
    val undoableTrash: List<String> = emptyList(),
) {
    val selecting: Boolean get() = selectMode || selectedIds.isNotEmpty()
    val selectedMessages: List<MessageListItemUi> get() = messages.filter { it.id in selectedIds }
}

/** Everything not derived from Room, combined in afterwards so it never re-runs the queries. */
private data class Transient(
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val syncFailed: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    val selectMode: Boolean = false,
    val undoableTrash: List<String> = emptyList(),
)

private const val UNDO_WINDOW_MILLIS = 5_000L

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class InboxViewModel @Inject constructor(
    private val repository: MailRepository,
    private val accountRepository: AccountRepository,
    private val syncGateway: MailSyncGateway,
    private val moveQueue: MoveQueue,
    private val later: LaterActions,
    private val prefsStore: PrefsStore,
) : ViewModel() {

    private val selectedAccountId = MutableStateFlow<String?>(null)
    private val mailbox = MutableStateFlow<Mailbox>(Mailbox.Inbox)
    private val transient = MutableStateFlow(Transient())
    private var undoExpiry: Job? = null

    /** Whether to ask for the settings background mail checks need (see DeliverySheet). */
    val askAboutDelivery: StateFlow<Boolean> =
        combine(prefsStore.notificationsEnabledPref, prefsStore.deliveryPromptDismissed) { notify, dismissed ->
            notify && !dismissed
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun dismissDeliveryPrompt() {
        viewModelScope.launch { prefsStore.dismissDeliveryPrompt() }
    }

    /** Folders that returned an empty older page; not asked again until the next refresh. */
    private var exhaustedFolderIds = emptySet<String>()

    private val accounts: Flow<List<Pair<AccountEntity, Int>>> =
        repository.observeAccounts().flatMapLatest { accounts ->
            if (accounts.isEmpty()) {
                flowOf(emptyList())
            } else {
                combine(accounts.map { repository.observeMailboxCounts(it.id) }) { counts ->
                    accounts.mapIndexed { index, account -> account to counts[index].inboxUnread }
                }
            }
        }.distinctUntilChanged()

    val mailboxes: StateFlow<List<MailboxAccount>> =
        combine(
            repository.observeAccounts().flatMapLatest { accounts ->
                if (accounts.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    combine(accounts.map { repository.observeMailboxCounts(it.id) }) { counts ->
                        accounts.mapIndexed { index, account -> account to counts[index] }
                    }
                }
            },
            repository.observeServerFolders(),
            repository.observeFolderUnreadCounts(),
            repository.observeSnoozed(null),
        ) { accounts, folders, unread, snoozed ->
            accounts.map { (account, counts) ->
                MailboxAccount(
                    id = account.id,
                    email = account.emailAddress,
                    inboxUnread = counts.inboxUnread,
                    drafts = counts.drafts,
                    snoozed = snoozed.count { it.accountId == account.id },
                    folders = folders
                        .filter { it.accountId == account.id }
                        .filter { it.type == FolderType.ARCHIVE || it.type == FolderType.CUSTOM }
                        .sortedWith(compareBy({ it.type != FolderType.ARCHIVE }, { it.displayName.lowercase() }))
                        .map { MailboxFolder(it.id, it.type, it.displayName, unread[it.id] ?: 0) },
                )
            }
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val uiState: StateFlow<InboxUiState> =
        combine(accounts, selectedAccountId, mailbox, ::Triple)
            .flatMapLatest { (accounts, requestedId, box) -> content(accounts, requestedId, box) }
            .combine(transient) { state, flags ->
                val ids = if (flags.selectedIds.isEmpty()) {
                    emptySet()
                } else {
                    flags.selectedIds.intersect(state.messages.mapTo(HashSet()) { it.id })
                }
                state.copy(
                    isRefreshing = flags.isRefreshing,
                    isLoadingMore = flags.isLoadingMore,
                    syncFailed = flags.syncFailed,
                    selectedIds = ids,
                    selectMode = flags.selectMode,
                    undoableTrash = flags.undoableTrash,
                )
            }
            .combine(prefsStore.confirmDelete) { state, confirm -> state.copy(confirmDelete = confirm) }
            .flowOn(Dispatchers.Default)
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InboxUiState())

    init {
        // Opening the app should show current mail, not what the last background sync left.
        refresh(showIndicator = false)
    }

    private fun content(
        accounts: List<Pair<AccountEntity, Int>>,
        requestedId: String?,
        box: Mailbox,
    ): Flow<InboxUiState> {
        // A selected account that has since been removed falls back to all accounts.
        val accountId = requestedId?.takeIf { id -> accounts.any { it.first.id == id } }
        val outgoing = box == Mailbox.Sent || box == Mailbox.Drafts
        val rows = when (box) {
            Mailbox.Inbox -> repository.observeInbox(accountId, null)
            is Mailbox.Category -> repository.observeInbox(accountId, box.id)
            Mailbox.Sent -> repository.observeSent(accountId)
            Mailbox.Drafts -> repository.observeDrafts(accountId)
            Mailbox.Trash -> repository.observeTrash(accountId)
            is Mailbox.Folder -> repository.observeFolder(box.id)
            Mailbox.Snoozed -> repository.observeSnoozed(accountId)
        }
        // Mail on its way to another folder is already gone from the list.
        val messages = combine(rows, moveQueue.hidden) { all, hidden ->
            if (hidden.isEmpty()) all else all.filterNot { it.id in hidden }
        }
        val categories: Flow<List<CategoryEntity>> =
            accountId?.let(repository::observeCategoriesForAccount) ?: repository.observeAllCategories()
        // Swipe actions are per account; with a single account "all accounts" means that one.
        val swipeConfig = ((box as? Mailbox.Folder)?.accountId ?: accountId ?: accounts.singleOrNull()?.first?.id)
            ?.let(accountRepository::observeSwipeConfig)
            ?: flowOf(null)

        val grouped = box == Mailbox.Inbox || box is Mailbox.Category || box is Mailbox.Folder
        val items = combine(messages, prefsStore.groupThreads) { rows, threads ->
            if (threads && grouped) {
                conversations(rows).map { it.toConversationUi(isOutgoing = outgoing) }
            } else {
                rows.map { it.toListItemUi(isOutgoing = outgoing) }
            }
        }

        return combine(items, categories, swipeConfig) { list, cats, config ->
            InboxUiState(
                isLoading = false,
                accounts = accounts.map { (account, unread) ->
                    InboxAccount(account.id, account.emailAddress, providerName(account.imapHost), unread)
                },
                selectedAccountId = accountId,
                categories = cats.map { InboxCategory(it.id, it.name) },
                mailbox = box,
                messages = list,
                swipeLeft = config?.swipeLeftAction ?: SwipeAction.DELETE,
                swipeRight = config?.swipeRightAction ?: SwipeAction.MARK_READ,
            )
        }
    }

    fun selectAccount(accountId: String?) {
        selectedAccountId.value = accountId
        mailbox.value = Mailbox.Inbox
        clearSelection()
    }

    fun selectMailbox(box: Mailbox) {
        mailbox.value = box
        clearSelection()
    }

    /** A row stands for its whole conversation, so that is what gets filed or deleted. */
    private fun everything(rowIds: Collection<String>): List<String> {
        val rows = uiState.value.messages.associateBy { it.id }
        return rowIds.flatMap { rows[it]?.threadIds ?: listOf(it) }
    }

    fun archiveSelection() {
        val ids = everything(uiState.value.selectedIds)
        val box = uiState.value.mailbox
        clearSelection()
        moveQueue.enqueue(ids, archiveTarget(box))
    }

    fun toggleSelection(messageId: String) {
        transient.update {
            val ids = if (messageId in it.selectedIds) it.selectedIds - messageId else it.selectedIds + messageId
            it.copy(selectedIds = ids, selectMode = true)
        }
    }

    fun clearSelection() = transient.update { it.copy(selectedIds = emptySet(), selectMode = false) }

    /** Selects every message loaded so far. */
    fun selectAll() {
        val ids = uiState.value.messages.mapTo(HashSet()) { it.id }
        transient.update { it.copy(selectedIds = ids) }
    }

    /** Marks the selection read, or unread when all of it already is read. */
    fun toggleReadOnSelection() {
        val selected = uiState.value.selectedMessages
        clearSelection()
        setRead(selected, read = selected.any { !it.isRead })
    }

    /** Reading covers the whole conversation; unreading only needs to mark its newest. */
    private fun setRead(rows: List<MessageListItemUi>, read: Boolean) {
        val ids = if (read) rows.flatMap { it.unreadIds } else rows.filter { it.isRead }.map { it.id }
        viewModelScope.launch { ids.forEach { syncGateway.setRead(it, read) } }
    }

    fun toggleStarOnSelection() {
        val selected = uiState.value.selectedMessages
        val star = selected.any { !it.isStarred }
        clearSelection()
        // Starring marks the newest message; unstarring has to clear whichever carries it.
        val ids = if (star) selected.filterNot { it.isStarred }.map { it.id } else selected.flatMap { it.threadIds }
        viewModelScope.launch { ids.forEach { syncGateway.setStarred(it, star) } }
    }

    /** Moves the selection to Trash; inside Trash it deletes for good. */
    fun deleteSelection() {
        val ids = everything(uiState.value.selectedIds)
        val inTrash = uiState.value.mailbox == Mailbox.Trash
        clearSelection()
        if (inTrash) deletePermanently(ids) else moveToTrash(ids)
    }

    fun applySwipeAction(messageId: String, action: SwipeAction) {
        val row = uiState.value.messages.firstOrNull { it.id == messageId } ?: return
        when (action) {
            SwipeAction.DELETE -> moveToTrash(row.threadIds)
            SwipeAction.ARCHIVE -> moveQueue.enqueue(row.threadIds, archiveTarget(uiState.value.mailbox))
            SwipeAction.MARK_READ -> setRead(listOf(row), read = true)
            SwipeAction.MARK_UNREAD -> setRead(listOf(row), read = false)
            // The screen asks for the time first, then calls [snooze].
            SwipeAction.SNOOZE, SwipeAction.NONE -> Unit
        }
    }

    fun snooze(rowId: String, until: Long) {
        val ids = everything(listOf(rowId))
        viewModelScope.launch { later.snooze(ids, until) }
    }

    fun unsnooze(messageId: String) {
        viewModelScope.launch { later.unsnooze(listOf(messageId)) }
    }

    /** Trash is local, so this is always reversible: the server is not touched. */
    private fun moveToTrash(ids: List<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { repository.moveToTrash(it) }
            transient.update { it.copy(undoableTrash = ids) }
            undoExpiry?.cancel()
            undoExpiry = viewModelScope.launch {
                delay(UNDO_WINDOW_MILLIS)
                transient.update { it.copy(undoableTrash = emptyList()) }
            }
        }
    }

    fun undoTrash() {
        val ids = transient.value.undoableTrash
        undoExpiry?.cancel()
        transient.update { it.copy(undoableTrash = emptyList()) }
        viewModelScope.launch { ids.forEach { repository.restoreFromTrash(it) } }
    }

    fun restore(messageId: String) {
        viewModelScope.launch { repository.restoreFromTrash(messageId) }
    }

    fun deletePermanently(ids: List<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            // The server delete needs the local rows to find each message, so it goes first.
            syncGateway.deleteMessagesRemote(ids)
            repository.permanentlyDeleteMessages(ids)
        }
    }

    fun emptyTrash() {
        val accountId = uiState.value.selectedAccountId
        viewModelScope.launch { deletePermanently(repository.getTrashMessageIds(accountId)) }
    }

    /** [showIndicator] is off for the automatic refresh, which also fails silently. */
    fun refresh(showIndicator: Boolean = true) {
        if (transient.value.isRefreshing) return
        viewModelScope.launch {
            transient.update { it.copy(isRefreshing = showIndicator, syncFailed = false) }
            val result = syncGateway.refresh((mailbox.value as? Mailbox.Folder)?.accountId ?: selectedAccountId.value)
            exhaustedFolderIds = emptySet()
            transient.update { it.copy(isRefreshing = false, syncFailed = result.isFailure && showIndicator) }
        }
    }

    /** Pages in older mail when the list nears its end. Only Inbox and Sent exist on the server. */
    fun loadMore() {
        val state = uiState.value
        if (transient.value.isLoadingMore) return
        val box = state.mailbox
        val folderType = when (box) {
            Mailbox.Inbox -> FolderType.INBOX
            Mailbox.Sent -> FolderType.SENT
            is Mailbox.Folder -> box.type
            else -> return
        }
        val accountIds = state.selectedAccountId?.let(::listOf) ?: state.accounts.map { it.id }

        viewModelScope.launch {
            val targets = if (box is Mailbox.Folder) {
                listOf(box.accountId to box.id)
            } else {
                accountIds.mapNotNull { id -> repository.getFolderIdByType(id, folderType)?.let { id to it } }
            }
                .filterNot { (_, folderId) -> folderId in exhaustedFolderIds }
            if (targets.isEmpty()) return@launch

            transient.update { it.copy(isLoadingMore = true) }
            for ((accountId, folderId) in targets) {
                // A failed attempt is parked too, so the list bottom can't retry in a loop.
                val added = syncGateway.loadOlderMessages(accountId, folderId).getOrDefault(0)
                if (added == 0) exhaustedFolderIds = exhaustedFolderIds + folderId
            }
            transient.update { it.copy(isLoadingMore = false) }
        }
    }
}

/** The archive button in the Archive folder brings mail back instead. */
fun archiveTarget(mailbox: Mailbox): MoveTarget =
    if ((mailbox as? Mailbox.Folder)?.type == FolderType.ARCHIVE) MoveTarget.INBOX else MoveTarget.ARCHIVE
