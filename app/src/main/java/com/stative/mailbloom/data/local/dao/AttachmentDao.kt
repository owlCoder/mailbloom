package com.stative.mailbloom.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import com.stative.mailbloom.data.local.entity.AttachmentEntity

@Dao
interface AttachmentDao {

    @Query("SELECT * FROM attachments WHERE messageId = :messageId")
    fun getAttachmentsForMessage(messageId: String): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE id = :attachmentId")
    suspend fun getAttachmentOnce(attachmentId: String): AttachmentEntity?

    @Upsert
    suspend fun upsertAll(attachments: List<AttachmentEntity>)

    @Query("UPDATE attachments SET localUri = :localUri WHERE id = :attachmentId")
    suspend fun setLocalUri(attachmentId: String, localUri: String?)

    /** Messages of [accountId] that have attachments — their cached files go with the account. */
    @Query(
        """
        SELECT DISTINCT attachments.messageId FROM attachments
        INNER JOIN messages ON attachments.messageId = messages.id
        WHERE messages.accountId = :accountId
        """
    )
    suspend fun getMessageIdsForAccount(accountId: String): List<String>

    /** Forgets the downloaded copies of server mail; drafts keep the files they were given. */
    @Query("UPDATE attachments SET localUri = NULL WHERE messageId IN (SELECT id FROM messages WHERE isSynced = 1)")
    suspend fun forgetDownloads()

    /** Files still attached to drafts. */
    @Query(
        """
        SELECT attachments.localUri FROM attachments
        INNER JOIN messages ON attachments.messageId = messages.id
        WHERE messages.isSynced = 0 AND attachments.localUri IS NOT NULL
        """
    )
    suspend fun getDraftUris(): List<String>

    @Query("DELETE FROM attachments WHERE messageId = :messageId")
    suspend fun deleteAllForMessage(messageId: String)
}
