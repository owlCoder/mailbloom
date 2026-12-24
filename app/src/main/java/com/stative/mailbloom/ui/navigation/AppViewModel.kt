package com.stative.mailbloom.ui.navigation

import com.stative.mailbloom.data.repository.LaterNotice
import com.stative.mailbloom.data.repository.LaterActions
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.Flow
import com.stative.mailbloom.security.LockGate
import com.stative.mailbloom.data.repository.PendingMove
import com.stative.mailbloom.data.repository.MoveQueue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stative.mailbloom.core.local.PrefsStore
import com.stative.mailbloom.core.model.AppIcon
import com.stative.mailbloom.core.model.Appearance
import com.stative.mailbloom.data.repository.AccountRepository
import com.stative.mailbloom.data.repository.PendingSend
import com.stative.mailbloom.data.repository.SendFailure
import com.stative.mailbloom.data.repository.SendQueue
import com.stative.mailbloom.ui.i18n.AppLanguage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the whole window depends on: look, language, first run and the outgoing mail. */
@HiltViewModel
class AppViewModel @Inject constructor(
    private val prefsStore: PrefsStore,
    accountRepository: AccountRepository,
    private val sendQueue: SendQueue,
    private val moveQueue: MoveQueue,
    private val lockGate: LockGate,
    private val later: LaterActions,
) : ViewModel() {

    /** `null` until read from disk; the splash screen stays up until then. */
    val appearance: StateFlow<Appearance?> =
        prefsStore.appearance.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val language: StateFlow<AppLanguage?> =
        prefsStore.languagePref.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val appIcon: StateFlow<AppIcon?> =
        prefsStore.appIcon.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Whether an account existed at launch. Decides the start screen and never changes after. */
    val startsWithAccounts: StateFlow<Boolean?> = flow {
        emit(accountRepository.observeAccounts().first().isNotEmpty())
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val hasAccounts: StateFlow<Boolean> = accountRepository.observeAccounts()
        .map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** `null` until the preference is read, so nothing is drawn before it is known. */
    val locked: StateFlow<Boolean?> = combine(prefsStore.appLock, lockGate.unlocked) { enabled, unlocked ->
        enabled && !unlocked
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val lockEnabled: Flow<Boolean> = prefsStore.appLock

    val previewLines: StateFlow<Int?> =
        prefsStore.previewLines.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun unlock() = lockGate.unlock()

    val pendingSend: StateFlow<PendingSend?> = sendQueue.pending
    val sendFailure: StateFlow<SendFailure?> = sendQueue.failure

    val pendingMove: StateFlow<PendingMove?> = moveQueue.pending
    val moveFailed: StateFlow<Boolean> = moveQueue.failed

    val laterNotice: StateFlow<LaterNotice?> = later.notice

    fun dismissLaterNotice() = later.dismissNotice()

    val ready: Boolean
        get() = appearance.value != null && appIcon.value != null && language.value != null &&
            startsWithAccounts.value != null && locked.value != null && previewLines.value != null

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefsStore.setLanguagePref(language) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setNotificationsEnabledPref(enabled) }
    }

    /** Takes the waiting message back; returns the draft to reopen. */
    fun undoSend(): String? = sendQueue.cancel()?.draftId

    fun dismissSendFailure() = sendQueue.dismissFailure()

    fun undoMove() = moveQueue.undo()

    fun dismissMoveFailure() = moveQueue.dismissFailure()
}
