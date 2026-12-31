package com.stative.mailbloom.ui.detail

import com.stative.mailbloom.sync.NewMailNotifier
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import com.stative.mailbloom.data.repository.conversations
import com.stative.mailbloom.data.repository.LaterActions
import com.stative.mailbloom.data.local.dao.ThreadRow
import com.stative.mailbloom.data.repository.MoveTarget
import com.stative.mailbloom.data.repository.MoveQueue
import com.stative.mailbloom.data.local.entity.FolderType
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stative.mailbloom.core.local.PrefsStore
import com.stative.mailbloom.data.local.entity.AttachmentEntity
import com.stative.mailbloom.data.local.entity.MessageEntity
import com.stative.mailbloom.data.repository.MailRepository
import com.stative.mailbloom.data.repository.MailSyncGateway
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MailDetailUiState(
    val isLoading: Boolean = true,
    val id: String = "",
    /** The whole conversation, oldest first; empty for a message on its own. */
    val conversation: List<ThreadRow> = emptyList(),
    val canSnooze: Boolean = false,
    val snoozedUntil: Long? = null,
    val notFound: Boolean = false,
    val subject: String = "",
    val fromName: String = "",
    val fromAddress: String = "",
    val toAddresses: List<String> = emptyList(),
    /** The receiving account's own address, to say "to me". */
    val ownAddress: String = "",
    val sentAt: Long = 0L,
    val bodyPlain: String = "",
    val bodyHtml: String? = null,
    val isStarred: Boolean = false,
    val inTrash: Boolean = false,
    /** Deleting asks first. */
    val confirmDelete: Boolean = false,
    /** Where the archive button sends the message; `null` for mail that is only on the phone. */
    val archiveTarget: MoveTarget? = null,
    val attachments: List<AttachmentUi> = emptyList(),
    val blockRemoteImages: Boolean = true,
)

data class AttachmentUi(
    val id: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val localUri: String?,
    val isDownloading: Boolean = false,
)

/** Id prefix of the local Trash folder (see MailRepository.moveToTrash). */
private const val LOCAL_TRASH_FOLDER_PREFIX = "local-trash-"

private data class ViewState(
    val downloading: Set<String> = emptySet(),
    /** The user asked to see this message's remote images. */
    val imagesAllowed: Boolean = false,
)

@HiltViewModel
class MailDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: MailRepository,
    private val syncGateway: MailSyncGateway,
    private val moveQueue: MoveQueue,
    private val later: LaterActions,
    private val notifier: NewMailNotifier,
    prefsStore: PrefsStore,
) : ViewModel() {

    private val handle = savedStateHandle
    private val openId = MutableStateFlow(checkNotNull(savedStateHandle.get<String>("messageId")))

    /** The message of the conversation that is shown in full. */
    val messageId: String get() = openId.value

    private val viewState = MutableStateFlow(ViewState())
    @OptIn(ExperimentalCoroutinesApi::class)
    private val message: Flow<MailDetailUiState> = openId.flatMapLatest { id ->
        combine(
            repository.observeMessage(id),
            repository.observeAttachmentsForMessage(id),
            viewState,
        ) { message, attachments, view ->
            if (message == null) return@combine MailDetailUiState(isLoading = false, notFound = true)
            val type = if (message.isSynced) repository.getFolderType(message.folderId) else null
            message.toUiState(attachments, view.downloading).copy(
                id = id,
                archiveTarget = when (type) {
                    FolderType.ARCHIVE -> MoveTarget.INBOX
                    FolderType.INBOX, FolderType.SENT, FolderType.CUSTOM -> MoveTarget.ARCHIVE
                    else -> null
                },
                // Only lists of received mail leave a snoozed message out.
                canSnooze = type == FolderType.INBOX || type == FolderType.CUSTOM || type == FolderType.ARCHIVE,
                snoozedUntil = message.snoozedUntil,
                ownAddress = repository.getAccountOnce(message.accountId)?.emailAddress.orEmpty(),
                blockRemoteImages = !view.imagesAllowed,
            )
        }
    }

    /** The conversation the first message belongs to, oldest first; empty when it is alone. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val conversation: Flow<List<ThreadRow>> = flow {
        val first = repository.getMessageOnce(openId.value)
        if (first == null || !first.isSynced || !prefsStore.groupThreads.first()) {
            emit(emptyList())
        } else {
            emitAll(
                repository.observeThreadRows(first.accountId).map { rows ->
                    conversations(rows).firstOrNull { group -> group.any { it.id == first.id } }
                        ?.takeIf { it.size > 1 }
                        ?.sortedBy { it.sentAt }
                        .orEmpty()
                },
            )
        }
    }

    val uiState: StateFlow<MailDetailUiState> = combine(
        message,
        conversation,
        prefsStore.blockRemoteImages,
        prefsStore.confirmDelete,
    ) { state, thread, block, confirm ->
        state.copy(
            conversation = thread,
            blockRemoteImages = block && state.blockRemoteImages,
            confirmDelete = confirm,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MailDetailUiState())

    init {
        viewModelScope.launch {
            // Opening a conversation reads it; already read mail costs no server round trip.
            val unread = conversation.first().filterNot { it.isRead }.map { it.id }
            val first = repository.getMessageOnce(openId.value)
            val opened = listOfNotNull(first?.takeUnless { it.isRead }?.id)
            // Also for mail already read, say on another client, whose notification is still up.
            notifier.dismiss(conversation.first().map { it.id } + openId.value)
            (unread + opened).distinct().forEach { syncGateway.setRead(it, true) }
        }
    }

    /** Opens another message of the conversation in place of the current one. */
    fun show(id: String) {
        viewState.update { ViewState() }
        handle["messageId"] = id
        openId.value = id
        notifier.dismiss(listOf(id))
        viewModelScope.launch {
            val message = repository.getMessageOnce(id) ?: return@launch
            if (!message.isRead) syncGateway.setRead(id, true)
        }
    }

    fun snooze(until: Long, onDone: () -> Unit) {
        val id = messageId
        viewModelScope.launch {
            later.snooze(listOf(id), until)
            onDone()
        }
    }

    fun unsnooze() {
        val id = messageId
        viewModelScope.launch { later.unsnooze(listOf(id)) }
    }

    fun showRemoteImages() = viewState.update { it.copy(imagesAllowed = true) }

    fun toggleStar() {
        val starred = uiState.value.isStarred
        viewModelScope.launch { syncGateway.setStarred(messageId, !starred) }
    }

    fun markUnread() {
        viewModelScope.launch { syncGateway.setRead(messageId, false) }
    }

    /** Files the message away, or brings it back; [onQueued] navigates back. */
    fun archive(onQueued: () -> Unit) {
        val target = uiState.value.archiveTarget ?: return
        moveQueue.enqueue(listOf(messageId), target)
        onQueued()
    }

    /** Moves to Trash, or deletes for good when already there. [onDeleted] navigates back. */
    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            val message = repository.getMessageOnce(messageId)
            if (message != null && message.folderId.startsWith(LOCAL_TRASH_FOLDER_PREFIX)) {
                syncGateway.deleteMessageRemote(messageId)
                repository.permanentlyDeleteMessage(messageId)
            } else {
                repository.moveToTrash(messageId)
            }
            onDeleted()
        }
    }

    /** Attachment bytes are fetched on demand; [onReady] gets the cached file's content URI. */
    fun downloadAttachment(attachmentId: String, onReady: (uri: String) -> Unit, onFailed: () -> Unit) {
        if (attachmentId in viewState.value.downloading) return
        viewModelScope.launch {
            viewState.update { it.copy(downloading = it.downloading + attachmentId) }
            val result = syncGateway.downloadAttachment(attachmentId)
            viewState.update { it.copy(downloading = it.downloading - attachmentId) }
            result.onSuccess(onReady).onFailure { onFailed() }
        }
    }
}

private fun MessageEntity.toUiState(attachments: List<AttachmentEntity>, downloading: Set<String>) =
    MailDetailUiState(
        isLoading = false,
        subject = subject,
        fromName = fromName,
        fromAddress = fromAddress,
        toAddresses = toAddresses.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        sentAt = sentAt,
        bodyPlain = bodyPlain,
        bodyHtml = bodyHtml.ifBlank { null },
        isStarred = isStarred,
        inTrash = folderId.startsWith(LOCAL_TRASH_FOLDER_PREFIX),
        attachments = attachments.map {
            AttachmentUi(it.id, it.fileName, it.mimeType, it.sizeBytes, it.localUri, it.id in downloading)
        },
    )
