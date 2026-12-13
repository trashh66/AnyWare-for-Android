package app.anyware.core

import app.anyware.core.grouping.AvailabilityGrouper
import app.anyware.core.grouping.GroupingInput
import app.anyware.core.model.MediaType
import app.anyware.core.model.Offer
import app.anyware.core.model.OfferType
import app.anyware.core.model.TitleRef
import app.anyware.core.net.Http
import app.anyware.core.net.JustWatchClient
import app.anyware.core.services.ServiceRegistry
import app.anyware.core.services.WebLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecommendTest {
    private var n = 0
    private fun offer(country: String, name: String, type: OfferType = OfferType.FLATRATE) =
        Offer(country, n++, name, type, ServiceRegistry.forProviderName(name)?.id)

    private fun names(vararg offers: Offer, vpn: Set<String> = setOf("US", "GB")) = AvailabilityGrouper.recommend(
        GroupingInput(offers.toList(), setOf("netflix"), "AU", vpn),
    ).map { it.offer.providerName }

    @Test fun homeServicesNotSetUpAreRecommendedFreeFirst() =
        assertEquals(listOf("SBS On Demand", "Stan", "Some New Service"), names(
            offer("AU", "Netflix"), offer("AU", "Stan"), offer("AU", "Some New Service"), offer("AU", "SBS On Demand", OfferType.ADS),
        ))

    @Test fun addOnChannelsAndDuplicatesAreLeftOut() =
        assertEquals(listOf("Foo"), names(offer("AU", "Foo"), offer("AU", "Foo with Ads"), offer("AU", "Binge Amazon Channel"), offer("AU", "Britbox Apple TV channel")))

    @Test fun abroadOnlyFreeServicesInReachableCountries() =
        assertEquals(listOf("Tubi TV", "BBC iPlayer"), names(
            offer("US", "Hulu"), offer("US", "Tubi TV", OfferType.ADS), offer("GB", "BBC iPlayer", OfferType.FREE), offer("FR", "Pluto TV", OfferType.ADS),
        ).sortedByDescending { it })

    @Test fun rentalsAreNotRecommended() = assertEquals(emptyList<String>(), names(offer("AU", "Stan", OfferType.RENT)))

    private val dune = TitleRef(438631, MediaType.MOVIE, "Dune & Co")

    @Test fun webLinksAreDirectFirst() {
        val links = WebLinks.forService(ServiceRegistry.byId("netflix")!!, dune, "https://www.netflix.com/title/1", "2")
        assertEquals("https://www.netflix.com/title/1", links[0])
        assertEquals("https://www.netflix.com/title/2", links[1].replace("/watch/", "/title/"))
        assertEquals("https://www.netflix.com/search?q=Dune%20%26%20Co", links[2])
    }

    @Test fun webLinksCoverUnknownProvidersAndSkipBareHomePages() {
        val reply = Http.json.parseToJsonElement("""{"data":{"popularTitles":{"edges":[{"node":{"objectType":"MOVIE",
            "content":{"externalIds":{"tmdbId":"438631"}},"offers":[
            {"standardWebURL":"https://play.stan.com.au/programs/1","deeplinkURL":null,"package":{"clearName":"Stan"}},
            {"standardWebURL":"https://tv.apple.com","deeplinkURL":null,"package":{"clearName":"Apple TV"}},
            {"standardWebURL":"https://www.foxtel.com.au/x","deeplinkURL":"intent://x","package":{"clearName":"Foxtel Now"}}]}}]}}}""")
        val links = JustWatchClient.parseWebLinks(reply, dune)
        assertEquals("https://play.stan.com.au/programs/1", links["stan"])
        assertEquals("https://www.foxtel.com.au/x", links[JustWatchClient.providerKey("Foxtel Now")])
        assertNull(links["appletv"])
    }
}
