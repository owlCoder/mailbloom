package com.stative.mailbloom.auth

import com.stative.mailbloom.discovery.formEncode
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Result of a completed sign-in; pass it to
 * [com.stative.mailbloom.data.repository.AccountRepository.saveMicrosoftAccount]. */
data class SignedIn(
    val email: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMillis: Long,
) {
    /** Keeps the tokens out of logs and crash reports. */
    override fun toString() = "SignedIn(email=$email)"
}

/**
 * OAuth2 authorization code flow with PKCE against the Microsoft identity platform, for IMAP
 * and SMTP (Outlook.com no longer accepts passwords there). Open [authorizationUrl] in the
 * browser and hand the `com.stative.mailbloom://oauth` redirect to [completeSignIn].
 */
@Singleton
class MicrosoftAuth @Inject constructor(
    @MicrosoftClientId private val clientId: String,
    private val store: OAuthStore,
    private val tokenClient: MicrosoftTokenClient,
) {

    val isConfigured: Boolean get() = clientId.isNotBlank()

    fun authorizationUrl(email: String): String {
        check(isConfigured) { "Microsoft sign-in is not configured" }
        val state = randomToken()
        val verifier = randomToken()
        val address = email.trim()
        store.savePendingSignIn(
            JsonObject(
                mapOf(
                    "state" to JsonPrimitive(state),
                    "verifier" to JsonPrimitive(verifier),
                    "email" to JsonPrimitive(address),
                    "createdAt" to JsonPrimitive(System.currentTimeMillis().toString()),
                ),
            ).toString(),
        )
        val query = formEncode(
            mapOf(
                "client_id" to clientId,
                "response_type" to "code",
                "response_mode" to "query",
                "redirect_uri" to MicrosoftEndpoints.REDIRECT_URI,
                "scope" to MicrosoftEndpoints.SCOPES,
                "state" to state,
                "code_challenge" to challengeFor(verifier),
                "code_challenge_method" to "S256",
                "login_hint" to address,
                "prompt" to "select_account",
            ),
        )
        return "${MicrosoftEndpoints.AUTHORIZE}?$query"
    }

    suspend fun completeSignIn(redirectUri: String): Result<SignedIn> {
        val params = redirectParameters(redirectUri) ?: return failure("Not a sign-in redirect")
        val pending = store.getPendingSignIn()
            ?.let { runCatching { Json.parseToJsonElement(it).jsonObject }.getOrNull() }
            ?: return failure("No sign-in in progress")

        // A redirect with the wrong state is someone else's: reject it and leave the real
        // sign-in waiting.
        val state = pending.string("state").orEmpty()
        if (state.isEmpty() || !MessageDigest.isEqual(state.toByteArray(), params["state"].orEmpty().toByteArray())) {
            return failure("Sign-in response does not match the request")
        }
        store.savePendingSignIn(null) // one use only

        val createdAt = pending.string("createdAt")?.toLongOrNull() ?: 0L
        if (System.currentTimeMillis() - createdAt > PENDING_LIFETIME_MS) return failure("Sign-in expired, try again")
        params["error"]?.let {
            return Result.failure(MicrosoftAuthException(params["error_description"] ?: it, it))
        }
        val code = params["code"] ?: return failure("Sign-in response has no code")

        return try {
            val tokens = tokenClient.exchangeCode(code, pending.string("verifier").orEmpty())
            val refreshToken = tokens.refreshToken ?: return failure("Microsoft granted no offline access")
            Result.success(
                SignedIn(
                    email = emailFrom(tokens.idToken, pending.string("email").orEmpty()),
                    accessToken = tokens.accessToken,
                    refreshToken = refreshToken,
                    expiresAtMillis = System.currentTimeMillis() + tokens.expiresInSeconds * 1_000,
                ),
            )
        } catch (e: MicrosoftAuthException) {
            Result.failure(e)
        } catch (e: IOException) {
            Result.failure(e)
        }
    }

    private fun failure(message: String): Result<SignedIn> = Result.failure(MicrosoftAuthException(message))

    private fun JsonObject.string(key: String): String? = get(key)?.jsonPrimitive?.contentOrNull

    private fun redirectParameters(redirectUri: String): Map<String, String>? = runCatching {
        val uri = URI(redirectUri)
        val expected = URI(MicrosoftEndpoints.REDIRECT_URI)
        if (!uri.scheme.equals(expected.scheme, ignoreCase = true) || uri.authority != expected.authority) return null
        uri.rawQuery.orEmpty().split('&').filter { it.isNotEmpty() }.associate { pair ->
            URLDecoder.decode(pair.substringBefore('='), "UTF-8") to
                URLDecoder.decode(pair.substringAfter('=', ""), "UTF-8")
        }
    }.getOrNull()

    /** The mailbox address of whoever actually signed in — the account picker allows a
     * different one than [typed]. The id token comes straight from the token endpoint over
     * TLS, so its claims are read without checking the signature (OpenID Connect 3.1.3.7). */
    private fun emailFrom(idToken: String?, typed: String): String {
        val claims = runCatching {
            val payload = Base64.getUrlDecoder().decode(idToken!!.split('.')[1])
            Json.parseToJsonElement(String(payload, Charsets.UTF_8)).jsonObject
        }.getOrNull() ?: return typed
        val candidates = listOfNotNull(claims.string("preferred_username"), claims.string("email"))
            .filter { '@' in it }
        return if (candidates.any { it.equals(typed, ignoreCase = true) }) typed else candidates.firstOrNull() ?: typed
    }

    private fun randomToken(): String {
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    internal fun challengeFor(verifier: String): String = Base64.getUrlEncoder().withoutPadding()
        .encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))

    private companion object {
        const val PENDING_LIFETIME_MS = 30 * 60_000L
    }
}
