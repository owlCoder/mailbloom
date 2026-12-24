package com.stative.mailbloom.discovery

import com.stative.mailbloom.data.local.entity.ConnectionSecurity
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Finds the IMAP/SMTP settings for an email address: known domain, then MX records, then
 * Mozilla autoconfiguration, then probing the conventional host names.
 *
 * Privacy: only the domain ever leaves the device, and no credentials are sent — the caller
 * shows the result and signs in only once the user confirms it.
 */
class ProviderDiscovery @Inject constructor(
    private val mxResolver: MxResolver,
    private val http: HttpsClient,
    private val prober: ServerProber,
) {

    /** Null when nothing was found (or [email] has no usable domain): ask the user for the
     * settings. [onProgress] is called in the caller's context. */
    suspend fun discover(email: String, onProgress: (DiscoveryProgress) -> Unit = {}): ProviderSettings? {
        val domain = DomainNames.ofEmail(email) ?: return null

        fun report(step: DiscoveryStep, state: StepState, detail: String? = null) =
            onProgress(DiscoveryProgress(step, state, detail))

        report(DiscoveryStep.KNOWN_PROVIDERS, StepState.RUNNING)
        ProviderCatalog.forKnownDomain(domain)?.let {
            report(DiscoveryStep.KNOWN_PROVIDERS, StepState.DONE, it.displayName)
            return it
        }
        report(DiscoveryStep.KNOWN_PROVIDERS, StepState.MISSED)

        report(DiscoveryStep.MX_RECORDS, StepState.RUNNING)
        val records = mxResolver.mxRecords(domain)
        val primaryMx = records.minByOrNull { it.preference }?.host
        MxProviderMapper.map(records, domain)?.let {
            report(DiscoveryStep.MX_RECORDS, StepState.DONE, primaryMx)
            return it
        }
        report(DiscoveryStep.MX_RECORDS, StepState.MISSED, primaryMx)

        report(DiscoveryStep.SERVER_PROBE, StepState.RUNNING)
        val found = autoconfig(domain) ?: probe(domain)
        report(
            DiscoveryStep.SERVER_PROBE,
            if (found != null) StepState.DONE else StepState.MISSED,
            found?.imap?.host,
        )
        return found
    }

    /** The domain's own file first, then Thunderbird's database. No `emailaddress` query
     * parameter, unlike other clients: the address stays on the device. */
    private suspend fun autoconfig(domain: String): ProviderSettings? {
        val urls = listOf(
            "https://autoconfig.$domain/mail/config-v1.1.xml",
            "https://autoconfig.thunderbird.net/v1.1/$domain",
        )
        for (url in urls) {
            val response = http.get(url)
            if (response?.status != 200) continue
            AutoconfigParser.parse(response.body, domain)?.let { return it }
        }
        return null
    }

    private suspend fun probe(domain: String): ProviderSettings? = coroutineScope {
        fun candidates(prefix: String, ssl: Int, startTls: Int, startTlsFirst: Boolean): List<ServerConfig> {
            val hosts = listOf("$prefix.$domain", "mail.$domain")
            val implicit = hosts.map { ServerConfig(it, ssl, ConnectionSecurity.SSL_TLS) }
            val explicit = hosts.map { ServerConfig(it, startTls, ConnectionSecurity.STARTTLS) }
            return if (startTlsFirst) explicit + implicit else implicit + explicit
        }

        // All at once, then the most preferred one that answered.
        suspend fun firstAnswering(servers: List<ServerConfig>, protocol: MailProtocol): Pair<ServerConfig, String>? {
            val attempts = servers.map { server -> server to async { prober.probe(server, protocol) } }
            for ((server, attempt) in attempts) {
                attempt.await()?.let { return server to it }
            }
            return null
        }

        val imapSearch = async { firstAnswering(candidates("imap", 993, 143, false), MailProtocol.IMAP) }
        val smtpSearch = async { firstAnswering(candidates("smtp", 465, 587, true), MailProtocol.SMTP) }
        val imap = imapSearch.await() ?: return@coroutineScope null
        val smtp = smtpSearch.await() ?: return@coroutineScope null

        val zimbra = imap.second.contains("zimbra", ignoreCase = true)
        ProviderSettings(
            provider = if (zimbra) ProviderId.ZIMBRA else ProviderId.OTHER,
            displayName = if (zimbra) "Zimbra" else domain,
            auth = AuthKind.PASSWORD,
            imap = imap.first,
            smtp = smtp.first,
            source = DiscoverySource.GUESS,
        )
    }
}
