package com.stative.mailbloom.ui.settings

import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.stative.mailbloom.data.repository.MailRepository
import com.stative.mailbloom.data.repository.StorageUsage
import com.stative.mailbloom.ui.components.AppBar
import com.stative.mailbloom.ui.components.GroupFooter
import com.stative.mailbloom.ui.components.GroupPosition
import com.stative.mailbloom.ui.components.ListGroup
import com.stative.mailbloom.ui.components.ListRow
import com.stative.mailbloom.ui.components.MailScreen
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class StorageViewModel @Inject constructor(private val repository: MailRepository) : ViewModel() {

    private val _usage = MutableStateFlow<StorageUsage?>(null)
    val usage: StateFlow<StorageUsage?> = _usage.asStateFlow()

    init {
        viewModelScope.launch { _usage.value = repository.storageUsage() }
    }

    fun clearAttachments() {
        viewModelScope.launch {
            repository.clearDownloadedAttachments()
            _usage.value = repository.storageUsage()
        }
    }
}

@Composable
fun StorageScreen(onBack: () -> Unit, viewModel: StorageViewModel = hiltViewModel()) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val usage by viewModel.usage.collectAsStateWithLifecycle()

    fun size(bytes: Long?): String = bytes?.let { Formatter.formatShortFileSize(context, it) }.orEmpty()

    MailScreen(header = { AppBar(strings.storageTitle, onBack = onBack) }, spacing = 22.dp) {
        ListGroup {
            ListRow(strings.storageMail, value = size(usage?.mailBytes), position = GroupPosition.FIRST, trailing = {})
            ListRow(strings.storageAttachments, value = size(usage?.attachmentBytes), position = GroupPosition.LAST, trailing = {})
        }
        Column {
            ListRow(strings.storageClear, titleColor = MailTheme.colors.pri, onClick = viewModel::clearAttachments, trailing = {})
            GroupFooter(strings.storageClearSub)
        }
    }
}
