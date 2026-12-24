package com.stative.mailbloom.ui.model

private val knownHosts = listOf(
    "gmail.com" to "Gmail",
    "googlemail.com" to "Gmail",
    "office365.com" to "Outlook",
    "outlook.com" to "Outlook",
    "infomaniak.com" to "Infomaniak",
    "ovh.net" to "OVHcloud",
    "ovh.ca" to "OVHcloud",
    "yahoo.com" to "Yahoo",
    "me.com" to "iCloud",
    "zoho.com" to "Zoho",
    "zoho.eu" to "Zoho",
    "fastmail.com" to "Fastmail",
)

/** A short name for the provider behind an IMAP host, for account lists. */
fun providerName(imapHost: String): String {
    val host = imapHost.lowercase()
    return knownHosts.firstOrNull { (suffix, _) -> host == suffix || host.endsWith(".$suffix") }?.second
        ?: host.substringAfter('.', host)
}
