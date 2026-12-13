package app.anyware.core.services

import app.anyware.core.model.TitleRef
import java.net.URLEncoder

/** Web links. */
object WebLinks {

    /** Pages for a title. */
    fun forService(service: StreamingService, title: TitleRef, justWatch: String?, id: String?): List<String> {
        val byId = if (id == null) emptyList() else service.deepLinks
            .filter { (it.forType == null || it.forType == title.type) && it.uriTemplate?.startsWith("https://") == true }
            .map { it.uriTemplate!!.replace("{id}", id) }.take(1)
        return (listOfNotNull(justWatch) + byId + listOfNotNull(search(service, title), service.homepage)).distinct()
    }

    fun search(service: StreamingService, title: TitleRef): String? =
        service.webSearch?.replace("{q}", URLEncoder.encode(title.name, "UTF-8").replace("+", "%20"))

    /** JustWatch search page. */
    fun justWatchSearch(title: TitleRef, country: String): String {
        val cc = if (country.equals("GB", true)) "uk" else country.lowercase()
        return "https://www.justwatch.com/$cc/search?q=" + URLEncoder.encode(title.name, "UTF-8")
    }
}
