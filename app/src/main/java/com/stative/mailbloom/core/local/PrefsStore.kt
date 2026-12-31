package com.stative.mailbloom.core.local

import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import com.stative.mailbloom.core.model.QuietHours
import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.stative.mailbloom.core.model.AppIcon
import com.stative.mailbloom.core.model.Appearance
import com.stative.mailbloom.core.model.ThemeMode
import com.stative.mailbloom.ui.i18n.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.prefsDataStore by preferencesDataStore("mail_prefs")

private const val MAX_RECENT_SEARCHES = 3
private const val SEPARATOR = "\n"

/** App-wide preferences backed by DataStore. */
@Singleton
class PrefsStore @Inject constructor(@ApplicationContext private val ctx: Context) {

    private fun <T> read(block: (Preferences) -> T): Flow<T> =
        ctx.prefsDataStore.data.map(block).distinctUntilChanged()

    private suspend fun <T> write(key: Preferences.Key<T>, value: T) {
        ctx.prefsDataStore.edit { it[key] = value }
    }

    val languagePref: Flow<AppLanguage> = read { prefs ->
        AppLanguage.entries.firstOrNull { it.code == prefs[KEY_LANGUAGE] } ?: AppLanguage.SR
    }

    suspend fun setLanguagePref(language: AppLanguage) = write(KEY_LANGUAGE, language.code)

    val appearance: Flow<Appearance> = read { prefs ->
        val defaults = Appearance()
        Appearance(
            mode = ThemeMode.entries.firstOrNull { it.name == prefs[KEY_MODE] } ?: defaults.mode,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = write(KEY_MODE, mode.name)

    val appIcon: Flow<AppIcon> = read { prefs ->
        AppIcon.entries.firstOrNull { it.name == prefs[KEY_APP_ICON] } ?: AppIcon.ORIGAMI
    }

    suspend fun setAppIcon(icon: AppIcon) = write(KEY_APP_ICON, icon.name)

    val notificationsEnabledPref: Flow<Boolean> = read { it[KEY_NOTIFICATIONS] ?: true }

    suspend fun setNotificationsEnabledPref(enabled: Boolean) = write(KEY_NOTIFICATIONS, enabled)

    suspend fun notificationsEnabledBlocking(): Boolean = notificationsEnabledPref.first()

    /** The user answered "not now" to the sheet about late mail. */
    val deliveryPromptDismissed: Flow<Boolean> = read { it[KEY_DELIVERY_PROMPT_DISMISSED] ?: false }

    suspend fun dismissDeliveryPrompt() = write(KEY_DELIVERY_PROMPT_DISMISSED, true)

    /** Silent unless the user turns the sound on. */
    val notificationSoundEnabledPref: Flow<Boolean> = read { it[KEY_NOTIFICATION_SOUND] ?: false }

    suspend fun setNotificationSoundEnabledPref(enabled: Boolean) = write(KEY_NOTIFICATION_SOUND, enabled)

    /** Remote images are tracking beacons as often as content, so they start blocked. */
    val blockRemoteImages: Flow<Boolean> = read { it[KEY_BLOCK_IMAGES] ?: true }

    suspend fun setBlockRemoteImages(enabled: Boolean) = write(KEY_BLOCK_IMAGES, enabled)

    val undoSend: Flow<Boolean> = read { it[KEY_UNDO_SEND] ?: true }

    suspend fun setUndoSend(enabled: Boolean) = write(KEY_UNDO_SEND, enabled)

    val recentSearches: Flow<List<String>> = read { prefs ->
        prefs[KEY_RECENT_SEARCHES]?.split(SEPARATOR)?.filter { it.isNotBlank() }.orEmpty()
    }

    suspend fun addRecentSearch(query: String) {
        val term = query.replace(SEPARATOR, " ").trim()
        if (term.isEmpty()) return
        ctx.prefsDataStore.edit { prefs ->
            val previous = prefs[KEY_RECENT_SEARCHES]?.split(SEPARATOR).orEmpty()
            prefs[KEY_RECENT_SEARCHES] = (listOf(term) + previous.filterNot { it.equals(term, ignoreCase = true) })
                .take(MAX_RECENT_SEARCHES)
                .joinToString(SEPARATOR)
        }
    }

    val appLock: Flow<Boolean> = read { it[KEY_APP_LOCK] ?: false }

    suspend fun setAppLock(enabled: Boolean) = write(KEY_APP_LOCK, enabled)

    /** Accounts whose new mail stays silent and unannounced. */
    val mutedAccounts: Flow<Set<String>> = read { it[KEY_MUTED_ACCOUNTS].orEmpty() }

    suspend fun setAccountMuted(accountId: String, muted: Boolean) {
        ctx.prefsDataStore.edit { prefs ->
            val current = prefs[KEY_MUTED_ACCOUNTS].orEmpty()
            prefs[KEY_MUTED_ACCOUNTS] = if (muted) current + accountId else current - accountId
        }
    }

    val quietHours: Flow<QuietHours> = read { prefs ->
        val defaults = QuietHours()
        QuietHours(
            enabled = prefs[KEY_QUIET] ?: defaults.enabled,
            startMinute = prefs[KEY_QUIET_START] ?: defaults.startMinute,
            endMinute = prefs[KEY_QUIET_END] ?: defaults.endMinute,
        )
    }

    suspend fun setQuietHours(hours: QuietHours) {
        ctx.prefsDataStore.edit { prefs ->
            prefs[KEY_QUIET] = hours.enabled
            prefs[KEY_QUIET_START] = hours.startMinute
            prefs[KEY_QUIET_END] = hours.endMinute
        }
    }

    /** The account new mail is written from; `null` means the first one. */
    val defaultAccountId: Flow<String?> = read { it[KEY_DEFAULT_ACCOUNT] }

    suspend fun setDefaultAccountId(accountId: String) = write(KEY_DEFAULT_ACCOUNT, accountId)

    /** Lines of message text under each row of a list: 0, 1 or 2. */
    val previewLines: Flow<Int> = read { (it[KEY_PREVIEW_LINES] ?: 2).coerceIn(0, 2) }

    suspend fun setPreviewLines(lines: Int) = write(KEY_PREVIEW_LINES, lines)

    /** Lists show one row per conversation. */
    val groupThreads: Flow<Boolean> = read { it[KEY_GROUP_THREADS] ?: true }

    suspend fun setGroupThreads(enabled: Boolean) = write(KEY_GROUP_THREADS, enabled)

    val confirmDelete: Flow<Boolean> = read { it[KEY_CONFIRM_DELETE] ?: false }

    suspend fun setConfirmDelete(enabled: Boolean) = write(KEY_CONFIRM_DELETE, enabled)

    private companion object {
        val KEY_APP_LOCK = booleanPreferencesKey("app_lock")
        val KEY_DELIVERY_PROMPT_DISMISSED = booleanPreferencesKey("delivery_prompt_dismissed")
        val KEY_MUTED_ACCOUNTS = stringSetPreferencesKey("muted_accounts")
        val KEY_QUIET = booleanPreferencesKey("quiet_hours")
        val KEY_QUIET_START = intPreferencesKey("quiet_start")
        val KEY_QUIET_END = intPreferencesKey("quiet_end")
        val KEY_DEFAULT_ACCOUNT = stringPreferencesKey("default_account")
        val KEY_PREVIEW_LINES = intPreferencesKey("preview_lines")
        val KEY_GROUP_THREADS = booleanPreferencesKey("group_threads")
        val KEY_CONFIRM_DELETE = booleanPreferencesKey("confirm_delete")
        val KEY_LANGUAGE = stringPreferencesKey("app_language")
        val KEY_MODE = stringPreferencesKey("theme_mode")
        val KEY_APP_ICON = stringPreferencesKey("app_icon")
        val KEY_NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val KEY_NOTIFICATION_SOUND = booleanPreferencesKey("notification_sound_enabled")
        val KEY_BLOCK_IMAGES = booleanPreferencesKey("block_remote_images")
        val KEY_UNDO_SEND = booleanPreferencesKey("undo_send")
        val KEY_RECENT_SEARCHES = stringPreferencesKey("recent_searches")
    }
}
