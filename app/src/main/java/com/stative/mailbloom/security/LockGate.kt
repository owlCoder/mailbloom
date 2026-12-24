package com.stative.mailbloom.security

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Long enough to pick an attachment or read a code elsewhere without unlocking again. */
const val LOCK_GRACE_MILLIS = 30_000L

/**
 * Whether the app lock is currently open. Starts closed with every process; closes again once
 * the app has been left for longer than [LOCK_GRACE_MILLIS]. Times are from a monotonic clock.
 */
@Singleton
class LockGate @Inject constructor() {

    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    private var leftAt: Long? = null

    fun unlock() {
        _unlocked.value = true
    }

    fun leave(now: Long) {
        leftAt = now
    }

    fun comeBack(now: Long) {
        val left = leftAt ?: return
        leftAt = null
        if (now - left > LOCK_GRACE_MILLIS) _unlocked.value = false
    }
}
