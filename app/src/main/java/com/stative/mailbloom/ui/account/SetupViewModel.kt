package com.stative.mailbloom.ui.account

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stative.mailbloom.auth.MicrosoftAuth
import com.stative.mailbloom.data.local.entity.AccountEntity
import com.stative.mailbloom.data.local.entity.ConnectionSecurity
import com.stative.mailbloom.data.repository.AccountRepository
import com.stative.mailbloom.data.repository.MailSyncGateway
import com.stative.mailbloom.discovery.AuthKind
import com.stative.mailbloom.discovery.DiscoveryProgress
import com.stative.mailbloom.discovery.DiscoveryStep
import com.stative.mailbloom.discovery.OvhRegion
import com.stative.mailbloom.discovery.ProviderCatalog
import com.stative.mailbloom.discovery.ProviderDiscovery
import com.stative.mailbloom.discovery.ProviderId
import com.stative.mailbloom.discovery.ProviderSettings
import com.stative.mailbloom.mail.MailError
import com.stative.mailbloom.sync.SyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class SetupStep { EMAIL, SEARCHING, PROVIDERS, SIGN_IN, ZIMBRA, MANUAL, DONE }

sealed interface SetupError {
    data object InvalidEmail : SetupError
    data object AlreadyAdded : SetupError
    data object Rejected : SetupError
    data object Unreachable : SetupError
    data object MicrosoftFailed : SetupError
    data class Other(val message: String) : SetupError
}

/** Server fields as typed on the manual and Zimbra pages. */
data class ServerForm(
    val imapHost: String = "",
    val imapPort: String = "993",
    val imapSecurity: ConnectionSecurity = ConnectionSecurity.SSL_TLS,
    val smtpHost: String = "",
    val smtpPort: String = "465",
    val smtpSecurity: ConnectionSecurity = ConnectionSecurity.SSL_TLS,
    val username: String = "",
) {
    val isComplete: Boolean
        get() = imapHost.isNotBlank() && smtpHost.isNotBlank() && username.isNotBlank() &&
            imapPort.toPortOrNull() != null && smtpPort.toPortOrNull() != null
}

internal fun String.toPortOrNull(): Int? = toIntOrNull()?.takeIf { it in 1..65535 }

private val EMAIL_PATTERN = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

/** The account setup wizard. Route argument `start`: "email", "providers" or "manual". */
@HiltViewModel
class SetupViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val discovery: ProviderDiscovery,
    private val microsoftAuth: MicrosoftAuth,
    private val accountRepository: AccountRepository,
    private val syncGateway: MailSyncGateway,
    private val syncScheduler: SyncScheduler,
) : ViewModel() {

    private val history = ArrayDeque<SetupStep>()

    var step by mutableStateOf(
        when (savedStateHandle.get<String>("start")) {
            "providers" -> SetupStep.PROVIDERS
            "manual" -> SetupStep.MANUAL
            else -> SetupStep.EMAIL
        },
    )
        private set
    var email by mutableStateOf("")
        private set
    var password by mutableStateOf("")
        private set
    var settings by mutableStateOf<ProviderSettings?>(null)
        private set
    var region by mutableStateOf(OvhRegion.EUROPE)
        private set
    var form by mutableStateOf(ServerForm())
        private set
    var progress by mutableStateOf(emptyMap<DiscoveryStep, DiscoveryProgress>())
        private set
    /** True when the manual page is shown because discovery found nothing. */
    var notFound by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<SetupError?>(null)
        private set
    var displayName by mutableStateOf("")
        private set
    /** True when the address was typed on a later page because the first one was skipped. */
    var emailMissing by mutableStateOf(false)
        private set

    val microsoftConfigured: Boolean get() = microsoftAuth.isConfigured
    val canGoBack: Boolean get() = step != SetupStep.DONE && history.isNotEmpty()

    private var discoveryJob: Job? = null
    private var accountId: String? = null

    private val domain: String get() = email.substringAfter('@', "").trim().lowercase()
    private val emailValid: Boolean get() = EMAIL_PATTERN.matches(email.trim())

    init {
        emailMissing = step != SetupStep.EMAIL
        viewModelScope.launch {
            OAuthRedirects.pending.filterNotNull().collect { OAuthRedirects.take()?.let { completeMicrosoft(it) } }
        }
    }

    fun changeEmail(value: String) {
        email = value
        error = null
        if (step == SetupStep.MANUAL) syncFormUsername()
    }

    fun changePassword(value: String) {
        password = value
        error = null
    }

    fun changeForm(value: ServerForm) {
        form = value
        error = null
    }

    fun changeDisplayName(value: String) {
        displayName = value
    }

    private fun goTo(next: SetupStep) {
        if (step != SetupStep.SEARCHING) history.addLast(step)
        step = next
        error = null
    }

    /** `false` when there is nowhere to go back to within the wizard. */
    fun back(): Boolean {
        discoveryJob?.cancel()
        busy = false
        error = null
        val previous = history.removeLastOrNull() ?: return false
        step = previous
        return true
    }

    fun findServer() {
        email = email.trim()
        if (!emailValid) {
            error = SetupError.InvalidEmail
            return
        }
        emailMissing = false
        notFound = false
        progress = emptyMap()
        goTo(SetupStep.SEARCHING)
        discoveryJob = viewModelScope.launch {
            val found = discovery.discover(email) { progress = progress + (it.step to it) }
            // The searching page is transient: back from the result returns to the address.
            if (found != null) {
                use(found)
                step = SetupStep.SIGN_IN
            } else {
                prefillForm()
                notFound = true
                step = SetupStep.MANUAL
            }
        }
    }

    fun showProviders() {
        emailMissing = !emailValid
        goTo(SetupStep.PROVIDERS)
    }

    fun chooseProvider(id: ProviderId) {
        emailMissing = !emailValid
        when (id) {
            ProviderId.OTHER -> showManual()
            ProviderId.ZIMBRA -> {
                use(ProviderCatalog.settings(id, domain))
                prefillForm()
                goTo(SetupStep.ZIMBRA)
            }
            else -> {
                use(ProviderCatalog.settings(id, domain, region))
                goTo(SetupStep.SIGN_IN)
            }
        }
    }

    fun showManual() {
        emailMissing = !emailValid
        notFound = false
        prefillForm()
        goTo(SetupStep.MANUAL)
    }

    fun setOvhRegion(value: OvhRegion) {
        region = value
        val current = settings ?: return
        settings = ProviderCatalog.settings(current.provider, domain, value).copy(source = current.source)
    }

    private fun use(found: ProviderSettings) {
        settings = found
        password = ""
    }

    private fun prefillForm() {
        val known = settings
        form = if (known != null) {
            ServerForm(
                imapHost = known.imap.host.takeUnless { domain.isEmpty() && known.provider == ProviderId.ZIMBRA }.orEmpty(),
                imapPort = known.imap.port.toString(),
                imapSecurity = known.imap.security,
                smtpHost = known.smtp.host.takeUnless { domain.isEmpty() && known.provider == ProviderId.ZIMBRA }.orEmpty(),
                smtpPort = known.smtp.port.toString(),
                smtpSecurity = known.smtp.security,
                username = usernameFor(known),
            )
        } else {
            ServerForm(
                imapHost = if (domain.isEmpty()) "" else "imap.$domain",
                smtpHost = if (domain.isEmpty()) "" else "smtp.$domain",
                username = email,
            )
        }
    }

    private fun syncFormUsername() {
        if (form.username.isEmpty() || email.startsWith(form.username) || form.username.startsWith(email)) {
            form = form.copy(username = email)
        }
    }

    private fun usernameFor(known: ProviderSettings): String =
        if (known.usernameIsLocalPart) email.substringBefore('@') else email.trim()

    /** Signs in with the detected provider's settings. */
    fun signIn() {
        val known = settings ?: return
        // Google and others display app passwords in groups; the spaces are not part of them.
        val secret = if (known.auth == AuthKind.APP_PASSWORD) password.filterNot { it.isWhitespace() } else password
        connect(
            AccountDraft(
                imapHost = known.imap.host, imapPort = known.imap.port, imapSecurity = known.imap.security,
                smtpHost = known.smtp.host, smtpPort = known.smtp.port, smtpSecurity = known.smtp.security,
                username = usernameFor(known), auth = known.auth,
            ),
            secret,
        )
    }

    /** Signs in with what was typed on the manual or Zimbra page. */
    fun signInManually() {
        val current = form
        if (!current.isComplete) return
        // Zimbra's page has one server field for both directions.
        val smtpHost = if (step == SetupStep.ZIMBRA) current.imapHost else current.smtpHost
        connect(
            AccountDraft(
                imapHost = current.imapHost.trim(), imapPort = checkNotNull(current.imapPort.toPortOrNull()),
                imapSecurity = current.imapSecurity,
                smtpHost = smtpHost.trim(), smtpPort = checkNotNull(current.smtpPort.toPortOrNull()),
                smtpSecurity = current.smtpSecurity,
                username = current.username.trim(), auth = AuthKind.PASSWORD,
            ),
            password,
        )
    }

    private data class AccountDraft(
        val imapHost: String,
        val imapPort: Int,
        val imapSecurity: ConnectionSecurity,
        val smtpHost: String,
        val smtpPort: Int,
        val smtpSecurity: ConnectionSecurity,
        val username: String,
        val auth: AuthKind,
    )

    private fun connect(draft: AccountDraft, secret: String) {
        if (busy || secret.isEmpty()) return
        email = email.trim()
        if (!emailValid) {
            error = SetupError.InvalidEmail
            return
        }
        viewModelScope.launch {
            busy = true
            error = null
            val existing = accountRepository.observeAccounts().first()
            if (existing.any { it.emailAddress.equals(email, ignoreCase = true) }) {
                error = SetupError.AlreadyAdded
                busy = false
                return@launch
            }
            val account = AccountEntity(
                id = UUID.randomUUID().toString(),
                displayName = defaultName(email),
                emailAddress = email,
                imapHost = draft.imapHost,
                imapPort = draft.imapPort,
                imapSecurity = draft.imapSecurity,
                smtpHost = draft.smtpHost,
                smtpPort = draft.smtpPort,
                smtpSecurity = draft.smtpSecurity,
                username = draft.username,
                syncIntervalMinutes = 15,
                supportsIdle = false,
                isActive = true,
                sortOrder = existing.size,
                createdAt = System.currentTimeMillis(),
                authKind = draft.auth,
            )
            val tested = accountRepository.testConnectionWithIdleProbe(account, secret)
            val failure = tested.exceptionOrNull()
                ?: syncGateway.testSmtpConnection(account, secret).exceptionOrNull()
            if (failure != null) {
                error = describe(failure)
            } else {
                val saved = account.copy(supportsIdle = tested.getOrDefault(false))
                accountRepository.saveAccount(saved, secret, secret)
                finish(saved)
            }
            busy = false
        }
    }

    /** The address to open in the browser, or null when Microsoft sign-in isn't set up. */
    fun microsoftSignInUrl(): String? {
        error = null
        if (!emailValid) {
            error = SetupError.InvalidEmail
            return null
        }
        return if (microsoftAuth.isConfigured) microsoftAuth.authorizationUrl(email.trim()) else null
    }

    private suspend fun completeMicrosoft(redirect: String) {
        busy = true
        error = null
        val result = microsoftAuth.completeSignIn(redirect).fold(
            onSuccess = { accountRepository.saveMicrosoftAccount(it, defaultName(it.email)) },
            onFailure = { Result.failure(it) },
        )
        result.fold(
            onSuccess = { account ->
                email = account.emailAddress
                finish(account)
            },
            onFailure = { error = if (it is MailError) describe(it) else SetupError.MicrosoftFailed },
        )
        busy = false
    }

    private fun finish(account: AccountEntity) {
        syncScheduler.scheduleFor(account)
        syncGateway.refreshInBackground(account.id)
        accountId = account.id
        displayName = account.displayName
        password = ""
        history.clear()
        step = SetupStep.DONE
    }

    fun saveName(onDone: () -> Unit) {
        val id = accountId ?: return onDone()
        viewModelScope.launch {
            val account = accountRepository.getAccountOnce(id)
            val name = displayName.trim()
            if (account != null && name.isNotEmpty() && name != account.displayName) {
                accountRepository.updateAccount(account.copy(displayName = name))
            }
            onDone()
        }
    }

    private fun defaultName(address: String): String =
        address.substringBefore('@').substringBefore('.').replaceFirstChar { it.uppercaseChar() }

    private fun describe(failure: Throwable): SetupError = when (failure) {
        is MailError.AuthenticationFailed -> SetupError.Rejected
        is MailError.ConnectionFailed -> SetupError.Unreachable
        else -> SetupError.Other(failure.message.orEmpty())
    }
}
