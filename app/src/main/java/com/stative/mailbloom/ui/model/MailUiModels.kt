package com.stative.mailbloom.ui.model

import com.stative.mailbloom.data.local.dao.MessageListRow

/** What a message row renders; view models map Room projections to it. */
data class MessageListItemUi(
    val id: String,
    val fromName: String,
    val fromAddress: String,
    val subject: String,
    val snippet: String,
    val sentAt: Long,
    val isRead: Boolean,
    val isStarred: Boolean,
    val hasAttachments: Boolean,
    /** Comma-separated recipients, shown instead of the sender when [isOutgoing]. */
    val toAddresses: String = "",
    /** True in Sent and Drafts, where the sender is always the user. */
    val isOutgoing: Boolean = false,
    /** Every message of the conversation this row stands for, newest (this one) first. */
    val threadIds: List<String> = listOf(id),
    val unreadIds: List<String> = if (isRead) emptyList() else listOf(id),
    /** When a scheduled draft goes out, or a snoozed message comes back. */
    val due: Long? = null,
) {
    val threadSize: Int get() = threadIds.size
}

fun MessageListRow.toListItemUi(isOutgoing: Boolean = false) = MessageListItemUi(
    id = id,
    fromName = fromName,
    fromAddress = fromAddress,
    subject = subject,
    snippet = snippet,
    sentAt = sentAt,
    isRead = isRead,
    isStarred = isStarred,
    hasAttachments = hasAttachments,
    toAddresses = toAddresses,
    isOutgoing = isOutgoing,
    due = scheduledAt ?: snoozedUntil,
)

/** One row for a whole conversation: its newest message, marked as its members are. */
fun List<MessageListRow>.toConversationUi(isOutgoing: Boolean = false): MessageListItemUi {
    val newest = first().toListItemUi(isOutgoing)
    if (size == 1) return newest
    return newest.copy(
        threadIds = map { it.id },
        unreadIds = filterNot { it.isRead }.map { it.id },
        isRead = all { it.isRead },
        isStarred = any { it.isStarred },
        hasAttachments = any { it.hasAttachments },
    )
}
