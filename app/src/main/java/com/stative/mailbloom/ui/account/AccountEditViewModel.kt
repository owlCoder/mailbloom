package com.stative.mailbloom.ui.account

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stative.mailbloom.auth.MicrosoftAuth
import com.stative.mailbloom.data.local.entity.AccountEntity
import com.stative.mailbloom.data.repository.AccountRepository
import com.stative.mailbloom.data.repository.MailSyncGateway
import com.stative.mailbloom.discovery.AuthKind
import com.stative.mailbloom.mail.MailError
import com.stative.mailbloom.security.CredentialStore
import com.stative.mailbloom.sync.SyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class AccountEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val accountRepository: AccountRepository,
    private val credentialStore: CredentialStore,
    private val microsoftAuth: MicrosoftAuth,
    private val syncGateway: MailSyncGateway,
    private val syncScheduler: SyncScheduler,
) : ViewModel() {

    private val accountId: String = checkNotNull(savedStateHandle["accountId"])

    var account by mutableStateOf<AccountEntity?>(null)
        private set
    var displayName by mutableStateOf("")
        private set
    var email by mutableStateOf("")
        private set
    /** Left empty to keep the stored password. */
    var password by mutableStateOf("")
        private set
    var form by mutableStateOf(ServerForm())
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<SetupError?>(null)
        private set

    val isMicrosoft: Boolean get() = account?.authKind == AuthKind.MICROSOFT_OAUTH
    val canSave: Boolean get() = email.isNotBlank() && displayName.isNotBlank() && (isMicrosoft || form.isComplete)

    init {
        viewModelScope.launch { accountRepository.getAccountOnce(accountId)?.let(::show) }
        viewModelScope.launch {
            OAuthRedirects.pending.filterNotNull().collect { OAuthRedirects.take()?.let { completeMicrosoft(it) } }
        }
    }

    private fun show(loaded: AccountEntity) {
        account = loaded
        displayName = loaded.displayName
        email = loaded.emailAddress
        form = ServerForm(
            imapHost = loaded.imapHost,
            imapPort = loaded.imapPort.toString(),
            imapSecurity = loaded.imapSecurity,
            smtpHost = loaded.smtpHost,
            smtpPort = loaded.smtpPort.toString(),
            smtpSecurity = loaded.smtpSecurity,
            username = loaded.username,
        )
    }

    fun changeDisplayName(value: String) {
        displayName = value
    }

    fun changeEmail(value: String) {
        email = value
        error = null
    }

    fun changePassword(value: String) {
        password = value
        error = null
    }

    fun changeForm(value: ServerForm) {
        form = value
        error = null
    }

    /** Re-tests the connection only when something that affects it has changed. */
    fun save(onSaved: () -> Unit) {
        val current = account ?: return
        if (busy || !canSave) return
        viewModelScope.launch {
            busy = true
            error = null
            val updated = if (isMicrosoft) {
                current.copy(displayName = displayName.trim())
            } else {
                current.copy(
                    displayName = displayName.trim(),
                    emailAddress = email.trim(),
                    imapHost = form.imapHost.trim(),
                    imapPort = checkNotNull(form.imapPort.toPortOrNull()),
                    imapSecurity = form.imapSecurity,
                    smtpHost = form.smtpHost.trim(),
                    smtpPort = checkNotNull(form.smtpPort.toPortOrNull()),
                    smtpSecurity = form.smtpSecurity,
                    username = form.username.trim(),
                )
            }
            val connectionChanged = !isMicrosoft && (
                password.isNotEmpty() ||
                    updated.copy(displayName = current.displayName, emailAddress = current.emailAddress) != current
                )
            if (connectionChanged) {
                saveAfterTest(updated, onSaved)
            } else {
                accountRepository.updateAccount(updated)
                onSaved()
            }
            busy = false
        }
    }

    private suspend fun saveAfterTest(updated: AccountEntity, onSaved: () -> Unit) {
        val imapSecret = password.ifEmpty { credentialStore.getImapPassword(accountId).orEmpty() }
        val smtpSecret = password.ifEmpty { credentialStore.getSmtpPassword(accountId).orEmpty() }
        val tested = accountRepository.testConnectionWithIdleProbe(updated, imapSecret)
        val failure = tested.exceptionOrNull()
            ?: syncGateway.testSmtpConnection(updated, smtpSecret).exceptionOrNull()
        if (failure != null) {
            error = describe(failure)
            return
        }
        val saved = updated.copy(supportsIdle = tested.getOrDefault(false))
        accountRepository.saveAccount(saved, imapSecret, smtpSecret)
        syncScheduler.scheduleFor(saved)
        syncGateway.refreshInBackground(saved.id)
        onSaved()
    }

    fun remove(onRemoved: (anyLeft: Boolean) -> Unit) {
        val current = account ?: return
        viewModelScope.launch {
            syncScheduler.cancelFor(current.id)
            accountRepository.deleteAccount(current)
            onRemoved(accountRepository.observeAccounts().first().isNotEmpty())
        }
    }

    fun microsoftSignInUrl(): String? =
        if (microsoftAuth.isConfigured) microsoftAuth.authorizationUrl(email) else null

    private suspend fun completeMicrosoft(redirect: String) {
        busy = true
        error = null
        microsoftAuth.completeSignIn(redirect).fold(
            onSuccess = { accountRepository.saveMicrosoftAccount(it, displayName) },
            onFailure = { Result.failure(it) },
        ).fold(
            onSuccess = {
                show(it)
                syncScheduler.scheduleFor(it)
                syncGateway.refreshInBackground(it.id)
            },
            onFailure = { error = if (it is MailError) describe(it) else SetupError.MicrosoftFailed },
        )
        busy = false
    }

    private fun describe(failure: Throwable): SetupError = when (failure) {
        is MailError.AuthenticationFailed -> SetupError.Rejected
        is MailError.ConnectionFailed -> SetupError.Unreachable
        else -> SetupError.Other(failure.message.orEmpty())
    }
}
