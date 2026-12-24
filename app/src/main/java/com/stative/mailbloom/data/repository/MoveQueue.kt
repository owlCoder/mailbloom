package com.stative.mailbloom.data.repository

import com.stative.mailbloom.di.ApplicationScope
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A move still inside its cancel window. */
data class PendingMove(val messageIds: List<String>, val target: MoveTarget)

/**
 * "Archived · Undo": messages leave the lists at once, the server is told only after a short
 * window, on the application scope so it survives the screen. A move that fails puts them
 * back where they were.
 */
@Singleton
class MoveQueue internal constructor(
    private val move: suspend (List<String>, MoveTarget) -> Result<Unit>,
    private val scope: CoroutineScope,
) {

    @Inject
    constructor(gateway: MailSyncGateway, @ApplicationScope scope: CoroutineScope) :
        this(move = gateway::moveMessages, scope = scope)

    private val lock = Any()
    private var timer: Job? = null

    private val _pending = MutableStateFlow<PendingMove?>(null)
    val pending: StateFlow<PendingMove?> = _pending.asStateFlow()

    private val _hidden = MutableStateFlow<Set<String>>(emptySet())
    /** Messages on their way somewhere else; lists leave them out. */
    val hidden: StateFlow<Set<String>> = _hidden.asStateFlow()

    private val _failed = MutableStateFlow(false)
    val failed: StateFlow<Boolean> = _failed.asStateFlow()

    /** A move still waiting from an earlier call runs right away: only the newest can be undone. */
    fun enqueue(messageIds: List<String>, target: MoveTarget) {
        if (messageIds.isEmpty()) return
        val next = PendingMove(messageIds, target)
        synchronized(lock) {
            take()?.let(::run)
            _hidden.update { it + messageIds }
            _pending.value = next
            timer = scope.launch {
                delay(UNDO_MILLIS)
                synchronized(lock) {
                    if (_pending.value === next) {
                        _pending.value = null
                        run(next)
                    }
                }
            }
        }
    }

    fun undo() {
        synchronized(lock) {
            take()?.let { move -> _hidden.update { it - move.messageIds.toSet() } }
        }
    }

    fun dismissFailure() {
        _failed.value = false
    }

    private fun take(): PendingMove? = _pending.value?.also {
        timer?.cancel()
        _pending.value = null
    }

    private fun run(pending: PendingMove) {
        scope.launch {
            val result = try {
                move(pending.messageIds, pending.target)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            _hidden.update { it - pending.messageIds.toSet() }
            if (result.isFailure) _failed.value = true
        }
    }

    companion object {
        const val UNDO_MILLIS = 4_000L
    }
}
