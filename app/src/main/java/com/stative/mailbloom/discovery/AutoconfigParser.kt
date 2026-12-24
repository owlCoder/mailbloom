package com.stative.mailbloom.discovery

import com.stative.mailbloom.data.local.entity.ConnectionSecurity
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/**
 * Parser for Mozilla's autoconfiguration format (`config-v1.1.xml`). The file comes from the
 * network and decides where the user's password will be sent, so anything that isn't a
 * TLS-protected server with a well-formed host name is ignored.
 */
internal object AutoconfigParser {

    private const val MAX_DISPLAY_NAME = 60

    private class Server(
        val config: ServerConfig,
        val passwordAuth: Boolean,
        val localPartUsername: Boolean,
    )

    fun parse(xml: String, domain: String): ProviderSettings? {
        // No DTDs: nothing legitimate needs one and they are the XML attack surface.
        if (xml.contains("<!DOCTYPE", ignoreCase = true)) return null
        val root = runCatching {
            DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(xml.byteInputStream()).documentElement
        }.getOrNull() ?: return null
        if (root.tagName != "clientConfig") return null

        val incoming = servers(root, "incomingServer", "imap", domain)
        val outgoing = servers(root, "outgoingServer", "smtp", domain)
        // Implicit TLS first for IMAP; SMTP keeps the file's own order of preference.
        val imap = incoming.sortedBy { if (it.config.security == ConnectionSecurity.SSL_TLS) 0 else 1 }
        val imapChoice = imap.firstOrNull() ?: return null

        ProviderCatalog.forImapHost(imapChoice.config.host, domain)
            ?.let { return it.copy(source = DiscoverySource.AUTOCONFIG) }

        // Unknown servers: the only sign-in the app can offer them is a password.
        val imapServer = imap.firstOrNull { it.passwordAuth } ?: return null
        val smtpServer = outgoing.firstOrNull { it.passwordAuth } ?: return null
        val name = elements(root, "displayName").firstOrNull()?.textContent?.trim()
            ?.take(MAX_DISPLAY_NAME)?.takeIf { it.isNotEmpty() } ?: domain
        return ProviderSettings(
            provider = ProviderId.OTHER,
            displayName = name,
            auth = AuthKind.PASSWORD,
            imap = imapServer.config,
            smtp = smtpServer.config,
            source = DiscoverySource.AUTOCONFIG,
            usernameIsLocalPart = imapServer.localPartUsername,
        )
    }

    private fun servers(root: Element, tag: String, type: String, domain: String): List<Server> =
        elements(root, tag)
            .filter { it.getAttribute("type").equals(type, ignoreCase = true) }
            .mapNotNull { server(it, domain) }

    private fun server(element: Element, domain: String): Server? {
        fun text(tag: String) = elements(element, tag).firstOrNull()?.textContent?.trim()

        val host = text("hostname")?.replace("%EMAILDOMAIN%", domain)?.let(DomainNames::normalize) ?: return null
        val port = text("port")?.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
        val security = when (text("socketType")?.uppercase()) {
            "SSL" -> ConnectionSecurity.SSL_TLS
            "STARTTLS" -> ConnectionSecurity.STARTTLS
            // "plain" (and anything unknown) is never accepted from the network.
            else -> return null
        }
        val auth = elements(element, "authentication").map { it.textContent.trim().lowercase() }
        return Server(
            config = ServerConfig(host, port, security),
            passwordAuth = auth.isEmpty() || auth.any { it.startsWith("password") || it == "plain" || it == "secure" },
            localPartUsername = text("username") == "%EMAILLOCALPART%",
        )
    }

    private fun elements(parent: Element, tag: String): List<Element> {
        val nodes = parent.getElementsByTagName(tag)
        return (0 until nodes.length).mapNotNull { nodes.item(it) as? Element }
    }
}
