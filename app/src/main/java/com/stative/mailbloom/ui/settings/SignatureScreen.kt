package com.stative.mailbloom.ui.settings

import com.stative.mailbloom.ui.components.ConfirmAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stative.mailbloom.data.local.entity.AccountEntity
import com.stative.mailbloom.data.repository.AccountRepository
import com.stative.mailbloom.ui.components.AppBar
import com.stative.mailbloom.ui.components.Chip
import com.stative.mailbloom.ui.components.ChipRow
import com.stative.mailbloom.ui.components.GroupLabel
import com.stative.mailbloom.ui.components.MailField
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.components.SwitchRow
import com.stative.mailbloom.ui.i18n.LocalStrings
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** One signature per account. Route argument `accountId` preselects an account. */
@HiltViewModel
class SignatureViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val accountRepository: AccountRepository,
) : ViewModel() {

    var accounts by mutableStateOf(emptyList<AccountEntity>())
        private set
    var selected by mutableStateOf<AccountEntity?>(null)
        private set
    var signature by mutableStateOf("")
        private set
    var onReplies by mutableStateOf(true)
        private set

    init {
        val wanted = savedStateHandle.get<String>("accountId")
        viewModelScope.launch {
            accounts = accountRepository.observeAccounts().first()
            (accounts.find { it.id == wanted } ?: accounts.firstOrNull())?.let(::show)
        }
    }

    private fun show(account: AccountEntity) {
        selected = account
        signature = account.signature
        onReplies = account.signatureOnReplies
    }

    fun select(accountId: String) {
        accounts.find { it.id == accountId }?.let(::show)
    }

    fun changeSignature(value: String) {
        signature = value
    }

    fun changeOnReplies(value: Boolean) {
        onReplies = value
    }

    fun save(onSaved: () -> Unit) {
        val id = selected?.id ?: return
        viewModelScope.launch {
            val current = accountRepository.getAccountOnce(id) ?: return@launch
            accountRepository.updateAccount(current.copy(signature = signature.trimEnd(), signatureOnReplies = onReplies))
            onSaved()
        }
    }
}

@Composable
fun SignatureScreen(onBack: () -> Unit, viewModel: SignatureViewModel = hiltViewModel()) {
    val strings = LocalStrings.current
    val selected = viewModel.selected ?: return

    MailScreen(
        header = {
            AppBar(strings.signatureTitle, onBack = onBack) {
                ConfirmAction(strings.commonSave, { viewModel.save(onBack) })
            }
        },
    ) {
        if (viewModel.accounts.size > 1) {
            GroupLabel(strings.signatureAccount)
            ChipRow(
                chips = viewModel.accounts.map { Chip(it.id, it.emailAddress) },
                isSelected = { it == selected.id },
                onSelect = viewModel::select,
            )
        }
        MailField(
            strings.signatureTitle,
            viewModel.signature,
            viewModel::changeSignature,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            minLines = 4,
        )
        SwitchRow(
            strings.signatureOnReplies,
            checked = viewModel.onReplies,
            onCheckedChange = viewModel::changeOnReplies,
        )
    }
}
