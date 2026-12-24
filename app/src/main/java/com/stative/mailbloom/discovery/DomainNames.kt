package com.stative.mailbloom.discovery

import java.net.IDN

/** Validation of everything that ends up in a URL, a DNS query or a socket address. */
internal object DomainNames {

    private val LABEL = Regex("[a-z0-9_]([a-z0-9_-]{0,61}[a-z0-9_])?")

    /** The domain of [email] as lowercase ASCII (punycode for IDNs), or null if there is no
     * usable one. Discovery only ever sends this value off the device, never the address. */
    fun ofEmail(email: String): String? {
        val trimmed = email.trim()
        val at = trimmed.lastIndexOf('@')
        if (at <= 0) return null
        return normalize(trimmed.substring(at + 1))
    }

    /** [raw] as a lowercase ASCII hostname with at least two labels, or null. IP literals and
     * anything containing URL punctuation are rejected. */
    fun normalize(raw: String): String? {
        val ascii = runCatching { IDN.toASCII(raw.trim().removeSuffix(".")) }.getOrNull()?.lowercase()
            ?: return null
        if (ascii.length > 253) return null
        val labels = ascii.split('.')
        if (labels.size < 2 || !labels.all(LABEL::matches)) return null
        if (labels.last().all(Char::isDigit)) return null
        return ascii
    }
}
