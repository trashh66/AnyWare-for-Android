package app.anyware.core.net

import app.anyware.core.model.ExternalId
import app.anyware.core.model.MediaType
import app.anyware.core.model.TitleRef
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl

/** Wikidata client. */
class WikidataClient {

    suspend fun externalIds(title: TitleRef): List<ExternalId> {
        val tmdbProp = if (title.type == MediaType.MOVIE) "P4947" else "P4983"
        val query = """
            SELECT ?prop ?propLabel ?value WHERE {
              ?item wdt:$tmdbProp "${title.tmdbId}" .
              ?item ?p ?value .
              ?prop wikibase:directClaim ?p ; wikibase:propertyType wikibase:ExternalId .
              SERVICE wikibase:label { bd:serviceParam wikibase:language "en". }
            }
        """.trimIndent()
        val url = "https://query.wikidata.org/sparql".toHttpUrl().newBuilder()
            .addQueryParameter("query", query)
            .addQueryParameter("format", "json")
            .build().toString()
        val bindings = fetchWithRetry(url).jsonObject["results"]!!.jsonObject["bindings"]!!.jsonArray
        return bindings.map { b ->
            val o = b.jsonObject
            fun v(k: String) = o[k]!!.jsonObject["value"]!!.jsonPrimitive.content
            ExternalId(property = v("prop").substringAfterLast('/'), label = v("propLabel"), value = v("value"))
        }
    }

    /** Query with retries. */
    private suspend fun fetchWithRetry(url: String): JsonElement {
        repeat(2) { attempt ->
            try {
                return Http.getJson(url, mapOf("Accept" to "application/sparql-results+json"))
            } catch (_: Exception) {
                delay(1500L * (attempt + 1))
            }
        }
        return Http.getJson(url, mapOf("Accept" to "application/sparql-results+json"))
    }
}
