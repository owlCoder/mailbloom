package com.stative.mailbloom.ui.search

import com.stative.mailbloom.data.repository.MoveQueue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stative.mailbloom.core.local.PrefsStore
import com.stative.mailbloom.data.repository.MailRepository
import com.stative.mailbloom.ui.model.MessageListItemUi
import com.stative.mailbloom.ui.model.toListItemUi
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchFilters(
    val accountId: String? = null,
    val hasAttachment: Boolean = false,
    val unread: Boolean = false,
    val starred: Boolean = false,
) {
    val isDefault: Boolean get() = !hasAttachment && !unread && !starred
}

data class SearchAccount(val id: String, val email: String)

data class SearchUiState(
    val accounts: List<SearchAccount> = emptyList(),
    val filters: SearchFilters = SearchFilters(),
    val recent: List<String> = emptyList(),
    /** `null` while there is nothing to search for, or the search has not run yet. */
    val results: List<MessageListItemUi>? = null,
)

private const val SEARCH_DEBOUNCE_MS = 250L

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: MailRepository,
    private val prefsStore: PrefsStore,
    private val moveQueue: MoveQueue,
) : ViewModel() {

    /** Compose state, so typing never waits on a flow round trip. */
    var query by mutableStateOf("")
        private set

    private val filters = MutableStateFlow(SearchFilters())

    private val results = combine(
        snapshotFlow { query.trim() }.debounce(SEARCH_DEBOUNCE_MS).distinctUntilChanged(),
        filters,
        ::Pair,
    ).flatMapLatest { (text, active) ->
        if (text.isEmpty()) {
            flowOf(null)
        } else {
            val found = repository.searchMessages(text, active.accountId, active.hasAttachment)
            combine(found, moveQueue.hidden) { rows, hidden ->
                rows.filter { it.id !in hidden && (!active.unread || !it.isRead) && (!active.starred || it.isStarred) }
                    .map { it.toListItemUi() }
            }
        }
    }

    val uiState: StateFlow<SearchUiState> = combine(
        repository.observeAccounts(),
        filters,
        prefsStore.recentSearches,
        results,
    ) { accounts, active, recent, found ->
        SearchUiState(
            accounts = accounts.map { SearchAccount(it.id, it.emailAddress) },
            filters = active,
            recent = recent,
            results = found,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun updateQuery(value: String) {
        query = value
    }

    fun selectAccount(accountId: String?) = filters.update { it.copy(accountId = accountId) }
    fun toggleAttachment() = filters.update { it.copy(hasAttachment = !it.hasAttachment) }
    fun toggleUnread() = filters.update { it.copy(unread = !it.unread) }
    fun toggleStarred() = filters.update { it.copy(starred = !it.starred) }

    /** Called when a search proved useful: a result was opened, or the keyboard key pressed. */
    fun rememberQuery() {
        val text = query
        viewModelScope.launch { prefsStore.addRecentSearch(text) }
    }
}
