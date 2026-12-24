package com.stative.mailbloom.mail

import android.content.ContentResolver
import android.net.Uri
import java.io.FileNotFoundException
import java.io.InputStream
import java.io.OutputStream
import java.util.Date
import javax.activation.DataHandler
import javax.activation.DataSource
import javax.mail.AuthenticationFailedException
import javax.mail.MessagingException
import javax.mail.Multipart
import javax.mail.Session
import javax.mail.internet.AddressException
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeBodyPart
import javax.mail.internet.MimeMessage
import javax.mail.internet.MimeMultipart
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.stative.mailbloom.data.local.entity.AccountEntity

/** A local file/content attachment to include on an outgoing message, referenced by
 * content [uri] (e.g. from the system file/photo picker) rather than bytes already in
 * memory, so large attachments aren't held twice. */
data class OutgoingAttachment(
    val uri: Uri,
    val fileName: String,
    val mimeType: String,
)

data class OutgoingMessage(
    val to: List<String>,
    val cc: List<String> = emptyList(),
    val bcc: List<String> = emptyList(),
    val subject: String,
    val bodyPlain: String,
    val bodyHtml: String? = null,
    val attachments: List<OutgoingAttachment> = emptyList(),
    /** RFC 822 `Message-ID` of the message being replied to, so the reply threads under it
     * in the recipient's (and this account's) mail clients. Null for new mail/forwards. */
    val inReplyTo: String? = null,
    /** The answered message's own references, so the whole chain travels with the reply. */
    val references: List<String> = emptyList(),
)

/**
 * Wraps outgoing mail via `javax.mail.Transport`. Builds a `MimeMultipart` with a text
 * part (plain, optionally alternative HTML) plus one `MimeBodyPart` per attachment, streamed
 * from the caller's `ContentResolver` rather than read fully into a `ByteArray` first.
 */
@Singleton
class SmtpClient @Inject constructor(
    private val contentResolver: ContentResolver,
) {

    /** Sends [message] and returns the built [MimeMessage] on success — callers (see
     * [com.stative.mailbloom.data.repository.DefaultMailSyncGateway]) reuse it to append a copy
     * into the account's Sent folder afterwards, since plain SMTP delivery never does that
     * itself (see [com.stative.mailbloom.mail.ImapClient.appendToSentFolder]). [password] is
     * the access token for OAuth accounts. */
    suspend fun send(
        account: AccountEntity,
        password: String,
        message: OutgoingMessage,
    ): Result<MimeMessage> = withContext(Dispatchers.IO) {
        try {
            val session = MailSession.smtpSession(account)
            val mimeMessage = buildMimeMessage(session, account, message)
            val transport = session.getTransport(MailSession.smtpProtocol(account))
            try {
                transport.connect(account.smtpHost, account.smtpPort, account.username, password)
                transport.sendMessage(mimeMessage, mimeMessage.allRecipients)
            } finally {
                runCatching { transport.close() }
            }
            Result.success(mimeMessage)
        } catch (e: AuthenticationFailedException) {
            Result.failure(MailError.AuthenticationFailed(e))
        } catch (e: AddressException) {
            // A mistyped recipient is not a connection problem — report it as what it is.
            Result.failure(MailError.InvalidAddress(e.ref.orEmpty(), e))
        } catch (e: MailError) {
            Result.failure(e)
        } catch (e: MessagingException) {
            Result.failure(MailError.ConnectionFailed(e))
        } catch (e: Exception) {
            Result.failure(MailError.Unknown(e))
        }
    }

    /** Verifies SMTP host/port/security/credentials without sending anything — the outgoing
     * half of the Add-Account "test connection" step, so wrong SMTP settings surface there
     * instead of on the first attempt to send a message. */
    suspend fun testConnection(account: AccountEntity, password: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val transport = MailSession.smtpSession(account).getTransport(MailSession.smtpProtocol(account))
                try {
                    transport.connect(account.smtpHost, account.smtpPort, account.username, password)
                } finally {
                    runCatching { transport.close() }
                }
                Result.success(Unit)
            } catch (e: AuthenticationFailedException) {
                Result.failure(MailError.AuthenticationFailed(e))
            } catch (e: MessagingException) {
                Result.failure(MailError.ConnectionFailed(e))
            } catch (e: Exception) {
                Result.failure(MailError.Unknown(e))
            }
        }

    internal fun buildMimeMessage(
        session: Session,
        account: AccountEntity,
        message: OutgoingMessage,
    ): MimeMessage = MimeMessage(session).apply {
        setFrom(InternetAddress(account.emailAddress, sanitizeHeader(account.displayName), "utf-8"))
        setRecipients(javax.mail.Message.RecipientType.TO, message.to.toAddressArray())
        if (message.cc.isNotEmpty()) {
            setRecipients(javax.mail.Message.RecipientType.CC, message.cc.toAddressArray())
        }
        if (message.bcc.isNotEmpty()) {
            setRecipients(javax.mail.Message.RecipientType.BCC, message.bcc.toAddressArray())
        }
        setSubject(sanitizeHeader(message.subject), "utf-8")
        // Neither Transport.sendMessage nor saveChanges adds a Date header; without one the
        // copy appended to Sent has no sent date of its own.
        sentDate = Date()
        message.inReplyTo?.let(::sanitizeHeader)?.takeIf { it.isNotBlank() }?.let {
            setHeader("In-Reply-To", it)
            val chain = (message.references.map(::sanitizeHeader) + it).distinct()
            // Folded one id per line: header lines have a length limit.
            setHeader("References", chain.joinToString("\r\n "))
        }
        setContent(buildContent(message))
        saveChanges()
    }

    private fun buildContent(message: OutgoingMessage): Multipart {
        val root = MimeMultipart("mixed")
        root.addBodyPart(buildTextPart(message))
        message.attachments.forEach { root.addBodyPart(buildAttachmentPart(it)) }
        return root
    }

    /** `multipart/alternative` when an HTML body is supplied (plain first as the
     * lowest-fidelity fallback, per MIME convention), otherwise a single plain-text part. */
    private fun buildTextPart(message: OutgoingMessage): MimeBodyPart {
        val html = message.bodyHtml
        if (html == null) {
            return MimeBodyPart().apply { setText(message.bodyPlain, "utf-8") }
        }
        val alt = MimeMultipart("alternative")
        alt.addBodyPart(MimeBodyPart().apply { setText(message.bodyPlain, "utf-8") })
        alt.addBodyPart(MimeBodyPart().apply { setContent(html, "text/html; charset=utf-8") })
        return MimeBodyPart().apply { setContent(alt) }
    }

    private fun buildAttachmentPart(attachment: OutgoingAttachment): MimeBodyPart {
        // Fails now, not halfway through the SMTP DATA command.
        contentResolver.openInputStream(attachment.uri)?.close()
            ?: throw MailError.Unknown(IllegalStateException("Cannot open ${attachment.fileName}"))
        val part = MimeBodyPart()
        part.dataHandler = DataHandler(UriDataSource(attachment))
        part.fileName = sanitizeHeader(attachment.fileName)
        part.setDisposition(javax.mail.Part.ATTACHMENT)
        // Stated up front so JavaMail doesn't read the whole file just to pick an encoding.
        part.setHeader("Content-Transfer-Encoding", "base64")
        return part
    }

    private inner class UriDataSource(private val attachment: OutgoingAttachment) : DataSource {
        override fun getInputStream(): InputStream = contentResolver.openInputStream(attachment.uri)
            ?: throw FileNotFoundException(attachment.fileName)

        override fun getOutputStream(): OutputStream = throw UnsupportedOperationException("Read-only")
        override fun getContentType(): String = sanitizeHeader(attachment.mimeType)
        override fun getName(): String = attachment.fileName
    }

    /** Strict parsing: `InternetAddress(String)` alone accepts a bare local part like "ana"
     * and only the SMTP server rejects it later, with a far less clear error. Control
     * characters would reach the SMTP command stream. */
    private fun List<String>.toAddressArray(): Array<javax.mail.Address> =
        map { address ->
            if (address.any { it.isISOControl() }) throw AddressException("Illegal character in address", address)
            InternetAddress(address, true) as javax.mail.Address
        }.toTypedArray()
}
