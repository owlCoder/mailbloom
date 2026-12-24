package com.stative.mailbloom.security

import com.stative.mailbloom.core.model.QuietHours
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockAndQuietTest {

    @Test
    fun `stays open for a short trip away and closes after a long one`() {
        val gate = LockGate()
        assertFalse(gate.unlocked.value)
        gate.unlock()

        gate.leave(now = 1_000)
        gate.comeBack(now = 1_000 + LOCK_GRACE_MILLIS)
        assertTrue(gate.unlocked.value)

        gate.leave(now = 100_000)
        gate.comeBack(now = 100_001 + LOCK_GRACE_MILLIS)
        assertFalse(gate.unlocked.value)
    }

    @Test
    fun `quiet hours run over midnight`() {
        val night = QuietHours(enabled = true, startMinute = 22 * 60, endMinute = 7 * 60)
        assertTrue(night.covers(22 * 60))
        assertTrue(night.covers(0))
        assertFalse(night.covers(7 * 60))
        assertFalse(night.covers(12 * 60))
        assertFalse(night.copy(enabled = false).covers(23 * 60))

        val noon = QuietHours(enabled = true, startMinute = 12 * 60, endMinute = 13 * 60)
        assertTrue(noon.covers(12 * 60 + 30))
        assertFalse(noon.covers(13 * 60))
    }
}
