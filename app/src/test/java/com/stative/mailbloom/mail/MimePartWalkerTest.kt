package com.stative.mailbloom.mail

import java.util.Properties
import javax.mail.Session
import javax.mail.internet.MimeMessage
import org.junit.Assert.assertEquals
import org.junit.Test

class MimePartWalkerTest {

    private fun parse(vararg parts: String): MimeMessage {
        val body = parts.joinToString("") { "--b\r\n$it\r\n" } + "--b--\r\n"
        val raw = "MIME-Version: 1.0\r\nContent-Type: multipart/mixed; boundary=b\r\n\r\n$body"
        return MimeMessage(Session.getInstance(Properties()), raw.byteInputStream())
    }

    private val inlineBody = "Content-Type: text/plain\r\nContent-Disposition: inline\r\n\r\nHello"
    private val file = "Content-Type: application/pdf\r\nContent-Disposition: ATTACHMENT; filename=a.pdf\r\n\r\nPDF"
    private val textFile = "Content-Type: text/plain\r\nContent-Disposition: ATTACHMENT; filename=n.txt\r\n\r\nnotes"

    /** The index assigned while parsing must find the same part when downloading. */
    @Test
    fun inlineBodyDoesNotShiftAttachmentIndexes() {
        val message = parse(inlineBody, file, textFile)

        val attachments = MimePartWalker.extractBody(message).third

        assertEquals(listOf("a.pdf", "n.txt"), attachments.map { it.fileName })
        attachments.forEach {
            assertEquals(it.fileName, MimePartWalker.findAttachmentPart(message, it.partIndex)?.fileName)
        }
    }
}
