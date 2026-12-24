package com.stative.mailbloom.auth

import com.stative.mailbloom.discovery.HttpResponse
import com.stative.mailbloom.discovery.HttpsClient
import java.net.URI
import java.net.URLDecoder
import java.util.Base64
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MicrosoftAuthTest {

    private class MemoryStore : OAuthStore {
        val refreshTokens = mutableMapOf<String, String>()
        var pending: String? = null
        override fun getRefreshToken(accountId: String) = refreshTokens[accountId]
        override fun saveRefreshToken(accountId: String, token: String) {
            refreshTokens[accountId] = token
        }
        override fun getPendingSignIn() = pending
        override fun savePendingSignIn(value: String?) {
            pending = value
        }
    }

    private val store = MemoryStore()
    private val posted = mutableListOf<Map<String, String>>()
    private var tokenResponse = HttpResponse(200, "")

    private val http = object : HttpsClient {
        override suspend fun get(url: String, accept: String?): HttpResponse? = null
        override suspend fun postForm(url: String, fields: Map<String, String>): HttpResponse {
            posted += fields
            return tokenResponse
        }
    }
    private val client = MicrosoftTokenClient(http, "client-id")
    private val auth = MicrosoftAuth("client-id", store, client)

    private fun queryOf(url: String): Map<String, String> = URI(url).rawQuery.split('&').associate {
        it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8")
    }

    private fun success(username: String): HttpResponse {
        val claims = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"preferred_username":"$username"}""".toByteArray())
        return HttpResponse(
            200,
            """{"access_token":"at","refresh_token":"rt","expires_in":3600,"id_token":"h.$claims.s"}""",
        )
    }

    @Test
    fun emptyClientIdMeansNotConfigured() {
        assertFalse(MicrosoftAuth("", store, client).isConfigured)
        assertTrue(auth.isConfigured)
    }

    @Test
    fun signInUsesPkceAndReturnsTheSignedInAddress() = runTest {
        val query = queryOf(auth.authorizationUrl("ana@outlook.com"))
        tokenResponse = success("ana@outlook.com")

        val signedIn = auth.completeSignIn("com.stative.mailbloom://oauth?code=abc&state=${query["state"]}").getOrThrow()

        assertEquals("ana@outlook.com", signedIn.email)
        assertEquals("rt", signedIn.refreshToken)
        assertEquals("S256", query["code_challenge_method"])
        assertEquals(query["code_challenge"], auth.challengeFor(posted.single().getValue("code_verifier")))
        assertNull(store.pending)
        assertFalse("tokens must not show up in logs", "rt" in signedIn.toString())
    }

    @Test
    fun wrongStateIsRejectedAndTheRealRedirectStillWorks() = runTest {
        val state = queryOf(auth.authorizationUrl("ana@outlook.com"))["state"]
        tokenResponse = success("ana@outlook.com")

        assertTrue(auth.completeSignIn("com.stative.mailbloom://oauth?code=evil&state=nope").isFailure)
        assertNotNull(store.pending)
        assertTrue(posted.isEmpty())
        assertTrue(auth.completeSignIn("com.stative.mailbloom://oauth?code=abc&state=$state").isSuccess)
        // Replay.
        assertTrue(auth.completeSignIn("com.stative.mailbloom://oauth?code=abc&state=$state").isFailure)
    }

    @Test
    fun errorRedirectAndForeignUri() = runTest {
        val state = queryOf(auth.authorizationUrl("ana@outlook.com"))["state"]

        assertTrue(auth.completeSignIn("https://oauth?code=abc&state=$state").isFailure)
        val result = auth.completeSignIn("com.stative.mailbloom://oauth?error=access_denied&state=$state")
        assertEquals("access_denied", (result.exceptionOrNull() as MicrosoftAuthException).errorCode)
        assertTrue(posted.isEmpty())
    }

    @Test
    fun refreshRotatesTheStoredToken() = runTest {
        val tokens = MicrosoftTokenProvider(store, client)
        assertNull(tokens.accessToken("a"))

        store.refreshTokens["a"] = "old"
        tokenResponse = HttpResponse(200, """{"access_token":"new-at","refresh_token":"new-rt","expires_in":3600}""")

        assertEquals("new-at", tokens.accessToken("a"))
        assertEquals("new-at", tokens.accessToken("a"))
        assertEquals("new-rt", store.refreshTokens["a"])
        assertEquals(1, posted.size)
    }
}
