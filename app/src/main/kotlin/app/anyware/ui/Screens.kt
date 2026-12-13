package app.anyware.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import app.anyware.MainViewModel
import app.anyware.Screen
import app.anyware.core.SampleTitles
import app.anyware.core.model.Offer
import app.anyware.core.model.OfferType
import app.anyware.core.services.ServiceRegistry
import app.anyware.vpn.VpnState
import java.text.DateFormat
import java.util.Date

@Composable
internal fun InitialFocus(requester: FocusRequester) {
    LaunchedEffect(Unit) { runCatching { requester.requestFocus() } }
}

// ---------------------------------------------------------------- Settings

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val first = remember { FocusRequester() }
    val items = listOf(
        Triple("Setup", "Add VPN files and your TMDB key", Screen.PhoneSetup),
        Triple("VPN", "Connect, switch countries, check the exit country", Screen.VpnLab),
        Triple("Deep-link test", "Which links open each app on the title", Screen.DeepLinkLab),
        Triple("Data test", "TMDB + Wikidata on 30 sample titles", Screen.DataLab),
        Triple("Installed apps", "The streaming apps AnyWare found here", Screen.InstalledApps),
        Triple("Test report", "Everything recorded so far", Screen.Report),
    )
    val panel: @Composable (Modifier) -> Unit = { m ->
        Panel(m) {
                SectionTitle(if (LocalIsTv.current) "This TV" else "This device")
                KeyValue("Home country", vm.homeCountry ?: "not set")
                KeyValue("VPN countries", vm.configs.map { it.country }.distinct().sorted().joinToString(" ").ifEmpty { "none yet" })
                KeyValue("Apps found", vm.installed.keys.mapNotNull { ServiceRegistry.byId(it)?.displayName }.joinToString().ifEmpty { "none" })
                KeyValue("TMDB key", vm.tmdbKeySource, if (vm.tmdbKeySet) Palette.green else Palette.red)
                vm.toast?.let { Body(it, Palette.cyan, 14) }
                Muted("Watch data from JustWatch via TMDB. This product uses the TMDB API but is not endorsed or certified by TMDB.", size = 12)
                Muted("Using a VPN to reach another country's catalogue may break a streaming service's terms of use.", size = 12)
        }
    }
    if (LocalPortrait.current) LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp)) {
        itemsIndexed(items) { i, (label, desc, screen) ->
            MenuItem(label, desc, { vm.go(screen) }, if (i == 0) Modifier.focusRequester(first) else Modifier)
        }
        item { panel(Modifier.fillMaxWidth()) }
    } else Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
        LazyColumn(Modifier.width(560.dp), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp)) {
            itemsIndexed(items) { i, (label, desc, screen) ->
                MenuItem(label, desc, { vm.go(screen) }, if (i == 0) Modifier.focusRequester(first) else Modifier)
            }
        }
        panel(Modifier.weight(1f))
    }
    InitialFocus(first)
}
// ---------------------------------------------------------------- Phone setup

@Composable
fun PhoneSetupScreen(vm: MainViewModel) {
    DisposableEffect(Unit) { vm.startLan(); onDispose { } }
    val done = remember { FocusRequester() }
    val outer = if (LocalPortrait.current) Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()) else Modifier.fillMaxSize()
    @Composable fun Layout(content: @Composable () -> Unit) =
        if (LocalPortrait.current) Column(outer, verticalArrangement = Arrangement.spacedBy(24.dp), horizontalAlignment = Alignment.CenterHorizontally) { content() }
        else Row(outer, horizontalArrangement = Arrangement.spacedBy(40.dp), verticalAlignment = Alignment.Top) { content() }
    Layout {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val url = vm.lanUrl
            if (url != null) {
                QrCode(url, 260.dp)
                Body(url)
                if (!LocalIsTv.current) {
                    val uri = androidx.compose.ui.platform.LocalUriHandler.current
                    PrimaryButton("Open setup page", { uri.openUri(url) })
                }
            } else Body("Starting… (is this device on Wi-Fi?)", Palette.amber)
            PrimaryButton("Done", { vm.back() }, Modifier.focusRequester(done))
        }
        Panel(Modifier.fillMaxWidth()) {
            if (!LocalIsTv.current) {
                val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments()) { vm.importFiles(it) }
                SectionTitle("Add files already on this device")
                PrimaryButton("Choose .conf files", { pick.launch(arrayOf("*/*")) })
                vm.toast?.let { Body(it, Palette.cyan, 14) }
            }
            SectionTitle(if (LocalIsTv.current) "Scan with your phone (same Wi-Fi)" else "Or open the setup page here, or from another device on the same Wi-Fi")
            Body("The page lets you:")
            Body("• upload WireGuard .conf files from your VPN, one per country (two per country is better)")
            Body(if (vm.tmdbKeySource == "not set") "• add your free TMDB API key, home country and audio language" else "• set your home country and audio language (the TMDB key is ${vm.tmdbKeySource})")
            Body("• download the test report")
            Muted("The setup page only works while this screen is open.")
            SectionTitle(if (LocalIsTv.current) "On the TV now" else "On this device now")
            Body("${vm.configs.size} config(s): " + vm.configs.groupBy { it.country }.entries.sortedBy { it.key }.joinToString { "${it.key} ×${it.value.size}" }.ifEmpty { "none yet" })
            Body("TMDB key: " + vm.tmdbKeySource, if (vm.tmdbKeySet) Palette.green else Palette.amber)
            Body("Home country: ${vm.homeCountry ?: "not set"}")
        }
    }
    InitialFocus(done)
}

// ---------------------------------------------------------------- VPN lab

private fun timerLabel(minutes: Int) = when {
    minutes == 0 -> "off"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "$minutes m"
}

@Composable
fun VpnLabScreen(vm: MainViewModel) {
    val state by vm.vpnState.collectAsState()
    val first = remember { FocusRequester() }
    Split(24.dp, 560.dp, { m ->
        Column(m, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Panel {
                KeyValue("Tunnel", when (val s = state) {
                    VpnState.Off -> "off"; is VpnState.Switching -> "switching to ${s.country}…"
                    is VpnState.On -> "${s.entry.country} · ${s.entry.fileName}"; is VpnState.Failed -> s.message
                }, if (state is VpnState.Failed) Palette.red else Palette.text)
                KeyValue("Exit", vm.exitInfo ?: "—")
                var now by remember { mutableStateOf(System.currentTimeMillis()) }
                LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(15_000); now = System.currentTimeMillis() } }
                val offAt = remember(state, vm.vpnTimerMinutes, now) { vm.vpnOffAt() }
                KeyValue("Auto-off", when {
                    vm.vpnTimerMinutes == 0 -> "never"
                    state is VpnState.On && offAt > now -> {
                        val left = (offAt - now) / 60_000
                        "in " + (if (left >= 60) "${left / 60} h ${left % 60} m" else "$left m") +
                            " (at " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(offAt)) + ")"
                    }
                    else -> "${timerLabel(vm.vpnTimerMinutes)} after connecting"
                })
                val peers by vm.c.peers.peers.collectAsState()
                KeyValue("Other AnyWares", if (peers.isEmpty()) "none seen on this network" else peers.joinToString(" · ") { p ->
                    val s = p.status
                    p.name + ": " + when {
                        !p.reachable -> "not answering"
                        s == null || s.inUse.isEmpty() -> "VPN off"
                        else -> "${s.country ?: "?"} · " + (vm.configs.firstOrNull { vm.c.configs.identity(it) in s.inUse }?.fileName?.removeSuffix(".conf") ?: "a config not on this device")
                    }
                })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(if (vm.vpnBusy) "Running…" else "Switch test", { vm.runSwitchTest() }, Modifier.focusRequester(first), enabled = !vm.vpnBusy)
                    SecondaryButton("Check exit IP", { vm.checkExit() })
                    SecondaryButton("VPN off", { vm.disconnect() })
                }
                SecondaryButton("Auto-off timer: " + timerLabel(vm.vpnTimerMinutes), { vm.cycleVpnTimer() })
            }
            SectionTitle("Configs (${vm.configs.size})")
            if (vm.configs.isEmpty()) Muted("None yet. Use Setup to add WireGuard files.")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(vm.configs.sortedBy { it.country }) { e ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        SmallButton("Connect ${e.country}", { vm.connect(e) }, enabled = !vm.vpnBusy && e.country != "??")
                        Column(Modifier.weight(1f)) {
                            Body(e.fileName, size = 14)
                            Muted("${e.endpoint} · country from ${e.countrySource}", size = 12)
                        }
                        if (e.country == "??") {
                            var cc by remember { mutableStateOf("") }
                            TvTextField(cc, { cc = it.take(2).uppercase() }, "CC", Modifier.width(70.dp), onDone = { vm.setConfigCountry(e, cc) })
                        }
                        SmallButton("Delete", { vm.deleteConfig(e) })
                    }
                }
            }
        }
    }, { m ->
        Panel(m) {
            SectionTitle("Log")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(vm.vpnLog) { Body(it, if (it.startsWith("✗")) Palette.red else if (it.startsWith("✓")) Palette.green else Palette.text, 13) }
            }
        }
    })
    InitialFocus(first)
}

// ---------------------------------------------------------------- Deep-link lab

@Composable
fun DeepLinkLabScreen(vm: MainViewModel) {
    val first = remember { FocusRequester() }
    Split(24.dp, 300.dp, { m ->
        Column(m, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionTitle("1. Pick a title")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(SampleTitles.all) { i, s ->
                    SmallButton("${s.name} (${s.year})", { vm.pickDeepLinkTitle(i) }, Modifier.fillMaxWidth().let { if (i == 0) it.focusRequester(first) else it })
                }
            }
        }
    }, { m ->
        Column(m, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("2. Try each link" + (vm.dlTitle?.let { " · ${it.name}" } ?: ""))
            if (vm.dlLoading) Body("Looking up ids…", Palette.muted)
            Muted("After the app opens, press Home or Back to return; AnyWare asks what happened.")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ServiceRegistry.all) { s ->
                    val pkg = vm.installed[s.id]
                    Panel {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionTitle(s.displayName)
                            Chip(pkg ?: "not installed", if (pkg != null) Palette.green else Palette.muted)
                            Chip("id: " + (vm.dlIds[s.id] ?: "none"))
                            if ((vm.dlAllIds[s.id]?.size ?: 0) > 1) SmallButton("Next id", { vm.nextDeepLinkId(s.id) })
                        }
                        if (pkg != null) {
                            val type = vm.dlTitle?.type
                            val cands = if (type != null) s.candidatesFor(type) else s.deepLinks + app.anyware.core.services.StreamingService.OPEN_APP
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(cands) { cand -> SmallButton(cand.label, { vm.testDeepLink(s, cand) }) }
                            }
                        }
                    }
                }
            }
        }
    })
    InitialFocus(first)
}

// ---------------------------------------------------------------- Data lab

@Composable
fun DataLabScreen(vm: MainViewModel) {
    val first = remember { FocusRequester() }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton(if (vm.dataRunning) "Running… ${vm.dataRows.size}/30" else "Run 30-title test", { vm.runDataLab() }, Modifier.focusRequester(first), enabled = !vm.dataRunning)
            Muted("Home ${vm.homeCountry ?: "?"} · installed: " + vm.installed.keys.joinToString().ifEmpty { "no known apps" })
        }
        if (vm.dataRows.isNotEmpty()) Body(vm.dataSummary(), Palette.amber, 14)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(vm.dataRows) { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Body(r.name, if (r.found) Palette.text else Palette.red, 14)
                    if (r.error != null) Muted(r.error, size = 13) else if (r.found) Muted(
                        "${r.countriesWithWatch} countries · now: ${r.watchNow.joinToString().ifEmpty { "—" }} · VPN countries: ${r.vpnCountries} · ids: ${r.wikidataServices.joinToString().ifEmpty { "—" }}",
                        size = 13,
                    )
                }
            }
        }
    }
    InitialFocus(first)
}

// ---------------------------------------------------------------- Installed apps

@Composable
fun InstalledAppsScreen(vm: MainViewModel) {
    val apps = remember { vm.c.installedApps.all() }
    val known = remember { ServiceRegistry.all.flatMap { s -> s.packages.map { it to s.displayName } }.toMap() }
    val first = remember { FocusRequester() }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton("Save list to report", { vm.saveInstalledApps() }, Modifier.focusRequester(first))
            Muted("${apps.size} apps · recognised: " + vm.installed.entries.joinToString { "${it.key}=${it.value}" }.ifEmpty { "none" })
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items(apps) { a ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Body(a.label, if (a.packageName in known) Palette.green else Palette.text, 14)
                    Muted(a.packageName + (if (a.leanback) "  [tv]" else "") + (known[a.packageName]?.let { "  ← $it" } ?: ""), size = 13)
                }
            }
        }
    }
    InitialFocus(first)
}

// ---------------------------------------------------------------- Report

@Composable
fun ReportScreen(vm: MainViewModel) {
    val entries by vm.c.report.entries.collectAsState()
    val first = remember { FocusRequester() }
    var confirm by remember { mutableStateOf(false) }
    val fmt = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton("Download from phone", { vm.go(Screen.PhoneSetup) }, Modifier.focusRequester(first))
            SecondaryButton(if (confirm) "Press again to clear" else "Clear report", { if (confirm) { vm.c.report.clear(); confirm = false } else confirm = true })
            Muted("${entries.size} entries")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(entries.reversed()) { e ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Muted(fmt.format(Date(e.time)), size = 13)
                    Chip(e.lab)
                    Body(e.summary, size = 14)
                    Muted(e.data.entries.take(4).joinToString(" · ") { "${it.key}=${it.value}" }.take(140), size = 12)
                }
            }
        }
    }
    InitialFocus(first)
}
