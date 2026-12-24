package com.stative.mailbloom

import com.stative.mailbloom.data.repository.LaterActions
import com.stative.mailbloom.ui.components.LocalPreviewLines
import com.stative.mailbloom.ui.lock.LockScreen
import com.stative.mailbloom.security.LockGate
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import android.view.WindowManager
import android.os.SystemClock
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.stative.mailbloom.core.local.AppIconSwitcher
import com.stative.mailbloom.data.local.dao.AccountDao
import com.stative.mailbloom.sync.IdleSyncService
import com.stative.mailbloom.sync.NewMailNotifier
import com.stative.mailbloom.sync.SyncScheduler
import com.stative.mailbloom.ui.account.OAuthRedirects
import com.stative.mailbloom.ui.components.LocalAppIcon
import com.stative.mailbloom.ui.components.splashTheme
import com.stative.mailbloom.ui.i18n.LocalAppLanguage
import com.stative.mailbloom.ui.i18n.LocalStrings
import com.stative.mailbloom.ui.i18n.stringsFor
import com.stative.mailbloom.ui.navigation.AppViewModel
import com.stative.mailbloom.ui.navigation.RootNavigation
import com.stative.mailbloom.ui.theme.MailbloomTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject lateinit var accountDao: AccountDao
    @Inject lateinit var syncScheduler: SyncScheduler
    @Inject lateinit var lockGate: LockGate
    @Inject lateinit var later: LaterActions

    private val appViewModel: AppViewModel by viewModels()

    /** The message of a tapped "new mail" notification, until it has been opened. */
    private var openMessageId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        splash.setKeepOnScreenCondition { !appViewModel.ready }

        // A recreated activity gets the same intent again; acting on it twice would reopen
        // the message or replay a sign-in redirect.
        if (savedInstanceState == null) handle(intent)
        keepPushAlive()
        rearmSync()
        hideFromRecentsWhileLockable()

        setContent {
            val appearance by appViewModel.appearance.collectAsStateWithLifecycle()
            val language by appViewModel.language.collectAsStateWithLifecycle()
            val appIcon by appViewModel.appIcon.collectAsStateWithLifecycle()
            val startsWithAccounts by appViewModel.startsWithAccounts.collectAsStateWithLifecycle()

            val look = appearance ?: return@setContent
            val chosen = language ?: return@setContent
            val hasAccounts = startsWithAccounts ?: return@setContent
            val icon = appIcon ?: return@setContent
            val locked = appViewModel.locked.collectAsStateWithLifecycle().value ?: return@setContent
            val previewLines = appViewModel.previewLines.collectAsStateWithLifecycle().value ?: return@setContent
            // Keeps the back stack and what was typed while the lock screen stands in its place.
            val behindLock = rememberSaveableStateHolder()

            MailbloomTheme(look) {
                CompositionLocalProvider(
                    LocalStrings provides stringsFor(chosen),
                    LocalAppLanguage provides chosen,
                    LocalAppIcon provides icon,
                    LocalPreviewLines provides previewLines,
                ) {
                    if (locked) {
                        LockScreen(onUnlocked = appViewModel::unlock)
                    } else {
                        behindLock.SaveableStateProvider("app") {
                            RootNavigation(
                                viewModel = appViewModel,
                                language = chosen,
                                startsWithAccounts = hasAccounts,
                                openMessageId = openMessageId,
                                onMessageOpened = { openMessageId = null },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        lockGate.comeBack(SystemClock.elapsedRealtime())
        super.onStart()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) lockGate.leave(SystemClock.elapsedRealtime())
        // The home screen icon changes only now, so the switch never pulls the app from under the user.
        val icon = appViewModel.appIcon.value ?: return
        if (isChangingConfigurations || !AppIconSwitcher.apply(this, icon)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) splashScreen.setSplashScreenTheme(icon.splashTheme)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    /** With the app lock on, the task switcher must not show the mail it is guarding. */
    private fun hideFromRecentsWhileLockable() {
        lifecycleScope.launch {
            appViewModel.lockEnabled.collect { enabled ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    setRecentsScreenshotEnabled(!enabled)
                } else if (enabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }
    }

    private fun handle(intent: Intent?) {
        OAuthRedirects.offer(intent)
        intent?.getStringExtra(NewMailNotifier.EXTRA_MESSAGE_ID)?.let { openMessageId = it }
    }

    /**
     * Runs the IDLE service while the app is visible and an account supports IDLE. Tied to
     * STARTED because the service stops itself after the app has been in the background for a
     * while, and coming back doesn't run onCreate again.
     */
    private fun keepPushAlive() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                accountDao.getActiveAccounts()
                    .map { accounts -> accounts.any { it.supportsIdle } }
                    .distinctUntilChanged()
                    .collect { hasIdleAccount ->
                        if (hasIdleAccount) {
                            runCatching {
                                ContextCompat.startForegroundService(
                                    this@MainActivity,
                                    Intent(this@MainActivity, IdleSyncService::class.java),
                                )
                            }
                        }
                    }
            }
        }
    }

    /** Puts the periodic sync back if the system dropped it; a no-op when it is in place. */
    private fun rearmSync() {
        lifecycleScope.launch {
            syncScheduler.rescheduleAll(accountDao.getActiveAccounts().first())
            later.rearm()
        }
    }
}
