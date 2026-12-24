package com.stative.mailbloom.ui.navigation

import com.stative.mailbloom.ui.settings.StorageScreen
import androidx.hilt.navigation.compose.hiltViewModel
import com.stative.mailbloom.ui.inbox.MailboxesScreen
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import android.os.Build
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.stative.mailbloom.ui.account.AccountEditScreen
import com.stative.mailbloom.ui.account.SetupScreen
import com.stative.mailbloom.ui.components.ContentMaxWidth
import com.stative.mailbloom.ui.compose.ComposeScreen
import com.stative.mailbloom.ui.detail.MailDetailScreen
import com.stative.mailbloom.ui.i18n.AppLanguage
import com.stative.mailbloom.ui.inbox.InboxScreen
import com.stative.mailbloom.ui.onboarding.LanguagePickerScreen
import com.stative.mailbloom.ui.onboarding.NotificationPermissionScreen
import com.stative.mailbloom.ui.onboarding.WelcomeScreen
import com.stative.mailbloom.ui.search.SearchScreen
import com.stative.mailbloom.ui.settings.AboutScreen
import com.stative.mailbloom.ui.settings.AppearanceScreen
import com.stative.mailbloom.ui.settings.CategoriesScreen
import com.stative.mailbloom.ui.settings.LanguageScreen
import com.stative.mailbloom.ui.settings.LicensesScreen
import com.stative.mailbloom.ui.settings.MailSettingsScreen
import com.stative.mailbloom.ui.settings.NotificationsScreen
import com.stative.mailbloom.ui.settings.PrivacyScreen
import com.stative.mailbloom.ui.settings.SettingsScreen
import com.stative.mailbloom.ui.settings.SignatureScreen
import com.stative.mailbloom.ui.theme.MailTheme

private val PlainRoutes = setOf(Routes.COMPOSE)

private const val SlideMillis = 380
private const val FadeMillis = 220

/** Quick to leave, long to settle, like the system's own push. */
private fun screenSlide() = tween<IntOffset>(SlideMillis, easing = CubicBezierEasing(.32f, .72f, 0f, 1f))

/**
 * A destination on its own opaque ground, so two screens can slide past each other. The ground
 * runs to the edges; what's on it stays clear of cutouts and side bars.
 */
private fun NavGraphBuilder.screen(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) = composable(route, arguments) { entry ->
    // Mail being written sits on the plain color, everything built of cards on the grouped one.
    Box(
        Modifier
            .fillMaxSize()
            .background(if (route in PlainRoutes) MailTheme.colors.plain else MailTheme.colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) { content(entry) }
}

private val ToolbarRoutes = setOf(Routes.INBOX, Routes.MAIL_DETAIL)

/** Ignores a second tap while the first one's transition is still running. */
private fun NavController.back() {
    if (previousBackStackEntry != null) popBackStack()
}

private fun NavController.startOver(route: String) {
    navigate(route) { popUpTo(graph.id) { inclusive = true } }
}

/**
 * The single window: the theme's artwork, the screens on top of it, and the send status above
 * everything. There is no bottom navigation bar.
 */
@Composable
fun RootNavigation(
    viewModel: AppViewModel,
    language: AppLanguage,
    startsWithAccounts: Boolean,
    openMessageId: String?,
    onMessageOpened: () -> Unit,
) {
    val navController = rememberNavController()
    val hasAccounts by viewModel.hasAccounts.collectAsStateWithLifecycle()
    // NavHost resets its whole graph if the start destination changes, so it is read once.
    val start = remember { if (startsWithAccounts) Routes.INBOX else Routes.LANGUAGE }

    fun go(route: String) = navController.navigate(route) { launchSingleTop = true }
    fun back() = navController.back()

    // A tapped "new mail" notification.
    LaunchedEffect(openMessageId, hasAccounts) {
        if (openMessageId != null && hasAccounts) {
            go(Routes.mailDetail(openMessageId))
            onMessageOpened()
        }
    }

    val current by navController.currentBackStackEntryAsState()

    Box(Modifier.fillMaxSize().background(MailTheme.colors.bg)) {
        NavHost(
            modifier = Modifier.fillMaxSize(),
            navController = navController,
            startDestination = start,
            // As on an iPhone: a new screen slides over from the right while the one under it
            // drifts aside; writing comes up from below, and search simply appears.
            enterTransition = {
                when (targetState.destination.route) {
                    Routes.COMPOSE -> slideInVertically(screenSlide()) { it }
                    Routes.SEARCH -> fadeIn(tween(FadeMillis))
                    else -> slideInHorizontally(screenSlide()) { it }
                }
            },
            exitTransition = {
                when (targetState.destination.route) {
                    Routes.COMPOSE, Routes.SEARCH -> ExitTransition.KeepUntilTransitionsFinished
                    else -> slideOutHorizontally(screenSlide()) { -it / 4 }
                }
            },
            popEnterTransition = {
                when (initialState.destination.route) {
                    Routes.COMPOSE, Routes.SEARCH -> EnterTransition.None
                    else -> slideInHorizontally(screenSlide()) { -it / 4 }
                }
            },
            popExitTransition = {
                when (initialState.destination.route) {
                    Routes.COMPOSE -> slideOutVertically(screenSlide()) { it }
                    Routes.SEARCH -> fadeOut(tween(FadeMillis))
                    else -> slideOutHorizontally(screenSlide()) { it }
                }
            },
        ) {
            screen(Routes.LANGUAGE) {
                LanguagePickerScreen(
                    selected = language,
                    onSelect = viewModel::setLanguage,
                    onNext = { go(Routes.WELCOME) },
                )
            }
            screen(Routes.WELCOME) {
                WelcomeScreen(
                    onAddAccount = { go(Routes.setup("email", firstRun = true)) },
                    onManual = { go(Routes.setup("manual", firstRun = true)) },
                )
            }
            screen(
                Routes.SETUP,
                arguments = listOf(
                    navArgument("start") { type = NavType.StringType; defaultValue = "email" },
                    navArgument("firstRun") { type = NavType.BoolType; defaultValue = false },
                ),
            ) { entry ->
                val firstRun = entry.arguments?.getBoolean("firstRun") == true
                SetupScreen(
                    onBack = ::back,
                    onFinished = {
                        when {
                            !firstRun -> back()
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                                navController.startOver(Routes.NOTIFICATION_PERMISSION)
                            else -> navController.startOver(Routes.INBOX)
                        }
                    },
                )
            }
            screen(Routes.NOTIFICATION_PERMISSION) {
                NotificationPermissionScreen { allow ->
                    viewModel.setNotificationsEnabled(allow)
                    navController.startOver(Routes.INBOX)
                }
            }

            screen(Routes.INBOX) {
                InboxScreen(
                    onOpenMessage = { go(Routes.mailDetail(it)) },
                    onOpenDraft = { go(Routes.compose("draft", it)) },
                    onSearch = { go(Routes.SEARCH) },
                    onCompose = { go(Routes.compose()) },
                    onSettings = { go(Routes.SETTINGS) },
                    onAddAccount = { go(Routes.setup()) },
                    onMailboxes = { go(Routes.MAILBOXES) },
                )
            }
            screen(Routes.MAILBOXES) { entry ->
                // The message list's own view model: what is picked here is shown there.
                val inbox = remember(entry) { navController.getBackStackEntry(Routes.INBOX) }
                MailboxesScreen(onBack = ::back, viewModel = hiltViewModel(inbox))
            }
            screen(Routes.SEARCH) {
                SearchScreen(onBack = ::back, onOpenMessage = { go(Routes.mailDetail(it)) })
            }
            screen(Routes.MAIL_DETAIL, arguments = listOf(navArgument("messageId") { type = NavType.StringType })) {
                MailDetailScreen(
                    onReply = { go(Routes.compose("reply", it)) },
                    onForward = { go(Routes.compose("forward", it)) },
                    onBack = ::back,
                )
            }
            screen(
                Routes.COMPOSE,
                arguments = listOf(
                    navArgument("mode") { type = NavType.StringType; defaultValue = "new" },
                    navArgument("messageId") { type = NavType.StringType; defaultValue = "" },
                ),
            ) {
                ComposeScreen(onClose = ::back)
            }

            screen(Routes.SETTINGS) {
                SettingsScreen(
                    onBack = ::back,
                    onEditAccount = { go(Routes.account(it)) },
                    onAddAccount = { go(Routes.setup()) },
                    onMail = { go(Routes.MAIL_SETTINGS) },
                    onNotifications = { go(Routes.NOTIFICATIONS) },
                    onStorage = { go(Routes.STORAGE) },
                    onAppearance = { go(Routes.APPEARANCE) },
                    onLanguage = { go(Routes.LANGUAGE_SETTINGS) },
                    onPrivacy = { go(Routes.PRIVACY) },
                    onAbout = { go(Routes.ABOUT) },
                )
            }
            screen(Routes.ACCOUNT, arguments = listOf(navArgument("accountId") { type = NavType.StringType })) {
                AccountEditScreen(
                    onBack = ::back,
                    onSignature = { go(Routes.signature(it)) },
                    onRemovedLast = { navController.startOver(Routes.WELCOME) },
                )
            }
            screen(Routes.MAIL_SETTINGS) {
                MailSettingsScreen(onBack = ::back, onCategories = { go(Routes.CATEGORIES) }, onSignature = { go(Routes.signature()) })
            }
            screen(Routes.CATEGORIES) { CategoriesScreen(onBack = ::back) }
            screen(Routes.SIGNATURE, arguments = listOf(navArgument("accountId") { type = NavType.StringType; defaultValue = "" })) {
                SignatureScreen(onBack = ::back)
            }
            screen(Routes.NOTIFICATIONS) { NotificationsScreen(onBack = ::back) }
            screen(Routes.STORAGE) { StorageScreen(onBack = ::back) }
            screen(Routes.APPEARANCE) { AppearanceScreen(onBack = ::back) }
            screen(Routes.LANGUAGE_SETTINGS) { LanguageScreen(onBack = ::back) }
            screen(Routes.PRIVACY) { PrivacyScreen(onBack = ::back) }
            screen(Routes.ABOUT) {
                AboutScreen(onBack = ::back, onPrivacy = { go(Routes.PRIVACY) }, onLicenses = { go(Routes.LICENSES) })
            }
            screen(Routes.LICENSES) { LicensesScreen(onBack = ::back) }
        }

        SendStatus(
            viewModel = viewModel,
            onReopenDraft = { go(Routes.compose("draft", it)) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .widthIn(max = ContentMaxWidth)
                .padding(horizontal = 16.dp)
                // Clear of the toolbar on the message list and on a message.
                .padding(bottom = if (current?.destination?.route in ToolbarRoutes) 84.dp else 16.dp),
        )
    }
}
