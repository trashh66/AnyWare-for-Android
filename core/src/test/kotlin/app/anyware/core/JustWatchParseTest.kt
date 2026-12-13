package app.anyware.core

import app.anyware.core.model.MediaType
import app.anyware.core.model.TitleRef
import app.anyware.core.net.Http
import app.anyware.core.net.JustWatchClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JustWatchParseTest {

    private val reply = Http.json.parseToJsonElement(
        """
        {"data":{"popularTitles":{"edges":[
          {"node":{"objectType":"SHOW","content":{"externalIds":{"tmdbId":"2316"}},"offers":[
            {"standardWebURL":"https://www.netflix.com/title/70136120","deeplinkURL":"intent://www.netflix.com/watch/70136120#Intent;scheme=https;package=com.netflix.ninja;S.source=30;end","package":{"clearName":"Netflix"}},
            {"standardWebURL":"https://play.hbomax.com/video/watch/66c0c553-47e5-473d-9f12-0825f0cb9607","deeplinkURL":null,"package":{"clearName":"HBO Max"}},
            {"standardWebURL":"https://example.com/x","deeplinkURL":null,"package":{"clearName":"Some Unknown Service"}}
          ]}},
          {"node":{"objectType":"SHOW","content":{"externalIds":{"tmdbId":"2996"}},"offers":[
            {"standardWebURL":"https://play.hbomax.com/video/watch/cf6b72e1","deeplinkURL":null,"package":{"clearName":"HBO Max"}}
          ]}}
        ]}}}
        """.trimIndent(),
    )

    @Test fun picksMatchingTitleAndMapsServices() {
        val links = JustWatchClient.parseLinks(reply, TitleRef(2316, MediaType.TV, "The Office", "2005"))
        assertEquals(setOf("netflix", "max"), links.keys)
        assertTrue(links["netflix"]!!.startsWith("intent://www.netflix.com/watch/70136120"))
        assertEquals("https://play.hbomax.com/video/watch/66c0c553-47e5-473d-9f12-0825f0cb9607", links["max"])
    }

    @Test fun otherTitleWithSameName() {
        val links = JustWatchClient.parseLinks(reply, TitleRef(2996, MediaType.TV, "The Office", "2001"))
        assertEquals("https://play.hbomax.com/video/watch/cf6b72e1", links["max"])
    }

    @Test fun noMatchOrWrongType() {
        assertTrue(JustWatchClient.parseLinks(reply, TitleRef(2316, MediaType.MOVIE, "The Office")).isEmpty())
        assertTrue(JustWatchClient.parseLinks(reply, TitleRef(1, MediaType.TV, "x")).isEmpty())
        assertTrue(JustWatchClient.parseLinks(Http.json.parseToJsonElement("""{"data":null}"""), TitleRef(1, MediaType.TV, "x")).isEmpty())
    }
}
