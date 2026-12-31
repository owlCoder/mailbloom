package com.stative.mailbloom.data.repository

import com.stative.mailbloom.sync.NewMailNotifier
import android.webkit.MimeTypeMap
import android.net.Uri
import com.sun.mail.imap.IMAPStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.stative.mailbloom.auth.AccountCredentials
import com.stative.mailbloom.data.local.dao.AccountDao
import com.stative.mailbloom.data.local.dao.AttachmentDao
import com.stative.mailbloom.data.local.dao.FolderDao
import com.stative.mailbloom.data.local.dao.MessageDao
import com.stative.mailbloom.data.local.entity.FolderEntity
import com.stative.mailbloom.data.local.entity.FolderType
import com.stative.mailbloom.data.local.entity.AccountEntity
import com.stative.mailbloom.data.local.entity.MessageEntity
import com.stative.mailbloom.di.ApplicationScope
import com.stative.mailbloom.discovery.AuthKind
import com.stative.mailbloom.mail.AttachmentCache
import com.stative.mailbloom.mail.FolderInfo
import com.stative.mailbloom.mail.ImapClient
import com.stative.mailbloom.mail.OutgoingAttachment
import com.stative.mailbloom.mail.OutgoingMessage
import com.stative.mailbloom.mail.SmtpClient

/** What the Sent folder is called when a mailbox has to be given one. */
private const val NEW_SENT_FOLDER = "Sent"

/** SMTP hosts whose provider files a copy of every sent message into the account's Sent
 * mailbox on its own (Gmail, Microsoft 365/Outlook.com). Appending one ourselves as well
 * would show every sent message twice. */
private val SELF_ARCHIVING_SMTP_HOSTS =
    listOf("gmail.com", "googlemail.com", "office365.com", "outlook.com")

/** A picked attachment ready to send: [uri] is the content:// Uri to stream bytes from,
 * [displayName] is the real file name (as shown in Compose's attachment chip via
 * `queryDisplayName`/`OpenDocument` picker) — NOT derived from [uri]'s last path segment,
 * which for content:// Uris is often an opaque id (e.g. "19493") rather than a real
 * filename, and is what recipients used to see instead of the actual file name/extension. */
data class OutgoingAttachmentRef(val uri: String, val displayName: String)

/** Where [MailSyncGateway.moveMessages] puts mail. */
enum class MoveTarget { ARCHIVE, INBOX }

/**
 * Network-facing operations the UI layer needs (pull-to-refresh, send mail). Defined as an
 * interface so Inbox/Compose ViewModels depend on a stable contract rather than the concrete
 * IMAP/SMTP-backed implementation below.
 */
interface MailSyncGateway {
    /** Triggers a fetch of new messages for [accountId] (or all active accounts if null,
     * synced concurrently). Suspends until the fetch completes; fails if any account failed. */
    suspend fun refresh(accountId: String? = null): Result<Unit>

    /** Fire-and-forget [refresh] on the application scope — for callers about to navigate
     * away (a just-added account's first sync), whose own scope would cancel it mid-flight. */
    fun refreshInBackground(accountId: String)

    /** "Load more" older mail for one folder, triggered when the user scrolls to the bottom
     * of the Inbox list — see [SyncRepository.loadOlderMessages]. Succeeds with the count of
     * older messages the server returned (0 = this folder has nothing older left, stop
     * paging); fails when the server couldn't be reached, in which case paging may be retried. */
    suspend fun loadOlderMessages(accountId: String, folderId: String): Result<Int>

    /** Verifies the account's SMTP settings without sending anything (Add-Account test).
     * For OAuth accounts [password] is ignored and the current token used. */
    suspend fun testSmtpConnection(account: AccountEntity, password: String): Result<Unit>

    /** Sends a composed message. Attachment URIs are content:// Uris from the picker; the
     * implementation is responsible for reading/streaming their bytes into the MIME body. */
    suspend fun sendMessage(
        accountId: String,
        to: List<String>,
        cc: List<String>,
        bcc: List<String>,
        subject: String,
        bodyPlain: String,
        attachments: List<OutgoingAttachmentRef>,
        inReplyToMessageId: String?,
    ): Result<Unit>

    /** Marks a message read/unread: the local Room write happens first and is the source of
     * truth for the UI, then the IMAP `\Seen` flag is mirrored best-effort so other
     * clients/webmail agree. A failed mirror (offline, server down) is never surfaced as
     * blocking — the change stays pending and is pushed by the next sync instead of being
     * reverted by it. The remote half no-ops for messages with no IMAP counterpart
     * (local-only drafts) or otherwise unresolvable to a server-side folder+UID. */
    suspend fun setRead(messageId: String, isRead: Boolean): Result<Unit>

    /** Star toggle — local write first, then a best-effort IMAP `\Flagged` mirror; same
     * contract as [setRead]. */
    suspend fun setStarred(messageId: String, isStarred: Boolean): Result<Unit>

    /** Best-effort IMAP-side permanent delete (`\Deleted` flag + expunge) mirroring a local
     * "permanently delete from Trash" action — same best-effort contract as
     * [setRead]'s remote half: must be called while the Room row still exists (before the local
     * delete) so [MessageEntity.originFolderId]/accountId/uid are still available to resolve
     * the message's real IMAP folder. */
    suspend fun deleteMessageRemote(messageId: String): Result<Unit>

    /** Batch counterpart of [deleteMessageRemote] — resolves every message in [messageIds] to
     * its real IMAP folder+UID, groups them by folder, and deletes each folder's group with a
     * single connection + one expunge (see [ImapClient.deleteMessagesPermanently]) instead of
     * one connect/delete/disconnect round-trip per message. Used by "Empty trash" so clearing
     * dozens of messages doesn't open dozens of IMAP connections one after another. Best-effort
     * per message, same as [deleteMessageRemote] — an unresolvable/already-gone message is
     * skipped rather than aborting the whole batch. */
    suspend fun deleteMessagesRemote(messageIds: List<String>): Result<Unit>

    /** Moves synced messages to another server folder and drops their cached rows; the next
     * sync brings them back under the new folder. Needs a connection. */
    suspend fun moveMessages(messageIds: List<String>, target: MoveTarget): Result<Unit>

    /** Downloads [attachmentId]'s bytes on demand (envelope sync never fetches attachment
     * bytes eagerly — see [ImapClient.fetchNewMessages]'s doc) and records the resulting
     * local file's `content://` URI in Room ([com.stative.mailbloom.data.local.dao.AttachmentDao.setLocalUri])
     * so subsequent opens/saves reuse the cached file instead of re-downloading. Returns the
     * `content://` URI string on success. */
    suspend fun downloadAttachment(attachmentId: String): Result<String>
}

/**
 * Real [MailSyncGateway] backed by [SyncRepository] (IMAP fetch/upsert) and [SmtpClient]
 * (send). Bound in [com.stative.mailbloom.di.RepositoryModule] in place of the placeholder
 * `NoOpMailSyncGateway` that existed before this protocol layer landed.
 */
@Singleton
class DefaultMailSyncGateway @Inject constructor(
    private val syncRepository: SyncRepository,
    private val smtpClient: SmtpClient,
    private val accountDao: AccountDao,
    private val credentials: AccountCredentials,
    private val imapClient: ImapClient,
    private val messageDao: MessageDao,
    private val folderDao: FolderDao,
    private val attachmentDao: AttachmentDao,
    private val contentResolver: android.content.ContentResolver,
    private val attachmentCache: AttachmentCache,
    private val newMailNotifier: NewMailNotifier,
    @dagger.hilt.android.qualifiers.ApplicationContext private val appContext: android.content.Context,
    @ApplicationScope private val appScope: CoroutineScope,
) : MailSyncGateway {

    override suspend fun refresh(accountId: String?): Result<Unit> {
        val ids = if (accountId != null) {
            listOf(accountId)
        } else {
            accountDao.getActiveAccounts().first().map { it.id }
        }
        // Accounts are independent servers — sync them side by side, and let one account's
        // failure neither cancel nor hide the others' results.
        val results = coroutineScope {
            ids.map { id -> async { runCatchingCancellable { syncRepository.syncAccount(id) } } }.awaitAll()
        }
        return results.firstOrNull { it.isFailure }?.map { } ?: Result.success(Unit)
    }

    override fun refreshInBackground(accountId: String) {
        appScope.launch { refresh(accountId) }
    }

    override suspend fun loadOlderMessages(accountId: String, folderId: String): Result<Int> =
        runCatchingCancellable { syncRepository.loadOlderMessages(accountId, folderId) }

    override suspend fun testSmtpConnection(account: AccountEntity, password: String): Result<Unit> =
        runCatchingCancellable {
            val secret = if (account.authKind == AuthKind.MICROSOFT_OAUTH) credentials.outgoing(account) else password
            smtpClient.testConnection(account, secret ?: error("Not signed in")).getOrThrow()
        }

    override suspend fun sendMessage(
        accountId: String,
        to: List<String>,
        cc: List<String>,
        bcc: List<String>,
        subject: String,
        bodyPlain: String,
        attachments: List<OutgoingAttachmentRef>,
        inReplyToMessageId: String?,
    ): Result<Unit> = runCatchingCancellable {
        val account = accountDao.getAccountOnce(accountId)
            ?: throw IllegalArgumentException("Unknown account $accountId")
        val password = credentials.outgoing(account)
            ?: throw IllegalStateException("No SMTP credentials for $accountId")

        val answered = inReplyToMessageId?.let { messageDao.getMessageOnce(it) }
        val message = OutgoingMessage(
            to = to,
            cc = cc,
            bcc = bcc,
            subject = subject,
            bodyPlain = bodyPlain,
            attachments = attachments.map { ref ->
                val uri = Uri.parse(ref.uri)
                OutgoingAttachment(
                    uri = uri,
                    // Real file name from the picker (Compose's queryDisplayName), not
                    // uri.lastPathSegment — for content:// Uris that's often an opaque id
                    // (e.g. "19493"/"document:19305") rather than the actual filename, which
                    // is what recipients used to see instead of a proper name + extension.
                    fileName = ref.displayName,
                    mimeType = contentResolver.getType(uri) ?: mimeTypeFor(ref.displayName),
                )
            },
            inReplyTo = answered?.messageIdHeader,
            references = answered?.referenceIds?.split(' ')?.filter { it.isNotBlank() }.orEmpty(),
        )
        val sentMimeMessage = smtpClient.send(account, password, message).getOrThrow()

        // On the application scope, not the caller's: Compose navigates away as soon as
        // the send succeeds, which cancels its viewModelScope — and with it a follow-up
        // that ran there, so the sent message often never reached the Sent list.
        appScope.launch {
            // Best-effort: append a copy to this account's IMAP Sent folder. Plain SMTP
            // delivery alone does NOT do this — some providers (Gmail, Microsoft) add it
            // server-side as part of accepting the send, but others (UNS, observed
            // directly: messages sent through this app's SMTP-only path never appeared in
            // Sent, while sending the same account through UNS's own webmail did) require
            // the client to append it itself. A failure here must never turn an
            // already-successful send into a reported failure — the recipient already
            // has the message either way.
            val host = account.smtpHost.lowercase()
            if (SELF_ARCHIVING_SMTP_HOSTS.none { host == it || host.endsWith(".$it") }) {
                runCatchingCancellable { appendToSent(account, sentMimeMessage) }
            }
            // Then pull the Sent copy into Room so it shows under the Sent chip right
            // away instead of whenever the next periodic sync happens to run.
            refresh(accountId)
        }
        Unit
    }

    private suspend fun appendToSent(account: AccountEntity, mimeMessage: javax.mail.internet.MimeMessage) =
        withContext(Dispatchers.IO) {
            val password = credentials.incoming(account) ?: return@withContext
            val cached = folderDao.getFolderOnceByType(account.id, FolderType.SENT)

            val store = imapClient.connect(account, password)
            try {
                val folderInfo = cached?.let { FolderInfo(it.remoteName, it.displayName, it.type) }
                    ?: imapClient.listFolders(store).firstOrNull { it.type == FolderType.SENT }
                    ?: FolderInfo(NEW_SENT_FOLDER, NEW_SENT_FOLDER, FolderType.SENT)
                imapClient.appendToSentFolder(store, folderInfo, mimeMessage)
            } finally {
                runCatching { store.close() }
            }
        }

    override suspend fun setRead(messageId: String, isRead: Boolean): Result<Unit> {
        // Marked pending BEFORE the local write so a sync pass racing with this call can
        // never see the new local value without also knowing not to overwrite it.
        syncRepository.markFlagsChangedLocally(messageId)
        messageDao.setRead(messageId, isRead)
        if (isRead) newMailNotifier.dismiss(listOf(messageId))
        return withRemoteMessage(messageId) { store, folderInfo, uid, uidValidity ->
            imapClient.setMessageSeen(store, folderInfo, uid, isRead, uidValidity)
        }.onSuccess { syncRepository.markFlagPushSucceeded(messageId) }
    }

    override suspend fun setStarred(messageId: String, isStarred: Boolean): Result<Unit> {
        syncRepository.markFlagsChangedLocally(messageId)
        messageDao.setStarred(messageId, isStarred)
        return withRemoteMessage(messageId) { store, folderInfo, uid, uidValidity ->
            imapClient.setMessageFlagged(store, folderInfo, uid, isStarred, uidValidity)
        }.onSuccess { syncRepository.markFlagPushSucceeded(messageId) }
    }

    override suspend fun deleteMessageRemote(messageId: String): Result<Unit> =
        withRemoteMessage(messageId) { store, folderInfo, uid, uidValidity ->
            imapClient.deleteMessagePermanently(store, folderInfo, uid, uidValidity)
        }

    override suspend fun deleteMessagesRemote(messageIds: List<String>): Result<Unit> =
        withContext(Dispatchers.IO) {
            var failure: Exception? = null
            val messages = messageIds.mapNotNull { messageDao.getMessageOnce(it) }
            // Group by (account, real IMAP folder) so each group needs only one connection
            // + one expunge, regardless of how many messages it contains.
            val groups = messages
                .filter { !(it.originFolderId ?: it.folderId).startsWith(LOCAL_FOLDER_ID_PREFIX) }
                .groupBy { it.accountId to (it.originFolderId ?: it.folderId) }

            groups.forEach { (accountAndFolder, groupMessages) ->
                val (accountId, folderId) = accountAndFolder
                try {
                    val account = accountDao.getAccountOnce(accountId) ?: return@forEach
                    val password = credentials.incoming(account) ?: return@forEach
                    val folder = folderDao.getFolderOnce(folderId) ?: return@forEach

                    syncRepository.withAccountLock(accountId) {
                        val store = imapClient.connect(account, password)
                        try {
                            val folderInfo = FolderInfo(folder.remoteName, folder.displayName, folder.type)
                            imapClient.deleteMessagesPermanently(
                                store, folderInfo, groupMessages.map { it.uid }, folder.uidValidity,
                            )
                        } finally {
                            runCatching { store.close() }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // One unreachable account must not keep the others' mail on the server.
                    failure = e
                }
            }
            failure?.let { Result.failure(it) } ?: Result.success(Unit)
        }

    override suspend fun moveMessages(messageIds: List<String>, target: MoveTarget): Result<Unit> =
        withContext(Dispatchers.IO) {
            var failure: Exception? = null
            val groups = messageIds.mapNotNull { messageDao.getMessageOnce(it) }
                .filterNot { it.folderId.startsWith(LOCAL_FOLDER_ID_PREFIX) }
                .groupBy { it.accountId to it.folderId }

            groups.forEach { (accountAndFolder, messages) ->
                val (accountId, folderId) = accountAndFolder
                try {
                    val account = accountDao.getAccountOnce(accountId) ?: return@forEach
                    val password = credentials.incoming(account) ?: error("Not signed in")
                    val source = folderDao.getFolderOnce(folderId) ?: return@forEach

                    syncRepository.withAccountLock(accountId) {
                        val store = imapClient.connect(account, password)
                        try {
                            val destination = when (target) {
                                MoveTarget.ARCHIVE ->
                                    folderDao.getFolderOnceByType(accountId, FolderType.ARCHIVE)?.toInfo()
                                        ?: imapClient.archiveFolder(store)
                                MoveTarget.INBOX ->
                                    folderDao.getFolderOnceByType(accountId, FolderType.INBOX)?.toInfo()
                                        ?: FolderInfo("INBOX", "INBOX", FolderType.INBOX)
                            }
                            imapClient.moveMessages(
                                store, source.toInfo(), destination, messages.map { it.uid }, source.uidValidity,
                            )
                        } finally {
                            runCatching { store.close() }
                        }
                        messages.forEach { messageDao.deleteById(it.id) }
                        newMailNotifier.dismiss(messages.map { it.id })
                        attachmentCache.deleteForMessages(messages.map { it.id })
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failure = e
                }
            }
            // Brings the moved mail back under its new folder.
            groups.keys.map { it.first }.distinct().forEach(::refreshInBackground)
            failure?.let { Result.failure(it) } ?: Result.success(Unit)
        }

    override suspend fun downloadAttachment(attachmentId: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatchingCancellable {
                val attachment = attachmentDao.getAttachmentOnce(attachmentId)
                    ?: throw IllegalArgumentException("Unknown attachment $attachmentId")
                // The cache directory can be purged by the system at any time.
                attachment.localUri?.takeIf(::isReadable)?.let { return@runCatchingCancellable it }

                val message = messageDao.getMessageOnce(attachment.messageId)
                    ?: throw IllegalStateException("Unknown message ${attachment.messageId}")
                // A message opened from local Trash still lives in its original mailbox on
                // the server — resolve that one, not the mailbox-less Trash pseudo-folder.
                val remoteFolderId = message.originFolderId ?: message.folderId
                val folder = folderDao.getFolderOnce(remoteFolderId)
                    ?.takeUnless { it.id.startsWith(LOCAL_FOLDER_ID_PREFIX) }
                    ?: throw IllegalStateException("Unknown folder $remoteFolderId")
                val account = accountDao.getAccountOnce(message.accountId)
                    ?: throw IllegalStateException("Unknown account ${message.accountId}")
                val password = credentials.incoming(account)
                    ?: throw IllegalStateException("No IMAP credentials for ${message.accountId}")

                val file = attachmentCache.fileFor(message.id, attachment.partIndex, attachment.fileName)
                val store = imapClient.connect(account, password)
                try {
                    val folderInfo = FolderInfo(folder.remoteName, folder.displayName, folder.type)
                    imapClient.downloadAttachment(
                        store, folderInfo, message.uid, attachment.partIndex, file, folder.uidValidity,
                    )
                } finally {
                    runCatching { store.close() }
                }

                val contentUri = androidx.core.content.FileProvider.getUriForFile(
                    appContext,
                    "${appContext.packageName}.fileprovider",
                    file,
                ).toString()
                attachmentDao.setLocalUri(attachmentId, contentUri)
                contentUri
            }
        }

    private fun isReadable(uri: String): Boolean = runCatching {
        contentResolver.openFileDescriptor(Uri.parse(uri), "r")?.use { true } ?: false
    }.getOrDefault(false)

    /** Resolves [messageId] to its real IMAP folder + UID, connects, runs [block], and always
     * disconnects — shared by [setRead]/[setStarred]/[deleteMessageRemote] so all best-effort
     * mutations follow the exact same "no-op if unresolvable, never throw past this method"
     * contract. Prefers [MessageEntity.originFolderId] (set when a message is moved into the
     * local-only Trash pseudo-folder — see [MailRepository.moveToTrash]) over [MessageEntity.folderId]
     * so messages already in local Trash still resolve to their real server-side mailbox
     * instead of the non-existent "local-trash-*" one. */
    private suspend fun withRemoteMessage(
        messageId: String,
        block: (store: IMAPStore, folderInfo: FolderInfo, uid: Long, uidValidity: Long) -> Unit,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            val message = messageDao.getMessageOnce(messageId) ?: return@runCatchingCancellable
            val remoteFolderId = message.originFolderId ?: message.folderId
            // Never had (or no longer has) a real IMAP mailbox to mutate — e.g. a
            // local-only draft, or a Trash message whose origin somehow wasn't recorded.
            if (remoteFolderId.startsWith(LOCAL_FOLDER_ID_PREFIX)) return@runCatchingCancellable
            val folder = folderDao.getFolderOnce(remoteFolderId) ?: return@runCatchingCancellable
            val account = accountDao.getAccountOnce(message.accountId) ?: return@runCatchingCancellable
            val password = credentials.incoming(account) ?: return@runCatchingCancellable

            // Under the account's sync lock so this mutation never interleaves with a sync
            // pass reading (and reconciling against) the same mailbox.
            syncRepository.withAccountLock(message.accountId) {
                val store = imapClient.connect(account, password)
                try {
                    val folderInfo = FolderInfo(folder.remoteName, folder.displayName, folder.type)
                    block(store, folderInfo, message.uid, folder.uidValidity)
                } finally {
                    runCatching { store.close() }
                }
            }
        }
    }
}

/** For files the app copied itself, which carry no type of their own. */
private fun mimeTypeFor(fileName: String): String =
    MimeTypeMap.getSingleton().getMimeTypeFromExtension(fileName.substringAfterLast('.', "").lowercase())
        ?: "application/octet-stream"

private fun FolderEntity.toInfo() = FolderInfo(remoteName, displayName, type)

/** `runCatching` that lets coroutine cancellation through instead of reporting it as a
 * failed [Result]. */
private suspend fun <T> runCatchingCancellable(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: kotlinx.coroutines.CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}
