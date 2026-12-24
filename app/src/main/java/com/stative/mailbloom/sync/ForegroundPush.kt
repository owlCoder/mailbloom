package com.stative.mailbloom.sync

import com.stative.mailbloom.auth.AccountCredentials
import com.stative.mailbloom.data.local.dao.AccountDao
import com.stative.mailbloom.data.local.dao.FolderDao
import com.stative.mailbloom.data.local.entity.AccountEntity
import com.stative.mailbloom.data.local.entity.FolderType
import com.stative.mailbloom.data.repository.SyncRepository
import com.stative.mailbloom.mail.ImapClient
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Instant mail while the app is open: one IMAP IDLE connection per account whose server
 * supports it (probed when the account was added, see
 * `ImapClient.testConnectionWithIdleProbe`). `MailApp` runs [watch] only while the app is
 * visible, so there is no service and no notification; in the background the periodic
 * [MailSyncWorker] and the sync alarms take over.
 */
@Singleton
class ForegroundPush @Inject constructor(
    private val imapClient: ImapClient,
    private val credentials: AccountCredentials,
    private val accountDao: AccountDao,
    private val folderDao: FolderDao,
    private val syncRepository: SyncRepository,
) {

    /** Follows the account list until cancelled; a change restarts the connections. */
    suspend fun watch() {
        accountDao.getActiveAccounts()
            .map { accounts -> accounts.filter { it.supportsIdle } }
            .distinctUntilChanged()
            .collectLatest { accounts ->
                coroutineScope {
                    accounts.forEach { account -> launch { idleOnInbox(account) } }
                }
            }
    }

    /** Only the inbox: watching every folder would multiply open sockets for little gain. */
    private suspend fun idleOnInbox(account: AccountEntity) {
        val inboxName = folderDao.getFolderOnceByType(account.id, FolderType.INBOX)?.remoteName ?: "INBOX"
        imapClient.idleLoop(
            account = account,
            password = { credentials.incoming(account) },
            folderName = inboxName,
            // On its own short-lived connection (normal timeouts), not the IDLE one: a
            // stalled fetch must fail fast rather than hang on the long IDLE read timeout
            // while holding the account's sync lock.
            onChange = { runCatching { syncRepository.syncInbox(account.id) } },
        )
    }
}
