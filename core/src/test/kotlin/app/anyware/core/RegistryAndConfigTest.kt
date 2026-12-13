package app.anyware.core

import app.anyware.core.model.ExternalId
import app.anyware.core.services.ServiceRegistry
import app.anyware.core.vpn.ConfigCountry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RegistryAndConfigTest {

    @Test fun providerNamesMap() {
        assertEquals("netflix", ServiceRegistry.forProviderName("Netflix basic with Ads")?.id)
        assertEquals("max", ServiceRegistry.forProviderName("Max")?.id)
        assertEquals("disneyplus", ServiceRegistry.forProviderName("Disney Plus")?.id)
        assertNull(ServiceRegistry.forProviderName("Maxdome"))
    }

    @Test fun wikidataIdsFollowLabelPriority() {
        val ids = listOf(
            ExternalId("P1874", "Netflix ID", "80057281"),
            ExternalId("P7596", "Disney+ series ID", "3jLIGMDYINqD"),
            ExternalId("P13902", "Disney+ browse ID", "entity-422f6dcc"),
            ExternalId("P6181", "Disney A to Z ID", "mandalorian-the-television"),
            ExternalId("P9999", "Apple TV episode ID", "e1"),
            ExternalId("P8055", "Amazon Prime Video ID", "B07QQQ52B3"),
        )
        val all = ServiceRegistry.allServiceIds(ids)
        assertEquals(listOf("entity-422f6dcc", "3jLIGMDYINqD"), all["disneyplus"])
        val best = ServiceRegistry.serviceIds(ids)
        assertEquals("80057281", best["netflix"])
        assertEquals("B07QQQ52B3", best["primevideo"])
        assertNull(best["appletv"])
    }

    @Test fun configCountryGuesses() {
        assertEquals("FR", ConfigCountry.guess("wg-FR-12.conf", ""))
        assertEquals("NL", ConfigCountry.guess("my.conf", "[Peer]\n# NL-FREE#3\n"))
        assertEquals("US", ConfigCountry.guess("x.conf", "# CH-US#1"))
        assertEquals("GB", ConfigCountry.guess("UK london.conf", "# GB#88"))
        assertEquals("JP", ConfigCountry.guess("jp_5.conf", ""))
        assertEquals("US", ConfigCountry.guess("AnyWare-US.conf", "[Peer]\n# US-FL#15\n"))
        assertEquals("US", ConfigCountry.guess("x.conf", "[Peer]\n# US-CA#739\n"))
        assertEquals("GB", ConfigCountry.guess("x.conf", "[Peer]\n# UK#189\n"))
        assertEquals("GB", ConfigCountry.guess("uk_7.conf", ""))
        assertEquals("DE", ConfigCountry.guess("x.conf", "# IS-DE#1"))
        assertEquals("CA", ConfigCountry.guess("x.conf", "[Peer]\n# CA-FREE#31\n"))
        assertNull(ConfigCountry.guess("home.conf", "[Interface]"))
    }
}
