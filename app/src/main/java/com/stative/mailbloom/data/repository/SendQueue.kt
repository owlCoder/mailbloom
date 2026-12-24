package com.stative.mailbloom.data.repository

import com.stative.mailbloom.data.local.entity.MessageEntity
import com.stative.mailbloom.di.ApplicationScope
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** A composed message on its way out; the arguments of [MailSyncGateway.sendMessage]. */
data class QueuedMessage(
    val accountId: String,
    val to: List<String>,
    val cc: List<String> = emptyList(),
    val bcc: List<String> = emptyList(),
    val subject: String = "",
    val bodyPlain: String = "",
    val attachments: List<OutgoingAttachmentRef> = emptyList(),
    val inReplyToMessageId: String? = null,
    /** The draft backing this message. Set it when sending a re-opened draft; otherwise the
     * queue assigns one. */
    val draftId: String? = null,
)

/** A message still inside its cancel window. */
data class PendingSend(val message: QueuedMessage, val sendAtMillis: Long)

/** A message that could not be sent. It is still in Drafts under [QueuedMessage.draftId]. */
data class SendFailure(val message: QueuedMessage, val error: Throwable)

internal interface Outbox {
    suspend fun keep(message: QueuedMessage)
    suspend fun discard(draftId: String)
}

/**
 * "Undo send": holds each message for a short window before handing it to SMTP, on the
 * application scope so it survives the compose screen. The message is stored as a local draft
 * first and removed only once it was sent, so neither a failed send nor a killed process
 * loses it.
 */
@Singleton
class SendQueue internal constructor(
    private val outbox: Outbox,
    private val send: suspend (QueuedMessage) -> Result<Unit>,
    private val scope: CoroutineScope,
) {

    @Inject
    constructor(
        repository: MailRepository,
        gateway: MailSyncGateway,
        @ApplicationScope scope: CoroutineScope,
    ) : this(
        outbox = DraftOutbox(repository),
        send = { message ->
            gateway.sendMessage(
                accountId = message.accountId,
                to = message.to,
                cc = message.cc,
                bcc = message.bcc,
                subject = message.subject,
                bodyPlain = message.bodyPlain,
                attachments = message.attachments,
                inReplyToMessageId = message.inReplyToMessageId,
            )
        },
        scope = scope,
    )

    private class Waiting(val entry: PendingSend, val stored: Deferred<Unit>) {
        var timer: Job? = null
    }

    private val lock = Any()
    private var waiting: Waiting? = null

    private val _pending = MutableStateFlow<PendingSend?>(null)
    val pending: StateFlow<PendingSend?> = _pending.asStateFlow()

    private val _failure = MutableStateFlow<SendFailure?>(null)
    /** The latest failed send, until [dismissFailure]. */
    val failure: StateFlow<SendFailure?> = _failure.asStateFlow()

    /** Sends [message] after [delayMillis] (0 = right away). A message still waiting from an
     * earlier call is sent immediately — only the newest one can be undone. */
    fun enqueue(message: QueuedMessage, delayMillis: Long = DEFAULT_DELAY_MILLIS) {
        val queued = message.copy(draftId = message.draftId ?: UUID.randomUUID().toString())
        // A draft that can't be written (account just removed) doesn't block the send.
        val stored = scope.async {
            try {
                outbox.keep(queued)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Unit
            }
        }
        synchronized(lock) {
            take()?.let { dispatch(it.entry.message, it.stored) }
            if (delayMillis <= 0) {
                dispatch(queued, stored)
                return
            }
            val next = Waiting(PendingSend(queued, System.currentTimeMillis() + delayMillis), stored)
            waiting = next
            _pending.value = next.entry
            next.timer = scope.launch {
                delay(delayMillis)
                synchronized(lock) {
                    if (waiting === next) {
                        waiting = null
                        _pending.value = null
                        dispatch(queued, stored)
                    }
                }
            }
        }
    }

    /** Takes back the waiting message, or null if it's already being sent. Its draft stays:
     * reopen it in Compose under [QueuedMessage.draftId], or discard it. */
    fun cancel(): QueuedMessage? = synchronized(lock) { take()?.entry?.message }

    fun dismissFailure() {
        _failure.value = null
    }

    private fun take(): Waiting? = waiting?.also {
        it.timer?.cancel()
        waiting = null
        _pending.value = null
    }

    private fun dispatch(message: QueuedMessage, stored: Deferred<Unit>) {
        scope.launch {
            stored.await()
            val result = try {
                send(message)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            result.fold(
                onSuccess = {
                    // The mail is out; a draft that won't delete must not crash the app.
                    try {
                        message.draftId?.let { outbox.discard(it) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Unit
                    }
                },
                onFailure = { _failure.value = SendFailure(message, it) },
            )
        }
    }

    companion object {
        const val DEFAULT_DELAY_MILLIS = 5_000L
    }
}

private class DraftOutbox(private val repository: MailRepository) : Outbox {

    override suspend fun keep(message: QueuedMessage) {
        val account = repository.getAccountOnce(message.accountId) ?: return
        repository.saveDraft(
            MessageEntity(
                id = checkNotNull(message.draftId),
                accountId = account.id,
                folderId = "", // assigned by saveDraft
                uid = 0,
                messageIdHeader = "",
                subject = message.subject,
                fromAddress = account.emailAddress,
                fromName = account.displayName,
                toAddresses = message.to.joinToString(","),
                sentAt = System.currentTimeMillis(),
                snippet = message.bodyPlain.take(140),
                bodyPlain = message.bodyPlain,
                bodyHtml = "",
                isRead = true,
                isStarred = false,
                hasAttachments = message.attachments.isNotEmpty(),
                categoryId = null,
                isSynced = false,
                ccAddresses = message.cc.joinToString(","),
                bccAddresses = message.bcc.joinToString(","),
            ),
            message.attachments,
        )
    }

    override suspend fun discard(draftId: String) = repository.discardDraft(draftId)
}
