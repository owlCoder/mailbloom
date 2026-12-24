package com.stative.mailbloom.data.repository

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.stative.mailbloom.auth.MicrosoftTokenProvider
import com.stative.mailbloom.auth.SignedIn
import com.stative.mailbloom.data.local.dao.AccountDao
import com.stative.mailbloom.data.local.dao.AttachmentDao
import com.stative.mailbloom.data.local.dao.CategoryDao
import com.stative.mailbloom.data.local.dao.CategoryRuleDao
import com.stative.mailbloom.data.local.dao.MessageDao
import com.stative.mailbloom.data.local.dao.SwipeActionConfigDao
import com.stative.mailbloom.data.local.entity.AccountEntity
import com.stative.mailbloom.data.local.entity.CategoryEntity
import com.stative.mailbloom.data.local.entity.CategoryMatcher
import com.stative.mailbloom.data.local.entity.CategoryRuleEntity
import com.stative.mailbloom.data.local.entity.SwipeActionConfigEntity
import com.stative.mailbloom.di.ApplicationScope
import com.stative.mailbloom.discovery.AuthKind
import com.stative.mailbloom.discovery.ProviderCatalog
import com.stative.mailbloom.discovery.ProviderId
import com.stative.mailbloom.mail.AttachmentCache
import com.stative.mailbloom.mail.ImapClient
import com.stative.mailbloom.mail.MailError
import com.stative.mailbloom.mail.SmtpClient
import com.stative.mailbloom.security.CredentialStore
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Account CRUD + connection-verification facade for the Add-Account and Settings screens.
 * Separate from [MailRepository] (which is scoped to Inbox/Detail/Compose/Search's read
 * needs) since this owns account/category/rule/swipe-config *writes*, credential storage, and
 * IMAP connection testing. Scheduling background sync stays with the caller.
 */
interface AccountRepository {
    fun observeAccounts(): Flow<List<AccountEntity>>
    suspend fun getAccountOnce(accountId: String): AccountEntity?
    suspend fun testConnection(account: AccountEntity, imapPassword: String): Result<Unit>
    suspend fun testConnectionWithIdleProbe(account: AccountEntity, imapPassword: String): Result<Boolean>
    suspend fun saveAccount(account: AccountEntity, imapPassword: String, smtpPassword: String)

    /** Saves changed account settings (name, signature, interval…) without touching its
     * stored password or sign-in. */
    suspend fun updateAccount(account: AccountEntity)

    /** Creates the account for a completed Microsoft sign-in — or, if one with that address
     * exists, renews its sign-in — after verifying that IMAP and SMTP accept the token. Fails
     * with [MailError] (Outlook.com has IMAP switched off by default). The caller schedules
     * sync and triggers the first refresh, as after [saveAccount]. */
    suspend fun saveMicrosoftAccount(
        signedIn: SignedIn,
        displayName: String,
        syncIntervalMinutes: Int = 15,
    ): Result<AccountEntity>

    suspend fun deleteAccount(account: AccountEntity)

    fun observeAllCategories(): Flow<List<CategoryEntity>>
    fun observeRulesForCategory(categoryId: String): Flow<List<CategoryRuleEntity>>
    suspend fun saveCategory(category: CategoryEntity)
    suspend fun deleteCategory(category: CategoryEntity)
    suspend fun saveRule(rule: CategoryRuleEntity)
    suspend fun deleteRule(rule: CategoryRuleEntity)

    /** Creates a category together with its initial rules in one step — so a new category
     * can be given rules in the same sheet it's created in, instead of save-then-reopen. */
    suspend fun saveCategoryWithRules(category: CategoryEntity, rules: List<CategoryRuleEntity>)

    fun observeSwipeConfig(accountId: String): Flow<SwipeActionConfigEntity?>
    suspend fun saveSwipeConfig(config: SwipeActionConfigEntity)
}

/** How much of each body BODY-rules are evaluated against when re-categorizing — matches
 * are overwhelmingly near the top, and this keeps the walk from reading whole bodies. */
private const val RULE_BODY_CHARS = 20_000
private const val RECATEGORIZE_PAGE_SIZE = 200

@Singleton
class DefaultAccountRepository @Inject constructor(
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val categoryRuleDao: CategoryRuleDao,
    private val swipeActionConfigDao: SwipeActionConfigDao,
    private val credentialStore: CredentialStore,
    private val imapClient: ImapClient,
    private val messageDao: MessageDao,
    private val smtpClient: SmtpClient,
    private val tokens: MicrosoftTokenProvider,
    private val attachmentDao: AttachmentDao,
    private val attachmentCache: AttachmentCache,
    @ApplicationScope private val appScope: CoroutineScope,
) : AccountRepository {

    /** Serializes [recategorizeCachedMail] runs — rapid rule edits would otherwise walk and
     * rewrite the same rows concurrently, with the older rule set possibly finishing last. */
    private val recategorizeMutex = Mutex()

    override fun observeAccounts(): Flow<List<AccountEntity>> = accountDao.getAllAccounts()

    override suspend fun getAccountOnce(accountId: String): AccountEntity? =
        accountDao.getAccountOnce(accountId)

    override suspend fun testConnection(account: AccountEntity, imapPassword: String): Result<Unit> =
        testConnectionWithIdleProbe(account, imapPassword).map { }

    override suspend fun testConnectionWithIdleProbe(account: AccountEntity, imapPassword: String): Result<Boolean> {
        val secret = if (account.authKind == AuthKind.MICROSOFT_OAUTH) {
            try {
                tokens.accessToken(account.id)
                    ?: return Result.failure(MailError.Unknown(IllegalStateException("Not signed in")))
            } catch (e: MailError) {
                return Result.failure(e)
            }
        } else {
            imapPassword
        }
        return imapClient.testConnectionWithIdleProbe(account, secret)
    }

    override suspend fun saveAccount(account: AccountEntity, imapPassword: String, smtpPassword: String) {
        // Credentials first: the account row is what wakes the IDLE service up.
        if (account.authKind != AuthKind.MICROSOFT_OAUTH) {
            credentialStore.saveImapPassword(account.id, imapPassword)
            credentialStore.saveSmtpPassword(account.id, smtpPassword)
        }
        accountDao.upsert(account)
    }

    override suspend fun updateAccount(account: AccountEntity) = accountDao.upsert(account)

    override suspend fun saveMicrosoftAccount(
        signedIn: SignedIn,
        displayName: String,
        syncIntervalMinutes: Int,
    ): Result<AccountEntity> {
        val accounts = accountDao.getAllAccounts().first()
        val existing = accounts.find { it.emailAddress.equals(signedIn.email, ignoreCase = true) }
        val settings = ProviderCatalog.settings(ProviderId.OUTLOOK, signedIn.email.substringAfter('@'))
        val base = existing ?: AccountEntity(
            id = UUID.randomUUID().toString(),
            displayName = displayName.trim().ifEmpty { signedIn.email.substringBefore('@') },
            emailAddress = signedIn.email,
            imapHost = settings.imap.host,
            imapPort = settings.imap.port,
            imapSecurity = settings.imap.security,
            smtpHost = settings.smtp.host,
            smtpPort = settings.smtp.port,
            smtpSecurity = settings.smtp.security,
            username = signedIn.email,
            syncIntervalMinutes = syncIntervalMinutes,
            supportsIdle = false,
            isActive = true,
            sortOrder = accounts.size,
            createdAt = System.currentTimeMillis(),
            authKind = AuthKind.MICROSOFT_OAUTH,
        )
        val account = base.copy(
            imapHost = settings.imap.host,
            imapPort = settings.imap.port,
            imapSecurity = settings.imap.security,
            smtpHost = settings.smtp.host,
            smtpPort = settings.smtp.port,
            smtpSecurity = settings.smtp.security,
            username = signedIn.email,
            authKind = AuthKind.MICROSOFT_OAUTH,
        )

        val supportsIdle = imapClient.testConnectionWithIdleProbe(account, signedIn.accessToken)
            .getOrElse { return Result.failure(it) }
        smtpClient.testConnection(account, signedIn.accessToken)
            .onFailure { return Result.failure(it) }

        val saved = account.copy(supportsIdle = supportsIdle)
        credentialStore.deletePasswords(saved.id)
        tokens.remember(saved.id, signedIn)
        accountDao.upsert(saved)
        return Result.success(saved)
    }

    override suspend fun deleteAccount(account: AccountEntity) {
        val cachedMessageIds = attachmentDao.getMessageIdsForAccount(account.id)
        tokens.forget(account.id)
        credentialStore.deleteCredentials(account.id)
        accountDao.delete(account)
        attachmentCache.deleteForMessages(cachedMessageIds)
    }

    override fun observeAllCategories(): Flow<List<CategoryEntity>> = categoryDao.getAllCategories()

    override fun observeRulesForCategory(categoryId: String): Flow<List<CategoryRuleEntity>> =
        categoryRuleDao.getRulesForCategory(categoryId)

    override suspend fun saveCategory(category: CategoryEntity) = categoryDao.upsert(category)

    override suspend fun deleteCategory(category: CategoryEntity) {
        categoryRuleDao.deleteAllForCategory(category.id)
        categoryDao.delete(category)
        recategorizeCachedMail()
    }

    override suspend fun saveRule(rule: CategoryRuleEntity) {
        categoryRuleDao.upsert(rule)
        recategorizeCachedMail()
    }

    override suspend fun deleteRule(rule: CategoryRuleEntity) {
        categoryRuleDao.delete(rule)
        recategorizeCachedMail()
    }

    override suspend fun saveCategoryWithRules(category: CategoryEntity, rules: List<CategoryRuleEntity>) {
        categoryDao.upsert(category)
        if (rules.isNotEmpty()) {
            categoryRuleDao.upsertAll(rules)
            recategorizeCachedMail()
        }
    }

    /** Re-runs the rules over mail that's already cached. Sync only categorizes messages as
     * they arrive, so without this a new or changed rule did nothing visible until the next
     * new mail happened to match it — and a deleted rule's messages stayed categorized. On
     * the application scope: it should finish even if the Settings screen is left. */
    private fun recategorizeCachedMail() {
        appScope.launch {
            recategorizeMutex.withLock {
                for (account in accountDao.getAllAccounts().first()) {
                    val rules = categoryRuleDao.getRulesForAccountOnce(account.id)
                    var offset = 0
                    while (true) {
                        val rows = messageDao.getCategorizableRows(account.id, RULE_BODY_CHARS, RECATEGORIZE_PAGE_SIZE, offset)
                        if (rows.isEmpty()) break
                        for (row in rows) {
                            val categoryId = CategoryMatcher.categorize(row.fromName, row.fromAddress, row.subject, row.bodyHead, rules)
                            if (categoryId != row.categoryId) messageDao.setCategory(row.id, categoryId)
                        }
                        offset += rows.size
                    }
                }
            }
        }
    }

    override fun observeSwipeConfig(accountId: String): Flow<SwipeActionConfigEntity?> =
        swipeActionConfigDao.getConfigForAccount(accountId)

    override suspend fun saveSwipeConfig(config: SwipeActionConfigEntity) =
        swipeActionConfigDao.upsert(config)
}
