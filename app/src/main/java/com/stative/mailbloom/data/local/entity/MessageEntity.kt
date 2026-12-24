package com.stative.mailbloom.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A cached email message, either synced from IMAP or composed offline and pending send. */
@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("accountId"),
        Index("folderId"),
        Index("categoryId"),
        Index("messageIdHeader"),
        // List queries filter by account and order by date; sync looks rows up by
        // (folder, uid) — including via originFolderId for messages in local Trash.
        Index("accountId", "sentAt"),
        Index("folderId", "uid"),
        Index("originFolderId"),
    ],
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val folderId: String,
    /** IMAP UID within [folderId], used for sync/dedup against the server. */
    val uid: Long,
    /** RFC 822 `Message-Id` header, used for threading and cross-folder search. */
    val messageIdHeader: String,
    val subject: String,
    val fromAddress: String,
    val fromName: String,
    /** Comma-separated list of recipient addresses. */
    val toAddresses: String,
    val sentAt: Long,
    val snippet: String,
    val bodyPlain: String,
    val bodyHtml: String,
    val isRead: Boolean,
    val isStarred: Boolean,
    val hasAttachments: Boolean,
    val categoryId: String?,
    /** False for offline-composed/pending-send messages not yet confirmed on the server. */
    val isSynced: Boolean,
    /** The [folderId] this message lived in on the IMAP server right before it was moved into
     * the local-only Trash pseudo-folder (see [com.stative.mailbloom.data.repository.MailRepository.moveToTrash]).
     * Null for messages that were never moved to local Trash (still in their real folder) or
     * that never had a remote folder to begin with (local-only drafts). [uid] is unaffected by
     * this move — the real IMAP mailbox is never touched, only this Room row's [folderId]
     * column changes — so `(accountId, originFolderId, uid)` is enough to resolve the original
     * server-side message for a remote flag/delete mutation after the local move. */
    val originFolderId: String? = null,
    /** Comma-separated `Cc` recipients. */
    val ccAddresses: String = "",
    /** Comma-separated `Bcc` recipients; only ever set on local drafts. */
    val bccAddresses: String = "",
    /** Comma-separated `Reply-To` addresses when they differ from the sender, else empty —
     * replies should go here instead of [fromAddress]. */
    val replyToAddresses: String = "",
    /** Space-separated `References`/`In-Reply-To` ids, what conversations are built from. */
    val referenceIds: String = "",
    /** Set on a draft that is to be sent at that time. */
    val scheduledAt: Long? = null,
    /** Set on a message the user wants to be reminded of; lists leave it out until then. */
    val snoozedUntil: Long? = null,
)
