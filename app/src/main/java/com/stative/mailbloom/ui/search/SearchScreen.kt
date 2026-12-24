package com.stative.mailbloom.ui.search

import com.stative.mailbloom.ui.components.mailCardRow
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import com.stative.mailbloom.ui.components.GlassButton
import com.stative.mailbloom.ui.components.glass
import com.stative.mailbloom.ui.components.fadeTopEdge
import com.stative.mailbloom.ui.components.SheetTitle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stative.mailbloom.ui.components.Chip
import com.stative.mailbloom.ui.components.ChipRow
import com.stative.mailbloom.ui.components.ChoiceRow
import com.stative.mailbloom.ui.components.ContentMaxWidth
import com.stative.mailbloom.ui.components.GroupLabel
import com.stative.mailbloom.ui.components.IconAction
import com.stative.mailbloom.ui.components.ListGroup
import com.stative.mailbloom.ui.components.ListRow
import com.stative.mailbloom.ui.components.MailIcons
import com.stative.mailbloom.ui.components.MailSheet
import com.stative.mailbloom.ui.components.MessageRow
import com.stative.mailbloom.ui.components.groupPosition
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType

private enum class Filter { ACCOUNT, ATTACHMENT, UNREAD, STARRED }

@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenMessage: (messageId: String) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalStrings.current
    val colors = MailTheme.colors
    val focusManager = LocalFocusManager.current
    var pickingAccount by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .statusBarsPadding()
            .wrapContentWidth()
            .widthIn(max = ContentMaxWidth),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val filters = state.filters
        val account = state.accounts.firstOrNull { it.id == filters.accountId }
        ChipRow(
            chips = listOf(
                Chip(Filter.ACCOUNT, account?.email ?: strings.allAccounts),
                Chip(Filter.ATTACHMENT, strings.filterHasAttachment),
                Chip(Filter.UNREAD, strings.filterUnread),
                Chip(Filter.STARRED, strings.filterStarred),
            ),
            isSelected = {
                when (it) {
                    Filter.ACCOUNT -> account != null || filters.isDefault
                    Filter.ATTACHMENT -> filters.hasAttachment
                    Filter.UNREAD -> filters.unread
                    Filter.STARRED -> filters.starred
                }
            },
            onSelect = {
                when (it) {
                    Filter.ACCOUNT -> pickingAccount = true
                    Filter.ATTACHMENT -> viewModel.toggleAttachment()
                    Filter.UNREAD -> viewModel.toggleUnread()
                    Filter.STARRED -> viewModel.toggleStarred()
                }
            },
            modifier = Modifier.padding(horizontal = 16.dp).padding(top = 8.dp),
        )

        val results = state.results
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().fadeTopEdge(),
            contentPadding = PaddingValues(bottom = 8.dp),
        ) {
            if (viewModel.query.isBlank() || results == null) {
                if (state.recent.isNotEmpty()) {
                    item { GroupLabel(strings.recentSearches, Modifier.padding(horizontal = 16.dp)) }
                    itemsIndexed(state.recent, key = { _, term -> term }) { index, term ->
                        ListRow(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            title = term,
                            icon = MailIcons.Search,
                            position = groupPosition(index, state.recent.size),
                            onClick = { viewModel.updateQuery(term) },
                        )
                    }
                }
                item {
                    Text(
                        strings.searchHint,
                        style = MailType.chip,
                        color = colors.mu,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 30.dp),
                    )
                }
            } else {
                item {
                    GroupLabel(
                        if (results.isEmpty()) strings.searchNoResults else strings.resultsCount(results.size),
                        Modifier.padding(horizontal = 16.dp),
                    )
                }
                itemsIndexed(results, key = { _, message -> message.id }) { index, message ->
                    MessageRow(
                        modifier = Modifier.mailCardRow(groupPosition(index, results.size)),
                        message = message,
                        position = groupPosition(index, results.size),
                        onClick = {
                            viewModel.rememberQuery()
                            onOpenMessage(message.id)
                        },
                    )
                }
            }
        }

        SearchField(
            query = viewModel.query,
            onQueryChange = viewModel::updateQuery,
            onSubmit = {
                viewModel.rememberQuery()
                focusManager.clearFocus()
            },
            onClose = onBack,
            modifier = Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
        )
    }

    if (pickingAccount) {
        fun pick(id: String?) {
            viewModel.selectAccount(id)
            pickingAccount = false
        }
        MailSheet(onDismiss = { pickingAccount = false }) {
            SheetTitle(strings.accountsTitle)
            ListGroup {
                val count = state.accounts.size + 1
                ChoiceRow(
                    title = strings.allAccounts,
                    icon = MailIcons.Inbox,
                    selected = state.filters.accountId == null,
                    onSelect = { pick(null) },
                    position = groupPosition(0, count),
                )
                state.accounts.forEachIndexed { index, account ->
                    ChoiceRow(
                        title = account.email,
                        icon = MailIcons.Mail,
                        selected = state.filters.accountId == account.id,
                        onSelect = { pick(account.id) },
                        position = groupPosition(index + 1, count),
                    )
                }
            }
        }
    }
}

/** The search field in a glass capsule, with the button that leaves search beside it. */
@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val colors = MailTheme.colors
    val focusRequester = remember { FocusRequester() }
    // Once per visit: coming back from a message must not pop the keyboard up again.
    var focused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!focused) {
            focusRequester.requestFocus()
            focused = true
        }
    }

    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier
                .weight(1f)
                .height(52.dp)
                .glass(CircleShape)
                .padding(start = 18.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(MailIcons.Search, contentDescription = null, tint = colors.mu, modifier = Modifier.size(20.dp))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MailType.body.copy(color = colors.tx),
                cursorBrush = SolidColor(colors.pri),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .semantics { contentDescription = strings.searchPlaceholder },
                decorationBox = { field ->
                    Box {
                        if (query.isEmpty()) Text(strings.searchPlaceholder, style = MailType.body, color = colors.mu)
                        field()
                    }
                },
            )
            if (query.isNotEmpty()) IconAction(MailIcons.Close, strings.commonClear, { onQueryChange("") }, size = 40.dp)
        }
        GlassButton(MailIcons.Close, strings.commonClose, onClose, size = 52.dp)
    }
}
