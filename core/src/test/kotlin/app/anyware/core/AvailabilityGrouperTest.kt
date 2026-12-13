package app.anyware.core

import app.anyware.core.grouping.AvailabilityGrouper
import app.anyware.core.grouping.GroupingInput
import app.anyware.core.model.Offer
import app.anyware.core.model.OfferType
import app.anyware.core.services.ServiceRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AvailabilityGrouperTest {

    private fun offer(country: String, provider: String, type: OfferType = OfferType.FLATRATE) =
        Offer(country, provider.hashCode(), provider, type, ServiceRegistry.forProviderName(provider)?.id)

    private fun input(offers: List<Offer>, installed: Set<String> = setOf("netflix"), vpn: Set<String> = setOf("FR", "GB")) =
        GroupingInput(offers, installed, "US", vpn)

    @Test fun localInstalledIsWatchNow() {
        val g = AvailabilityGrouper.group(input(listOf(offer("US", "Netflix"))))
        assertEquals(listOf("netflix"), g.watchNow.map { it.serviceId })
        assertTrue(g.viaVpn.isEmpty())
    }

    @Test fun abroadOnInstalledWithConfigIsViaVpn() {
        val g = AvailabilityGrouper.group(input(listOf(offer("FR", "Netflix"), offer("JP", "Netflix"))))
        assertEquals("FR", g.viaVpn.single().best.offer.country)
        assertEquals(listOf("JP"), g.missingConfig.map { it.country })
    }

    @Test fun primeVideoNeverViaVpn() {
        val g = AvailabilityGrouper.group(input(listOf(offer("FR", "Amazon Prime Video")), installed = setOf("primevideo")))
        assertTrue(g.viaVpn.isEmpty())
        assertTrue(g.missingConfig.isEmpty())
    }

    @Test fun rentBuyHiddenWhenVpnOptionExists() {
        val g = AvailabilityGrouper.group(input(listOf(offer("FR", "Netflix"), offer("US", "Apple TV", OfferType.RENT))))
        assertTrue(g.rentBuy.isEmpty())
    }

    @Test fun rentBuyShownAlongsideNotInstalledSubscription() {
        val g = AvailabilityGrouper.group(input(listOf(offer("US", "Hulu"), offer("US", "Apple TV", OfferType.RENT))))
        assertEquals(listOf("hulu"), g.getApp.map { it.serviceId })
        assertEquals(1, g.rentBuy.size)
    }

    @Test fun rentBuyOnlyFromHomeCountry() {
        val g = AvailabilityGrouper.group(input(listOf(offer("FR", "Apple TV", OfferType.BUY))))
        assertTrue(g.rentBuy.isEmpty())
    }

    @Test fun preferredLanguageCountryRanksFirst() {
        val g = AvailabilityGrouper.group(input(listOf(offer("FR", "Netflix"), offer("GB", "Netflix"))))
        assertEquals("GB", g.viaVpn.single().best.offer.country)
        assertEquals(listOf("FR"), g.viaVpn.single().others.map { it.offer.country })
    }

    @Test fun failuresLowerRank() {
        val base = input(listOf(offer("FR", "Netflix"), offer("GB", "Netflix")))
        val g = AvailabilityGrouper.group(base.copy(failures = mapOf(("netflix" to "GB") to 1)))
        assertEquals("FR", g.viaVpn.single().best.offer.country)
    }
}
