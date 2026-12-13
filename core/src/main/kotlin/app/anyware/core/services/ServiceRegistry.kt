package app.anyware.core.services

import app.anyware.core.model.ExternalId
import app.anyware.core.model.MediaType

/** Region behaviour. */
enum class VpnUnlock { YES, PARTIAL, NO }

/** Deep link candidate. */
data class DeepLinkCandidate(
    val label: String,
    val uriTemplate: String?,
    val forType: MediaType? = null,
    val extras: Map<String, String> = emptyMap(),
)

data class StreamingService(
    val id: String,
    val displayName: String,
    /** Package names. */
    val packages: List<String>,
    /** Provider names. */
    val providerNamePattern: Regex,
    /** Wikidata labels. */
    val wikidataLabels: List<Regex>,
    val vpnUnlock: VpnUnlock,
    val deepLinks: List<DeepLinkCandidate>,
    /** Search link. */
    val searchUri: String? = null,
    /** Website. */
    val homepage: String? = null,
    /** Website search page. */
    val webSearch: String? = null,
    /** Watching needs no subscription. */
    val free: Boolean = false,
) {
    fun candidatesFor(type: MediaType): List<DeepLinkCandidate> =
        deepLinks.filter { it.forType == null || it.forType == type } + OPEN_APP

    companion object {
        val OPEN_APP = DeepLinkCandidate("Open app (no title)", null)
    }
}

private fun names(vararg n: String) = Regex("^(" + n.joinToString("|") + ")$", RegexOption.IGNORE_CASE)
private fun label(p: String) = Regex(p, RegexOption.IGNORE_CASE)

object ServiceRegistry {

    val all: List<StreamingService> = listOf(
        StreamingService(
            id = "netflix", displayName = "Netflix",
            homepage = "https://www.netflix.com/", webSearch = "https://www.netflix.com/search?q={q}",
            packages = listOf("com.netflix.ninja", "com.netflix.mediaclient"),
            providerNamePattern = names("netflix", "netflix basic with ads", "netflix standard with ads", "netflix kids"),
            wikidataLabels = listOf(label("^netflix id$")),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = listOf(
                DeepLinkCandidate("netflix://title/{id}", "netflix://title/{id}"),
                DeepLinkCandidate("https …/title/{id} + source=30", "https://www.netflix.com/title/{id}", extras = mapOf("source" to "30")),
                DeepLinkCandidate("https …/watch/{id} + source=30", "https://www.netflix.com/watch/{id}", extras = mapOf("source" to "30")),
                DeepLinkCandidate("https …/title/{id}", "https://www.netflix.com/title/{id}"),
            ),
        ),
        StreamingService(
            id = "disneyplus", displayName = "Disney+",
            homepage = "https://www.disneyplus.com/", webSearch = "https://www.disneyplus.com/browse/search?q={q}",
            packages = listOf("com.disney.disneyplus"),
            providerNamePattern = names("disney plus", "disney\\+"),
            wikidataLabels = listOf(label("^disney\\+ browse id"), label("^disney\\+ (movie|series) id")),
            vpnUnlock = VpnUnlock.PARTIAL,
            deepLinks = listOf(
                DeepLinkCandidate("…/movies/x/{id}", "https://www.disneyplus.com/movies/x/{id}", MediaType.MOVIE),
                DeepLinkCandidate("…/series/x/{id}", "https://www.disneyplus.com/series/x/{id}", MediaType.TV),
                DeepLinkCandidate("…/video/{id}", "https://www.disneyplus.com/video/{id}"),
                DeepLinkCandidate("…/browse/{id} (entity- ids)", "https://www.disneyplus.com/browse/{id}"),
            ),
        ),
        StreamingService(
            id = "primevideo", displayName = "Prime Video",
            homepage = "https://www.primevideo.com/", webSearch = "https://www.primevideo.com/search?phrase={q}",
            packages = listOf("com.amazon.avod", "com.amazon.firebat", "com.amazon.avod.thirdpartyclient"),
            providerNamePattern = names("amazon prime video", "prime video", "amazon video", "amazon prime video with ads"),
            wikidataLabels = listOf(label("prime video")),
            vpnUnlock = VpnUnlock.NO,
            deepLinks = listOf(
                DeepLinkCandidate("app.primevideo.com/detail?gti=", "https://app.primevideo.com/detail?gti={id}"),
                DeepLinkCandidate("watch.amazon.com/detail?gti=", "https://watch.amazon.com/detail?gti={id}"),
                DeepLinkCandidate("primevideo.com/detail/{id}", "https://www.primevideo.com/detail/{id}"),
                DeepLinkCandidate("amazon.com/gp/video/detail/{id}", "https://www.amazon.com/gp/video/detail/{id}"),
            ),
        ),
        StreamingService(
            id = "appletv", displayName = "Apple TV",
            homepage = "https://tv.apple.com/", webSearch = "https://tv.apple.com/search?term={q}",
            packages = listOf("com.apple.atve.amazon.appletv", "com.apple.atve.androidtv.appletv"),
            providerNamePattern = names("apple tv plus", "apple tv\\+", "apple tv", "apple tv store"),
            wikidataLabels = listOf(label("^apple tv (movie|show|series) id")),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = listOf(
                DeepLinkCandidate("tv.apple.com/movie/{id}", "https://tv.apple.com/movie/{id}", MediaType.MOVIE),
                DeepLinkCandidate("tv.apple.com/show/{id}", "https://tv.apple.com/show/{id}", MediaType.TV),
                DeepLinkCandidate("tv.apple.com/us/movie/x/{id}", "https://tv.apple.com/us/movie/x/{id}", MediaType.MOVIE),
                DeepLinkCandidate("tv.apple.com/us/show/x/{id}", "https://tv.apple.com/us/show/x/{id}", MediaType.TV),
            ),
        ),
        StreamingService(
            id = "max", displayName = "Max",
            homepage = "https://play.hbomax.com/", webSearch = "https://play.hbomax.com/search/result?q={q}",
            packages = listOf("com.wbd.stream", "com.hbo.hbonow"),
            providerNamePattern = names("max", "hbo max", "max amazon channel"),
            wikidataLabels = listOf(label("^(hbo )?max .*id")),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = listOf(
                DeepLinkCandidate("play.max.com/movie/{id}", "https://play.max.com/movie/{id}", MediaType.MOVIE),
                DeepLinkCandidate("play.max.com/show/{id}", "https://play.max.com/show/{id}", MediaType.TV),
            ),
            searchUri = "https://play.hbomax.com/search",
        ),
        StreamingService(
            id = "hulu", displayName = "Hulu",
            homepage = "https://www.hulu.com/", webSearch = "https://www.hulu.com/search?q={q}",
            packages = listOf("com.hulu.plus", "com.hulu.livingroomplus"),
            providerNamePattern = names("hulu"),
            wikidataLabels = listOf(label("^hulu (movie|series|show) id")),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = listOf(
                DeepLinkCandidate("hulu.com/movie/{id}", "https://www.hulu.com/movie/{id}", MediaType.MOVIE),
                DeepLinkCandidate("hulu.com/series/{id}", "https://www.hulu.com/series/{id}", MediaType.TV),
                DeepLinkCandidate("hulu.com/watch/{id}", "https://www.hulu.com/watch/{id}"),
            ),
        ),
        StreamingService(
            id = "paramountplus", displayName = "Paramount+",
            homepage = "https://www.paramountplus.com/", webSearch = "https://www.paramountplus.com/search/",
            packages = listOf("com.cbs.ott", "com.cbs.app"),
            providerNamePattern = names("paramount plus", "paramount\\+", "paramount plus premium", "paramount plus essential"),
            wikidataLabels = listOf(label("^paramount\\+")),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = listOf(
                DeepLinkCandidate("paramountplus.com/movies/x/{id}", "https://www.paramountplus.com/movies/x/{id}/", MediaType.MOVIE),
                DeepLinkCandidate("paramountplus.com/shows/{id}", "https://www.paramountplus.com/shows/{id}/", MediaType.TV),
            ),
        ),
        StreamingService(
            id = "peacock", displayName = "Peacock",
            homepage = "https://www.peacocktv.com/",
            packages = listOf("com.peacocktv.peacockandroid", "com.peacock.peacockfiretv"),
            providerNamePattern = names("peacock", "peacock premium", "peacock premium plus"),
            wikidataLabels = listOf(label("^peacock")),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = listOf(
                DeepLinkCandidate("peacocktv.com/watch/asset/{id}", "https://www.peacocktv.com/watch/asset/{id}"),
            ),
        ),
        StreamingService(
            id = "bbciplayer", displayName = "BBC iPlayer",
            homepage = "https://www.bbc.co.uk/iplayer", webSearch = "https://www.bbc.co.uk/iplayer/search?q={q}", free = true,
            packages = listOf("bbc.iplayer.android", "uk.co.bbc.iplayer"),
            providerNamePattern = names("bbc iplayer"),
            wikidataLabels = listOf(label("iplayer")),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = listOf(
                DeepLinkCandidate("bbc.co.uk/iplayer/episodes/{id}", "https://www.bbc.co.uk/iplayer/episodes/{id}", MediaType.TV),
                DeepLinkCandidate("bbc.co.uk/iplayer/episode/{id}", "https://www.bbc.co.uk/iplayer/episode/{id}"),
            ),
        ),
        StreamingService(
            id = "crunchyroll", displayName = "Crunchyroll",
            homepage = "https://www.crunchyroll.com/", webSearch = "https://www.crunchyroll.com/search?q={q}",
            packages = listOf("com.crunchyroll.crunchyroid"),
            providerNamePattern = names("crunchyroll"),
            wikidataLabels = listOf(label("^crunchyroll")),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = listOf(
                DeepLinkCandidate("crunchyroll.com/series/{id}", "https://www.crunchyroll.com/series/{id}", MediaType.TV),
            ),
        ),
        StreamingService(
            id = "tubi", displayName = "Tubi",
            homepage = "https://tubitv.com/", webSearch = "https://tubitv.com/search/{q}", free = true,
            packages = listOf("com.tubitv"),
            providerNamePattern = names("tubi", "tubi tv"),
            wikidataLabels = listOf(label("^tubi")),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = listOf(
                DeepLinkCandidate("tubitv.com/movies/{id}", "https://tubitv.com/movies/{id}", MediaType.MOVIE),
                DeepLinkCandidate("tubitv.com/series/{id}", "https://tubitv.com/series/{id}", MediaType.TV),
            ),
        ),
        StreamingService(
            id = "plutotv", displayName = "Pluto TV",
            homepage = "https://pluto.tv/", free = true,
            packages = listOf("tv.pluto.android"),
            providerNamePattern = names("pluto tv"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "stan", displayName = "Stan",
            homepage = "https://play.stan.com.au/",
            packages = listOf("au.com.stan.and"),
            providerNamePattern = names("stan"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "binge", displayName = "BINGE",
            homepage = "https://binge.com.au/",
            packages = listOf("au.com.streamotion.ares"),
            providerNamePattern = names("binge"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "sbs", displayName = "SBS On Demand",
            homepage = "https://www.sbs.com.au/ondemand/", free = true,
            packages = listOf("com.sbs.ondemand.android"),
            providerNamePattern = names("sbs on demand"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "iview", displayName = "ABC iview",
            homepage = "https://iview.abc.net.au/", free = true,
            packages = listOf("au.net.abc.iview"),
            providerNamePattern = names("abc iview"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "9now", displayName = "9Now",
            homepage = "https://www.9now.com.au/", free = true,
            packages = listOf("au.com.mi9.jumpin.app"),
            providerNamePattern = names("9now"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "7plus", displayName = "7plus",
            homepage = "https://7plus.com.au/", free = true,
            packages = listOf("com.swm.live"),
            providerNamePattern = names("7plus"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "10", displayName = "10",
            homepage = "https://10.com.au/", free = true,
            packages = emptyList(),
            providerNamePattern = names("tenplay", "10 play", "ten play", "10"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "britbox", displayName = "BritBox",
            homepage = "https://www.britbox.com/",
            packages = listOf("com.britbox.us"),
            providerNamePattern = names("britbox"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "amcplus", displayName = "AMC+",
            homepage = "https://www.amcplus.com/",
            packages = listOf("com.amcplus.amcfullepisodes"),
            providerNamePattern = names("amc\\+", "amc plus"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "shudder", displayName = "Shudder",
            homepage = "https://www.shudder.com/",
            packages = emptyList(),
            providerNamePattern = names("shudder"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "acorntv", displayName = "Acorn TV",
            homepage = "https://acorn.tv/",
            packages = listOf("com.acorn.tv"),
            providerNamePattern = names("acorn tv", "acorntv"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "mubi", displayName = "MUBI",
            homepage = "https://mubi.com/",
            packages = listOf("com.mubi"),
            providerNamePattern = names("mubi"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "viki", displayName = "Rakuten Viki",
            homepage = "https://www.viki.com/",
            packages = listOf("com.viki.android"),
            providerNamePattern = names("rakuten viki"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "itvx", displayName = "ITVX",
            homepage = "https://www.itv.com/", free = true,
            packages = listOf("air.ITVMobilePlayer"),
            providerNamePattern = names("itvx", "itvx premium"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "channel4", displayName = "Channel 4",
            homepage = "https://www.channel4.com/", free = true,
            packages = listOf("com.channel4.ondemand"),
            providerNamePattern = names("channel 4"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "my5", displayName = "5",
            homepage = "https://www.channel5.com/", free = true,
            packages = listOf("com.mobileiq.demand5"),
            providerNamePattern = names("my5", "channel 5"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "cbcgem", displayName = "CBC Gem",
            homepage = "https://gem.cbc.ca/", free = true,
            packages = listOf("ca.cbc.android.cbctv"),
            providerNamePattern = names("cbc gem"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "crave", displayName = "Crave",
            homepage = "https://www.crave.ca/",
            packages = listOf("ca.bellmedia.cravetv"),
            providerNamePattern = names("crave"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "discoveryplus", displayName = "discovery+",
            homepage = "https://www.discoveryplus.com/",
            packages = listOf("com.discovery.discoveryplus.mobile"),
            providerNamePattern = names("discovery\\+", "discovery plus"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "roku", displayName = "The Roku Channel",
            homepage = "https://therokuchannel.roku.com/", free = true,
            packages = listOf("com.roku.web.trc"),
            providerNamePattern = names("the roku channel"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "plex", displayName = "Plex",
            homepage = "https://watch.plex.tv/", free = true,
            packages = listOf("com.plexapp.android"),
            providerNamePattern = names("plex"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
        StreamingService(
            id = "kanopy", displayName = "Kanopy",
            homepage = "https://www.kanopy.com/", free = true,
            packages = listOf("com.kanopy"),
            providerNamePattern = names("kanopy"),
            wikidataLabels = emptyList(),
            vpnUnlock = VpnUnlock.YES,
            deepLinks = emptyList(),
        ),
    )

    private val byId = all.associateBy { it.id }

    fun byId(id: String): StreamingService? = byId[id]

    fun forProviderName(name: String): StreamingService? =
        all.firstOrNull { it.providerNamePattern.matches(name.trim()) }

    /** All ids per service. */
    fun allServiceIds(ids: List<ExternalId>): Map<String, List<String>> {
        val titleIds = ids.filter { !it.label.contains("episode", true) && !it.label.contains("season", true) }
        return all.mapNotNull { service ->
            val found = service.wikidataLabels.flatMap { pattern -> titleIds.filter { pattern.containsMatchIn(it.label) } }
                .map { it.value }.distinct()
            if (found.isEmpty()) null else service.id to found
        }.toMap()
    }

    /** Best id per service. */
    fun serviceIds(ids: List<ExternalId>): Map<String, String> = allServiceIds(ids).mapValues { it.value.first() }
}
