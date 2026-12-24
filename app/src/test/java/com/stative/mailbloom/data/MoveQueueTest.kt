package com.stative.mailbloom.data

import com.stative.mailbloom.data.repository.MoveQueue
import com.stative.mailbloom.data.repository.MoveTarget
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MoveQueueTest {

    private val moved = mutableListOf<List<String>>()
    private var result = Result.success(Unit)

    private fun TestScope.queue() = MoveQueue({ ids, _ -> moved += ids; result }, this)

    @Test
    fun `moves only once the undo window is over`() = runTest {
        val queue = queue()
        queue.enqueue(listOf("a"), MoveTarget.ARCHIVE)
        advanceTimeBy(MoveQueue.UNDO_MILLIS - 1)
        assertTrue(moved.isEmpty())
        assertEquals(setOf("a"), queue.hidden.value)

        advanceTimeBy(2)
        runCurrent()
        assertEquals(listOf(listOf("a")), moved)
        assertTrue(queue.hidden.value.isEmpty())
    }

    @Test
    fun `undo leaves the server alone`() = runTest {
        val queue = queue()
        queue.enqueue(listOf("a"), MoveTarget.ARCHIVE)
        queue.undo()
        advanceTimeBy(MoveQueue.UNDO_MILLIS * 2)
        assertTrue(moved.isEmpty())
        assertTrue(queue.hidden.value.isEmpty())
    }

    @Test
    fun `a second move sends the first one at once`() = runTest {
        val queue = queue()
        queue.enqueue(listOf("a"), MoveTarget.ARCHIVE)
        queue.enqueue(listOf("b"), MoveTarget.ARCHIVE)
        runCurrent()
        assertEquals(listOf(listOf("a")), moved)
        assertEquals(setOf("b"), queue.hidden.value)
    }

    @Test
    fun `a failed move shows the messages again`() = runTest {
        result = Result.failure(IllegalStateException("offline"))
        val queue = queue()
        queue.enqueue(listOf("a"), MoveTarget.ARCHIVE)
        advanceTimeBy(MoveQueue.UNDO_MILLIS + 1)
        runCurrent()
        assertTrue(queue.hidden.value.isEmpty())
        assertTrue(queue.failed.value)
    }
}
