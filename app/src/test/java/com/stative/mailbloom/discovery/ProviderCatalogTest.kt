package com.stative.mailbloom.discovery

import com.stative.mailbloom.data.local.entity.ConnectionSecurity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProviderCatalogTest {

    @Test
    fun noCatalogEntryIsPlaintext() {
        ProviderId.entries.forEach { id ->
            val settings = ProviderCatalog.settings(id, "example.com")
            assertEquals(id, settings.provider)
            assertEquals(DiscoverySource.MANUAL, settings.source)
            assert(settings.imap.security != ConnectionSecurity.NONE)
            assert(settings.smtp.security != ConnectionSecurity.NONE)
        }
    }

    @Test
    fun knownDomains() {
        assertEquals(ProviderId.GMAIL, ProviderCatalog.forKnownDomain("googlemail.com")?.provider)
        assertEquals(ProviderId.OUTLOOK, ProviderCatalog.forKnownDomain("hotmail.co.uk")?.provider)
        assertEquals(ProviderId.INFOMANIAK, ProviderCatalog.forKnownDomain("ik.me")?.provider)
        assertEquals(ProviderId.YAHOO, ProviderCatalog.forKnownDomain("yahoo.fr")?.provider)
        assertNull(ProviderCatalog.forKnownDomain("yahoo.co.jp"))
        assertNull(ProviderCatalog.forKnownDomain("example.com"))
    }

    @Test
    fun outlookSmtpHostDependsOnAccountType() {
        assertEquals("smtp-mail.outlook.com", ProviderCatalog.settings(ProviderId.OUTLOOK, "outlook.com").smtp.host)
        assertEquals("smtp.office365.com", ProviderCatalog.settings(ProviderId.OUTLOOK, "firma.rs").smtp.host)
        assertEquals(AuthKind.MICROSOFT_OAUTH, ProviderCatalog.settings(ProviderId.OUTLOOK, "firma.rs").auth)
    }

    @Test
    fun ovhRegionAndZohoHosts() {
        val americas = ProviderCatalog.settings(ProviderId.OVH_MXPLAN, "a.ca", OvhRegion.AMERICAS)
        assertEquals("imap.mail.ovh.ca", americas.imap.host)
        assertEquals("smtp.mail.ovh.net", ProviderCatalog.settings(ProviderId.OVH_ZIMBRA, "a.fr").smtp.host)
        assertEquals("imap.zoho.eu", ProviderCatalog.settings(ProviderId.ZOHO, "zohomail.eu").imap.host)
        assertEquals("imappro.zoho.com", ProviderCatalog.settings(ProviderId.ZOHO, "firma.rs").imap.host)
    }

    @Test
    fun domainExtraction() {
        assertEquals("example.com", DomainNames.ofEmail(" Ana@Example.COM. "))
        assertEquals("xn--mller-kva.de", DomainNames.ofEmail("a@müller.de"))
        assertNull(DomainNames.ofEmail("ana"))
        assertNull(DomainNames.ofEmail("ana@localhost"))
        assertNull(DomainNames.ofEmail("ana@192.168.0.1"))
        assertNull(DomainNames.ofEmail("ana@evil.com/path?x="))
    }
}
