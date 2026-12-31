package com.stative.mailbloom.sync

import com.stative.mailbloom.data.repository.LaterActions
import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import com.stative.mailbloom.data.repository.AccountRepository
import com.stative.mailbloom.data.repository.SyncRepository
import com.stative.mailbloom.di.ApplicationScope
import javax.inject.Inject

/**
 * Fires the exact per-account sync alarm (see [MailAlarmScheduler]) and, on
 * device boot, app update or a newly allowed exact alarm, re-arms alarms for all accounts. Each fire syncs
 * the account and re-arms the next interval so the chain survives OEM killers.
 */
@AndroidEntryPoint
class MailSyncAlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var syncRepository: SyncRepository
    @Inject lateinit var accountRepository: AccountRepository
    @Inject lateinit var alarmScheduler: MailAlarmScheduler
    @Inject lateinit var syncScheduler: SyncScheduler
    @Inject lateinit var later: LaterActions
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        appScope.launch {
            try {
                when (intent.action) {
                    Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
                    AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
                    -> {
                        // Re-arm after a reboot or update, and as exact once that is allowed.
                        val accounts = accountRepository.observeAccounts().first()
                        alarmScheduler.rescheduleAll(accounts.map { it.id to it.syncIntervalMinutes })
                        later.rearm()
                    }
                    ACTION_SYNC -> {
                        val accountId = intent.getStringExtra(EXTRA_ACCOUNT_ID)
                        val account = accountId?.let { accountRepository.getAccountOnce(it) }
                        if (account != null) {
                            // Re-arm first so a sync failure can't break the chain.
                            alarmScheduler.scheduleFor(account.id, account.syncIntervalMinutes)
                            syncWithinBroadcastBudget(account.id)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Nothing to report to; an uncaught exception here would crash the app.
            } finally {
                pending.finish()
            }
        }
    }

    /** Only the inbox: in Doze the network is open for a few seconds after an alarm, and the
     * periodic worker covers the other folders. Alarm broadcasts are delivered as foreground broadcasts, so this receiver has ~10s
     * before the system reports an ANR and kills the process — while a full account sync on a
     * slow server can take longer. The sync itself runs on the application scope (it
     * keeps going past this receiver), and if it hasn't finished within the budget the work
     * is also handed to WorkManager, which can hold the process alive properly. */
    private suspend fun syncWithinBroadcastBudget(accountId: String) {
        val sync = appScope.launch { runCatching { syncRepository.syncInbox(accountId) } }
        val finished = withTimeoutOrNull(BROADCAST_BUDGET_MS) { sync.join() } != null
        if (!finished) syncScheduler.syncNow(accountId)
    }

    companion object {
        const val ACTION_SYNC = "com.stative.mailbloom.SYNC_ALARM"
        const val EXTRA_ACCOUNT_ID = "account_id"
        private const val BROADCAST_BUDGET_MS = 8_000L
    }
}
