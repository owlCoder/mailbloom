package com.stative.mailbloom.data.local.dao

import kotlinx.coroutines.flow.Flow
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.stative.mailbloom.data.local.entity.FolderEntity
import com.stative.mailbloom.data.local.entity.FolderType

@Dao
interface FolderDao {

    @Query("SELECT * FROM folders WHERE accountId = :accountId")
    suspend fun getFoldersForAccountOnce(accountId: String): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :folderId")
    suspend fun getFolderOnce(folderId: String): FolderEntity?

    /** The account's real IMAP mailbox with role [type] — excludes the local-only
     * `local-*` pseudo-folders (Drafts/Trash), which share a [FolderType] with their
     * server-side counterparts but have no mailbox behind them. */
    @Query("SELECT * FROM folders WHERE accountId = :accountId AND type = :type AND id NOT LIKE 'local-%' LIMIT 1")
    suspend fun getFolderOnceByType(accountId: String, type: FolderType): FolderEntity?

    /** Every server folder, for the Mailboxes screen. */
    @Query("SELECT * FROM folders WHERE id NOT LIKE 'local-%'")
    fun observeServerFolders(): Flow<List<FolderEntity>>

    @Upsert
    suspend fun upsert(folder: FolderEntity)

    @Upsert
    suspend fun upsertAll(folders: List<FolderEntity>)

    @Query("UPDATE folders SET uidValidity = :uidValidity, lastUid = :lastUid WHERE id = :folderId")
    suspend fun setSyncCursor(folderId: String, uidValidity: Long, lastUid: Long)

    @Query("DELETE FROM folders WHERE id IN (:folderIds)")
    suspend fun deleteByIds(folderIds: List<String>)
}
