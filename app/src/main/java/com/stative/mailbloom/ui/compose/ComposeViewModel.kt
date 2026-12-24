package com.stative.mailbloom.ui.compose

import kotlinx.coroutines.CancellationException
import com.stative.mailbloom.data.repository.suggestContacts
import com.stative.mailbloom.data.repository.addresses
import com.stative.mailbloom.data.repository.LaterActions
import com.stative.mailbloom.data.repository.Contact
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stative.mailbloom.core.local.PrefsStore
import com.stative.mailbloom.data.local.entity.AccountEntity
import com.stative.mailbloom.data.local.entity.MessageEntity
import com.stative.mailbloom.data.repository.MailRepository
import com.stative.mailbloom.data.repository.OutgoingAttachmentRef
import com.stative.mailbloom.data.repository.QueuedMessage
import com.stative.mailbloom.data.repository.SendQueue
import com.stative.mailbloom.ui.i18n.Strings
import com.stative.mailbloom.ui.i18n.stringsFor
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class ComposeKind { NEW, REPLY, FORWARD }

data class ComposeAccount(val id: String, val email: String, val signature: String, val signatureOnReplies: Boolean)

/** Everything the user can change; comparing two tells whether there is something to keep. */
data class ComposeFields(
    val to: String = "",
    val cc: String = "",
    val bcc: String = "",
    val subject: String = "",
    val body: String = "",
    val attachments: List<OutgoingAttachmentRef> = emptyList(),
)

/** Deliberately loose: the server is the real validator, this only catches obvious slips. */
private val EMAIL_PATTERN = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

/**
 * Route arguments: `mode` is "new", "reply", "forward" or "draft"; `messageId` names the
 * source message for all but "new".
 */
@HiltViewModel
class ComposeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: MailRepository,
    private val prefsStore: PrefsStore,
    private val sendQueue: SendQueue,
    private val later: LaterActions,
) : ViewModel() {

    private val mode: String = savedStateHandle.get<String>("mode") ?: "new"
    private val sourceId: String? = savedStateHandle.get<String>("messageId")?.takeIf { it.isNotEmpty() }

    var kind by mutableStateOf(ComposeKind.NEW)
        private set
    var accounts by mutableStateOf(emptyList<ComposeAccount>())
        private set
    var accountId by mutableStateOf<String?>(null)
        private set
    var fields by mutableStateOf(ComposeFields())
        private set
    var showCopies by mutableStateOf(false)
        private set
    /** Recipient that failed validation, if the last send attempt found one. */
    var invalidRecipient by mutableStateOf<String?>(null)
        private set
    /** Scheduling did not work out, most likely over an attachment. */
    var scheduleFailed by mutableStateOf(false)
        private set

    /** When the message is to go out; `null` means as soon as it is sent. */
    var sendAt by mutableStateOf<Long?>(null)
        private set
    /** The time the open draft was already scheduled for. */
    private var armedAt by mutableStateOf<Long?>(null)
    private var contacts = emptyList<Contact>()

    private var initial = ComposeFields()
    private var draftId: String? = null
    private var inReplyTo: String? = null
    private var closed = false

    val account: ComposeAccount? by derivedStateOf { accounts.firstOrNull { it.id == accountId } }
    val hasChanges: Boolean by derivedStateOf { fields != initial || sendAt != armedAt }
    val canSend: Boolean by derivedStateOf { account != null && fields.to.isNotBlank() }

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        accounts = repository.observeAccounts().first().map { it.toCompose() }
        val source = sourceId?.let { repository.getMessageOnce(it) }
        val preferred = prefsStore.defaultAccountId.first()
        accountId = source?.accountId
            ?: accounts.firstOrNull { it.id == preferred }?.id
            ?: accounts.firstOrNull()?.id
        val strings = stringsFor(prefsStore.languagePref.first())
        contacts = repository.contacts(accounts.mapTo(HashSet()) { it.email })

        fields = when {
            source == null -> ComposeFields(body = signatureBlock(account, kind))
            mode == "reply" -> {
                kind = ComposeKind.REPLY
                inReplyTo = source.id
                ComposeFields(
                    // Mailing lists and ticket systems ask for replies elsewhere.
                    to = source.replyToAddresses.ifBlank { source.fromAddress },
                    subject = prefixed("Re:", source.subject),
                    body = signatureBlock(account, kind) + quoted(source, strings),
                )
            }
            mode == "forward" -> {
                kind = ComposeKind.FORWARD
                ComposeFields(
                    subject = prefixed("Fwd:", source.subject),
                    body = signatureBlock(account, kind) + quoted(source, strings),
                )
            }
            else -> {
                draftId = source.id
                sendAt = source.scheduledAt
                armedAt = source.scheduledAt
                if (source.scheduledAt != null) later.hold(source.id)
                ComposeFields(
                    to = source.toAddresses,
                    cc = source.ccAddresses,
                    bcc = source.bccAddresses,
                    subject = source.subject,
                    body = source.bodyPlain,
                    attachments = repository.observeAttachmentsForMessage(source.id).first()
                        .mapNotNull { row -> row.localUri?.let { OutgoingAttachmentRef(it, row.fileName) } },
                )
            }
        }
        showCopies = fields.cc.isNotEmpty() || fields.bcc.isNotEmpty()
        initial = fields
    }

    /** A new message or draft can move to another account; its untouched signature follows. */
    fun selectAccount(id: String) {
        val before = signatureBlock(account, kind)
        accountId = id
        val after = signatureBlock(account, kind)
        val body = fields.body
        val updated = when {
            before.isNotEmpty() && body.contains(before) -> body.replaceFirst(before, after)
            body.isBlank() -> after
            else -> body
        }
        val untouched = fields == initial
        fields = fields.copy(body = updated)
        if (untouched) initial = fields
    }

    fun setTo(value: String) {
        invalidRecipient = null
        fields = fields.copy(to = value)
    }

    fun setCc(value: String) {
        invalidRecipient = null
        fields = fields.copy(cc = value)
    }

    fun setBcc(value: String) {
        invalidRecipient = null
        fields = fields.copy(bcc = value)
    }

    /** People matching what is being typed into an address field. */
    fun suggestions(field: String): List<Contact> = suggestContacts(contacts, field)

    fun setSubject(value: String) {
        fields = fields.copy(subject = value)
    }

    fun setBody(value: String) {
        fields = fields.copy(body = value)
    }

    fun toggleCopies() {
        showCopies = !showCopies
    }

    fun addAttachments(added: List<OutgoingAttachmentRef>) {
        fields = fields.copy(attachments = (fields.attachments + added).distinctBy { it.uri })
    }

    fun removeAttachment(uri: String) {
        fields = fields.copy(attachments = fields.attachments.filterNot { it.uri == uri })
    }

    /** The draft as it stands, ready to be saved. */
    private fun draft(from: ComposeAccount, scheduledAt: Long? = null): MessageEntity {
        val current = fields
        return MessageEntity(
            id = draftId ?: UUID.randomUUID().toString(),
            accountId = from.id,
            folderId = "", // assigned by saveDraft
            uid = 0L,
            messageIdHeader = "",
            subject = current.subject,
            fromAddress = from.email,
            fromName = from.email,
            toAddresses = current.to,
            sentAt = System.currentTimeMillis(),
            snippet = current.body.trim().take(140),
            bodyPlain = current.body,
            bodyHtml = "",
            isRead = true,
            isStarred = false,
            hasAttachments = current.attachments.isNotEmpty(),
            categoryId = null,
            isSynced = false,
            ccAddresses = current.cc,
            bccAddresses = current.bcc,
            scheduledAt = scheduledAt,
        )
    }

    /** False, and a warning on screen, when a recipient is not an address. */
    private fun recipientsAreValid(): Boolean {
        val all = addresses(fields.to) + addresses(fields.cc) + addresses(fields.bcc)
        invalidRecipient = all.firstOrNull { !EMAIL_PATTERN.matches(it) }
        return invalidRecipient == null && addresses(fields.to).isNotEmpty()
    }

    fun chooseSendTime(at: Long?) {
        sendAt = at
    }

    /** Keeps the message on the phone to be sent at [at]. */
    private fun schedule(from: ComposeAccount, at: Long, onScheduled: () -> Unit) {
        closed = true
        viewModelScope.launch {
            try {
                later.schedule(draft(from), fields.attachments, at)
                onScheduled()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // An attachment that can no longer be read; the composer stays open.
                closed = false
                scheduleFailed = true
            }
        }
    }

    /** Hands the message to the send queue, which outlives this screen. */
    fun send(onQueued: () -> Unit) {
        val from = accountId ?: return
        val to = addresses(fields.to)
        val cc = addresses(fields.cc)
        val bcc = addresses(fields.bcc)
        if (closed || !recipientsAreValid()) return
        val at = sendAt
        if (at != null && at > System.currentTimeMillis()) {
            account?.let { schedule(it, at, onQueued) }
            return
        }
        closed = true

        val message = QueuedMessage(
            accountId = from,
            to = to,
            cc = cc,
            bcc = bcc,
            subject = fields.subject,
            bodyPlain = fields.body,
            attachments = fields.attachments,
            inReplyToMessageId = inReplyTo,
            draftId = draftId,
        )
        viewModelScope.launch {
            val delay = if (prefsStore.undoSend.first()) SendQueue.DEFAULT_DELAY_MILLIS else 0L
            sendQueue.enqueue(message, delay)
            onQueued()
        }
    }

    fun saveDraft(onDone: () -> Unit) {
        val from = account
        if (from == null || closed) return onDone()
        closed = true
        viewModelScope.launch {
            // Only Send puts a message on the schedule; saving keeps one that was there.
            val at = sendAt.takeIf { armedAt != null }
            val saved = repository.saveDraft(draft(from, at), fields.attachments)
            at?.let { later.release(saved.id, it) }
            onDone()
        }
    }

    /** Leaving without saving: a held schedule carries on with the draft as it was. */
    fun close(onDone: () -> Unit) {
        val id = draftId
        val at = armedAt
        if (id != null && at != null && !closed) later.release(id, at)
        onDone()
    }

    fun discard(onDone: () -> Unit) {
        val id = draftId
        if (id == null || closed) return onDone()
        closed = true
        viewModelScope.launch {
            repository.discardDraft(id)
            onDone()
        }
    }
}

private fun AccountEntity.toCompose() = ComposeAccount(id, emailAddress, signature, signatureOnReplies)

/** The signature as it sits in the body, with room to type above it. */
fun signatureBlock(account: ComposeAccount?, kind: ComposeKind): String {
    if (account == null || account.signature.isBlank()) return ""
    if (kind != ComposeKind.NEW && !account.signatureOnReplies) return ""
    return "\n\n${account.signature.trim()}"
}

private fun prefixed(prefix: String, subject: String): String =
    if (subject.startsWith(prefix, ignoreCase = true)) subject else "$prefix $subject"

/** The original with `> ` prefixes under an attribution line, as mail clients quote. */
private fun quoted(source: MessageEntity, strings: Strings): String {
    val attribution = strings.originalMessage(source.fromName.ifBlank { source.fromAddress })
    return "\n\n$attribution\n" + source.bodyPlain.trimEnd().lines().joinToString("\n") { "> $it" }
}
