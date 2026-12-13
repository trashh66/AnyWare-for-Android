package app.anyware.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import app.anyware.core.net.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------- background

/** Animated background. */
@Composable
fun MovingBackdrop(modifier: Modifier = Modifier) {
    val t by rememberInfiniteTransition(label = "bg").animateFloat(
        0f, (2 * PI).toFloat(), infiniteRepeatable(tween(28_000, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(Palette.bg, Palette.bgDeep)))
        val w = size.width; val h = size.height
        glow(Palette.magenta, Offset(w * (0.18f + 0.10f * sin(t)), h * (0.25f + 0.12f * cos(t * 1f))), w * 0.45f, 0.20f)
        glow(Palette.blue, Offset(w * (0.80f + 0.08f * cos(t)), h * (0.70f + 0.10f * sin(t * 2f))), w * 0.50f, 0.20f)
        glow(Palette.cyan, Offset(w * (0.62f + 0.14f * sin(t + 2f)), h * (0.15f + 0.08f * cos(t + 1f))), w * 0.30f, 0.12f)
        glow(Palette.violet, Offset(w * (0.35f + 0.12f * cos(t + 4f)), h * (0.90f + 0.06f * sin(t + 3f))), w * 0.40f, 0.15f)
    }
}

private fun DrawScope.glow(color: Color, center: Offset, radius: Float, alpha: Float) {
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center, radius), radius, center)
}

// ---------------------------------------------------------------- remote images

private object ImageCache {
    val cache = LruCache<String, ImageBitmap>(48)

    suspend fun load(url: String): ImageBitmap? {
        cache.get(url)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                Http.client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                    if (!r.isSuccessful) null else BitmapFactory.decodeStream(r.body.byteStream())?.asImageBitmap()
                }
            }.getOrNull()
        }?.also { cache.put(url, it) }
    }
}

/** Poster image. */
@Composable
fun RemoteImage(url: String?, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop, alpha: Float = 1f) {
    var bmp by remember(url) { mutableStateOf(url?.let { ImageCache.cache.get(it) }) }
    LaunchedEffect(url) { if (bmp == null && url != null) bmp = ImageCache.load(url) }
    val b = bmp
    if (b != null) Image(b, contentDescription = null, modifier = modifier, contentScale = contentScale, alpha = alpha)
    else Box(modifier.background(Brush.linearGradient(listOf(Color(0x22E23CF5), Color(0x221FD6F7)))))
}

// ---------------------------------------------------------------- icons

@Composable
fun MagnifierIcon(modifier: Modifier) {
    Canvas(modifier) {
        val r = size.minDimension * 0.33f
        val c = Offset(size.width * 0.42f, size.height * 0.42f)
        drawCircle(Color.White, r, c, style = Stroke(size.minDimension * 0.11f))
        val d = r * 0.72f
        drawLine(Color.White, Offset(c.x + d, c.y + d), Offset(size.width * 0.92f, size.height * 0.92f), size.minDimension * 0.13f, StrokeCap.Round)
    }
}

// ---------------------------------------------------------------- globe

/** Country centres. */
val CountryCentres: Map<String, Pair<Float, Float>> = mapOf(
    "AF" to (34f to 66f), "AR" to (-34f to -64f), "AT" to (47.5f to 14.5f), "AU" to (-25f to 134f), "BE" to (50.8f to 4.5f),
    "BR" to (-14f to -51f), "CA" to (56f to -106f), "CH" to (46.8f to 8.2f), "CL" to (-33f to -71f), "CO" to (4.5f to -74f),
    "CZ" to (49.8f to 15.5f), "DE" to (51f to 10f), "DK" to (56f to 10f), "EC" to (-1.8f to -78f), "ES" to (40f to -4f),
    "FI" to (64f to 26f), "FR" to (46.5f to 2.5f), "GB" to (54f to -2f), "GR" to (39f to 22f), "IE" to (53f to -8f),
    "IS" to (65f to -18f), "IT" to (42.8f to 12.5f), "JP" to (36f to 138f), "NL" to (52.2f to 5.3f), "NO" to (61f to 9f),
    "PA" to (8.5f to -80f), "PE" to (-10f to -76f), "PL" to (52f to 19f), "PT" to (39.5f to -8f), "SE" to (62f to 15f),
    "US" to (39f to -98f), "MX" to (23f to -102f), "IN" to (21f to 78f), "KR" to (36.5f to 128f), "SG" to (1.35f to 103.8f),
    "HK" to (22.3f to 114.2f), "TW" to (23.7f to 121f), "NZ" to (-41f to 174f), "ZA" to (-29f to 24f), "TR" to (39f to 35f),
    "IL" to (31.5f to 35f), "AE" to (24f to 54f), "RO" to (46f to 25f), "HU" to (47f to 19.5f), "UY" to (-33f to -56f),
)

private data class V3(val x: Float, val y: Float, val z: Float)

private fun toVec(lat: Float, lon: Float): V3 {
    val p = lat * PI.toFloat() / 180f; val l = lon * PI.toFloat() / 180f
    return V3(cos(p) * cos(l), cos(p) * sin(l), sin(p))
}

private fun toLatLon(v: V3): Pair<Float, Float> {
    val lat = kotlin.math.asin(v.z.coerceIn(-1f, 1f)) * 180f / PI.toFloat()
    val lon = kotlin.math.atan2(v.y, v.x) * 180f / PI.toFloat()
    return lat to lon
}

/** Great-circle interpolation. */
private fun slerp(a: V3, b: V3, t: Float): V3 {
    val dot = (a.x * b.x + a.y * b.y + a.z * b.z).coerceIn(-1f, 1f)
    val om = acos(dot)
    if (om < 1e-4f) return a
    val s = sin(om)
    val ka = sin((1 - t) * om) / s; val kb = sin(t * om) / s
    return V3(a.x * ka + b.x * kb, a.y * ka + b.y * kb, a.z * ka + b.z * kb)
}

/** Globe with route. */
@Composable
fun RouteGlobe(from: String?, to: String?, progress: Float, spin: Float, pulse: Float, connected: Boolean, modifier: Modifier = Modifier) {
    val a = CountryCentres[from] ?: CountryCentres[to] ?: (0f to 0f)
    val b = CountryCentres[to] ?: a
    val va = toVec(a.first, a.second); val vb = toVec(b.first, b.second)
    Canvas(modifier) {
        val r = size.minDimension * 0.46f
        val c = Offset(size.width / 2, size.height / 2)
        val (lat0, lon0Raw) = toLatLon(slerp(va, vb, progress))
        val lon0 = lon0Raw + spin
        val phi0 = (lat0 * 0.6f) * PI.toFloat() / 180f
        fun project(lat: Float, lon: Float): Pair<Offset, Float> {
            val p = lat * PI.toFloat() / 180f; val dl = (lon - lon0) * PI.toFloat() / 180f
            val x = cos(p) * sin(dl)
            val y = cos(phi0) * sin(p) - sin(phi0) * cos(p) * cos(dl)
            val z = sin(phi0) * sin(p) + cos(phi0) * cos(p) * cos(dl)
            return Offset(c.x + r * x, c.y - r * y) to z
        }
        drawCircle(Brush.radialGradient(listOf(Color(0x332468FF), Color(0x0A1FD6F7), Color.Transparent), c, r * 1.25f), r * 1.25f, c)
        drawCircle(Color(0xFF0E1424), r, c)
        drawCircle(Brush.sweepGradient(Palette.logo + Palette.magenta, c), r, c, style = Stroke(3f))
        for (lat in -75..75 step 15) for (lon in -180 until 180 step 5) {
            val (o, z) = project(lat.toFloat(), lon.toFloat())
            if (z > 0) drawCircle(Color(0xFF5B7BD8).copy(alpha = 0.15f + 0.45f * z), 1.6f, o)
        }
        for (lon in -180 until 180 step 20) for (lat in -88..88 step 4) {
            val (o, z) = project(lat.toFloat(), lon.toFloat())
            if (z > 0) drawCircle(Color(0xFF5B7BD8).copy(alpha = 0.12f + 0.35f * z), 1.4f, o)
        }
        CountryCentres.values.forEach { (la, lo) ->
            val (o, z) = project(la, lo)
            if (z > 0) drawCircle(Palette.cyan.copy(alpha = 0.25f * z), 3f, o)
        }
        if (from != null && to != null && from != to) {
            val steps = 64
            var prev: Pair<Offset, Float>? = null
            val shown = (progress * steps).toInt()
            for (i in 0..shown) {
                val v = slerp(va, vb, i / steps.toFloat())
                val lift = 1f + 0.18f * sin(PI.toFloat() * i / steps)
                val (la, lo) = toLatLon(v)
                val (o, z) = project(la, lo)
                val lifted = Offset(c.x + (o.x - c.x) * lift, c.y + (o.y - c.y) * lift)
                val p = prev
                if (p != null && z > -0.2f) {
                    val col = androidx.compose.ui.graphics.lerp(Palette.magenta, Palette.cyan, i / steps.toFloat())
                    drawLine(col, p.first, lifted, 4f, StrokeCap.Round)
                }
                prev = lifted to z
            }
            prev?.let { drawCircle(Color.White, 6f, it.first) }
            val (ao, az) = project(a.first, a.second)
            if (az > 0) drawCircle(Palette.magenta, 7f, ao)
        }
        val (bo, bz) = project(b.first, b.second)
        if (bz > 0) {
            val col = if (connected) Palette.green else Palette.cyan
            drawCircle(col, 8f, bo)
            for (k in 0..1) {
                val ph = (pulse + k * 0.5f) % 1f
                drawCircle(col.copy(alpha = (1f - ph) * 0.8f), 10f + 50f * ph, bo, style = Stroke(3f))
            }
        }
    }
}
