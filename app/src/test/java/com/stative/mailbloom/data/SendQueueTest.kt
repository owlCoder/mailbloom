package com.stative.mailbloom.data

import com.stative.mailbloom.data.repository.Outbox
import com.stative.mailbloom.data.repository.QueuedMessage
import com.stative.mailbloom.data.repository.SendQueue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SendQueueTest {

    private val drafts = mutableSetOf<String>()
    private val sent = mutableListOf<String>()
    private var sendResult = Result.success(Unit)

    private val outbox = object : Outbox {
        override suspend fun keep(message: QueuedMessage) {
            drafts += message.draftId!!
        }
        override suspend fun discard(draftId: String) {
            drafts -= draftId
        }
    }

    private fun TestScope.queue() = SendQueue(outbox, { sent += it.subject; sendResult }, this)

    private fun message(subject: String) = QueuedMessage(accountId = "a", to = listOf("b@c.rs"), subject = subject)

    @Test
    fun sendsAfterTheWindowAndDropsTheDraft() = runTest {
        val queue = queue()
        queue.enqueue(message("one"), 5_000)
        advanceTimeBy(4_000)
        assertTrue(sent.isEmpty())
        assertNotNull(queue.pending.value)
        assertEquals(1, drafts.size)

        advanceTimeBy(1_001)
        runCurrent()

        assertEquals(listOf("one"), sent)
        assertNull(queue.pending.value)
        assertTrue(drafts.isEmpty())
    }

    @Test
    fun cancelReturnsTheMessageAndSendsNothing() = runTest {
        val queue = queue()
        queue.enqueue(message("one"), 5_000)
        advanceTimeBy(1_000)

        val back = queue.cancel()
        advanceTimeBy(10_000)

        assertEquals("one", back?.subject)
        assertEquals(setOf(back?.draftId), drafts)
        assertTrue(sent.isEmpty())
        assertNull(queue.cancel())
    }

    @Test
    fun aSecondMessageFlushesTheFirst() = runTest {
        val queue = queue()
        queue.enqueue(message("one"), 5_000)
        queue.enqueue(message("two"), 5_000)
        runCurrent()

        assertEquals(listOf("one"), sent)
        assertEquals("two", queue.pending.value?.message?.subject)
        advanceTimeBy(6_000)
        assertEquals(listOf("one", "two"), sent)
    }

    @Test
    fun failedSendKeepsTheDraft() = runTest {
        sendResult = Result.failure(IllegalStateException("offline"))
        val queue = queue()

        queue.enqueue(message("one"), 0)
        runCurrent()

        assertEquals(queue.failure.value?.message?.draftId, drafts.single())
        queue.dismissFailure()
        assertNull(queue.failure.value)
    }
}
