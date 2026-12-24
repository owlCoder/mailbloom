package com.stative.mailbloom.auth

import com.stative.mailbloom.mail.MailError
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Hands out valid access tokens for OAuth accounts, refreshing them as needed. Access tokens
 * live in memory only; refresh tokens only in [OAuthStore].
 */
@Singleton
class MicrosoftTokenProvider @Inject constructor(
    private val store: OAuthStore,
    private val client: MicrosoftTokenClient,
) {

    private class AccessToken(val value: String, val expiresAtMillis: Long)

    private val cache = ConcurrentHashMap<String, AccessToken>()
    private val locks = ConcurrentHashMap<String, Mutex>()

    /** Stores the tokens of a fresh sign-in for [accountId]. */
    fun remember(accountId: String, signedIn: SignedIn) {
        store.saveRefreshToken(accountId, signedIn.refreshToken)
        cache[accountId] = AccessToken(signedIn.accessToken, signedIn.expiresAtMillis)
    }

    /** Drops the in-memory token of a removed account. */
    fun forget(accountId: String) {
        cache.remove(accountId)
    }

    /** Null if the account has no sign-in. Throws [MailError.AuthenticationFailed] when the
     * user has to sign in again and [MailError.ConnectionFailed] when Microsoft is
     * unreachable. */
    suspend fun accessToken(accountId: String): String? = locks.computeIfAbsent(accountId) { Mutex() }.withLock {
        cache[accountId]
            ?.takeIf { it.expiresAtMillis - System.currentTimeMillis() > EXPIRY_MARGIN_MS }
            ?.let { return@withLock it.value }
        val refreshToken = store.getRefreshToken(accountId) ?: return@withLock null
        val response = try {
            client.refresh(refreshToken)
        } catch (e: MicrosoftAuthException) {
            throw MailError.AuthenticationFailed(e)
        } catch (e: IOException) {
            throw MailError.ConnectionFailed(e)
        }
        // The account may have been removed while the request was in flight.
        if (store.getRefreshToken(accountId) == null) return@withLock null
        response.refreshToken?.let { store.saveRefreshToken(accountId, it) }
        cache[accountId] = AccessToken(
            response.accessToken,
            System.currentTimeMillis() + response.expiresInSeconds * 1_000,
        )
        response.accessToken
    }

    private companion object {
        const val EXPIRY_MARGIN_MS = 5 * 60_000L
    }
}
