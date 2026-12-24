package com.stative.mailbloom.discovery

import com.stative.mailbloom.data.local.entity.ConnectionSecurity

/**
 * Server settings of the providers the app knows by name. Sources (checked December 2026):
 * provider help pages for Outlook.com, OVHcloud, Infomaniak, Zoho, Fastmail and Yahoo, and
 * the Thunderbird autoconfiguration database for Gmail, iCloud and the Zoho consumer hosts.
 */
object ProviderCatalog {

    fun settings(id: ProviderId, domain: String, region: OvhRegion = OvhRegion.EUROPE): ProviderSettings {
        val d = domain.trim().lowercase()
        return when (id) {
            ProviderId.GMAIL -> entry(
                id, if (d in GMAIL_DOMAINS) "Gmail" else "Google Workspace", AuthKind.APP_PASSWORD,
                ssl("imap.gmail.com", 993), ssl("smtp.gmail.com", 465),
            )
            ProviderId.OUTLOOK -> {
                val consumer = d in OUTLOOK_DOMAINS
                entry(
                    id, if (consumer) "Outlook.com" else "Microsoft 365", AuthKind.MICROSOFT_OAUTH,
                    ssl("outlook.office365.com", 993),
                    startTls(if (consumer) "smtp-mail.outlook.com" else "smtp.office365.com", 587),
                )
            }
            ProviderId.INFOMANIAK -> entry(
                id, "Infomaniak", AuthKind.APP_PASSWORD,
                ssl("mail.infomaniak.com", 993), startTls("mail.infomaniak.com", 587),
            )
            ProviderId.OVH_ZIMBRA, ProviderId.OVH_MXPLAN -> {
                val tld = if (region == OvhRegion.AMERICAS) "ca" else "net"
                entry(
                    id, if (id == ProviderId.OVH_ZIMBRA) "OVHcloud Zimbra" else "OVHcloud MX Plan", AuthKind.PASSWORD,
                    ssl("imap.mail.ovh.$tld", 993), ssl("smtp.mail.ovh.$tld", 465),
                )
            }
            ProviderId.ZIMBRA -> entry(
                id, "Zimbra", AuthKind.PASSWORD, ssl("mail.$d", 993), startTls("mail.$d", 587),
            )
            ProviderId.YAHOO -> entry(
                id, "Yahoo Mail", AuthKind.APP_PASSWORD,
                ssl("imap.mail.yahoo.com", 993), ssl("smtp.mail.yahoo.com", 465),
            )
            ProviderId.ICLOUD -> entry(
                id, "iCloud Mail", AuthKind.APP_PASSWORD,
                ssl("imap.mail.me.com", 993), startTls("smtp.mail.me.com", 587),
            )
            ProviderId.ZOHO -> {
                val consumerBase = ZOHO_CONSUMER_DOMAINS[d]
                zoho(base = consumerBase ?: "zoho.com", organization = consumerBase == null)
            }
            ProviderId.FASTMAIL -> entry(
                id, "Fastmail", AuthKind.APP_PASSWORD,
                ssl("imap.fastmail.com", 993), ssl("smtp.fastmail.com", 465),
            )
            ProviderId.OTHER -> entry(
                id, d, AuthKind.PASSWORD, ssl("mail.$d", 993), startTls("mail.$d", 587),
            )
        }
    }

    /** Settings for an address domain that itself identifies the provider, else null. */
    internal fun forKnownDomain(domain: String): ProviderSettings? {
        val id = when (domain) {
            in GMAIL_DOMAINS -> ProviderId.GMAIL
            in OUTLOOK_DOMAINS -> ProviderId.OUTLOOK
            in INFOMANIAK_DOMAINS -> ProviderId.INFOMANIAK
            in YAHOO_DOMAINS -> ProviderId.YAHOO
            in ICLOUD_DOMAINS -> ProviderId.ICLOUD
            in ZOHO_CONSUMER_DOMAINS -> ProviderId.ZOHO
            in FASTMAIL_DOMAINS -> ProviderId.FASTMAIL
            else -> return null
        }
        return settings(id, domain).copy(source = DiscoverySource.KNOWN_DOMAIN)
    }

    /** Recognizes a known provider from an IMAP host name, so that an autoconfig file of a
     * custom domain pointing at it gets the right sign-in method. */
    internal fun forImapHost(host: String, domain: String): ProviderSettings? {
        val h = host.lowercase()
        zohoBaseOf(h)?.let { return zoho(it, organization = h.startsWith("imappro.")) }
        return when (h) {
            "imap.gmail.com" -> settings(ProviderId.GMAIL, domain)
            "outlook.office365.com" -> settings(ProviderId.OUTLOOK, domain)
            "mail.infomaniak.com" -> settings(ProviderId.INFOMANIAK, domain)
            "imap.mail.ovh.net", "ssl0.ovh.net" -> settings(ProviderId.OVH_MXPLAN, domain)
            "imap.mail.ovh.ca" -> settings(ProviderId.OVH_MXPLAN, domain, OvhRegion.AMERICAS)
            "imap.mail.yahoo.com" -> settings(ProviderId.YAHOO, domain)
            "imap.mail.me.com" -> settings(ProviderId.ICLOUD, domain)
            "imap.fastmail.com" -> settings(ProviderId.FASTMAIL, domain)
            else -> null
        }
    }

    /** Zoho runs separate data centers with their own host names. */
    internal fun zoho(base: String, organization: Boolean): ProviderSettings {
        val suffix = if (organization) "pro" else ""
        return entry(
            ProviderId.ZOHO, "Zoho Mail", AuthKind.PASSWORD,
            ssl("imap$suffix.$base", 993), ssl("smtp$suffix.$base", 465),
        )
    }

    /** The Zoho data-center domain [host] belongs to, or null if it isn't a Zoho host. */
    internal fun zohoBaseOf(host: String): String? =
        ZOHO_BASES.firstOrNull { host == it || host.endsWith(".$it") }

    private fun entry(id: ProviderId, name: String, auth: AuthKind, imap: ServerConfig, smtp: ServerConfig) =
        ProviderSettings(id, name, auth, imap, smtp, DiscoverySource.MANUAL)

    private fun ssl(host: String, port: Int) = ServerConfig(host, port, ConnectionSecurity.SSL_TLS)

    private fun startTls(host: String, port: Int) = ServerConfig(host, port, ConnectionSecurity.STARTTLS)

    private fun domains(name: String, suffixes: String): List<String> = suffixes.split(' ').map { "$name.$it" }

    private val GMAIL_DOMAINS = setOf("gmail.com", "googlemail.com")

    private val OUTLOOK_DOMAINS: Set<String> = (
        listOf("outlook.com", "hotmail.com", "live.com", "msn.com", "windowslive.com") +
            domains(
                "outlook",
                "at be cl cz de dk es fr hu ie in it jp kr lv my ph pt sa sg sk co.id co.il co.th " +
                    "com.ar com.au com.br com.gr com.tr com.vn",
            ) +
            domains(
                "hotmail",
                "be ca cl cz de dk es fi fr gr hu it lt lv my nl no ph rs se sg sk co.id co.il co.in " +
                    "co.jp co.kr co.th co.uk co.za com.ar com.au com.br com.hk com.tr com.tw com.vn",
            ) +
            domains(
                "live",
                "at be ca cl cn de dk fi fr hk ie in it jp nl no ru se co.jp co.kr co.uk co.za com.ar " +
                    "com.au com.mx com.my com.ph com.pt com.sg",
            )
        ).toSet()

    private val INFOMANIAK_DOMAINS = setOf("ik.me", "ikmail.com", "etik.com")

    // Not "yahoo.*": Yahoo Japan is a separate service with other servers.
    private val YAHOO_DOMAINS: Set<String> = (
        domains("yahoo", "com ca de it fr es se co.in co.uk co.nz com.au com.ar com.br com.mx") +
            listOf("ymail.com", "myyahoo.com", "rocketmail.com")
        ).toSet()

    private val ICLOUD_DOMAINS = setOf("icloud.com", "me.com", "mac.com")

    private val ZOHO_CONSUMER_DOMAINS = mapOf(
        "zoho.com" to "zoho.com",
        "zohomail.com" to "zoho.com",
        "zoho.eu" to "zoho.eu",
        "zohomail.eu" to "zoho.eu",
        "zohomail.in" to "zoho.in",
    )

    private val ZOHO_BASES = listOf(
        "zoho.com", "zoho.eu", "zoho.in", "zoho.com.au", "zoho.jp", "zoho.sa", "zoho.com.cn", "zohocloud.ca",
    )

    private val FASTMAIL_DOMAINS = setOf("fastmail.com", "fastmail.fm")
}
