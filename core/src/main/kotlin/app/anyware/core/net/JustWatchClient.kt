package app.anyware.core.net

import app.anyware.core.model.MediaType
import app.anyware.core.model.TitleRef
import app.anyware.core.services.ServiceRegistry
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** JustWatch client. */
class JustWatchClient {

    private val cache = mutableMapOf<String, Map<String, String>>()

    /** Links per service. */
    suspend fun links(title: TitleRef, country: String): Map<String, String> {
        val key = "${title.type}:${title.tmdbId}:$country"
        cache[key]?.let { return it }
        return parseLinks(fetch(title, country), title).also { cache[key] = it }
    }

    private val webCache = mutableMapOf<String, Map<String, String>>()

    /** Web links per provider. */
    suspend fun webLinks(title: TitleRef, country: String): Map<String, String> {
        val key = "${title.type}:${title.tmdbId}:$country"
        webCache[key]?.let { return it }
        return parseWebLinks(fetch(title, country), title).also { webCache[key] = it }
    }

    private suspend fun fetch(title: TitleRef, country: String): JsonElement {
        val body = buildJsonObject {
            put("query", QUERY)
            put("variables", buildJsonObject {
                put("c", country.uppercase())
                put("q", title.name)
            })
        }.toString()
        return Http.postJson(ENDPOINT, body, userAgent = "Mozilla/5.0 (Linux; Android 9; AFT) AnyWare")
    }

    companion object {
        const val ENDPOINT = "https://apis.justwatch.com/graphql"

        val QUERY = """
            query AnyWareLinks(${'$'}c: Country!, ${'$'}q: String!) {
              popularTitles(country: ${'$'}c, first: 8, filter: { searchQuery: ${'$'}q }) {
                edges { node {
                  objectType
                  content(country: ${'$'}c, language: "en") { externalIds { tmdbId } }
                  offers(country: ${'$'}c, platform: WEB) {
                    standardWebURL
                    deeplinkURL(platform: ANDROID_TV)
                    package { clearName }
                  }
                } }
              }
            }
        """.trimIndent()

        /** Provider key. */
        fun providerKey(providerName: String): String =
            ServiceRegistry.forProviderName(providerName)?.id ?: providerName.trim().lowercase()

        /** Parses web links. */
        fun parseWebLinks(reply: JsonElement, title: TitleRef): Map<String, String> {
            val out = linkedMapOf<String, String>()
            offersOf(reply, title).forEach { offer ->
                val name = offer["package"]?.obj()?.str("clearName") ?: return@forEach
                val link = offer.str("standardWebURL")?.takeIf { it.startsWith("https://") && it.removePrefix("https://").trimEnd('/').contains('/') } ?: return@forEach
                out.putIfAbsent(providerKey(name), link)
            }
            return out
        }

        /** Parses a JustWatch search. */
        fun parseLinks(reply: JsonElement, title: TitleRef): Map<String, String> {
            val out = linkedMapOf<String, String>()
            offersOf(reply, title).forEach { offer ->
                val name = offer["package"]?.obj()?.str("clearName") ?: return@forEach
                val service = ServiceRegistry.forProviderName(name) ?: return@forEach
                val link = offer.str("deeplinkURL")?.takeIf { it.startsWith("intent://") } ?: offer.str("standardWebURL") ?: return@forEach
                out.putIfAbsent(service.id, link)
            }
            return out
        }

        private fun offersOf(reply: JsonElement, title: TitleRef): List<JsonObject> {
            val wantType = if (title.type == MediaType.MOVIE) "MOVIE" else "SHOW"
            val edges = reply.jsonObject["data"]?.obj()?.get("popularTitles")?.obj()?.get("edges")?.jsonArray ?: return emptyList()
            val node = edges.map { it.jsonObject["node"]!!.jsonObject }.firstOrNull { n ->
                n.str("objectType") == wantType &&
                    n["content"]?.obj()?.get("externalIds")?.obj()?.str("tmdbId") == title.tmdbId.toString()
            } ?: return emptyList()
            return node["offers"]?.takeIf { it !is JsonNull }?.jsonArray?.map { it.jsonObject } ?: emptyList()
        }

        private fun JsonElement.obj(): JsonObject? = this as? JsonObject
        private fun JsonObject.str(k: String): String? = (this[k]?.takeIf { it !is JsonNull })?.jsonPrimitive?.contentOrNull
    }
}
