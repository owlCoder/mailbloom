package com.stative.mailbloom.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Canonical role of a mail folder, independent of its provider-specific remote name. */
enum class FolderType {
    INBOX,
    SENT,
    DRAFTS,
    TRASH,
    /** Spam/Junk mailbox — provisioned so it's recognized, but never synced or shown. */
    JUNK,
    CUSTOM,
    ARCHIVE,
}

/** A folder/mailbox synced from an [AccountEntity]'s IMAP server. */
@Entity(
    tableName = "folders",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("accountId")],
)
data class FolderEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    /** Provider-specific mailbox name as seen over IMAP, e.g. "INBOX", "[Gmail]/Sent Mail". */
    val remoteName: String,
    val displayName: String,
    val type: FolderType,
    val unreadCount: Int,
    /** IMAP UIDVALIDITY the cached uids belong to; 0 until the folder's first sync. When the
     * server reports another value the uids mean different messages. */
    val uidValidity: Long = 0,
    /** Highest uid ever synced. Kept apart from the cached rows so that deleting the newest
     * message locally doesn't make the next sync fetch (and announce) it again. */
    val lastUid: Long = 0,
)
