package com.stative.mailbloom.discovery

import com.stative.mailbloom.data.local.entity.ConnectionSecurity

data class ServerConfig(val host: String, val port: Int, val security: ConnectionSecurity)

enum class ProviderId { GMAIL, OUTLOOK, INFOMANIAK, OVH_ZIMBRA, OVH_MXPLAN, ZIMBRA, YAHOO, ICLOUD, ZOHO, FASTMAIL, OTHER }

enum class AuthKind { PASSWORD, APP_PASSWORD, MICROSOFT_OAUTH }

enum class DiscoverySource { KNOWN_DOMAIN, MX_RECORD, AUTOCONFIG, GUESS, MANUAL }

enum class OvhRegion { EUROPE, AMERICAS }

data class ProviderSettings(
    val provider: ProviderId,
    val displayName: String,
    val auth: AuthKind,
    val imap: ServerConfig,
    val smtp: ServerConfig,
    val source: DiscoverySource,
    /** True when the server's autoconfig says to log in with the part before `@` instead of
     * the whole address. */
    val usernameIsLocalPart: Boolean = false,
)

enum class DiscoveryStep { KNOWN_PROVIDERS, MX_RECORDS, SERVER_PROBE }

enum class StepState { RUNNING, MISSED, DONE }

data class DiscoveryProgress(val step: DiscoveryStep, val state: StepState, val detail: String? = null)
