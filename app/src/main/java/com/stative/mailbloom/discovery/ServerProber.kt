package com.stative.mailbloom.discovery

import com.stative.mailbloom.data.local.entity.ConnectionSecurity
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import javax.inject.Inject
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class MailProtocol { IMAP, SMTP }

interface ServerProber {
    /** The server's greeting line if [server] speaks [protocol] over TLS with a certificate
     * valid for its host name, else null. Never authenticates. */
    suspend fun probe(server: ServerConfig, protocol: MailProtocol): String?
}

class SocketServerProber @Inject constructor() : ServerProber {

    override suspend fun probe(server: ServerConfig, protocol: MailProtocol): String? =
        withContext(Dispatchers.IO) {
            try {
                Socket().use { plain ->
                    plain.connect(InetSocketAddress(server.host, server.port), TIMEOUT_MS)
                    plain.soTimeout = TIMEOUT_MS
                    when (server.security) {
                        ConnectionSecurity.SSL_TLS -> secure(plain, server).use { tls ->
                            greeting(tls.inputStream, protocol)
                        }
                        ConnectionSecurity.STARTTLS -> {
                            val banner = greeting(plain.getInputStream(), protocol) ?: return@withContext null
                            if (!requestStartTls(plain, protocol)) return@withContext null
                            secure(plain, server).close()
                            banner
                        }
                        ConnectionSecurity.NONE -> null
                    }
                }
            } catch (e: IOException) {
                null
            } catch (e: RuntimeException) {
                null
            }
        }

    private fun secure(plain: Socket, server: ServerConfig): SSLSocket {
        val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
        val socket = factory.createSocket(plain, server.host, server.port, true) as SSLSocket
        socket.sslParameters = socket.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
        socket.startHandshake()
        // Raw SSL sockets don't check the host name on their own on Android.
        if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(server.host, socket.session)) {
            throw IOException("Certificate does not match ${server.host}")
        }
        return socket
    }

    private fun greeting(input: InputStream, protocol: MailProtocol): String? {
        var line = readLine(input)
        val expected = if (protocol == MailProtocol.IMAP) "* OK" else "220"
        if (!line.startsWith(expected)) return null
        val first = line
        // SMTP greetings may span several "220-" lines.
        var extra = 0
        while (protocol == MailProtocol.SMTP && line.startsWith("220-") && extra++ < MAX_LINES) {
            line = readLine(input)
        }
        return first
    }

    private fun requestStartTls(socket: Socket, protocol: MailProtocol): Boolean {
        val input = socket.getInputStream()
        val output = socket.getOutputStream()
        fun send(command: String) {
            output.write("$command\r\n".toByteArray(Charsets.US_ASCII))
            output.flush()
        }
        if (protocol == MailProtocol.IMAP) {
            send("a1 STARTTLS")
            return readLine(input).startsWith("a1 OK")
        }
        send("EHLO [127.0.0.1]")
        var offered = false
        for (i in 0 until MAX_LINES) {
            val line = readLine(input)
            if (!line.startsWith("250")) return false
            if (line.drop(4).equals("STARTTLS", ignoreCase = true)) offered = true
            if (!line.startsWith("250-")) break
        }
        if (!offered) return false
        send("STARTTLS")
        return readLine(input).startsWith("220")
    }

    /** One CRLF-terminated line, length-bounded; read byte by byte so nothing belonging to the
     * TLS handshake is consumed. */
    private fun readLine(input: InputStream): String {
        val line = StringBuilder()
        while (line.length < MAX_LINE_LENGTH) {
            val byte = input.read()
            if (byte < 0) throw IOException("Connection closed")
            if (byte == '\n'.code) break
            if (byte != '\r'.code) line.append(byte.toChar())
        }
        return line.toString()
    }

    private companion object {
        const val TIMEOUT_MS = 5_000
        const val MAX_LINE_LENGTH = 2_048
        const val MAX_LINES = 50
    }
}
