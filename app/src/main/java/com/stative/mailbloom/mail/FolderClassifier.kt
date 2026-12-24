package com.stative.mailbloom.mail

import com.stative.mailbloom.data.local.entity.FolderType

/** Decides a mailbox's role. Prefers the server's RFC 6154 special-use attributes (they
 * survive localized or renamed mailboxes, e.g. Gmail's "[Gmail]/Послате") and falls back to
 * the usual names — matched exactly, since a substring turns "Presentations" into Sent. */
internal object FolderClassifier {

    private val SENT_NAMES = setOf(
        "sent", "sent items", "sent messages", "sent mail", "sent-mail", "sentitems", "poslato", "poslate",
        "poslata pošta", "poslane", "gesendet", "gesendete elemente", "gesendete objekte", "enviados",
        "elementos enviados", "envoyés", "éléments envoyés", "messages envoyés",
    )
    private val DRAFTS_NAMES = setOf(
        "drafts", "draft", "nedovršeno", "nedovršene", "radne verzije", "entwürfe", "borradores", "brouillons",
    )
    private val TRASH_NAMES = setOf(
        "trash", "bin", "deleted", "deleted items", "deleted messages", "otpad", "smeće", "papierkorb",
        "gelöschte elemente", "papelera", "corbeille",
    )
    private val JUNK_NAMES = setOf(
        "junk", "spam", "junk e-mail", "junk email", "bulk", "bulk mail", "neželjena pošta",
    )

    private val ARCHIVE_NAMES = setOf(
        "archive", "archives", "archived", "arhiva", "arhivirano", "archiv", "archivo", "archivos", "archief",
    )

    /** [attributes] must be lowercase. */
    fun typeOf(fullName: String, name: String, attributes: Collection<String>): FolderType {
        val lower = name.lowercase()
        return when {
            "\\sent" in attributes -> FolderType.SENT
            "\\drafts" in attributes -> FolderType.DRAFTS
            "\\trash" in attributes -> FolderType.TRASH
            "\\junk" in attributes -> FolderType.JUNK
            "\\archive" in attributes -> FolderType.ARCHIVE
            fullName.equals("inbox", ignoreCase = true) -> FolderType.INBOX
            lower in SENT_NAMES -> FolderType.SENT
            lower in DRAFTS_NAMES -> FolderType.DRAFTS
            lower in TRASH_NAMES -> FolderType.TRASH
            lower in JUNK_NAMES -> FolderType.JUNK
            lower in ARCHIVE_NAMES -> FolderType.ARCHIVE
            else -> FolderType.CUSTOM
        }
    }
}
