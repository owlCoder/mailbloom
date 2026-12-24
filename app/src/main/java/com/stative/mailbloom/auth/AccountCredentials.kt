package com.stative.mailbloom.auth

import com.stative.mailbloom.data.local.entity.AccountEntity
import com.stative.mailbloom.discovery.AuthKind
import com.stative.mailbloom.security.CredentialStore
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The secret to log an account in with: its stored password, or for OAuth accounts a current
 * access token. Null when there is none. Can throw [com.stative.mailbloom.mail.MailError]
 * (token refresh needs the network and may be refused).
 */
@Singleton
class AccountCredentials @Inject constructor(
    private val credentialStore: CredentialStore,
    private val tokens: MicrosoftTokenProvider,
) {

    suspend fun incoming(account: AccountEntity): String? =
        if (account.authKind == AuthKind.MICROSOFT_OAUTH) {
            tokens.accessToken(account.id)
        } else {
            credentialStore.getImapPassword(account.id)
        }

    suspend fun outgoing(account: AccountEntity): String? =
        if (account.authKind == AuthKind.MICROSOFT_OAUTH) {
            tokens.accessToken(account.id)
        } else {
            credentialStore.getSmtpPassword(account.id)
        }
}
