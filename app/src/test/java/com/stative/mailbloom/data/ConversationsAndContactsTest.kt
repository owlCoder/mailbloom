package com.stative.mailbloom.data

import com.stative.mailbloom.core.model.LaterChoice
import com.stative.mailbloom.core.model.laterTime
import com.stative.mailbloom.data.repository.AddressRow
import com.stative.mailbloom.data.repository.Threadable
import com.stative.mailbloom.data.repository.completeRecipient
import com.stative.mailbloom.data.repository.contactsFrom
import com.stative.mailbloom.data.repository.conversations
import com.stative.mailbloom.data.repository.suggestContacts
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private class Mail(
    val name: String,
    override val messageIdHeader: String,
    override val referenceIds: String = "",
    override val accountId: String = "a",
) : Threadable

class ConversationsAndContactsTest {

    private fun names(vararg mail: Mail) = conversations(mail.toList()).map { group -> group.map { it.name } }

    @Test
    fun `replies join their conversation where the newest one stands`() {
        assertEquals(
            listOf(listOf("reply2", "start"), listOf("other")),
            names(
                Mail("reply2", "<3>", "<1> <2>"),
                Mail("other", "<9>"),
                Mail("start", "<1>"),
            ),
        )
    }

    @Test
    fun `two replies to a message that is not listed belong together`() {
        assertEquals(listOf(listOf("b", "c")), names(Mail("b", "<2>", "<1>"), Mail("c", "<3>", "<1>")))
    }

    @Test
    fun `accounts and missing ids are kept apart`() {
        assertEquals(
            listOf(listOf("x"), listOf("y"), listOf("p"), listOf("q")),
            names(Mail("x", "<1>"), Mail("y", "<1>", accountId = "b"), Mail("p", ""), Mail("q", "")),
        )
    }

    @Test
    fun `people written to come first and own address is left out`() {
        val contacts = contactsFrom(
            listOf(
                AddressRow("Marko Ilić", "marko@x.rs", "ana@x.rs", "", isOutgoing = false),
                AddressRow("Ana", "ana@x.rs", "mira@x.rs", "", isOutgoing = true),
            ),
            own = setOf("Ana@x.rs"),
        )
        assertEquals(listOf("mira@x.rs", "marko@x.rs"), contacts.map { it.address })

        assertEquals(listOf("marko@x.rs"), suggestContacts(contacts, "mira@x.rs, ili").map { it.address })
        assertEquals(emptyList<String>(), suggestContacts(contacts, "mira@x.rs, ").map { it.address })
        assertEquals("mira@x.rs, marko@x.rs, ", completeRecipient("mira@x.rs, mar", "marko@x.rs"))
        assertEquals("marko@x.rs, ", completeRecipient("mar", "marko@x.rs"))
    }

    @Test
    fun `later times`() {
        // Thursday 24 December 2026, 18:30.
        val now = ZonedDateTime.of(2026, 12, 24, 18, 30, 42, 0, ZoneId.of("Europe/Belgrade"))
        assertEquals("2026-12-24T19:30", laterTime(LaterChoice.IN_AN_HOUR, now)!!.toLocalDateTime().toString())
        assertEquals("2026-12-24T20:00", laterTime(LaterChoice.TONIGHT, now)!!.toLocalDateTime().toString())
        assertEquals("2026-12-25T08:00", laterTime(LaterChoice.TOMORROW, now)!!.toLocalDateTime().toString())
        assertEquals("2026-12-28T08:00", laterTime(LaterChoice.NEXT_MONDAY, now)!!.toLocalDateTime().toString())
        assertNull(laterTime(LaterChoice.TONIGHT, now.withHour(19)))
        assertNull(laterTime(LaterChoice.NEXT_MONDAY, now.plusDays(3)))
    }
}
