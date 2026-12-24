package com.stative.mailbloom.mail

import java.io.InputStreamReader
import javax.mail.FolderClosedException
import javax.mail.Multipart
import javax.mail.Part
import javax.mail.StoreClosedException
import javax.mail.internet.ContentType
import javax.mail.internet.MimeBodyPart
import javax.mail.internet.MimePart
import javax.mail.internet.MimeUtility

/**
 * Recursive MIME body-part traversal shared by [ImapClient]'s message parsing (text +
 * attachment metadata) and attachment-download-by-index lookup. Both go through [collect] so
 * a `partIndex` always means the same part.
 */
internal object MimePartWalker {

    /** Text parts bigger than this are read only up to [MAX_TEXT_CHARS] instead of being
     * materialized whole. */
    private const val LARGE_TEXT_BYTES = 2 * 1024 * 1024
    private const val MAX_TEXT_CHARS = 600_000

    private class Parts {
        val plain = mutableListOf<Part>()
        val html = mutableListOf<Part>()
        val attachments = mutableListOf<Part>()
    }

    /** Extracts the first readable plain-text part, first HTML part, and attachment metadata
     * (no bytes) found while walking [part]'s MIME tree. */
    fun extractBody(part: Part): Triple<String?, String?, List<ParsedAttachment>> {
        val parts = collect(part)
        return Triple(
            parts.plain.firstNotNullOfOrNull(::textOf),
            parts.html.firstNotNullOfOrNull(::textOf),
            parts.attachments.mapIndexed { index, attachment -> toParsedAttachment(attachment, index) },
        )
    }

    /** The attachment [Part] that [extractBody] numbered [targetIndex]. */
    fun findAttachmentPart(part: Part, targetIndex: Int): Part? = collect(part).attachments.getOrNull(targetIndex)

    private fun collect(root: Part): Parts = Parts().also { walk(root, it) }

    private fun walk(part: Part, parts: Parts) {
        when {
            part.isMimeType("multipart/*") -> {
                val mp = part.content as Multipart
                for (i in 0 until mp.count) walk(mp.getBodyPart(i), parts)
            }
            part.isMimeType("text/plain") && isBodyText(part, parts.plain) -> parts.plain.add(part)
            part.isMimeType("text/html") && isBodyText(part, parts.html) -> parts.html.add(part)
            isAttachment(part) -> parts.attachments.add(part)
        }
    }

    /** A text part is the message body unless it's marked as an attachment, or it is a named
     * file next to a body already found. (`Content-Disposition: inline` is normal for bodies.) */
    private fun isBodyText(part: Part, found: List<Part>): Boolean =
        !Part.ATTACHMENT.equals(disposition(part), ignoreCase = true) && (found.isEmpty() || part.fileName == null)

    /** A part's decoded text, or null if it can't be decoded (unknown charset, broken
     * encoding). A dropped connection is NOT swallowed here — it must abort the whole message
     * parse, otherwise the message would be stored with an empty body and, since sync never
     * re-fetches a UID it already has, stay that way for good. */
    private fun textOf(part: Part): String? = try {
        if (part.size > LARGE_TEXT_BYTES) readHead(part) else part.content as? String
    } catch (e: FolderClosedException) {
        throw e
    } catch (e: StoreClosedException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private fun readHead(part: Part): String {
        val charset = runCatching { ContentType(part.contentType).getParameter("charset") }.getOrNull()
        val javaCharset = charset?.let(MimeUtility::javaCharset) ?: "UTF-8"
        InputStreamReader(part.inputStream, javaCharset).use { reader ->
            val buffer = CharArray(MAX_TEXT_CHARS)
            var length = 0
            while (length < buffer.size) {
                val read = reader.read(buffer, length, buffer.size - length)
                if (read < 0) break
                length += read
            }
            return String(buffer, 0, length)
        }
    }

    private fun toParsedAttachment(part: Part, index: Int) = ParsedAttachment(
        partIndex = index,
        fileName = decodeFileName(part.fileName) ?: "attachment",
        mimeType = part.contentType?.substringBefore(';')?.trim() ?: "application/octet-stream",
        sizeBytes = decodedSize(part),
        // getContentID comes with the IMAP body structure; getHeader would fetch headers.
        contentId = (part as? MimeBodyPart)?.contentID,
    )

    /** IMAP reports the transfer-encoded size; base64 is a third bigger than the file. */
    private fun decodedSize(part: Part): Long {
        val size = part.size.toLong().coerceAtLeast(0)
        val base64 = runCatching { (part as? MimePart)?.encoding }.getOrNull().equals("base64", ignoreCase = true)
        return if (base64) size * 57 / 78 else size
    }

    private fun disposition(part: Part): String? = runCatching { part.disposition }.getOrNull()

    private fun isAttachment(part: Part): Boolean {
        val disp = disposition(part)
        return Part.ATTACHMENT.equals(disp, ignoreCase = true) ||
            Part.INLINE.equals(disp, ignoreCase = true) ||
            part.fileName != null
    }

    private fun decodeFileName(raw: String?): String? =
        raw?.let { runCatching { MimeUtility.decodeText(it) }.getOrDefault(it) }
}
