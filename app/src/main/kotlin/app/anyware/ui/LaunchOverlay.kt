package app.anyware.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.anyware.LaunchPhase
import app.anyware.LaunchSeq
import app.anyware.MainViewModel
import kotlinx.coroutines.delay
import kotlin.random.Random

/** Launch sequence overlay. */
@Composable
fun LaunchOverlay(vm: MainViewModel, seq: LaunchSeq) {
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(450)) }

    val inf = rememberInfiniteTransition(label = "launch")
    val pulse by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "pulse")
    val blink by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "blink")
    val drift by inf.animateFloat(-6f, 6f, infiniteRepeatable(tween(9000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "drift")

    val route = remember { Animatable(if (seq.viaVpn) 0f else 1f) }
    LaunchedEffect(seq.phase) {
        when (seq.phase) {
            LaunchPhase.Connecting -> route.animateTo(0.85f, tween(2800, easing = FastOutSlowInEasing))
            LaunchPhase.Loading, LaunchPhase.Ready -> route.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
            LaunchPhase.Failed -> {}
        }
    }
    val shatter = remember { Animatable(0f) }
    LaunchedEffect(seq.phase) {
        if (seq.phase == LaunchPhase.Ready) { delay(200); shatter.animateTo(1f, tween(1050, easing = FastOutLinearInEasing)) }
    }
    val progress by animateFloatAsState(
        when (seq.phase) {
            LaunchPhase.Connecting -> 0.1f + 0.5f * route.value
            LaunchPhase.Loading -> 0.65f + 0.05f * seq.lines.size.coerceAtMost(5)
            LaunchPhase.Ready -> 1f
            LaunchPhase.Failed -> 1f
        }, tween(400), label = "progress",
    )

    val focus = remember { FocusRequester() }
    LaunchedEffect(seq.phase == LaunchPhase.Failed) { delay(100); runCatching { focus.requestFocus() } }

    val s = shatter.value
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = enter.value }.background(Palette.bgDeep)) {
        MovingBackdrop(Modifier.graphicsLayer { alpha = 0.6f })
        ScanLines()
        Row(
            Modifier.fillMaxSize().padding(horizontal = 64.dp, vertical = 48.dp).graphicsLayer {
                val k = 1f + 0.9f * s * s; scaleX = k; scaleY = k; alpha = (1f - s * 1.6f).coerceAtLeast(0f)
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(48.dp),
        ) {
            RouteGlobe(
                from = if (seq.viaVpn) seq.from else seq.to, to = seq.to, progress = route.value, spin = drift, pulse = pulse,
                connected = seq.phase != LaunchPhase.Connecting, modifier = Modifier.size(380.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ANYWARE // LINK", color = Palette.cyan, fontSize = 12.sp, fontFamily = FontFamily.Monospace, letterSpacing = 3.sp)
                Text(seq.title.name, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    seq.service + "  ·  " + countryName(seq.to) + if (seq.viaVpn) "  ·  VPN" else "",
                    color = Palette.muted, fontSize = 16.sp,
                )
                Spacer(Modifier.height(6.dp))
                val status = when (seq.phase) {
                    LaunchPhase.Connecting -> "CONNECTING TO ${countryName(seq.to).uppercase()}"
                    LaunchPhase.Loading -> "LOADING TITLE"
                    LaunchPhase.Ready -> "READY"
                    LaunchPhase.Failed -> "STOPPED"
                }
                Text(
                    status, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp,
                    color = if (seq.phase == LaunchPhase.Failed) Palette.red else Color.White,
                )
                ProgressLine(progress, failed = seq.phase == LaunchPhase.Failed)
                Spacer(Modifier.height(4.dp))
                Column(
                    Modifier.fillMaxWidth().background(Color(0x66000000), RoundedCornerShape(12.dp)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    val shown = seq.lines.takeLast(8)
                    shown.forEachIndexed { i, l ->
                        Text(
                            l + if (i == shown.lastIndex && seq.phase != LaunchPhase.Failed && blink > 0.5f) " █" else "",
                            color = when {
                                l.trimStart().startsWith("✗") -> Palette.red
                                i == shown.lastIndex -> Color.White
                                else -> Color(0xFF9FB4E0)
                            },
                            fontSize = 13.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (shown.isEmpty()) Text(if (blink > 0.5f) "█" else " ", color = Color.White, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                }
                if (seq.phase == LaunchPhase.Failed) {
                    Text(seq.error ?: "Something went wrong.", color = Palette.red, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
                    GlowButton("Back", { vm.cancelLaunch() }, Modifier.focusRequester(focus))
                }
            }
        }
        if (seq.phase != LaunchPhase.Failed) Box(Modifier.size(1.dp).focusRequester(focus).focusable())
        if (s > 0f) Shards(seq, s)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = (s * s).coerceIn(0f, 1f))))
    }
}

@Composable
private fun ProgressLine(value: Float, failed: Boolean) {
    Box(Modifier.width(520.dp).height(4.dp).background(Color(0x22FFFFFF), RoundedCornerShape(50))) {
        Box(
            Modifier.width(520.dp * value.coerceIn(0f, 1f)).height(4.dp)
                .background(if (failed) Brush.horizontalGradient(listOf(Palette.red, Palette.red)) else Palette.accentH, RoundedCornerShape(50)),
        )
    }
}

@Composable
private fun ScanLines() {
    Canvas(Modifier.fillMaxSize()) {
        var y = 0f
        while (y < size.height) { drawRect(Color(0x08FFFFFF), Offset(0f, y), Size(size.width, 1f)); y += 6f }
    }
}

private class Shard(val x: Float, val y: Float, val size: Float, val speed: Float, val color: Color, val glyph: Char?)

/** Shatter effect. */
@Composable
private fun Shards(seq: LaunchSeq, s: Float) {
    val shards = remember(seq.title.tmdbId) {
        val rnd = Random(seq.title.tmdbId)
        val letters = (seq.title.name + seq.service + seq.to + "0123456789ABCDEF<>/#").filter { !it.isWhitespace() }
        val cols = Palette.logo + Color.White
        List(240) {
            val glyph = if (rnd.nextFloat() < 0.4f) letters[rnd.nextInt(letters.length)] else null
            Shard(
                x = rnd.nextFloat(), y = rnd.nextFloat(),
                size = if (glyph != null) 10f + rnd.nextFloat() * 14f else 3f + rnd.nextFloat() * 9f,
                speed = 0.4f + rnd.nextFloat() * 1.4f,
                color = cols[rnd.nextInt(cols.size)], glyph = glyph,
            )
        }
    }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.MONOSPACE; isFakeBoldText = true } }
    Canvas(Modifier.fillMaxSize()) {
        val c = Offset(size.width / 2, size.height / 2)
        val appear = (s / 0.12f).coerceAtMost(1f)
        val fade = (1f - s).coerceAtLeast(0f)
        shards.forEach { p ->
            val start = Offset(p.x * size.width, p.y * size.height)
            val k = 1f + s * s * p.speed * 5f
            val pos = Offset(c.x + (start.x - c.x) * k, c.y + (start.y - c.y) * k)
            val grow = 1f + s * s * p.speed * 9f
            val a = appear * fade
            if (p.glyph == null) {
                val sz = p.size * grow
                drawRect(p.color.copy(alpha = a), Offset(pos.x - sz / 2, pos.y - sz / 2), Size(sz, sz))
            } else drawIntoCanvas {
                paint.color = p.color.copy(alpha = a).toArgb()
                paint.textSize = p.size * grow * density / 2f
                it.nativeCanvas.drawText(p.glyph.toString(), pos.x, pos.y, paint)
            }
        }
    }
}
