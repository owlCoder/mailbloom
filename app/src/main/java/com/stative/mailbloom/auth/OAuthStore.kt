package com.stative.mailbloom.auth

/** Secret storage OAuth needs; implemented by
 * [com.stative.mailbloom.security.CredentialStore] (Keystore-encrypted). */
interface OAuthStore {
    fun getRefreshToken(accountId: String): String?
    fun saveRefreshToken(accountId: String, token: String)

    /** The one sign-in currently waiting for its browser redirect. Persisted because the
     * process may be killed while the user is in the browser. */
    fun getPendingSignIn(): String?
    fun savePendingSignIn(value: String?)
}
