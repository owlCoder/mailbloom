package com.stative.mailbloom.mail

import java.util.Properties
import javax.mail.MessagingException
import com.stative.mailbloom.data.local.entity.AccountEntity
import com.stative.mailbloom.data.local.entity.ConnectionSecurity
import com.stative.mailbloom.discovery.AuthKind

/**
 * Builds [javax.mail.Session] instances for a given [AccountEntity], one for IMAP
 * (read/IDLE) and one for SMTP (send). Kept as a stateless object: sessions are cheap to
 * build and callers should not cache a shared mutable [Properties] instance across accounts.
 */
object MailSession {

    /** Connection/read timeouts short enough that a stalled UNS-style server fails fast
     * instead of tying up a thread (and, for the foreground IDLE service, blocking its
     * lifecycle scope) for minutes. */
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 20_000

    /** Read timeout for the long-lived IDLE connection only. The socket read timeout also
     * applies while blocked in IDLE, so the normal [READ_TIMEOUT_MS] would kill every IDLE
     * after 20s of server silence; this is long enough to actually wait for mail, yet still
     * bounded so a silently dropped connection (NAT timeout, network switch) is noticed and
     * re-established instead of idling forever on a dead socket. */
    private const val IDLE_READ_TIMEOUT_MS = 9 * 60_000

    /** Body parts are fetched in chunks of this size; the 16 KB default costs one IMAP
     * round-trip per 16 KB of message text. */
    private const val FETCH_SIZE_BYTES = 256 * 1024

    /** The only hosts an OAuth access token may be sent to — editing an account's server
     * must never hand the Microsoft token to someone else. */
    private val MICROSOFT_HOSTS = setOf("outlook.office365.com", "smtp.office365.com", "smtp-mail.outlook.com")

    /** JavaMail reads properties under the protocol name actually used, so both the session
     * properties and `getStore`/`getTransport` must go through these. */
    fun imapProtocol(account: AccountEntity): String =
        if (account.imapSecurity == ConnectionSecurity.SSL_TLS) "imaps" else "imap"

    fun smtpProtocol(account: AccountEntity): String =
        if (account.smtpSecurity == ConnectionSecurity.SSL_TLS) "smtps" else "smtp"

    fun imapSession(account: AccountEntity, forIdle: Boolean = false): javax.mail.Session =
        javax.mail.Session.getInstance(imapProperties(account, forIdle))

    fun smtpSession(account: AccountEntity): javax.mail.Session =
        javax.mail.Session.getInstance(smtpProperties(account))

    internal fun imapProperties(account: AccountEntity, forIdle: Boolean = false): Properties {
        val props = Properties()
        val protocol = imapProtocol(account)
        val prefix = "mail.$protocol"

        props["mail.store.protocol"] = protocol
        props["$prefix.host"] = account.imapHost
        props["$prefix.port"] = account.imapPort.toString()
        props["$prefix.connectiontimeout"] = CONNECT_TIMEOUT_MS.toString()
        props["$prefix.timeout"] = (if (forIdle) IDLE_READ_TIMEOUT_MS else READ_TIMEOUT_MS).toString()
        props["$prefix.writetimeout"] = READ_TIMEOUT_MS.toString()
        props["$prefix.fetchsize"] = FETCH_SIZE_BYTES.toString()
        // Fetch without flipping \Seen so background sync doesn't mark mail read before
        // the user has actually opened it in the UI.
        props["$prefix.peek"] = "true"

        props.applySecurity(prefix, account.imapSecurity)
        props.applyAuth(prefix, account, account.imapHost, account.imapSecurity)
        return props
    }

    internal fun smtpProperties(account: AccountEntity): Properties {
        val props = Properties()
        val prefix = "mail.${smtpProtocol(account)}"

        props["$prefix.host"] = account.smtpHost
        props["$prefix.port"] = account.smtpPort.toString()
        props["$prefix.auth"] = "true"
        props["$prefix.connectiontimeout"] = CONNECT_TIMEOUT_MS.toString()
        props["$prefix.timeout"] = READ_TIMEOUT_MS.toString()
        props["$prefix.writetimeout"] = READ_TIMEOUT_MS.toString()
        // Used to build Message-ID; the default is derived from the device's user/host name.
        props["mail.from"] = account.emailAddress

        props.applySecurity(prefix, account.smtpSecurity)
        props.applyAuth(prefix, account, account.smtpHost, account.smtpSecurity)
        return props
    }

    private fun Properties.applySecurity(prefix: String, security: ConnectionSecurity) {
        // JavaMail 1.6 accepts a valid certificate for ANY host name unless told otherwise.
        this["$prefix.ssl.checkserveridentity"] = "true"
        when (security) {
            ConnectionSecurity.SSL_TLS -> this["$prefix.ssl.enable"] = "true"
            ConnectionSecurity.STARTTLS -> {
                this["$prefix.starttls.enable"] = "true"
                this["$prefix.starttls.required"] = "true"
            }
            // Plaintext — only for local/dev servers entered by hand; discovery never
            // produces it.
            ConnectionSecurity.NONE -> Unit
        }
    }

    private fun Properties.applyAuth(
        prefix: String,
        account: AccountEntity,
        host: String,
        security: ConnectionSecurity,
    ) {
        if (account.authKind != AuthKind.MICROSOFT_OAUTH) return
        if (security == ConnectionSecurity.NONE || host.lowercase() !in MICROSOFT_HOSTS) {
            throw MessagingException("Microsoft sign-in can only be used with Microsoft's servers over TLS")
        }
        // The access token is passed to connect() in place of the password.
        this["$prefix.auth.mechanisms"] = "XOAUTH2"
    }
}
