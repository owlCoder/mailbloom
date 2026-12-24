package com.stative.mailbloom.mail

import java.io.InputStream
import com.stative.mailbloom.data.repository.OutgoingAttachmentRef
import android.net.Uri
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/** Downloaded attachment files, under the FileProvider's `attachments/` cache path. */
@Singleton
class AttachmentCache @Inject constructor(@ApplicationContext private val context: Context) {

    /** One directory per message and part: IMAP UIDs repeat across folders and accounts, and
     * one message can carry several files with the same name. */
    fun fileFor(messageId: String, partIndex: Int, fileName: String): File {
        val dir = File(directoryFor(messageId), partIndex.toString()).apply { mkdirs() }
        return File(dir, safeFileName(fileName))
    }

    fun deleteForMessages(messageIds: List<String>) {
        messageIds.forEach { directoryFor(it).deleteRecursively() }
    }

    /**
     * Copies a draft's attachments into the app's own storage. A picked content Uri may stop
     * being readable once the process is gone, long before a scheduled message is due.
     * [open] reads a source Uri; files already kept are left where they are.
     */
    fun keepForLater(
        draftId: String,
        attachments: List<OutgoingAttachmentRef>,
        open: (String) -> InputStream,
    ): List<OutgoingAttachmentRef> {
        val folder = outbox(draftId)
        return attachments.mapIndexed { index, attachment ->
            val kept = File(File(folder, index.toString()), safeFileName(attachment.displayName))
            if (attachment.uri.startsWith(Uri.fromFile(folder).toString())) return@mapIndexed attachment
            kept.parentFile?.mkdirs()
            open(attachment.uri).use { input -> kept.outputStream().use { input.copyTo(it) } }
            attachment.copy(uri = Uri.fromFile(kept).toString())
        }
    }

    fun deleteOutbox(draftId: String) {
        outbox(draftId).deleteRecursively()
    }

    /** Not in the cache directory: the system may empty that at any time. */
    private fun outbox(draftId: String) = File(File(context.filesDir, "outbox"), safeFileName(draftId))

    fun sizeBytes(): Long = root().walkBottomUp().filter { it.isFile }.sumOf { it.length() }

    /** Drops every downloaded file, and the camera photos that no draft in [keep] still needs. */
    fun clearDownloads(keep: Set<String>) {
        root().listFiles().orEmpty().filterNot { it.name == CAMERA_DIR }.forEach { it.deleteRecursively() }
        File(root(), CAMERA_DIR).listFiles().orEmpty()
            .filterNot { photo -> keep.any { it.endsWith("/${photo.name}") } }
            .forEach { it.delete() }
    }

    private fun root() = File(context.cacheDir, "attachments")

    /** Message ids contain `:`/`/` from account ids and IMAP folder names, hence the hash. */
    private fun directoryFor(messageId: String): File {
        val key = MessageDigest.getInstance("SHA-256").digest(messageId.toByteArray())
            .take(12).joinToString("") { "%02x".format(it) }
        return File(root(), key)
    }

    private companion object {
        /** Where the composer puts the photos it takes (see AttachmentPickers). */
        const val CAMERA_DIR = "camera"
    }
}
