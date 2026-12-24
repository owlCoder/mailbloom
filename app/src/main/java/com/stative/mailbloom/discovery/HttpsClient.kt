package com.stative.mailbloom.discovery

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class HttpResponse(val status: Int, val body: String)

/** The little HTTP that server discovery and Microsoft sign-in need. HTTPS only. */
interface HttpsClient {
    /** Null when no response could be obtained. */
    suspend fun get(url: String, accept: String? = null): HttpResponse?

    /** `application/x-www-form-urlencoded` POST; redirects are not followed. */
    suspend fun postForm(url: String, fields: Map<String, String>): HttpResponse?
}

internal fun formEncode(fields: Map<String, String>): String =
    fields.entries.joinToString("&") { (key, value) ->
        "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
    }

class UrlConnectionHttpsClient @Inject constructor() : HttpsClient {

    override suspend fun get(url: String, accept: String?): HttpResponse? = withContext(Dispatchers.IO) {
        try {
            var target = URL(url)
            repeat(MAX_REDIRECTS + 1) {
                val connection = open(target) ?: return@withContext null
                try {
                    accept?.let { connection.setRequestProperty("Accept", it) }
                    val status = connection.responseCode
                    val location = connection.getHeaderField("Location")
                    if (status !in 300..399 || location == null) {
                        return@withContext HttpResponse(status, readBody(connection, status))
                    }
                    // Re-checked by open(): a redirect to plain HTTP ends the request.
                    target = URL(target, location)
                } finally {
                    connection.disconnect()
                }
            }
            null
        } catch (e: IOException) {
            null
        }
    }

    override suspend fun postForm(url: String, fields: Map<String, String>): HttpResponse? =
        withContext(Dispatchers.IO) {
            try {
                val connection = open(URL(url)) ?: return@withContext null
                try {
                    connection.requestMethod = "POST"
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                    connection.outputStream.use { it.write(formEncode(fields).toByteArray()) }
                    val status = connection.responseCode
                    HttpResponse(status, readBody(connection, status))
                } finally {
                    connection.disconnect()
                }
            } catch (e: IOException) {
                null
            }
        }

    private fun open(url: URL): HttpsURLConnection? {
        if (!url.protocol.equals("https", ignoreCase = true)) return null
        return (url.openConnection() as HttpsURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = false
        }
    }

    private fun readBody(connection: HttpsURLConnection, status: Int): String {
        val stream: InputStream? = if (status >= 400) connection.errorStream else connection.inputStream
        return stream?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                out.write(buffer, 0, read)
                if (out.size() > MAX_BODY_BYTES) throw IOException("Response too large")
            }
            out.toString("UTF-8")
        }.orEmpty()
    }

    private companion object {
        const val TIMEOUT_MS = 8_000
        const val MAX_REDIRECTS = 3
        const val MAX_BODY_BYTES = 256 * 1024
    }
}
