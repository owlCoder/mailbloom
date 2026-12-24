package com.stative.mailbloom.discovery

import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MxRecordsTest {

    private fun map(vararg hosts: String) =
        MxProviderMapper.map(hosts.mapIndexed { i, host -> MxRecord(10 + i, host) }, "firma.rs")

    @Test
    fun mapsHostedProviders() {
        assertEquals(ProviderId.GMAIL, map("aspmx.l.google.com")?.provider)
        assertEquals(ProviderId.GMAIL, map("smtp.google.com")?.provider)
        assertEquals(ProviderId.OUTLOOK, map("firma-rs.mail.protection.outlook.com")?.provider)
        assertEquals(ProviderId.OUTLOOK, map("firma-rs.abc.mx.microsoft")?.provider)
        assertEquals(ProviderId.INFOMANIAK, map("mta-gw.infomaniak.ch")?.provider)
        assertEquals(ProviderId.FASTMAIL, map("in1-smtp.messagingengine.com")?.provider)
        assertEquals("imap.mail.ovh.net", map("mx1.mail.ovh.net")?.imap?.host)
        assertEquals("imap.mail.ovh.ca", map("mx0.mail.ovh.ca")?.imap?.host)
        assertEquals("imappro.zoho.eu", map("mx.zoho.eu")?.imap?.host)
        assertEquals(DiscoverySource.MX_RECORD, map("mx.zoho.com")?.source)
    }

    @Test
    fun ignoresLookalikesAndBackupRecords() {
        assertNull(map("mx.notinfomaniak.ch.example.com"))
        assertNull(map("eviloutlook.mx.example.com"))
        assertNull(map("mx1.ovh.net"))
        assertNull(map("mx.firma.rs", "aspmx.l.google.com"))
        assertNull(MxProviderMapper.map(emptyList(), "firma.rs"))
    }

    @Test
    fun parsesDnsPacketWithCompressedNames() {
        val out = ByteArrayOutputStream()
        fun u16(value: Int) {
            out.write(value shr 8)
            out.write(value and 0xFF)
        }
        fun label(value: String) {
            out.write(value.length)
            out.write(value.toByteArray())
        }
        u16(1); u16(0x8180); u16(1); u16(1); u16(0); u16(0)
        label("firma"); label("rs"); out.write(0) // question name at offset 12
        u16(15); u16(1)
        u16(0xC00C); u16(15); u16(1); u16(0); u16(300)
        u16(7) // preference + "mx" + pointer
        u16(10); label("mx"); u16(0xC00C)

        assertEquals(listOf(MxRecord(10, "mx.firma.rs")), DnsMxParser.parse(out.toByteArray()))
    }

    @Test
    fun rejectsBrokenPackets() {
        assertNull(DnsMxParser.parse(ByteArray(5)))
        // One answer announced, none present.
        assertNull(DnsMxParser.parse(byteArrayOf(0, 1, -127, -128, 0, 0, 0, 1, 0, 0, 0, 0)))
        // A name that points at itself.
        assertNull(
            DnsMxParser.parse(byteArrayOf(0, 1, -127, -128, 0, 1, 0, 0, 0, 0, 0, 0, -64, 12, 0, 15, 0, 1)),
        )
        // NXDOMAIN is an answer: no records.
        assertEquals(emptyList<MxRecord>(), DnsMxParser.parse(byteArrayOf(0, 1, -127, -125, 0, 0, 0, 0, 0, 0, 0, 0)))
    }

    @Test
    fun parsesDnsOverHttpsJson() {
        val body = """{"Status":0,"Answer":[
            {"name":"firma.rs","type":5,"data":"other.rs."},
            {"name":"firma.rs","type":15,"data":"5 MTA-GW.infomaniak.ch."}]}"""
        assertEquals(listOf(MxRecord(5, "mta-gw.infomaniak.ch")), DohMxParser.parse(body))
        assertEquals(emptyList<MxRecord>(), DohMxParser.parse("""{"Status":3}"""))
        assertNull(DohMxParser.parse("""{"Status":2}"""))
        assertNull(DohMxParser.parse("<html>"))
    }
}
