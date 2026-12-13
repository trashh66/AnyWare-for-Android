package app.anyware

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.anyware.core.SampleTitles
import app.anyware.core.grouping.AvailabilityGrouper
import app.anyware.core.grouping.Groups
import app.anyware.core.grouping.GroupingInput
import app.anyware.core.grouping.Recommendation
import app.anyware.core.net.JustWatchClient
import app.anyware.core.services.WebLinks
import app.anyware.core.model.ExternalId
import app.anyware.core.model.Offer
import app.anyware.core.model.TitleRef
import app.anyware.core.services.DeepLinkCandidate
import app.anyware.core.services.ServiceRegistry
import app.anyware.core.services.StreamingService
import app.anyware.core.vpn.ConfigCountry
import app.anyware.core.peers.ConfigSelector
import app.anyware.lan.LanHandler
import app.anyware.lan.LanServer
import app.anyware.launcher.LaunchResult
import app.anyware.vpn.ConfigEntry
import app.anyware.vpn.ConfigStore
import app.anyware.vpn.VpnState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

enum class Screen(val title: String) {
    Home("AnyWare"), Detail("Title"), Settings("Settings"), PhoneSetup("Setup"),
    VpnLab("VPN"), DeepLinkLab("Deep-link test"), DataLab("Data test"),
    InstalledApps("Installed apps"), Report("Test report"),
}

enum class LaunchPhase { Connecting, Loading, Ready, Failed }

/** Launch sequence state. */
data class LaunchSeq(
    val title: TitleRef,
    val service: String,
    val from: String?,
    val to: String,
    val viaVpn: Boolean,
    val phase: LaunchPhase,
    val lines: List<String> = emptyList(),
    val error: String? = null,
)

/** A launch awaiting the user's verdict. */
data class PendingVerdict(
    val lab: String,
    val question: String,
    val options: List<String>,
    val data: Map<String, String>,
    val failureKey: Pair<String, String>? = null,
)

data class DetailState(
    val title: TitleRef,
    val loading: Boolean = true,
    val error: String? = null,
    val offers: List<Offer> = emptyList(),
    val serviceIds: Map<String, String> = emptyMap(),
    val groups: Groups? = null,
    /** Recommendations. */
    val recommended: List<Recommendation> = emptyList(),
)

data class DataRow(
    val name: String,
    val found: Boolean,
    val countriesWithWatch: Int = 0,
    val watchNow: List<String> = emptyList(),
    val vpnCountries: Int = 0,
    val servicesAnywhere: Set<String> = emptySet(),
    val wikidataServices: Set<String> = emptySet(),
    val error: String? = null,
)

class MainViewModel(app: Application) : AndroidViewModel(app), LanHandler {

    val c = (app as AnyWareApp).container
    private val ctx: Context get() = getApplication()
    val isTv: Boolean = Device.isTv(app)

    // ---------- navigation ----------
    private val backStack = mutableStateListOf(Screen.Home)
    val screen: Screen get() = backStack.last()
    fun go(s: Screen) { toast = null; backStack.add(s) }
    fun back(): Boolean {
        if (backStack.size <= 1) return false
        if (screen == Screen.PhoneSetup) stopLan()
        backStack.removeAt(backStack.lastIndex)
        return true
    }

    // ---------- shared status ----------
    val vpnState = c.vpn.state
    var exitInfo by mutableStateOf<String?>(null)
    var toast by mutableStateOf<String?>(null)
    var configs by mutableStateOf(c.configs.list())
        private set
    var installed by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var homeCountry by mutableStateOf(c.settings.homeCountry)
        private set
    var tmdbKeySet by mutableStateOf(c.settings.tmdbKey != null)
        private set
    /** Where the TMDB key comes from. */
    var tmdbKeySource by mutableStateOf(c.settings.tmdbKeySource)
        private set
    /** VPN auto-off time in minutes. */
    var vpnTimerMinutes by mutableStateOf(c.settings.vpnTimerMinutes)
        private set

    /** Cycles the auto-off timer. */
    fun cycleVpnTimer() {
        val choices = Settings.VPN_TIMER_CHOICES
        val next = choices[(choices.indexOf(vpnTimerMinutes) + 1).mod(choices.size)]
        c.settings.vpnTimerMinutes = next
        vpnTimerMinutes = next
        (c.vpn.state.value as? VpnState.On)?.let { TunnelKeepAliveService.start(ctx, it.entry.country) }
    }

    /** When the tunnel turns itself off. */
    fun vpnOffAt(): Long = c.settings.vpnOffAt

    init {
        refreshInstalled()
        if (homeCountry == null) viewModelScope.launch {
            runCatching { c.ipGeo.lookup() }.onSuccess {
                if (c.vpn.state.value !is VpnState.On) {
                    c.settings.homeCountry = it.countryCode
                    homeCountry = it.countryCode
                }
            }
        }
    }

    fun refreshInstalled() { installed = c.installedApps.installedServices() }
    private fun refreshConfigs() { configs = c.configs.list() }
    private fun refreshSettings() { homeCountry = c.settings.homeCountry; tmdbKeySet = c.settings.tmdbKey != null; tmdbKeySource = c.settings.tmdbKeySource }

    // ---------- VPN permission (Activity launches the system dialog) ----------
    var permissionRequest by mutableStateOf<Intent?>(null)
        private set
    private var permissionResult: CompletableDeferred<Boolean>? = null

    fun onPermissionResult(granted: Boolean) {
        permissionRequest = null
        permissionResult?.complete(granted)
    }

    private suspend fun ensureVpnPermission(): Boolean {
        val intent = c.vpn.permissionIntent() ?: return true
        val d = CompletableDeferred<Boolean>()
        permissionResult = d
        permissionRequest = intent
        return d.await() && c.vpn.permissionIntent() == null
    }

    // ---------- verdict after launching another app ----------
    var pendingVerdict by mutableStateOf<PendingVerdict?>(null)
        private set
    var showVerdict by mutableStateOf(false)
        private set
    private var pausedSinceLaunch = false
    private var verdictFallback: Job? = null
    private val failures = mutableMapOf<Pair<String, String>, Int>()

    private fun askAfterLaunch(v: PendingVerdict) {
        pendingVerdict = v
        pausedSinceLaunch = false
        showVerdict = false
        verdictFallback?.cancel()
        verdictFallback = viewModelScope.launch { delay(6000); if (!pausedSinceLaunch && pendingVerdict != null) showVerdict = true }
    }

    fun onActivityPaused() { if (pendingVerdict != null) pausedSinceLaunch = true }
    fun onActivityResumed() { if (pendingVerdict != null && pausedSinceLaunch) showVerdict = true }

    fun answerVerdict(answer: String?) {
        val v = pendingVerdict ?: return
        if (answer != null) {
            c.report.add(v.lab, answer, v.data + ("verdict" to answer))
            if (v.failureKey != null && answer != v.options.first()) failures[v.failureKey] = (failures[v.failureKey] ?: 0) + 1
            toast = "Saved: $answer"
        }
        pendingVerdict = null
        showVerdict = false
        verdictFallback?.cancel()
    }

    // ---------- phone setup (LAN server) ----------
    var lanUrl by mutableStateOf<String?>(null)
        private set
    private var lan: LanServer? = null

    fun startLan() {
        if (lan != null) return
        val s = LanServer(this)
        if (s.start()) {
            lan = s
            lanUrl = s.url()
        } else toast = "Couldn't start the setup server"
    }

    fun stopLan() { lan?.stop(); lan = null; lanUrl = null }

    override fun onConfigUpload(fileName: String, text: String): String {
        val config = try { ConfigStore.parse(text) } catch (e: Exception) { return "Error: not a valid WireGuard config (${e.message})" }
        var source = "name"
        val country = ConfigCountry.guess(fileName, text) ?: run {
            source = "ip"
            val host = config.peers.firstOrNull()?.endpoint?.orElse(null)?.host
            host?.let { h -> runCatching { runBlocking { c.ipGeo.lookup(h) }.countryCode }.getOrNull() }
        } ?: run { source = "unknown"; "??" }
        val entry = c.configs.add(fileName, text, country, source)
        viewModelScope.launch(Dispatchers.Main) { refreshConfigs() }
        c.report.add("vpn-import", "Imported ${entry.country}", mapOf("file" to fileName, "country" to entry.country, "countrySource" to source, "endpoint" to entry.endpoint))
        return "Saved as ${entry.country} " + when (source) {
            "name" -> "(from the server name)"
            "ip" -> "(from the server's IP address)"
            else -> "(country unknown: set it in AnyWare)"
        }
    }

    /** Adds picked config files. */
    fun importFiles(uris: List<android.net.Uri>) = viewModelScope.launch {
        if (uris.isEmpty()) return@launch
        var ok = 0
        withContext(Dispatchers.IO) {
            for (u in uris) runCatching {
                val name = ctx.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "config.conf"
                val text = ctx.contentResolver.openInputStream(u)!!.use { it.readBytes().take(64 * 1024).toByteArray().decodeToString() }
                if (!onConfigUpload(name, text).startsWith("Error")) ok++
            }
        }
        toast = "Added $ok of ${uris.size} file(s)"
    }

    override fun onSettings(form: Map<String, String>): String {
        val changed = mutableListOf<String>()
        form["tmdb"]?.trim()?.takeIf { it.isNotEmpty() }?.let { c.settings.tmdbKey = it; changed += "TMDB key" }
        form["home"]?.trim()?.takeIf { it.length == 2 }?.let { c.settings.homeCountry = it; changed += "home country" }
        form["audio"]?.trim()?.takeIf { it.length == 2 }?.let { c.settings.audioLang = it; changed += "audio language" }
        viewModelScope.launch(Dispatchers.Main) { refreshSettings() }
        return if (changed.isEmpty()) "Nothing to save" else "Saved: " + changed.joinToString()
    }

    override fun statusJson(): String = buildJsonObject {
        put("configs", c.configs.list().size)
        putJsonArray("countries") { c.configs.countries().sorted().forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } }
        put("tmdbKeySet", c.settings.tmdbKey != null)
        put("tmdbKey", c.settings.tmdbKeySource)
        put("home", c.settings.homeCountry ?: "")
        put("audio", c.settings.audioLang)
    }.toString()

    override fun reportJson(): String = c.report.exportJson(BuildConfigInfo.version(ctx))

    // ---------- VPN ----------
    val vpnLog = mutableStateListOf<String>()
    var vpnBusy by mutableStateOf(false)
        private set

    private fun log(s: String) { vpnLog.add(0, s); if (vpnLog.size > 60) vpnLog.removeAt(vpnLog.lastIndex) }

    /** Connects to a config. */
    private suspend fun connectAndVerify(entry: ConfigEntry, lab: String): Boolean {
        val t0 = System.currentTimeMillis()
        val timing = try { c.vpn.connect(entry) } catch (e: Exception) {
            log("✗ ${entry.country} ${entry.fileName}: ${e.message}")
            c.report.add(lab, "Connect failed ${entry.country}", mapOf("file" to entry.fileName, "country" to entry.country, "error" to (e.message ?: "")))
            return false
        }
        TunnelKeepAliveService.start(ctx, entry.country)
        var geo = runCatching { c.ipGeo.lookup() }
        if (geo.getOrNull()?.countryCode != entry.country) { delay(1500); geo = runCatching { c.ipGeo.lookup() } }
        val total = System.currentTimeMillis() - t0
        val g = geo.getOrNull()
        val ok = g?.countryCode == entry.country
        exitInfo = g?.let { "${it.countryCode} · ${it.city ?: "?"} · ${it.ip}" } ?: "exit check failed"
        log(
            (if (ok) "✓ " else "✗ ") + "${entry.country} (${entry.fileName}): tunnel up ${timing.upMs} ms, handshake " +
                (timing.handshakeMs?.let { "$it ms" } ?: "NONE") + ", verified in $total ms, exit ${g?.countryCode ?: "?"}",
        )
        c.report.add(
            lab, (if (ok) "Connected " else "Exit mismatch ") + entry.country,
            mapOf(
                "file" to entry.fileName, "country" to entry.country, "endpoint" to entry.endpoint,
                "downMs" to timing.downMs.toString(), "upMs" to timing.upMs.toString(),
                "handshakeMs" to (timing.handshakeMs?.toString() ?: "none"), "verifiedMs" to total.toString(),
                "exitCountry" to (g?.countryCode ?: "?"), "exitIp" to (g?.ip ?: "?"), "exitOrg" to (g?.org ?: "?"),
                "geoSource" to (g?.source ?: geo.exceptionOrNull()?.message ?: "?"),
            ),
        )
        return ok
    }

    fun connect(entry: ConfigEntry) = viewModelScope.launch {
        if (vpnBusy) return@launch
        vpnBusy = true
        try {
            if (!ensureVpnPermission()) { log("✗ VPN permission not given"); return@launch }
            connectAndVerify(entry, "vpn")
        } finally { vpnBusy = false }
    }

    fun disconnect() = viewModelScope.launch {
        c.vpn.disconnect()
        TunnelKeepAliveService.stop(ctx)
        exitInfo = null
        log("VPN off")
    }

    fun checkExit() = viewModelScope.launch {
        exitInfo = "checking…"
        exitInfo = runCatching { c.ipGeo.lookup() }.fold({ "${it.countryCode} · ${it.city ?: "?"} · ${it.ip} · ${it.org ?: ""} (${it.source})" }, { "failed: ${it.message}" })
    }

    /** Switch test across all countries. */
    fun runSwitchTest() = viewModelScope.launch {
        if (vpnBusy) return@launch
        vpnBusy = true
        try {
            if (!ensureVpnPermission()) { log("✗ VPN permission not given"); return@launch }
            val firstPerCountry = configs.filter { it.country != "??" }.groupBy { it.country }.map { it.value.first() }
            if (firstPerCountry.size < 2) { log("Add configs for at least 2 countries first"); return@launch }
            log("Switch test: ${firstPerCountry.joinToString { it.country }} and back")
            val order = firstPerCountry + firstPerCountry.first()
            var ok = 0
            for (e in order) if (connectAndVerify(e, "vpn-switch")) ok++
            log("Switch test done: $ok/${order.size} verified")
            c.report.add("vpn-switch", "Switch test: $ok/${order.size} verified", mapOf("countries" to order.joinToString { it.country }))
        } finally { vpnBusy = false }
    }

    fun deleteConfig(entry: ConfigEntry) { c.configs.delete(entry.id); refreshConfigs() }

    fun setConfigCountry(entry: ConfigEntry, country: String) {
        if (country.length != 2) return
        c.configs.setCountry(entry.id, country)
        refreshConfigs()
    }

    // ---------- search & detail ----------
    var query by mutableStateOf("")
    var results by mutableStateOf<List<TitleRef>>(emptyList())
        private set
    var searchBusy by mutableStateOf(false)
        private set
    var searchError by mutableStateOf<String?>(null)
        private set
    var detail by mutableStateOf<DetailState?>(null)
        private set

    private var lastSearched: String? = null
    /** Voice search key presses. */
    var voiceRequests by mutableStateOf(0)
        private set

    fun onVoiceKey() {
        if (!isTv || launchSeq != null) return
        while (screen != Screen.Home && back()) { }
        voiceRequests++
    }

    /** Searches if the text changed. */
    fun searchIfChanged() { if (query.trim() != lastSearched && !searchBusy) search() }

    fun search() = viewModelScope.launch {
        if (query.isBlank()) return@launch
        lastSearched = query.trim()
        searchBusy = true
        searchError = null
        runCatching { c.tmdb.search(query.trim()) }
            .onSuccess { r -> results = r.sortedBy { it.posterPath == null }; if (r.isEmpty()) searchError = "Nothing found for \"${query.trim()}\"" }
            .onFailure { searchError = it.message }
        searchBusy = false
    }

    fun openDetail(t: TitleRef) {
        detail = DetailState(t)
        go(Screen.Detail)
        viewModelScope.launch { loadDetail(t) }
    }

    private suspend fun loadDetail(t: TitleRef) {
        val offers = runCatching { c.tmdb.watchProviders(t) }
        if (offers.isFailure) { detail = DetailState(t, false, offers.exceptionOrNull()?.message); return }
        val ids = runCatching { ServiceRegistry.serviceIds(c.wikidata.externalIds(t)) }.getOrDefault(emptyMap())
        val input = GroupingInput(
            offers = offers.getOrThrow(),
            installedServices = installed.keys,
            homeCountry = homeCountry ?: "US",
            vpnCountries = c.configs.countries(),
            deepLinkServices = ids.keys,
            preferredAudioLang = c.settings.audioLang,
            failures = failures,
        )
        val more = if (isTv) emptyList() else AvailabilityGrouper.recommend(input)
        detail = DetailState(t, false, null, offers.getOrThrow(), ids, AvailabilityGrouper.group(input), more)
    }

    /** Best way to open a service for this title. */
    private fun bestCandidate(service: StreamingService, t: TitleRef, ids: Map<String, String>): DeepLinkCandidate =
        service.candidatesFor(t.type).firstOrNull { it.uriTemplate != null && ids[service.id] != null } ?: StreamingService.OPEN_APP

    /** One way to open a title. */
    private class Attempt(val how: String, val onTitle: Boolean, val start: () -> LaunchResult)

    /** Ways to open a service on a title. */
    private suspend fun planOpen(service: StreamingService, pkg: String, t: TitleRef, ids: Map<String, String>, country: String): List<Attempt> {
        val out = mutableListOf<Attempt>()
        if (!isTv) {
            val jw = runCatching { c.justWatch.webLinks(t, country)[service.id] }.getOrNull()
            WebLinks.forService(service, t, jw, ids[service.id]).filter { it != service.homepage }
                .forEachIndexed { i, url -> out += Attempt("web link", i == 0 && jw != null) { c.launcher.launchUri(pkg, url) } }
            out += Attempt(StreamingService.OPEN_APP.label, false) { c.launcher.launch(pkg, StreamingService.OPEN_APP, null) }
            return out
        }
        val cand = bestCandidate(service, t, ids)
        if (cand.uriTemplate != null) out += Attempt(cand.label, true) { c.launcher.launch(pkg, cand, ids[service.id]) }
        else {
            val jw = runCatching { c.justWatch.links(t, country)[service.id] }
                .onFailure { c.report.add("justwatch", "JustWatch lookup failed", mapOf("title" to t.name, "country" to country, "error" to (it.message ?: "?"))) }
                .getOrNull()
            if (jw != null) out += Attempt("justwatch", true) { c.launcher.launchUri(pkg, jw) }
        }
        service.searchUri?.let { s -> out += Attempt("search screen", false) { c.launcher.launchUri(pkg, s) } }
        out += Attempt(StreamingService.OPEN_APP.label, false) { c.launcher.launch(pkg, StreamingService.OPEN_APP, null) }
        return out
    }

    private suspend fun planWeb(offer: Offer, d: DetailState): List<Attempt> {
        val jw = runCatching { c.justWatch.webLinks(d.title, offer.country)[JustWatchClient.providerKey(offer.providerName)] }.getOrNull()
        val service = offer.serviceId?.let(ServiceRegistry::byId)
        val urls = (if (service != null) WebLinks.forService(service, d.title, jw, d.serviceIds[service.id]) else listOfNotNull(jw)) +
            WebLinks.justWatchSearch(d.title, offer.country)
        return urls.mapIndexed { i, url -> Attempt("browser", i == 0 && jw != null) { c.launcher.openInBrowser(url) } }
    }

    fun openStore(offer: Offer) {
        if (!isTv) return watchOnWeb(offer)
        val pkg = offer.serviceId?.let(ServiceRegistry::byId)?.packages?.firstOrNull() ?: run { toast = "${offer.providerName} isn't in AnyWare's app list yet"; return }
        (c.launcher.openStorePage(pkg) as? LaunchResult.Failed)?.let { toast = it.reason }
    }

    // ---------- launch sequence: (VPN) → find the link → shatter → open the app ----------
    var launchSeq by mutableStateOf<LaunchSeq?>(null)
        private set
    private var launchJob: Job? = null

    /** Cancels the launch sequence. */
    fun cancelLaunch() { launchJob?.cancel(); launchJob = null; launchSeq = null }

    /** Plays an offer. */
    fun play(offer: Offer) {
        if (launchJob?.isActive == true) return
        launchJob = viewModelScope.launch { runPlay(offer) }
    }

    /** Watches an offer on the web. */
    fun watchOnWeb(offer: Offer) {
        if (launchJob?.isActive == true) return
        launchJob = viewModelScope.launch { runPlay(offer, web = true) }
    }

    private suspend fun runPlay(offer: Offer, web: Boolean = false) {
        val d = detail ?: return
        val service = offer.serviceId?.let(ServiceRegistry::byId)
        val serviceLabel = service?.displayName ?: offer.providerName
        val pkg = service?.let { installed[it.id] }
        if (!web && pkg == null) return
        val failKey = service?.id ?: offer.providerName
        val country = offer.country
        val home = homeCountry
        val viaVpn = country != home
        var seq = LaunchSeq(d.title, serviceLabel, home, country, viaVpn, if (viaVpn) LaunchPhase.Connecting else LaunchPhase.Loading)
        launchSeq = seq
        suspend fun line(s: String) { seq = seq.copy(lines = seq.lines + s); launchSeq = seq; delay(220) }
        fun phase(p: LaunchPhase) { seq = seq.copy(phase = p); launchSeq = seq }
        fun fail(msg: String) { seq = seq.copy(phase = LaunchPhase.Failed, error = msg); launchSeq = seq }
        val t0 = System.currentTimeMillis()
        delay(450)
        var config: String? = null
        if (viaVpn) {
            line("> route   ${home ?: "??"} ⟶ $country   ${countryName(country)}")
            if (!ensureVpnPermission()) return fail("The VPN permission wasn't given.")
            val current = (c.vpn.state.value as? VpnState.On)?.entry
            if (current?.country == country) {
                config = current.fileName
                line("> tunnel  already up   ${exitInfo ?: country}")
            } else {
                line("> closing $serviceLabel so it sees the new country")
                if (pkg != null) runCatching { ctx.getSystemService(ActivityManager::class.java).killBackgroundProcesses(pkg) }
                val others = c.peers.query(500)
                val busyIds = others.flatMap { it.inUse }.toSet()
                val sel = ConfigSelector.order(c.configs.forCountry(country), { c.configs.identity(it) }, busyIds) { failures[failKey to "cfg:" + it.id] ?: 0 }
                if (others.isNotEmpty()) line("> peers   ${others.size} other AnyWare · ${sel.busy.size} of ${sel.ordered.size} $country config(s) in use")
                for (e in sel.ordered) {
                    val busy = e in sel.busy
                    if (busy) {
                        line("  ! every free server tried, sharing one in use on another device")
                        c.report.add("peers", "Used a config another device had", mapOf("country" to country, "config" to e.fileName,
                            "devices" to others.filter { o -> c.configs.identity(e) in o.inUse }.joinToString { it.name }))
                    }
                    line("> wireguard  ${e.fileName.removeSuffix(".conf")}  ${e.endpoint}")
                    if (connectAndVerify(e, "handoff-vpn")) { config = e.fileName; break }
                    failures[failKey to "cfg:" + e.id] = (failures[failKey to "cfg:" + e.id] ?: 0) + 1
                    line("  ✗ no answer, trying the next server")
                }
                if (config == null) return fail("Couldn't reach a ${countryName(country)} server. Add another $country config in Settings.")
                line("> handshake ok   exit ${exitInfo ?: country}")
            }
        } else if (c.vpn.state.value is VpnState.On) {
            line("> VPN off, using your own country")
            c.vpn.disconnect(); TunnelKeepAliveService.stop(ctx); exitInfo = null
        }
        phase(LaunchPhase.Loading)
        line("> title   ${d.title.name}${d.title.year?.let { " ($it)" } ?: ""}")
        line("> lookup  $serviceLabel catalogue · $country")
        val plan = if (service != null && pkg != null) planOpen(service, pkg, d.title, d.serviceIds, country) else planWeb(offer, d)
        line("> link    " + if (plan.first().onTitle) "direct to the title" else "search")
        line("> ready")
        phase(LaunchPhase.Ready)
        delay(1250)
        var used = plan.last()
        var result: LaunchResult = LaunchResult.Failed("Nothing to open")
        for (a in plan) { result = a.start(); used = a; if (result is LaunchResult.Started) break }
        if (result is LaunchResult.Failed) return fail(result.reason)
        c.report.add(
            if (viaVpn) "handoff" else "watch-now", "Opened ${d.title.name} on $serviceLabel ($country)",
            mapOf(
                "title" to d.title.name, "tmdbId" to d.title.tmdbId.toString(), "service" to failKey, "country" to country,
                "config" to (config ?: ""), "candidate" to used.how, "totalMs" to (System.currentTimeMillis() - t0).toString(),
            ),
        )
        delay(1500)
        launchSeq = null
    }

    private fun countryName(cc: String): String = java.util.Locale("", cc).displayCountry.ifBlank { cc }

    // ---------- deep-link lab ----------
    var dlTitle by mutableStateOf<TitleRef?>(null)
        private set
    var dlExternalIds by mutableStateOf<List<ExternalId>>(emptyList())
        private set
    val dlIds = androidx.compose.runtime.mutableStateMapOf<String, String>()
    /** All ids per service. */
    val dlAllIds = androidx.compose.runtime.mutableStateMapOf<String, List<String>>()

    fun nextDeepLinkId(serviceId: String) {
        val all = dlAllIds[serviceId] ?: return
        val i = all.indexOf(dlIds[serviceId])
        dlIds[serviceId] = all[(i + 1) % all.size]
    }
    var dlLoading by mutableStateOf(false)
        private set

    fun pickDeepLinkTitle(index: Int) = viewModelScope.launch {
        val s = SampleTitles.all[index]
        dlLoading = true
        try {
            val t = c.tmdb.find(s.name, s.year, s.type) ?: run { toast = "${s.name} not found on TMDB"; return@launch }
            dlTitle = t
            dlExternalIds = runCatching { c.wikidata.externalIds(t) }.getOrElse { toast = "Wikidata: ${it.message}"; emptyList() }
            dlIds.clear()
            dlAllIds.clear()
            dlAllIds.putAll(ServiceRegistry.allServiceIds(dlExternalIds))
            dlAllIds.forEach { (k, v) -> dlIds[k] = v.first() }
            if (dlIds["netflix"] == null) dlIds["netflix"] = "80057281"
        } catch (e: Exception) {
            toast = e.message
        } finally { dlLoading = false }
    }

    fun testDeepLink(service: StreamingService, cand: DeepLinkCandidate) {
        val pkg = installed[service.id] ?: run { toast = "${service.displayName} isn't installed"; return }
        val id = dlIds[service.id]
        when (val r = c.launcher.launch(pkg, cand, id)) {
            is LaunchResult.Started -> askAfterLaunch(
                PendingVerdict(
                    "deeplink", "What did ${service.displayName} do?", DEEPLINK_OPTIONS,
                    mapOf(
                        "service" to service.id, "package" to pkg, "candidate" to cand.label, "id" to (id ?: ""),
                        "title" to (dlTitle?.name ?: ""), "intent" to r.description,
                    ),
                ),
            )
            is LaunchResult.Failed -> {
                toast = r.reason
                c.report.add("deeplink", "Launch failed", mapOf("service" to service.id, "package" to pkg, "candidate" to cand.label, "id" to (id ?: ""), "verdict" to "Launch failed: ${r.reason}"))
            }
        }
    }

    // ---------- data lab ----------
    val dataRows = mutableStateListOf<DataRow>()
    var dataRunning by mutableStateOf(false)
        private set

    fun runDataLab() = viewModelScope.launch {
        if (dataRunning) return@launch
        dataRunning = true
        dataRows.clear()
        val home = homeCountry ?: "US"
        try {
            for (s in SampleTitles.all) {
                val row = try {
                    val t = c.tmdb.find(s.name, s.year, s.type)
                    if (t == null) DataRow(s.name, false) else {
                        val offers = c.tmdb.watchProviders(t)
                        val ids = runCatching { ServiceRegistry.serviceIds(c.wikidata.externalIds(t)) }.getOrDefault(emptyMap())
                        val g = AvailabilityGrouper.group(GroupingInput(offers, installed.keys, home, c.configs.countries(), ids.keys))
                        DataRow(
                            name = "${t.name} (${t.year ?: "?"})", found = true,
                            countriesWithWatch = offers.filter { it.type.isWatch }.map { it.country }.distinct().size,
                            watchNow = g.watchNow.mapNotNull { it.serviceId },
                            vpnCountries = (g.viaVpn.flatMap { listOf(it.best) + it.others }.map { it.offer.country } + g.missingConfig.map { it.country }).distinct().size,
                            servicesAnywhere = offers.filter { it.type.isWatch }.mapNotNull { it.serviceId }.toSet(),
                            wikidataServices = ids.keys,
                        )
                    }
                } catch (e: Exception) { DataRow(s.name, false, error = e.message) }
                dataRows += row
                c.report.add(
                    "data", row.name,
                    mapOf(
                        "found" to row.found.toString(), "countriesWithWatch" to row.countriesWithWatch.toString(),
                        "watchNow" to row.watchNow.joinToString(), "vpnCountries" to row.vpnCountries.toString(),
                        "servicesAnywhere" to row.servicesAnywhere.joinToString(), "wikidataServices" to row.wikidataServices.joinToString(),
                        "error" to (row.error ?: ""),
                    ),
                )
                if (row.error?.contains("TMDB key") == true) break
            }
            c.report.add("data-summary", dataSummary(), mapOf("home" to home))
        } finally { dataRunning = false }
    }

    fun dataSummary(): String {
        val found = dataRows.count { it.found }
        if (found == 0) return "No results yet"
        val withNow = dataRows.count { it.watchNow.isNotEmpty() }
        val withVpn = dataRows.count { it.vpnCountries > 0 }
        val coverage = ServiceRegistry.all.mapNotNull { s ->
            val on = dataRows.filter { s.id in it.servicesAnywhere }
            if (on.isEmpty()) null else "${s.displayName} ${on.count { s.id in it.wikidataServices }}/${on.size}"
        }
        return "$found/${dataRows.size} found · $withNow watch now · $withVpn via VPN · Wikidata ids: " + coverage.joinToString()
    }

    // ---------- installed apps ----------
    fun saveInstalledApps() {
        val apps = c.installedApps.all()
        val known = ServiceRegistry.all.flatMap { it.packages }.toSet()
        c.report.add(
            "installed-apps", "${apps.size} apps",
            apps.associate { it.packageName to (it.label + (if (it.leanback) " [tv]" else "") + (if (it.packageName in known) " [known]" else "")) },
        )
        toast = "Saved ${apps.size} apps to the report"
    }

    override fun onCleared() { stopLan() }

    companion object {
        val DEEPLINK_OPTIONS = listOf("Opened the title", "Opened the app, not the title", "Wrong title", "Error message", "Nothing happened")
        val HANDOFF_OPTIONS = listOf("It played", "Title found, but playback blocked (VPN/proxy error)", "Title not found in that country", "App opened, not the title", "Other problem")
    }
}

object BuildConfigInfo {
    fun version(ctx: Context): String =
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"
}
