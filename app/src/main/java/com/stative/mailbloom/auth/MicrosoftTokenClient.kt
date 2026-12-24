package com.stative.mailbloom.auth

import com.stative.mailbloom.discovery.HttpsClient
import java.io.IOException
import javax.inject.Inject
import javax.inject.Qualifier
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The Entra application (client) id, `BuildConfig.MS_CLIENT_ID`; may be empty. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class MicrosoftClientId

/** [errorCode] is the OAuth `error` value when Microsoft rejected the request. */
class MicrosoftAuthException(message: String, val errorCode: String? = null) : Exception(message)

internal object MicrosoftEndpoints {
    const val AUTHORIZE = "https://login.microsoftonline.com/common/oauth2/v2.0/authorize"
    const val TOKEN = "https://login.microsoftonline.com/common/oauth2/v2.0/token"
    const val REDIRECT_URI = "com.stative.mailbloom://oauth"
    const val SCOPES = "openid email profile offline_access " +
        "https://outlook.office.com/IMAP.AccessAsUser.All https://outlook.office.com/SMTP.Send"
}

class TokenResponse(
    val accessToken: String,
    val refreshToken: String?,
    val expiresInSeconds: Long,
    val idToken: String?,
)

/** Token endpoint calls of a public client (no client secret). Never logs anything. */
class MicrosoftTokenClient @Inject constructor(
    private val http: HttpsClient,
    @MicrosoftClientId private val clientId: String,
) {

    suspend fun exchangeCode(code: String, codeVerifier: String): TokenResponse = request(
        mapOf(
            "grant_type" to "authorization_code",
            "code" to code,
            "redirect_uri" to MicrosoftEndpoints.REDIRECT_URI,
            "code_verifier" to codeVerifier,
        ),
    )

    suspend fun refresh(refreshToken: String): TokenResponse = request(
        mapOf("grant_type" to "refresh_token", "refresh_token" to refreshToken),
    )

    /** Throws [IOException] when Microsoft can't be reached, [MicrosoftAuthException] when it
     * says no. */
    private suspend fun request(fields: Map<String, String>): TokenResponse {
        val response = http.postForm(
            MicrosoftEndpoints.TOKEN,
            mapOf("client_id" to clientId, "scope" to MicrosoftEndpoints.SCOPES) + fields,
        ) ?: throw IOException("Could not reach Microsoft")
        if (response.status >= 500) throw IOException("Microsoft sign-in is unavailable (${response.status})")

        val json = runCatching { Json.parseToJsonElement(response.body).jsonObject }.getOrNull()
            ?: throw MicrosoftAuthException("Unexpected answer from Microsoft (${response.status})")
        val accessToken = json.string("access_token")
        if (response.status != 200 || accessToken == null) {
            val error = json.string("error")
            val description = json.string("error_description")?.lineSequence()?.firstOrNull()
            throw MicrosoftAuthException(description ?: error ?: "Sign-in failed (${response.status})", error)
        }
        return TokenResponse(
            accessToken = accessToken,
            refreshToken = json.string("refresh_token"),
            expiresInSeconds = json.string("expires_in")?.toLongOrNull() ?: DEFAULT_LIFETIME_SECONDS,
            idToken = json.string("id_token"),
        )
    }

    private fun JsonObject.string(key: String): String? = get(key)?.jsonPrimitive?.contentOrNull

    private companion object {
        const val DEFAULT_LIFETIME_SECONDS = 3_600L
    }
}
