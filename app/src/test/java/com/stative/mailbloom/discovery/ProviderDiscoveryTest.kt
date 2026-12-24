package com.stative.mailbloom.discovery

import com.stative.mailbloom.data.local.entity.ConnectionSecurity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun autoconfig(socketType: String = "SSL", imapHost: String = "imap.%EMAILDOMAIN%") = """
    <?xml version="1.0"?>
    <clientConfig version="1.1">
      <emailProvider id="x">
        <displayName>Fakultet</displayName>
        <incomingServer type="pop3">
          <hostname>pop.example.org</hostname><port>995</port><socketType>SSL</socketType>
        </incomingServer>
        <incomingServer type="imap">
          <hostname>$imapHost</hostname><port>993</port><socketType>$socketType</socketType>
          <username>%EMAILLOCALPART%</username><authentication>password-cleartext</authentication>
        </incomingServer>
        <outgoingServer type="smtp">
          <hostname>smtp.example.org</hostname><port>587</port><socketType>STARTTLS</socketType>
          <authentication>password-cleartext</authentication>
        </outgoingServer>
      </emailProvider>
    </clientConfig>
""".trimIndent()

class ProviderDiscoveryTest {

    private val requested = mutableListOf<String>()
    private val progress = mutableListOf<DiscoveryProgress>()

    private fun discovery(
        mx: List<MxRecord> = emptyList(),
        pages: Map<String, String> = emptyMap(),
        greetings: Map<String, String> = emptyMap(),
    ) = ProviderDiscovery(
        object : MxResolver {
            override suspend fun mxRecords(domain: String): List<MxRecord> {
                requested += "mx:$domain"
                return mx
            }
        },
        object : HttpsClient {
            override suspend fun get(url: String, accept: String?): HttpResponse {
                requested += url
                return pages[url]?.let { HttpResponse(200, it) } ?: HttpResponse(404, "")
            }

            override suspend fun postForm(url: String, fields: Map<String, String>): HttpResponse? = null
        },
        object : ServerProber {
            override suspend fun probe(server: ServerConfig, protocol: MailProtocol): String? {
                requested += "probe:${server.host}:${server.port}"
                return greetings["${server.host}:${server.port}"]
            }
        },
    )

    @Test
    fun knownDomainNeedsNoNetwork() = runTest {
        val found = discovery().discover("ana@gmail.com", progress::add)

        assertEquals(DiscoverySource.KNOWN_DOMAIN, found?.source)
        assertTrue(requested.isEmpty())
        assertEquals(listOf(StepState.RUNNING, StepState.DONE), progress.map { it.state })
    }

    @Test
    fun customDomainFoundThroughMx() = runTest {
        val found = discovery(mx = listOf(MxRecord(5, "mta-gw.infomaniak.ch"))).discover("ana@firma.rs", progress::add)

        assertEquals(ProviderId.INFOMANIAK, found?.provider)
        assertEquals(DiscoveryProgress(DiscoveryStep.MX_RECORDS, StepState.DONE, "mta-gw.infomaniak.ch"), progress.last())
    }

    @Test
    fun autoconfigNeverSendsTheAddress() = runTest {
        val url = "https://autoconfig.thunderbird.net/v1.1/uni.rs"
        val found = discovery(pages = mapOf(url to autoconfig())).discover("secret.person@uni.rs")

        assertEquals(DiscoverySource.AUTOCONFIG, found?.source)
        assertEquals("imap.uni.rs", found?.imap?.host)
        assertEquals("Fakultet", found?.displayName)
        assertTrue(found!!.usernameIsLocalPart)
        assertTrue(requested.none { "secret" in it })
    }

    @Test
    fun plaintextAutoconfigIsIgnored() {
        assertNull(AutoconfigParser.parse(autoconfig(socketType = "plain"), "uni.rs"))
        assertNull(AutoconfigParser.parse("<!DOCTYPE x><clientConfig/>", "uni.rs"))
        assertNull(AutoconfigParser.parse("not xml", "uni.rs"))
        assertNull(AutoconfigParser.parse(autoconfig(imapHost = "bad host/"), "uni.rs"))
    }

    @Test
    fun autoconfigPointingAtKnownProviderUsesItsSignIn() {
        val found = AutoconfigParser.parse(autoconfig(imapHost = "outlook.office365.com"), "uni.rs")

        assertEquals(ProviderId.OUTLOOK, found?.provider)
        assertEquals(AuthKind.MICROSOFT_OAUTH, found?.auth)
    }

    @Test
    fun probingRecognizesZimbra() = runTest {
        val found = discovery(
            greetings = mapOf(
                "mail.uni.rs:993" to "* OK Zimbra IMAP4rev1 server ready",
                "mail.uni.rs:587" to "220 mail.uni.rs ESMTP",
            ),
        ).discover("ana@uni.rs")

        assertEquals(ProviderId.ZIMBRA, found?.provider)
        assertEquals(ServerConfig("mail.uni.rs", 993, ConnectionSecurity.SSL_TLS), found?.imap)
        assertEquals(ServerConfig("mail.uni.rs", 587, ConnectionSecurity.STARTTLS), found?.smtp)
        assertEquals(DiscoverySource.GUESS, found?.source)
    }

    @Test
    fun nothingFound() = runTest {
        assertNull(discovery().discover("ana@nothing.rs", progress::add))
        assertEquals(StepState.MISSED, progress.last().state)
    }
}
