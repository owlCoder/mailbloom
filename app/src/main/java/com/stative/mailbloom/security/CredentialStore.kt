package com.stative.mailbloom.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.stative.mailbloom.auth.OAuthStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.security.GeneralSecurityException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keystore-backed encrypted storage for account passwords and OAuth refresh tokens.
 *
 * Mailbloom has no backend: this is the only place credentials are persisted, and they never
 * leave the device except to the mail server / identity provider they belong to. Backed by
 * Jetpack Security's [EncryptedSharedPreferences] — keys are encrypted with AES256-SIV, values
 * with AES256-GCM, and both are wrapped by a Keystore-resident [MasterKey], so the underlying
 * prefs file on disk is never plaintext.
 *
 * One shared prefs file for all accounts, with per-account key namespacing, since Android
 * pays a fixed Keystore/Tink setup cost per EncryptedSharedPreferences instance.
 */
@Singleton
class CredentialStore @Inject constructor(@ApplicationContext private val context: Context) : OAuthStore {

    /** Lazy: the Keystore setup is slow and this is injected into ViewModels on the main thread. */
    private val prefs: SharedPreferences by lazy {
        try {
            open()
        } catch (e: GeneralSecurityException) {
            recreate()
        } catch (e: IOException) {
            recreate()
        }
    }

    private fun open(): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            context,
            PREFS_FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    /** A file whose Keystore key is gone (restored from a backup, broken keystore) can never
     * be read again and would crash the app on every start; dropping it only costs the user
     * signing in again. */
    private fun recreate(): SharedPreferences {
        context.deleteSharedPreferences(PREFS_FILE_NAME)
        return open()
    }

    fun saveImapPassword(accountId: String, password: String) {
        prefs.edit().putString(imapKey(accountId), password).apply()
    }

    fun getImapPassword(accountId: String): String? = prefs.getString(imapKey(accountId), null)

    fun saveSmtpPassword(accountId: String, password: String) {
        prefs.edit().putString(smtpKey(accountId), password).apply()
    }

    fun getSmtpPassword(accountId: String): String? = prefs.getString(smtpKey(accountId), null)

    override fun getRefreshToken(accountId: String): String? = prefs.getString(refreshKey(accountId), null)

    override fun saveRefreshToken(accountId: String, token: String) {
        prefs.edit().putString(refreshKey(accountId), token).apply()
    }

    override fun getPendingSignIn(): String? = prefs.getString(PENDING_SIGN_IN_KEY, null)

    override fun savePendingSignIn(value: String?) {
        prefs.edit().putString(PENDING_SIGN_IN_KEY, value).apply()
    }

    fun deletePasswords(accountId: String) {
        prefs.edit()
            .remove(imapKey(accountId))
            .remove(smtpKey(accountId))
            .apply()
    }

    fun deleteCredentials(accountId: String) {
        prefs.edit()
            .remove(imapKey(accountId))
            .remove(smtpKey(accountId))
            .remove(refreshKey(accountId))
            .apply()
    }

    private fun imapKey(accountId: String) = "imap_pw_$accountId"

    private fun smtpKey(accountId: String) = "smtp_pw_$accountId"

    private fun refreshKey(accountId: String) = "oauth_refresh_$accountId"

    private companion object {
        const val PREFS_FILE_NAME = "mailbloom_credentials"
        const val PENDING_SIGN_IN_KEY = "oauth_pending"
    }
}
