package com.stative.mailbloom.ui.navigation

/** Route patterns and builders for [RootNavigation]. */
object Routes {
    const val LANGUAGE = "language"
    const val WELCOME = "welcome"
    const val SETUP = "setup?start={start}&firstRun={firstRun}"
    const val NOTIFICATION_PERMISSION = "notification_permission"

    const val INBOX = "inbox"
    const val MAILBOXES = "mailboxes"
    const val SEARCH = "search"
    const val MAIL_DETAIL = "mail/{messageId}"
    const val COMPOSE = "compose?mode={mode}&messageId={messageId}"

    const val SETTINGS = "settings"
    const val ACCOUNT = "settings/account/{accountId}"
    const val MAIL_SETTINGS = "settings/mail"
    const val CATEGORIES = "settings/categories"
    const val SIGNATURE = "settings/signature?accountId={accountId}"
    const val NOTIFICATIONS = "settings/notifications"
    const val APPEARANCE = "settings/appearance"
    const val LANGUAGE_SETTINGS = "settings/language"
    const val STORAGE = "settings/storage"
    const val PRIVACY = "settings/privacy"
    const val ABOUT = "settings/about"
    const val LICENSES = "settings/licenses"

    /** [start] is "email", "providers" or "manual". */
    fun setup(start: String = "email", firstRun: Boolean = false) = "setup?start=$start&firstRun=$firstRun"
    fun mailDetail(messageId: String) = "mail/$messageId"
    fun compose(mode: String = "new", messageId: String? = null) = "compose?mode=$mode&messageId=${messageId.orEmpty()}"
    fun account(accountId: String) = "settings/account/$accountId"
    fun signature(accountId: String? = null) = "settings/signature?accountId=${accountId.orEmpty()}"
}
