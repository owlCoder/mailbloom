package com.stative.mailbloom.discovery

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class MxRecord(val preference: Int, val host: String)

private const val DNS_TYPE_MX = 15
private const val DNS_RCODE_NO_ERROR = 0
private const val DNS_RCODE_NAME_ERROR = 3

/** Reads the MX answers out of a raw DNS response packet (RFC 1035). */
internal object DnsMxParser {

    private const val HEADER_SIZE = 12
    private const val MAX_POINTER_JUMPS = 20

    /** Null when the packet can't be trusted (server failure, truncated, malformed), an empty
     * list when the domain definitely has no MX. */
    fun parse(packet: ByteArray): List<MxRecord>? = try {
        read(packet)
    } catch (e: IndexOutOfBoundsException) {
        null
    }

    private fun read(packet: ByteArray): List<MxRecord>? {
        if (packet.size < HEADER_SIZE) return null
        val flags = packet.u16(2)
        val rcode = flags and 0x0F
        if (rcode == DNS_RCODE_NAME_ERROR) return emptyList()
        if (rcode != DNS_RCODE_NO_ERROR || flags and 0x0200 != 0) return null

        var offset = HEADER_SIZE
        repeat(packet.u16(4)) { offset = readName(packet, offset).second + 4 }

        val records = mutableListOf<MxRecord>()
        repeat(packet.u16(6)) {
            offset = readName(packet, offset).second
            val type = packet.u16(offset)
            val length = packet.u16(offset + 8)
            val data = offset + 10
            if (type == DNS_TYPE_MX) {
                records += MxRecord(packet.u16(data), readName(packet, data + 2).first)
            }
            offset = data + length
        }
        return records
    }

    /** The domain name at [start] and the offset just past it, following compression
     * pointers (bounded, so a looping packet can't hang the parser). */
    private fun readName(packet: ByteArray, start: Int): Pair<String, Int> {
        val labels = mutableListOf<String>()
        var offset = start
        var end = -1
        var jumps = 0
        while (true) {
            val length = packet[offset].toInt() and 0xFF
            when {
                length == 0 -> {
                    offset++
                    break
                }
                length and 0xC0 == 0xC0 -> {
                    if (end < 0) end = offset + 2
                    if (++jumps > MAX_POINTER_JUMPS) throw IndexOutOfBoundsException("Compression loop")
                    offset = packet.u16(offset) and 0x3FFF
                }
                else -> {
                    labels += String(packet, offset + 1, length, Charsets.US_ASCII)
                    offset += 1 + length
                }
            }
        }
        return labels.joinToString(".").lowercase() to if (end >= 0) end else offset
    }

    private fun ByteArray.u16(offset: Int): Int =
        ((this[offset].toInt() and 0xFF) shl 8) or (this[offset + 1].toInt() and 0xFF)
}

/** Reads the MX answers out of a DNS-over-HTTPS JSON response. */
internal object DohMxParser {

    fun parse(body: String): List<MxRecord>? = runCatching {
        val root = Json.parseToJsonElement(body).jsonObject
        when (root.getValue("Status").jsonPrimitive.int) {
            DNS_RCODE_NAME_ERROR -> emptyList()
            DNS_RCODE_NO_ERROR -> root["Answer"]?.jsonArray.orEmpty().mapNotNull { element ->
                val answer = element.jsonObject
                if (answer.getValue("type").jsonPrimitive.int != DNS_TYPE_MX) return@mapNotNull null
                // "10 mx.example.com."
                val parts = answer.getValue("data").jsonPrimitive.content.trim().split(' ')
                val preference = parts.firstOrNull()?.toIntOrNull()
                if (preference == null || parts.size != 2) return@mapNotNull null
                MxRecord(preference, parts[1].removeSuffix(".").lowercase())
            }
            else -> null
        }
    }.getOrNull()
}

/** Which hosted mail service a custom domain's MX records point at. */
internal object MxProviderMapper {

    /** Looks only at the most preferred records — a backup MX says nothing about where the
     * mailboxes are. */
    fun map(records: List<MxRecord>, domain: String): ProviderSettings? {
        val best = records.minOfOrNull { it.preference } ?: return null
        return records.asSequence()
            .filter { it.preference == best }
            .mapNotNull { forHost(it.host.lowercase().removeSuffix("."), domain) }
            .firstOrNull()
            ?.copy(source = DiscoverySource.MX_RECORD)
    }

    private fun forHost(host: String, domain: String): ProviderSettings? {
        fun under(vararg suffixes: String) = suffixes.any { host == it || host.endsWith(".$it") }
        fun catalog(id: ProviderId, region: OvhRegion = OvhRegion.EUROPE) =
            ProviderCatalog.settings(id, domain, region)

        ProviderCatalog.zohoBaseOf(host)?.let { return ProviderCatalog.zoho(it, organization = true) }
        return when {
            under("l.google.com", "googlemail.com", "smtp.google.com") -> catalog(ProviderId.GMAIL)
            under("mail.protection.outlook.com", "olc.protection.outlook.com", "mx.microsoft") ->
                catalog(ProviderId.OUTLOOK)
            under("infomaniak.ch") -> catalog(ProviderId.INFOMANIAK)
            // MX Plan and Zimbra share both the MX records and the mail servers.
            under("mail.ovh.net") -> catalog(ProviderId.OVH_MXPLAN).copy(displayName = "OVHcloud")
            under("mail.ovh.ca") -> catalog(ProviderId.OVH_MXPLAN, OvhRegion.AMERICAS).copy(displayName = "OVHcloud")
            under("messagingengine.com") -> catalog(ProviderId.FASTMAIL)
            else -> null
        }
    }
}
