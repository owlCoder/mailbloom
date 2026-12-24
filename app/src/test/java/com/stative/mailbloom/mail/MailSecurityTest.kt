package com.stative.mailbloom.mail

import com.stative.mailbloom.data.local.entity.AccountEntity
import com.stative.mailbloom.data.local.entity.ConnectionSecurity
import com.stative.mailbloom.data.local.entity.FolderType
import com.stative.mailbloom.discovery.AuthKind
import javax.mail.MessagingException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private fun account(
    security: ConnectionSecurity = ConnectionSecurity.SSL_TLS,
    host: String = "outlook.office365.com",
    authKind: AuthKind = AuthKind.PASSWORD,
) = AccountEntity(
    id = "a",
    displayName = "Ana",
    emailAddress = "ana@example.com",
    imapHost = host,
    imapPort = 993,
    imapSecurity = security,
    smtpHost = "smtp.office365.com",
    smtpPort = 465,
    smtpSecurity = security,
    username = "ana@example.com",
    syncIntervalMinutes = 15,
    supportsIdle = false,
    isActive = true,
    sortOrder = 0,
    createdAt = 0,
    authKind = authKind,
)

class MailSecurityTest {

    @Test
    fun serverIdentityIsAlwaysChecked() {
        assertEquals("true", MailSession.imapProperties(account())["mail.imaps.ssl.checkserveridentity"])
        val startTls = MailSession.imapProperties(account(ConnectionSecurity.STARTTLS))
        assertEquals("true", startTls["mail.imap.ssl.checkserveridentity"])
        assertEquals("true", startTls["mail.imap.starttls.required"])
    }

    @Test
    fun implicitTlsSmtpGetsItsOwnProperties() {
        val props = MailSession.smtpProperties(account())

        assertEquals("true", props["mail.smtps.ssl.checkserveridentity"])
        assertEquals("20000", props["mail.smtps.timeout"])
        assertNull(props["mail.smtp.timeout"])
    }

    @Test
    fun accessTokenOnlyGoesToMicrosoftOverTls() {
        val oauth = account(authKind = AuthKind.MICROSOFT_OAUTH)
        assertEquals("XOAUTH2", MailSession.imapProperties(oauth)["mail.imaps.auth.mechanisms"])
        assertThrows(MessagingException::class.java) {
            MailSession.imapProperties(oauth.copy(imapHost = "evil.example"))
        }
        assertThrows(MessagingException::class.java) {
            MailSession.imapProperties(oauth.copy(imapSecurity = ConnectionSecurity.NONE))
        }
    }

    @Test
    fun headersCannotBeInjected() {
        assertEquals("Hi Bcc: x@evil.example", sanitizeHeader("Hi\r\nBcc: x@evil.example"))
    }

    @Test
    fun attachmentNamesCannotEscapeOrDisguise() {
        assertFalse('/' in safeFileName("../../databases/mailbloom"))
        assertEquals("attachment", safeFileName(".."))
        assertFalse('\u202E' in safeFileName("photo\u202Egpj.exe"))
        val long = safeFileName("š".repeat(300) + ".pdf")
        assertTrue(long.toByteArray().size <= 180)
        assertTrue(long.endsWith(".pdf"))
    }

    @Test
    fun folderNamesAreMatchedExactly() {
        fun type(name: String, vararg attributes: String) = FolderClassifier.typeOf(name, name, attributes.toList())

        assertEquals(FolderType.CUSTOM, type("Presentations"))
        assertEquals(FolderType.CUSTOM, type("Entwicklung"))
        assertEquals(FolderType.SENT, type("Sent Items"))
        assertEquals(FolderType.SENT, type("Послате", "\\sent"))
        assertEquals(FolderType.INBOX, type("INBOX"))
        assertEquals(FolderType.ARCHIVE, type("Archive"))
        assertEquals(FolderType.ARCHIVE, type("Sačuvano", "\\archive"))
    }
}
