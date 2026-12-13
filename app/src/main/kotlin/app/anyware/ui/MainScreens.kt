package app.anyware.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.anyware.MainViewModel
import app.anyware.R
import app.anyware.Screen
import app.anyware.core.model.MediaType
import app.anyware.core.model.Offer
import app.anyware.core.model.OfferType
import app.anyware.core.model.TitleRef
import app.anyware.core.services.ServiceRegistry
import app.anyware.vpn.VpnState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------- Home: logo, big search bar, posters

@Composable
fun HomeScreen(vm: MainViewModel) {
    val field = remember { FocusRequester() }
    val hasResults = vm.results.isNotEmpty()
    val returnTo = vm.detail?.title?.tmdbId
    val posterFocus = remember { FocusRequester() }
    val firstPoster = remember { FocusRequester() }
    var barFocused by remember { mutableStateOf(false) }
    val rowState = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val downToFirst = Modifier.onPreviewKeyEvent { e ->
        if (e.key != androidx.compose.ui.input.key.Key.DirectionDown || !hasResults) return@onPreviewKeyEvent false
        if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown) scope.launch {
            if (rowState.firstVisibleItemIndex != 0 || rowState.firstVisibleItemScrollOffset != 0) rowState.scrollToItem(0)
            runCatching { firstPoster.requestFocus() }
        }
        true
    }

    LaunchedEffect(Unit) {
        delay(150)
        if (hasResults && returnTo != null) runCatching { posterFocus.requestFocus() }
        else runCatching { field.requestFocus() }
    }

    LaunchedEffect(vm.query) {
        if (vm.query.trim().length < 2) return@LaunchedEffect
        delay(800)
        vm.searchIfChanged()
    }

    val portrait = LocalPortrait.current
    val logoSize by animateDpAsState(if (hasResults) 64.dp else if (portrait) 96.dp else 150.dp, tween(500), label = "logo")
    val wordSize by animateFloatAsState(if (hasResults) 40f else if (portrait) 48f else 72f, tween(500), label = "word")
    val topGap by animateDpAsState(if (hasResults) 0.dp else 40.dp, tween(500), label = "gap")

    Box(Modifier.fillMaxSize()) {
        TopRight(vm, Modifier.align(Alignment.TopEnd))
        Column(Modifier.fillMaxSize().padding(top = topGap), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Image(painterResource(R.drawable.logo_mark), contentDescription = null, modifier = Modifier.size(logoSize))
                Wordmark(wordSize.toInt())
            }
            Spacer(Modifier.height(if (hasResults) 14.dp else 26.dp))
            TvTextField(
                vm.query, { vm.query = it }, "Search movies and shows",
                Modifier.widthIn(max = 640.dp).fillMaxWidth().then(downToFirst).onFocusChanged { barFocused = it.hasFocus }.focusRequester(field),
                onDone = { vm.search() }, big = true,
                leading = { MagnifierIcon(Modifier.size(30.dp)) }, editRequests = vm.voiceRequests,
            )
            Spacer(Modifier.height(10.dp))
            val hint = when {
                vm.searchBusy -> "Searching…"
                vm.searchError != null -> vm.searchError!!
                hasResults -> "${vm.results.size} results"
                else -> if (LocalIsTv.current) "Press Enter to search" else "Tap to search"
            }
            val isPrompt = !vm.searchBusy && vm.searchError == null && !hasResults
            val hintAlpha by animateFloatAsState(if (!isPrompt || barFocused) 1f else 0f, tween(300), label = "hint")
            Text(hint, color = if (vm.searchError != null) Palette.red else Palette.muted, fontSize = 15.sp, modifier = Modifier.graphicsLayer { alpha = hintAlpha })
            Spacer(Modifier.height(18.dp))
            AnimatedVisibility(hasResults, enter = fadeIn(tween(400)), exit = fadeOut(tween(200))) {
                if (!LocalIsTv.current) LazyVerticalGrid(
                    GridCells.Adaptive(150.dp),
                    Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 22.dp),
                ) {
                    items(vm.results, key = { t -> "${t.type}${t.tmdbId}" }) { t -> Box(contentAlignment = Alignment.Center) { PosterCard(t, { vm.openDetail(t) }) } }
                } else LazyRow(
                    Modifier.fillMaxWidth().fadedEdges(fade = 90.dp),
                    state = rowState,
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    contentPadding = PaddingValues(horizontal = 96.dp, vertical = 22.dp),
                ) {
                    itemsIndexed(vm.results, key = { _, t -> "${t.type}${t.tmdbId}" }) { i, t ->
                        var m: Modifier = Modifier
                        if (returnTo != null && t.tmdbId == returnTo) m = m.focusRequester(posterFocus)
                        if (i == 0) m = m.focusRequester(firstPoster)
                        PosterCard(t, { vm.openDetail(t) }, m)
                    }
                }
            }
        }
    }
}

@Composable
private fun TopRight(vm: MainViewModel, modifier: Modifier) {
    val vpn by vm.vpnState.collectAsState()
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        (vpn as? VpnState.On)?.let { s ->
            Row(
                Modifier.border(1.dp, Palette.green.copy(alpha = 0.5f), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(8.dp).background(Palette.green, RoundedCornerShape(50)))
                Text("VPN · ${countryName(s.entry.country)}", color = Palette.text, fontSize = 13.sp)
            }
        }
        IconButton({ vm.go(Screen.Settings) }, Modifier.semantics { contentDescription = "Settings" }) { GearIcon(Modifier.size(24.dp)) }
    }
}

/** Round icon button. */
@Composable
fun IconButton(onClick: () -> Unit, modifier: Modifier = Modifier, icon: @Composable () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    Surface(
        onClick = onClick,
        modifier = modifier.size(52.dp).tappable(onClick = onClick).onFocusChanged { focused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.12f),
        colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
    ) {
        Box(
            Modifier.fillMaxSize()
                .background(if (focused) Palette.cardFocused else Palette.card, shape)
                .border(if (focused) 3.dp else 1.dp, if (focused) RotatingSweep(spinAngle()) else androidx.compose.ui.graphics.SolidColor(Palette.cardBorder), shape),
            contentAlignment = Alignment.Center,
        ) { icon() }
    }
}

@Composable
fun PosterCard(t: TitleRef, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.width(140.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            modifier = modifier.size(140.dp, 210.dp).tappable(onClick = onClick).onFocusChanged { focused = it.isFocused },
            shape = ClickableSurfaceDefaults.shape(shape),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
            border = ClickableSurfaceDefaults.border(
                focusedBorder = Border(BorderStroke(3.dp, if (focused) RotatingSweep(spinAngle()) else Palette.accent), shape = shape),
            ),
            glow = ClickableSurfaceDefaults.glow(focusedGlow = Glow(Palette.violet.copy(alpha = 0.7f), 16.dp)),
            colors = ClickableSurfaceDefaults.colors(containerColor = Color(0xFF1C1C24), focusedContainerColor = Color(0xFF1C1C24)),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (t.posterPath == null) Text(t.name, color = Palette.text, fontSize = 15.sp, modifier = Modifier.padding(12.dp))
                RemoteImage(t.posterUrl(342), Modifier.fillMaxSize())
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(t.name, color = if (focused) Color.White else Palette.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(listOfNotNull(t.year, if (t.type == MediaType.MOVIE) "Movie" else "Series").joinToString(" · "), color = Palette.muted, fontSize = 11.sp)
    }
}

// ---------------------------------------------------------------- Detail: poster, info, the ways to watch

@Composable
fun DetailScreen(vm: MainViewModel) {
    val d = vm.detail ?: return
    val t = d.title
    Box(Modifier.fillMaxSize()) {
        RemoteImage(t.backdropUrl(1280), Modifier.fillMaxSize(), alpha = 0.5f)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Palette.bg, 0.5f to Palette.bg.copy(alpha = 0.85f), 1f to Color.Transparent)))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Palette.bg)))
        Row(Modifier.fillMaxSize().padding(horizontal = 56.dp, vertical = 40.dp), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
            RemoteImage(t.posterUrl(500), Modifier.size(200.dp, 300.dp).clip(RoundedCornerShape(16.dp)))
            val scroll = if (LocalIsTv.current) Modifier else Modifier.verticalScroll(rememberScrollState())
            Column(Modifier.weight(1f).then(scroll), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(t.name, color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 42.sp)
                Text(listOfNotNull(t.year, if (t.type == MediaType.MOVIE) "Movie" else "Series").joinToString("  ·  "), color = Palette.muted, fontSize = 15.sp)
                t.overview?.let { Text(it, color = Color(0xFFD5D7E3), fontSize = 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, lineHeight = 21.sp, modifier = Modifier.widthIn(max = 560.dp)) }
                Spacer(Modifier.height(10.dp))
                when {
                    d.loading -> Text("Finding where it's streaming…", color = Palette.muted, fontSize = 16.sp)
                    d.error != null -> Text(d.error, color = Palette.red, fontSize = 15.sp)
                    d.groups != null -> WatchOptions(vm, d.groups, d.recommended)
                }
                vm.toast?.let { Text(it, color = Palette.muted, fontSize = 14.sp) }
            }
        }
    }
}

@Composable
private fun WatchOptions(vm: MainViewModel, g: app.anyware.core.grouping.Groups, recommended: List<app.anyware.core.grouping.Recommendation>) {
    val first = remember { FocusRequester() }
    val nothingToStream = g.watchNow.isEmpty() && g.viaVpn.isEmpty()
    val focusSection = when {
        g.watchNow.isNotEmpty() -> 0; g.viaVpn.isNotEmpty() -> 1; g.rentBuy.isNotEmpty() -> 2; else -> 3
    }
    fun mod(section: Int, index: Int): Modifier = if (section == focusSection && index == 0) Modifier.focusRequester(first) else Modifier

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (g.watchNow.isNotEmpty()) OptionRow("Stream") {
            itemsIndexed(g.watchNow) { i, o ->
                GlowButton(serviceName(o), { vm.play(o) }, mod(0, i), subtitle = typeLabel(o.type), big = true, leading = { PlayIcon(Modifier.size(20.dp)) })
            }
        }
        if (g.viaVpn.isNotEmpty()) OptionRow("Stream with VPN") {
            itemsIndexed(g.viaVpn) { i, grp ->
                GlowButton(
                    grp.service.displayName, { vm.play(grp.best.offer) }, mod(1, i),
                    subtitle = "via ${countryName(grp.best.offer.country)}" + if (grp.others.isNotEmpty()) "  ·  +${grp.others.size} more" else "",
                    big = true, leading = { PlayIcon(Modifier.size(20.dp)) },
                )
            }
        }
        if (nothingToStream && g.rentBuy.isNotEmpty()) OptionRow("Rent or buy") {
            itemsIndexed(g.rentBuy) { i, o ->
                val installed = o.serviceId != null && vm.installed[o.serviceId] != null
                GlowButton(o.providerName, { if (installed) vm.play(o) else vm.openStore(o) }, mod(2, i), subtitle = typeLabel(o.type), big = true)
            }
        }
        if (recommended.isNotEmpty()) OptionRow("More places to watch") {
            itemsIndexed(recommended) { i, r ->
                val abroad = r.offer.country != vm.homeCountry
                GlowButton(
                    serviceName(r.offer), { vm.watchOnWeb(r.offer) }, mod(3, i),
                    subtitle = (if (r.free) "Free" else "Needs a subscription") + if (abroad) "  ·  via ${countryName(r.offer.country)}" else "",
                    big = true,
                )
            }
        }
        if (LocalIsTv.current && nothingToStream && g.getApp.isNotEmpty()) OptionRow("Get the app") {
            itemsIndexed(g.getApp) { i, o -> GlowButton(o.providerName, { vm.openStore(o) }, mod(3, i), subtitle = "Streams here · not installed", big = true) }
        }
        if (nothingToStream && g.rentBuy.isEmpty() && g.getApp.isEmpty() && recommended.isEmpty()) {
            Text("Not streaming anywhere AnyWare can reach right now.", color = Palette.muted, fontSize = 16.sp)
            if (g.missingConfig.isNotEmpty()) Text(
                "It is on " + g.missingConfig.groupBy { it.serviceId }.entries.joinToString("; ") { (s, offers) ->
                    "${ServiceRegistry.byId(s!!)?.displayName} in " + offers.joinToString(", ") { countryName(it.country) }
                } + ". Add a VPN config for one of those countries in Settings.",
                color = Palette.muted, fontSize = 14.sp, modifier = Modifier.widthIn(max = 620.dp),
            )
        }
    }
    LaunchedEffect(g) { delay(150); runCatching { first.requestFocus() } }
}

@Composable
private fun OptionRow(label: String, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label.uppercase(), color = Palette.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp, modifier = Modifier.padding(start = 4.dp))
        LazyRow(
            Modifier.fillMaxWidth().fadedEdges(fade = 36.dp, bleed = 36.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(vertical = 18.dp, horizontal = 40.dp),
            content = content,
        )
    }
}

private fun serviceName(o: Offer) = o.serviceId?.let { ServiceRegistry.byId(it)?.displayName } ?: o.providerName
private fun typeLabel(t: OfferType) = when (t) {
    OfferType.FLATRATE -> "Included with your subscription"; OfferType.FREE -> "Free"; OfferType.ADS -> "Free with ads"
    OfferType.RENT -> "Rent"; OfferType.BUY -> "Buy"
}

fun countryName(cc: String): String = Locale("", cc).displayCountry.ifBlank { cc }

// ---------------------------------------------------------------- small icons

@Composable
fun PlayIcon(modifier: Modifier) {
    Canvas(modifier) {
        val p = Path().apply { moveTo(size.width * 0.18f, size.height * 0.08f); lineTo(size.width * 0.92f, size.height * 0.5f); lineTo(size.width * 0.18f, size.height * 0.92f); close() }
        drawPath(p, Color.White)
    }
}

@Composable
fun GearIcon(modifier: Modifier) {
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension * 0.30f
        for (i in 0 until 8) {
            val a = i * PI.toFloat() / 4
            drawLine(Color.White, Offset(c.x + cos(a) * r, c.y + sin(a) * r), Offset(c.x + cos(a) * r * 1.55f, c.y + sin(a) * r * 1.55f), size.minDimension * 0.16f)
        }
        drawCircle(Color.White, r, c, style = Stroke(size.minDimension * 0.14f))
    }
}
