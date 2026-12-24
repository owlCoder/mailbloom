package com.stative.mailbloom.data.repository

import android.content.ContentResolver
import android.net.Uri
import com.stative.mailbloom.data.local.dao.AccountDao
import com.stative.mailbloom.data.local.dao.AttachmentDao
import com.stative.mailbloom.data.local.dao.MessageDao
import com.stative.mailbloom.data.local.entity.MessageEntity
import com.stative.mailbloom.mail.AttachmentCache
import com.stative.mailbloom.mail.MailError
import com.stative.mailbloom.sync.LaterKind
import com.stative.mailbloom.sync.LaterScheduler
import com.stative.mailbloom.sync.NewMailNotifier
import java.io.FileNotFoundException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** "Scheduled for …" or "You will be reminded …", shown once after the choice. */
class LaterNotice(val kind: LaterKind, val atMillis: Long)

/** An alarm may arrive a little before its time; that still counts as due. */
private const val EARLY_MILLIS = 60_000L

/**
 * Everything that waits for a time: scheduled messages (drafts with `scheduledAt`) and
 * reminders (messages with `snoozedUntil`). Both live only on this phone.
 */
@Singleton
class LaterActions @Inject constructor(
    private val messageDao: MessageDao,
    private val accountDao: AccountDao,
    private val attachmentDao: AttachmentDao,
    private val attachmentCache: AttachmentCache,
    private val repository: MailRepository,
    private val gateway: MailSyncGateway,
    private val scheduler: LaterScheduler,
    private val notifier: NewMailNotifier,
    private val contentResolver: ContentResolver,
) {

    private val _notice = MutableStateFlow<LaterNotice?>(null)
    val notice: StateFlow<LaterNotice?> = _notice.asStateFlow()

    fun dismissNotice() {
        _notice.value = null
    }

    /** Takes messages out of the lists until [until]. */
    suspend fun snooze(messageIds: List<String>, until: Long) {
        messageIds.forEach {
            messageDao.setSnoozed(it, until)
            scheduler.arm(LaterKind.REMIND, it, until)
        }
        _notice.value = LaterNotice(LaterKind.REMIND, until)
    }

    suspend fun unsnooze(messageIds: List<String>) {
        messageIds.forEach {
            scheduler.disarm(LaterKind.REMIND, it)
            messageDao.setSnoozed(it, null)
        }
    }

    /** Saves [draft] with its own copy of the attachments and sends it at [at]. */
    suspend fun schedule(draft: MessageEntity, attachments: List<OutgoingAttachmentRef>, at: Long) {
        val kept = withContext(Dispatchers.IO) {
            attachmentCache.keepForLater(draft.id, attachments) { uri ->
                contentResolver.openInputStream(Uri.parse(uri)) ?: throw FileNotFoundException(uri)
            }
        }
        repository.saveDraft(draft.copy(scheduledAt = at), kept)
        scheduler.arm(LaterKind.SEND, draft.id, at)
        _notice.value = LaterNotice(LaterKind.SEND, at)
    }

    /** While a scheduled draft is open in the composer it must not go out underneath it. */
    fun hold(draftId: String) = scheduler.disarm(LaterKind.SEND, draftId)

    fun release(draftId: String, at: Long) = scheduler.arm(LaterKind.SEND, draftId, at)

    /** Arms every alarm again: after a reboot, an update, or the app having been stopped. */
    suspend fun rearm() {
        messageDao.getWaiting().forEach { row ->
            row.scheduledAt?.let { scheduler.arm(LaterKind.SEND, row.id, it) }
            row.snoozedUntil?.let { scheduler.arm(LaterKind.REMIND, row.id, it) }
        }
    }

    /** Brings a snoozed message back, unread, and says so. */
    suspend fun remind(messageId: String) {
        val message = messageDao.getMessageOnce(messageId) ?: return
        val due = message.snoozedUntil ?: return
        if (due > System.currentTimeMillis() + EARLY_MILLIS) return
        messageDao.setSnoozed(messageId, null)
        gateway.setRead(messageId, false)
        val account = accountDao.getAccountOnce(message.accountId) ?: return
        notifier.notifyReminder(account.displayName, message)
    }

    /**
     * Sends the scheduled draft [draftId] if it still is one and is due. False asks for another
     * attempt later; after a refusal that retrying cannot fix, or on [lastAttempt], the message
     * stays in Drafts, unscheduled, and the user is told.
     */
    suspend fun sendDue(draftId: String, lastAttempt: Boolean): Boolean {
        val draft = messageDao.getMessageOnce(draftId) ?: return true
        val due = draft.scheduledAt ?: return true
        if (draft.isSynced || due > System.currentTimeMillis() + EARLY_MILLIS) return true

        val attachments = attachmentDao.getAttachmentsForMessage(draftId).first()
            .mapNotNull { row -> row.localUri?.let { OutgoingAttachmentRef(it, row.fileName) } }
        val result = gateway.sendMessage(
            accountId = draft.accountId,
            to = addresses(draft.toAddresses),
            cc = addresses(draft.ccAddresses),
            bcc = addresses(draft.bccAddresses),
            subject = draft.subject,
            bodyPlain = draft.bodyPlain,
            attachments = attachments,
            inReplyToMessageId = null,
        )
        if (result.isSuccess) {
            repository.discardDraft(draftId)
            return true
        }
        val error = result.exceptionOrNull()
        val hopeless = error is MailError.AuthenticationFailed || error is MailError.InvalidAddress
        if (!hopeless && !lastAttempt) return false
        messageDao.setScheduled(draftId, null)
        notifier.notifySendFailed(draft)
        return true
    }
}

/** The single addresses of a comma- or semicolon-separated field. */
fun addresses(raw: String): List<String> =
    raw.split(",", ";").map { it.trim() }.filter { it.isNotEmpty() }
