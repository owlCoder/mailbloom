package com.stative.mailbloom.ui.settings

import com.stative.mailbloom.security.LockGate
import com.stative.mailbloom.core.model.QuietHours
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stative.mailbloom.core.local.PrefsStore
import com.stative.mailbloom.core.model.AppIcon
import com.stative.mailbloom.core.model.Appearance
import com.stative.mailbloom.core.model.ThemeMode
import com.stative.mailbloom.data.local.entity.AccountEntity
import com.stative.mailbloom.data.local.entity.CategoryEntity
import com.stative.mailbloom.data.local.entity.CategoryRuleEntity
import com.stative.mailbloom.data.local.entity.RuleMatchField
import com.stative.mailbloom.data.local.entity.RuleMatchType
import com.stative.mailbloom.data.local.entity.SwipeAction
import com.stative.mailbloom.data.local.entity.SwipeActionConfigEntity
import com.stative.mailbloom.data.repository.AccountRepository
import com.stative.mailbloom.sync.SyncScheduler
import com.stative.mailbloom.ui.i18n.AppLanguage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A rule entered for a category that hasn't been saved yet (see [SettingsViewModel.saveCategory]). */
data class PendingRule(val field: RuleMatchField, val type: RuleMatchType, val value: String)

/** A category with its rules, as listed on the categories page. */
data class CategoryItem(val category: CategoryEntity, val rules: List<CategoryRuleEntity>)

data class MailSettingsState(
    val accounts: List<AccountEntity> = emptyList(),
    val selectedAccountId: String? = null,
    val swipeConfig: SwipeActionConfigEntity? = null,
    val blockRemoteImages: Boolean = true,
    val undoSend: Boolean = true,
    val defaultAccountId: String? = null,
    val previewLines: Int = 2,
    val confirmDelete: Boolean = false,
    val groupThreads: Boolean = true,
) {
    val selectedAccount: AccountEntity?
        get() = accounts.find { it.id == selectedAccountId } ?: accounts.firstOrNull()
}

private data class ListPrefs(
    val sendFrom: String?,
    val previewLines: Int,
    val confirmDelete: Boolean,
    val groupThreads: Boolean,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val accountRepository: AccountRepository,
    private val syncScheduler: SyncScheduler,
    private val prefsStore: PrefsStore,
    private val lockGate: LockGate,
) : ViewModel() {

    private val selectedAccountId = MutableStateFlow<String?>(null)

    private fun <T> Flow<T>.shared(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    val accounts: StateFlow<List<AccountEntity>> = accountRepository.observeAccounts().shared(emptyList())
    val language: StateFlow<AppLanguage> = prefsStore.languagePref.shared(AppLanguage.SR)
    val appearance: StateFlow<Appearance> = prefsStore.appearance.shared(Appearance())
    val appIcon: StateFlow<AppIcon> = prefsStore.appIcon.shared(AppIcon.ORIGAMI)
    val notificationsEnabled: StateFlow<Boolean> = prefsStore.notificationsEnabledPref.shared(true)
    val notificationSound: StateFlow<Boolean> = prefsStore.notificationSoundEnabledPref.shared(false)
    val mutedAccounts: StateFlow<Set<String>> = prefsStore.mutedAccounts.shared(emptySet())
    val quietHours: StateFlow<QuietHours> = prefsStore.quietHours.shared(QuietHours())
    val appLock: StateFlow<Boolean> = prefsStore.appLock.shared(false)

    private val listPrefs = combine(
        prefsStore.defaultAccountId, prefsStore.previewLines, prefsStore.confirmDelete, prefsStore.groupThreads,
    ) { sendFrom, lines, confirm, threads -> ListPrefs(sendFrom, lines, confirm, threads) }

    private val selection = combine(accountRepository.observeAccounts(), selectedAccountId) { accounts, id ->
        accounts to (accounts.find { it.id == id } ?: accounts.firstOrNull())?.id
    }

    val mail: StateFlow<MailSettingsState> = selection.flatMapLatest { (accounts, id) ->
        combine(
            id?.let { accountRepository.observeSwipeConfig(it) } ?: flowOf(null),
            prefsStore.blockRemoteImages,
            prefsStore.undoSend,
            listPrefs,
        ) { swipe, block, undo, list ->
            MailSettingsState(
                accounts, id, swipe, block, undo, list.sendFrom, list.previewLines, list.confirmDelete, list.groupThreads,
            )
        }
    }.shared(MailSettingsState())

    val categories: StateFlow<List<CategoryItem>?> = accountRepository.observeAllCategories()
        .flatMapLatest { categories ->
            if (categories.isEmpty()) {
                flowOf(emptyList())
            } else {
                combine(categories.map { accountRepository.observeRulesForCategory(it.id) }) { rules ->
                    categories.mapIndexed { index, category -> CategoryItem(category, rules[index]) }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun selectAccount(accountId: String) {
        selectedAccountId.value = accountId
    }

    fun setLanguage(language: AppLanguage) = edit { prefsStore.setLanguagePref(language) }
    fun setThemeMode(mode: ThemeMode) = edit { prefsStore.setThemeMode(mode) }
    fun setAppIcon(icon: AppIcon) = edit { prefsStore.setAppIcon(icon) }
    fun setNotificationsEnabled(enabled: Boolean) = edit { prefsStore.setNotificationsEnabledPref(enabled) }
    fun setNotificationSound(enabled: Boolean) = edit { prefsStore.setNotificationSoundEnabledPref(enabled) }
    fun setBlockRemoteImages(enabled: Boolean) = edit { prefsStore.setBlockRemoteImages(enabled) }
    fun setUndoSend(enabled: Boolean) = edit { prefsStore.setUndoSend(enabled) }
    fun setDefaultAccount(accountId: String) = edit { prefsStore.setDefaultAccountId(accountId) }
    fun setPreviewLines(lines: Int) = edit { prefsStore.setPreviewLines(lines) }
    fun setConfirmDelete(enabled: Boolean) = edit { prefsStore.setConfirmDelete(enabled) }
    fun setGroupThreads(enabled: Boolean) = edit { prefsStore.setGroupThreads(enabled) }
    fun setAccountMuted(accountId: String, muted: Boolean) = edit { prefsStore.setAccountMuted(accountId, muted) }
    fun setQuietHours(hours: QuietHours) = edit { prefsStore.setQuietHours(hours) }

    /** Called only after the owner has just proven it is them, so the app stays open. */
    fun setAppLock(enabled: Boolean) {
        lockGate.unlock()
        edit { prefsStore.setAppLock(enabled) }
    }

    private fun edit(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    /** Applies the interval to every account and reschedules their background sync. */
    fun setSyncInterval(minutes: Int) = edit {
        accounts.value.ifEmpty { mail.value.accounts }.forEach { account ->
            val updated = account.copy(syncIntervalMinutes = minutes)
            accountRepository.updateAccount(updated)
            syncScheduler.scheduleFor(updated)
        }
    }

    fun setSwipeConfig(accountId: String, left: SwipeAction, right: SwipeAction) = edit {
        accountRepository.saveSwipeConfig(
            SwipeActionConfigEntity(accountId = accountId, swipeLeftAction = left, swipeRightAction = right),
        )
    }

    /** [newRules] are rules typed before the category had an id to attach them to. */
    fun saveCategory(name: String, existing: CategoryEntity?, newRules: List<PendingRule>) = edit {
        val categoryId = existing?.id ?: UUID.randomUUID().toString()
        val selected = mail.value.selectedAccountId ?: accounts.value.firstOrNull()?.id
        accountRepository.saveCategoryWithRules(
            category = CategoryEntity(
                id = categoryId,
                // An existing category keeps its own scope; a new one belongs to the selected account.
                accountId = if (existing != null) existing.accountId else selected,
                name = name.trim(),
                colorIndex = existing?.colorIndex ?: (abs(name.hashCode() % 6)),
                isSystemDefault = false,
            ),
            rules = newRules.map { rule ->
                CategoryRuleEntity(
                    id = UUID.randomUUID().toString(),
                    categoryId = categoryId,
                    matchField = rule.field,
                    matchType = rule.type,
                    matchValue = rule.value,
                )
            },
        )
    }

    fun deleteCategory(category: CategoryEntity) = edit { accountRepository.deleteCategory(category) }

    fun deleteRule(rule: CategoryRuleEntity) = edit { accountRepository.deleteRule(rule) }
}
