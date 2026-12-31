package com.stative.mailbloom.data.repository

import com.stative.mailbloom.sync.NewMailNotifier
import com.stative.mailbloom.data.local.dao.ThreadRow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.io.File
import com.stative.mailbloom.data.local.MailDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.stative.mailbloom.mail.AttachmentCache
import com.stative.mailbloom.data.local.dao.AccountDao
import com.stative.mailbloom.data.local.dao.AttachmentDao
import com.stative.mailbloom.data.local.dao.CategoryDao
import com.stative.mailbloom.data.local.dao.FolderDao
import com.stative.mailbloom.data.local.dao.MailboxCounts
import com.stative.mailbloom.data.local.dao.MessageDao
import com.stative.mailbloom.data.local.dao.MessageListRow
import com.stative.mailbloom.data.local.entity.AccountEntity
import com.stative.mailbloom.data.local.entity.AttachmentEntity
import com.stative.mailbloom.data.local.entity.CategoryEntity
import com.stative.mailbloom.data.local.entity.FolderEntity
import com.stative.mailbloom.data.local.entity.FolderType
import com.stative.mailbloom.data.local.entity.MessageEntity
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Read/local-mutation facade over the Room DAOs for the four UI screens (Inbox, Detail,
 * Compose, Search) — screens/ViewModels never call DAOs directly per project convention.
 *
 * This does NOT cover network I/O (IMAP fetch, SMTP send): those are exposed separately via
 * [MailSyncGateway], implemented by the sync-layer agent's work, so this repository stays a
 * thin, easily-testable Room wrapper.
 */
interface MailRepository {
    fun observeAccounts(): Flow<List<AccountEntity>>
    fun observeActiveAccounts(): Flow<List<AccountEntity>>
    suspend fun getAccountOnce(accountId: String): AccountEntity?

    /** Main Inbox list for [accountId] (null = all accounts), optionally narrowed to one
     * user category. Only synced mail in real INBOX/custom mailboxes — Sent, drafts, Trash and
     * Junk are never mixed in (see [com.stative.mailbloom.data.local.dao.MessageDao.observeInbox]). */
    fun observeInbox(accountId: String?, categoryId: String?): Flow<List<MessageListRow>>
    fun observeMessage(messageId: String): Flow<MessageEntity?>
    suspend fun getMessageOnce(messageId: String): MessageEntity?
    fun searchMessages(query: String, accountId: String?, attachmentsOnly: Boolean): Flow<List<MessageListRow>>

    /** Badge counts for the fixed chips, independent of which chip is selected. */
    fun observeMailboxCounts(accountId: String?): Flow<MailboxCounts>

    /** Unread count per category id within the Inbox view. */
    fun observeCategoryUnreadCounts(accountId: String?): Flow<Map<String, Int>>

    fun observeCategoriesForAccount(accountId: String): Flow<List<CategoryEntity>>
    fun observeAllCategories(): Flow<List<CategoryEntity>>

    /** One server folder's mail. */
    fun observeFolder(folderId: String): Flow<List<MessageListRow>>
    /** Server folders of every account. */
    fun observeServerFolders(): Flow<List<FolderEntity>>
    /** Unread count per folder id. */
    fun observeFolderUnreadCounts(): Flow<Map<String, Int>>
    suspend fun getFolderType(folderId: String): FolderType?

    fun observeSnoozed(accountId: String?): Flow<List<MessageListRow>>
    /** Cached mail of one account, the raw material of conversations. */
    fun observeThreadRows(accountId: String): Flow<List<ThreadRow>>
    /** Everyone mail has been exchanged with, [own] addresses aside. */
    suspend fun contacts(own: Set<String>): List<Contact>

    /** What the mail database and the downloaded files take up on the phone. */
    suspend fun storageUsage(): StorageUsage
    /** Removes downloaded attachments; they are fetched again when opened. */
    suspend fun clearDownloadedAttachments()

    fun observeAttachmentsForMessage(messageId: String): Flow<List<AttachmentEntity>>

    /** Read/star changes go through [MailSyncGateway], which mirrors them to the server. */
    suspend fun setCategory(messageId: String, categoryId: String?)

    /** Local-only drafts (never IMAP-synced — [MessageEntity.isSynced] stays false). Auto-
     * provisions a per-account "Drafts" [FolderEntity] on first use so this works even for
     * accounts whose IMAP server has no Drafts mailbox of its own. */
    fun observeDrafts(accountId: String?): Flow<List<MessageListRow>>

    /** [attachments] replaces the draft's attachment rows (their `localUri` is the picked
     * content Uri); null leaves them as they are. */
    suspend fun saveDraft(draft: MessageEntity, attachments: List<OutgoingAttachmentRef>? = null): MessageEntity
    suspend fun discardDraft(messageId: String)

    /** Local-only Trash, same auto-provisioned-folder pattern as Drafts: swiping/deleting a
     * synced message just moves it here (no IMAP call, since these accounts' own Trash mailbox
     * semantics vary too much to rely on) — permanently removing it is a separate, explicit
     * action from inside the Trash view. */
    fun observeTrash(accountId: String?): Flow<List<MessageListRow>>
    suspend fun getTrashMessageIds(accountId: String?): List<String>
    suspend fun moveToTrash(messageId: String)
    suspend fun restoreFromTrash(messageId: String)
    suspend fun permanentlyDeleteMessage(messageId: String)
    suspend fun permanentlyDeleteMessages(messageIds: List<String>)

    /** Messages sent from this account (the account's real IMAP Sent mailbox, synced like any
     * other folder) — kept out of the main Inbox view (see [observeInbox]) so
     * sent mail doesn't mix in with received mail; this pseudo-category is the one place to
     * see "what I sent" separately. */
    fun observeSent(accountId: String?): Flow<List<MessageListRow>>

    /** Resolves the account's real IMAP folder id for [type] (e.g. its INBOX or Sent
     * mailbox) — used by "load more" (see [com.stative.mailbloom.data.repository.MailSyncGateway.loadOlderMessages])
     * to know which folder to page against for whichever pseudo-category is currently
     * selected. Returns null before the account's first sync has provisioned its folders. */
    suspend fun getFolderIdByType(accountId: String, type: FolderType): String?
}

data class StorageUsage(val mailBytes: Long, val attachmentBytes: Long)

private const val SEARCH_RESULT_LIMIT = 200
private const val CONTACT_SCAN_LIMIT = 2_000

/** Stays well under SQLite's bind-variable limit for `IN (...)` lists. */
private const val SQL_CHUNK_SIZE = 500

/** Escapes LIKE wildcards so a search for "50%" or "a_b" matches those characters literally
 * (the DAO query declares `\` as its ESCAPE character). */
private fun escapeLike(query: String): String =
    query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

@Singleton
class RoomMailRepository @Inject constructor(
    private val accountDao: AccountDao,
    private val messageDao: MessageDao,
    private val categoryDao: CategoryDao,
    private val attachmentDao: AttachmentDao,
    private val folderDao: FolderDao,
    private val attachmentCache: AttachmentCache,
    private val newMailNotifier: NewMailNotifier,
    @ApplicationContext private val context: Context,
) : MailRepository {

    override fun observeSnoozed(accountId: String?): Flow<List<MessageListRow>> = messageDao.observeSnoozed(accountId)

    override fun observeThreadRows(accountId: String): Flow<List<ThreadRow>> = messageDao.observeThreadRows(accountId)

    override suspend fun contacts(own: Set<String>): List<Contact> = withContext(Dispatchers.Default) {
        contactsFrom(messageDao.getAddressRows(CONTACT_SCAN_LIMIT), own)
    }

    override suspend fun storageUsage(): StorageUsage = withContext(Dispatchers.IO) {
        val database = context.getDatabasePath(MailDatabase.DATABASE_NAME)
        val mail = listOf("", "-wal", "-shm").sumOf { File(database.path + it).length() }
        StorageUsage(mailBytes = mail, attachmentBytes = attachmentCache.sizeBytes())
    }

    override suspend fun clearDownloadedAttachments() = withContext(Dispatchers.IO) {
        val drafts = attachmentDao.getDraftUris().toSet()
        attachmentDao.forgetDownloads()
        attachmentCache.clearDownloads(keep = drafts)
    }

    override fun observeAccounts(): Flow<List<AccountEntity>> = accountDao.getAllAccounts()

    override fun observeActiveAccounts(): Flow<List<AccountEntity>> = accountDao.getActiveAccounts()

    override suspend fun getAccountOnce(accountId: String): AccountEntity? =
        accountDao.getAccountOnce(accountId)

    override fun observeInbox(accountId: String?, categoryId: String?): Flow<List<MessageListRow>> =
        messageDao.observeInbox(accountId, categoryId)

    override fun observeMessage(messageId: String): Flow<MessageEntity?> =
        messageDao.getMessage(messageId)

    override suspend fun getMessageOnce(messageId: String): MessageEntity? =
        messageDao.getMessageOnce(messageId)

    override fun searchMessages(query: String, accountId: String?, attachmentsOnly: Boolean): Flow<List<MessageListRow>> =
        messageDao.searchMessages(escapeLike(query.trim()), accountId, attachmentsOnly, SEARCH_RESULT_LIMIT)

    override fun observeMailboxCounts(accountId: String?): Flow<MailboxCounts> =
        messageDao.observeMailboxCounts(accountId)

    override fun observeCategoryUnreadCounts(accountId: String?): Flow<Map<String, Int>> =
        messageDao.getCategoryUnreadCounts(accountId).map { counts ->
            counts.associate { it.categoryId to it.count }
        }

    override fun observeCategoriesForAccount(accountId: String): Flow<List<CategoryEntity>> =
        categoryDao.getCategoriesForAccount(accountId)

    override fun observeAllCategories(): Flow<List<CategoryEntity>> = categoryDao.getAllCategories()

    override fun observeAttachmentsForMessage(messageId: String): Flow<List<AttachmentEntity>> =
        attachmentDao.getAttachmentsForMessage(messageId)

    override fun observeFolder(folderId: String): Flow<List<MessageListRow>> = messageDao.observeFolder(folderId)

    override fun observeServerFolders(): Flow<List<FolderEntity>> = folderDao.observeServerFolders()

    override fun observeFolderUnreadCounts(): Flow<Map<String, Int>> =
        messageDao.observeFolderUnreadCounts().map { counts -> counts.associate { it.folderId to it.count } }

    override suspend fun getFolderType(folderId: String): FolderType? = folderDao.getFolderOnce(folderId)?.type

    override suspend fun setCategory(messageId: String, categoryId: String?) =
        messageDao.setCategory(messageId, categoryId)

    override fun observeDrafts(accountId: String?): Flow<List<MessageListRow>> =
        messageDao.observeDrafts(accountId)

    override suspend fun saveDraft(draft: MessageEntity, attachments: List<OutgoingAttachmentRef>?): MessageEntity {
        val draftsFolderId = getOrCreateDraftsFolder(draft.accountId)
        val toSave = draft.copy(
            folderId = draftsFolderId,
            isSynced = false,
            hasAttachments = attachments?.isNotEmpty() ?: draft.hasAttachments,
        )
        messageDao.upsert(toSave)
        if (attachments != null) {
            attachmentDao.deleteAllForMessage(toSave.id)
            attachmentDao.upsertAll(
                attachments.mapIndexed { index, attachment ->
                    AttachmentEntity(
                        id = "${toSave.id}:$index",
                        messageId = toSave.id,
                        fileName = attachment.displayName,
                        mimeType = "application/octet-stream",
                        sizeBytes = 0,
                        localUri = attachment.uri,
                        contentId = null,
                        partIndex = index,
                    )
                },
            )
        }
        return toSave
    }

    override suspend fun discardDraft(messageId: String) {
        messageDao.deleteById(messageId)
        attachmentCache.deleteOutbox(messageId)
    }

    override fun observeTrash(accountId: String?): Flow<List<MessageListRow>> =
        messageDao.observeTrash(accountId)

    override suspend fun getTrashMessageIds(accountId: String?): List<String> =
        messageDao.getTrashIds(accountId)

    override suspend fun moveToTrash(messageId: String) {
        val message = messageDao.getMessageOnce(messageId) ?: return
        val trashFolderId = getOrCreateTrashFolder(message.accountId)
        // The real IMAP mailbox is never touched here — only this row's folderId changes,
        // with its original folder remembered in originFolderId (first move only), so
        // accountId+originFolderId+uid still resolves the server-side message later for a
        // remote flag/delete mutation (see MailSyncGateway.deleteMessageRemote) or a restore.
        messageDao.moveToTrash(messageId, trashFolderId)
        newMailNotifier.dismiss(listOf(messageId))
    }

    override suspend fun restoreFromTrash(messageId: String) {
        val message = messageDao.getMessageOnce(messageId) ?: return
        // Back to wherever it came from (Inbox, Sent, a custom folder, local Drafts). If that
        // folder is gone it stays in Trash: its uid means nothing in any other mailbox, and
        // the next sync would delete it or mix it up with another message.
        val targetFolderId = message.originFolderId
            ?.let { folderDao.getFolderOnce(it)?.id }
            ?: return
        messageDao.restoreToFolder(messageId, targetFolderId)
    }

    override suspend fun permanentlyDeleteMessage(messageId: String) {
        messageDao.deleteById(messageId)
        attachmentCache.deleteForMessages(listOf(messageId))
    }

    override suspend fun permanentlyDeleteMessages(messageIds: List<String>) {
        messageIds.chunked(SQL_CHUNK_SIZE).forEach { messageDao.deleteByIds(it) }
        attachmentCache.deleteForMessages(messageIds)
    }

    override fun observeSent(accountId: String?): Flow<List<MessageListRow>> =
        messageDao.observeSent(accountId)

    override suspend fun getFolderIdByType(accountId: String, type: FolderType): String? =
        folderDao.getFolderOnceByType(accountId, type)?.id

    /** Drafts folders created for local-only drafts are never IMAP-synced, so their id
     * doesn't need to match any remote mailbox — a stable per-account id keeps
     * [getOrCreateDraftsFolder] idempotent without a lookup race. Deliberately looked up by
     * that id, NOT by [FolderType]: the account's real server-side Drafts mailbox has the same
     * type, and filing local drafts under it would tie them to a folder sync may prune. */
    private suspend fun getOrCreateDraftsFolder(accountId: String): String {
        val folderId = "local-drafts-$accountId"
        folderDao.getFolderOnce(folderId)?.let { return it.id }
        val folder = FolderEntity(
            id = folderId,
            accountId = accountId,
            remoteName = "Drafts",
            displayName = "Drafts",
            type = FolderType.DRAFTS,
            unreadCount = 0,
        )
        folderDao.upsert(folder)
        return folder.id
    }

    /** Same rationale as [getOrCreateDraftsFolder]: a local-only Trash folder, excluded from
     * IMAP sync via [com.stative.mailbloom.data.repository.SyncRepository]'s `local-` id prefix
     * filter, so moving a message here never triggers a remote fetch/parse against it. Looked
     * up by id for the same reason as Drafts — resolving by type used to return the server's
     * own Trash mailbox, and messages "moved" there showed up in neither Trash nor Inbox. */
    private suspend fun getOrCreateTrashFolder(accountId: String): String {
        val folderId = "local-trash-$accountId"
        folderDao.getFolderOnce(folderId)?.let { return it.id }
        val folder = FolderEntity(
            id = folderId,
            accountId = accountId,
            remoteName = "Trash",
            displayName = "Trash",
            type = FolderType.TRASH,
            unreadCount = 0,
        )
        folderDao.upsert(folder)
        return folder.id
    }
}
