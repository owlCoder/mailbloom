package com.stative.mailbloom.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

/** Supported UI languages, each with its name written in that language. */
enum class AppLanguage(val code: String, val nativeName: String) {
    SR("sr", "Srpski (latinica)"),
    EN("en", "English"),
    NL("nl", "Nederlands"),
    DE("de", "Deutsch"),
    ES("es", "Español"),
    FR("fr", "Français"),
}

/**
 * Locale for `java.time` formatters, so dates follow the in-app language. Serbian is pinned
 * to Latin script; a plain "sr" tag formats month names in Cyrillic.
 */
fun AppLanguage.toLocale(): Locale = Locale.forLanguageTag(if (this == AppLanguage.SR) "sr-Latn" else code)

/**
 * Every user-facing text. One implementation per language, so a missing translation is a
 * compile error.
 */
interface Strings {
    // common
    val commonBack: String
    val commonClose: String
    val commonClear: String
    val commonCancel: String
    val commonNext: String
    val commonSave: String
    val commonDelete: String
    val commonOpen: String
    val commonRetry: String
    val commonShow: String
    val commonAllow: String
    val commonUndo: String
    val showPassword: String
    val hidePassword: String

    // first run
    val languagePickerTitle: String
    val languagePickerSubtitle: String
    val welcomeHeadline: String
    val welcomeText: String
    val welcomeAddAccount: String
    val welcomeManual: String
    val notifPermTitle: String
    val notifPermSubtext: String
    val notifPermAllow: String
    val notifPermSkip: String

    // wizard
    val wizEmailTitle: String
    val wizEmailSubtitle: String
    val wizEmailPlaceholder: String
    val wizPrivacyNote: String
    val wizChooseProvider: String
    val wizInvalidEmail: String
    val wizSearching: String
    val stepKnown: String
    val stepMx: String
    val stepProbe: String
    val stepRunning: String
    val stepMissed: String
    val stepDone: String
    val wizPasswordTitle: String
    val foundKnown: String
    val foundMx: String
    val foundAutoconfig: String
    val foundGuess: String
    val foundManual: String
    val fieldPassword: String
    val infomaniakHelp: String
    val serverSettingsAuto: String
    val wizSignIn: String
    val wizEditSettings: String
    val ovhRegion: String
    val ovhEurope: String
    val ovhAmericas: String
    val wizNotMyProvider: String
    val appPasswordTitle: String
    val gmailStep1: String
    val gmailStep3: String
    val appStep1: String
    val appStepCreate: String
    val appStep3: String
    val openGoogleSettings: String
    val openProviderSettings: String
    val appPasswordField: String
    val msTitle: String
    val msNoPassword: String
    val msExplain: String
    val msSignIn: String
    val msUnavailable: String
    val msFailed: String
    val chooseProviderTitle: String
    val providerAppPassword: String
    val providerMicrosoft: String
    val providerOwnZimbra: String
    val providerOther: String
    val zimbraTitle: String
    val fieldServer: String
    val zimbraHelp: String
    val fieldUsername: String
    val fieldEmailAddress: String
    val testAndSignIn: String
    val manualTitle: String
    val manualNotFound: String
    val manualChosen: String
    val fieldImapHost: String
    val fieldSmtpHost: String
    val fieldPort: String
    val testConnection: String
    val loginFailedTitle: String
    val loginRejected: String
    val loginUnreachable: String
    val loginHint: String
    val whatToCheck: String
    fun helpFor(value: String): String
    val serverSettings: String
    val accountExists: String
    val doneTitle: String
    val doneSubtitle: String
    val fieldDisplayName: String
    val openInbox: String

    // inbox
    val searchPlaceholder: String
    val accountsTitle: String
    val allAccounts: String
    val addAccount: String
    val mailboxesTitle: String
    val allInboxes: String
    val folderArchive: String
    val actionArchive: String
    val actionUnarchive: String
    val archived: String
    val movedToInbox: String
    val moveFailed: String
    val emptyFolder: String
    val appLock: String
    val appLockSub: String
    val appLockUnavailable: String
    val lockTitle: String
    val lockUnlock: String
    val lockPrompt: String
    val quietHours: String
    val quietHoursSub: String
    val quietFrom: String
    val quietTo: String
    val sendFrom: String
    val previewLines: String
    val previewNone: String
    val previewOne: String
    val previewTwo: String
    val confirmDelete: String
    val confirmTrashTitle: String
    val confirmTrashText: String
    val confirmTrashAction: String
    val storageTitle: String
    val storageMail: String
    val storageAttachments: String
    val storageClear: String
    val storageClearSub: String
    val sendWhen: String
    val sendNow: String
    val sendLater: String
    fun scheduledFor(value: String): String
    val scheduleFailed: String
    val scheduledFailed: String
    val actionSnooze: String
    val removeReminder: String
    fun reminderAt(value: String): String
    fun reminderTitle(value: String): String
    val snoozedTitle: String
    val emptySnoozed: String
    val groupThreads: String
    val laterInHour: String
    val laterInThreeHours: String
    val laterTonight: String
    val laterTomorrow: String
    val laterMonday: String
    val laterCustom: String
    val laterConfirm: String
    fun todayAt(value: String): String
    fun tomorrowAt(value: String): String
    val chipInbox: String
    val chipSent: String
    val chipDrafts: String
    val chipTrash: String
    val draftSender: String
    val messageNoRecipient: String
    val messageToPrefix: String
    val composeFab: String
    val settingsTitle: String
    val emptyTrashAction: String
    val emptyTrashTitle: String
    val emptyTrashMessage: String
    val emptyTrashConfirm: String
    val allReadTitle: String
    val allReadText: String
    val refresh: String
    val emptySent: String
    val emptyDrafts: String
    val emptyTrashState: String
    val emptyCategory: String
    val syncFailed: String
    val swipeRead: String
    val swipeUnread: String
    val swipeRestore: String
    val dateToday: String
    val dateYesterday: String
    val datePrevious7: String
    val datePrevious30: String
    val selectAll: String
    val movedToTrash: String
    val clearSelection: String
    val markRead: String
    val markUnread: String
    val addStar: String
    val removeStar: String
    val stateUnread: String
    val stateStarred: String
    val stateHasAttachment: String
    val loading: String

    // search
    val filterHasAttachment: String
    val filterUnread: String
    val filterStarred: String
    val recentSearches: String
    val searchHint: String
    val searchNoResults: String

    // detail
    val detailReply: String
    val detailForward: String
    val detailMessageNotFound: String
    val detailNoSubject: String
    val detailToMe: String
    fun detailTo(value: String): String
    fun detailAttachments(value: Int): String
    val remoteImagesBlocked: String
    val openLinkTitle: String
    val openLinkMessage: String
    val linkUnsupported: String
    val linkOpenFailed: String
    val noAppForAttachment: String
    val downloadFailed: String
    val attachmentSaved: String
    val saveToDevice: String

    // compose
    val composeNew: String
    val composeReply: String
    val composeForward: String
    val composeFrom: String
    val composeTo: String
    val composeCc: String
    val composeBcc: String
    val composeShowCopies: String
    val composeSubject: String
    val composeBodyPlaceholder: String
    val composeAddAttachment: String
    val composeSend: String
    val composeRemoveAttachment: String
    val composeTakePhoto: String
    val composeAddImage: String
    val composeAddFile: String
    val discardTitle: String
    val discardMessage: String
    val saveDraft: String
    val discard: String
    fun originalMessage(value: String): String
    fun invalidRecipient(value: String): String
    val sendFailed: String
    fun sendingIn(value: Int): String

    // signature
    val signatureTitle: String
    val signatureAccount: String
    val signatureOnReplies: String

    // settings
    val settingsMail: String
    val settingsNotifications: String
    val settingsAppearance: String
    val settingsLanguage: String
    val settingsPrivacy: String
    val settingsAbout: String
    val editAccountTitle: String
    val serverSection: String
    val incomingServer: String
    val outgoingServer: String
    val keepPassword: String
    val saveAccount: String
    val removeAccount: String
    val removeAccountTitle: String
    fun removeAccountMessage(value: String): String
    val removeConfirm: String
    val checkEvery: String
    fun minutesShort(value: Int): String
    fun hoursShort(value: Int): String
    val sectionSwipe: String
    val swipeRightLabel: String
    val swipeLeftLabel: String
    val swipeActionNone: String
    val sectionSorting: String
    val categoriesAndRules: String
    val swipeRightShort: String
    val swipeLeftShort: String
    val sectionReading: String
    val blockImages: String
    val blockImagesSub: String
    val undoSend: String
    val undoSendSub: String
    val categoriesTitle: String
    val categoriesIntro: String
    val noCategories: String
    val addCategory: String
    val newCategory: String
    val editCategory: String
    val categoryName: String
    fun ruleNumber(value: Int): String
    val ruleFieldLabel: String
    val ruleConditionLabel: String
    val ruleValueLabel: String
    val addRule: String
    val deleteRule: String
    val saveCategory: String
    val deleteCategory: String
    val deleteCategoryTitle: String
    fun deleteCategoryMessage(value: String): String
    val ruleSender: String
    val ruleSubject: String
    val ruleBody: String
    val ruleContains: String
    val ruleEquals: String
    val ruleStartsWith: String
    val newMail: String
    val newMailSub: String
    val sound: String
    val batteryBanner: String
    val notificationsBlocked: String
    val themeAuto: String
    val themeLight: String
    val themeDark: String
    val appIconLabel: String
    val appIconHint: String
    val privacyIntro: String
    val privacyDirectTitle: String
    val privacyDirectText: String
    val privacyPasswordsTitle: String
    val privacyPasswordsText: String
    val privacyMessagesTitle: String
    val privacyMessagesText: String
    val privacyLookupTitle: String
    val privacyLookupText: String
    val privacyTrackingTitle: String
    val privacyTrackingText: String
    fun versionLabel(value: String): String
    val aboutStatement: String
    val website: String
    val support: String
    val privacyPolicy: String
    val openSourceLicenses: String
    fun copyright(value: String): String
    val exactAlarmsAction: String
    val exactAlarmsSub: String
    val lateMailTitle: String
    val batteryAction: String

    // counts
    fun messagesCount(count: Int): String
    fun accountsCount(count: Int): String
    fun unreadCount(count: Int): String
    fun resultsCount(count: Int): String
    fun categoriesCount(count: Int): String
    fun selectedCount(count: Int): String
    fun notificationNewMessages(count: Int): String
}

fun stringsFor(language: AppLanguage): Strings = when (language) {
    AppLanguage.SR -> SrStrings
    AppLanguage.EN -> EnStrings
    AppLanguage.NL -> NlStrings
    AppLanguage.DE -> DeStrings
    AppLanguage.ES -> EsStrings
    AppLanguage.FR -> FrStrings
}

val LocalStrings = staticCompositionLocalOf<Strings> { SrStrings }
val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.SR }
