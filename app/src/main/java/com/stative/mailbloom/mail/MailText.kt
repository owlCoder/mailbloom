package com.stative.mailbloom.mail

/** Pure helpers for text that crosses a trust boundary: headers, file names. */

private val HEADER_BREAKS = Regex("[\\r\\n\\u0000\\u0085\\u2028\\u2029]+")

/** A value safe to put in a mail header: JavaMail keeps line breaks, which would let the
 * value (e.g. a subject quoted from a received message) add headers of its own. */
internal fun sanitizeHeader(value: String): String = value.replace(HEADER_BREAKS, " ")

private const val MAX_FILE_NAME_BYTES = 180
private const val MAX_EXTENSION_LENGTH = 16
private val UNSAFE_FILE_NAME_CHARS = Regex("[\\\\/:*?\"<>|\\p{Cc}\\p{Cf}]")

/** Attachment names come straight from the sender's MIME headers — strip anything that could
 * escape the target directory, isn't a legal file name or disguises the extension (bidi
 * overrides), and keep it within the file system's byte limit without losing the extension. */
internal fun safeFileName(raw: String): String {
    val clean = raw.replace(UNSAFE_FILE_NAME_CHARS, "_").trim('.', ' ').ifBlank { "attachment" }
    if (clean.toByteArray().size <= MAX_FILE_NAME_BYTES) return clean
    val dot = clean.lastIndexOf('.')
    val extension = if (dot > 0 && clean.length - dot <= MAX_EXTENSION_LENGTH) clean.substring(dot) else ""
    var stem = clean.dropLast(extension.length)
    while ((stem + extension).toByteArray().size > MAX_FILE_NAME_BYTES && stem.isNotEmpty()) {
        stem = stem.dropLast(if (stem.last().isLowSurrogate()) 2 else 1)
    }
    return stem + extension
}
