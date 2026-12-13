package app.anyware.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.tv.material3.ProvideTextStyle
import androidx.tv.material3.Typography
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ColorScheme
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/** App colours. */
object Palette {
    val bg = Color(0xFF131318)
    val bgDeep = Color(0xFF0B0B0F)
    val card = Color(0x1FFFFFFF)
    val cardFocused = Color(0x33FFFFFF)
    val cardBorder = Color(0x26FFFFFF)
    val text = Color(0xFFF4F5FA)
    val muted = Color(0xFF9EA2B8)
    val magenta = Color(0xFFE23CF5)
    val violet = Color(0xFF7B3CF0)
    val blue = Color(0xFF2468FF)
    val cyan = Color(0xFF1FD6F7)
    val green = Color(0xFF6EE7A8)
    val red = Color(0xFFFF7A8A)
    val amber = cyan
    val pink = magenta

    val logo = listOf(magenta, violet, blue, cyan)
    val accent = Brush.linearGradient(logo)
    val accentH = Brush.horizontalGradient(logo)
}

val AnyWareColors: ColorScheme = darkColorScheme(
    primary = Palette.blue,
    onPrimary = Color.White,
    secondary = Palette.magenta,
    background = Palette.bg,
    surface = Palette.card,
    onSurface = Palette.text,
    onBackground = Palette.text,
)

val Lexend = FontFamily(
    Font(app.anyware.R.font.lexend_light, FontWeight.Light),
    Font(app.anyware.R.font.lexend_regular, FontWeight.Normal),
    Font(app.anyware.R.font.lexend_medium, FontWeight.Medium),
    Font(app.anyware.R.font.lexend_semibold, FontWeight.SemiBold),
    Font(app.anyware.R.font.lexend_bold, FontWeight.Bold),
    Font(app.anyware.R.font.lexend_extrabold, FontWeight.ExtraBold),
)

private val LexendTypography = Typography().let { b ->
    fun TextStyle.g() = copy(fontFamily = Lexend)
    Typography(
        displayLarge = b.displayLarge.g(), displayMedium = b.displayMedium.g(), displaySmall = b.displaySmall.g(),
        headlineLarge = b.headlineLarge.g(), headlineMedium = b.headlineMedium.g(), headlineSmall = b.headlineSmall.g(),
        titleLarge = b.titleLarge.g(), titleMedium = b.titleMedium.g(), titleSmall = b.titleSmall.g(),
        bodyLarge = b.bodyLarge.g(), bodyMedium = b.bodyMedium.g(), bodySmall = b.bodySmall.g(),
        labelLarge = b.labelLarge.g(), labelMedium = b.labelMedium.g(), labelSmall = b.labelSmall.g(),
    )
}

@Composable
fun AnyWareTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = AnyWareColors, typography = LexendTypography) {
    ProvideTextStyle(TextStyle(fontFamily = Lexend), content)
}

/** AnyWare wordmark. */
@Composable
fun Wordmark(size: Int, modifier: Modifier = Modifier) {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = Color.White)) { append("any") }
            withStyle(SpanStyle(brush = Brush.horizontalGradient(listOf(Palette.cyan, Palette.blue, Palette.violet, Palette.magenta)))) { append("ware") }
        },
        fontFamily = Lexend, fontWeight = FontWeight.Bold, fontSize = size.sp, letterSpacing = (-0.02 * size).sp, modifier = modifier,
    )
}

/** Whether the screen is portrait. */
val LocalPortrait = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Side-by-side or stacked panes. */
@Composable
fun Split(
    gap: androidx.compose.ui.unit.Dp,
    firstWidth: androidx.compose.ui.unit.Dp,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
) {
    if (LocalPortrait.current) Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
        first(Modifier.fillMaxWidth().weight(1f))
        second(Modifier.fillMaxWidth().weight(1f))
    } else Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
        first(Modifier.width(firstWidth))
        second(Modifier.weight(1f))
    }
}

/** Whether this is a TV. */
val LocalIsTv = androidx.compose.runtime.staticCompositionLocalOf { true }

/** Tap handling. */
@Composable
fun Modifier.tappable(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val latest by androidx.compose.runtime.rememberUpdatedState(onClick)
    if (LocalIsTv.current || !enabled) return this
    return pointerInput(Unit) { detectTapGestures { latest() } }
}

/** App button. */
@Composable
fun GlowButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
    big: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = if (big) RoundedCornerShape(18.dp) else RoundedCornerShape(50)
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.tappable(enabled, onClick).onFocusChanged { focused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent, focusedContainerColor = Color.Transparent,
            contentColor = Palette.text, focusedContentColor = Color.White,
            disabledContainerColor = Color.Transparent,
        ),
    ) {
        Box(
            Modifier
                .background(if (focused) Palette.cardFocused else Palette.card, shape)
                .border(if (focused) 3.dp else 1.dp, if (focused) RotatingSweep(spinAngle()) else SolidColor(Palette.cardBorder), shape)
                .padding(horizontal = if (big) 28.dp else 22.dp, vertical = if (big) 10.dp else 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                leading?.invoke()
                Column {
                    Text(text, fontSize = if (big) 20.sp else 15.sp, fontWeight = FontWeight.SemiBold, color = if (enabled) Color.White else Palette.muted)
                    if (subtitle != null) Text(subtitle, fontSize = 13.sp, color = if (focused) Color(0xE6FFFFFF) else Palette.muted)
                }
            }
        }
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    GlowButton(text, onClick, modifier, enabled = enabled)

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    GlowButton(text, onClick, modifier, enabled = enabled)

@Composable
fun SmallButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    Surface(
        onClick = onClick, enabled = enabled,
        modifier = modifier.tappable(enabled, onClick).onFocusChanged { focused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
        colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent, disabledContainerColor = Color.Transparent),
    ) {
        Text(
            text, fontSize = 13.sp, color = if (enabled) Color.White else Palette.muted,
            modifier = Modifier.background(if (focused) Palette.cardFocused else Palette.card, shape)
                .border(if (focused) 2.dp else 1.dp, if (focused) RotatingSweep(spinAngle()) else SolidColor(Palette.cardBorder), shape)
                .padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

/** Settings menu row. */
@Composable
fun MenuItem(title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    GlowButton(title, onClick, modifier.fillMaxWidth(), subtitle = subtitle, big = true)

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .background(Color(0x14FFFFFF), RoundedCornerShape(18.dp))
            .border(1.dp, Palette.cardBorder, RoundedCornerShape(18.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

@Composable
fun SectionTitle(text: String, color: Color = Palette.text) {
    Text(text, color = color, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
fun Muted(text: String, modifier: Modifier = Modifier, size: Int = 14) {
    Text(text, color = Palette.muted, fontSize = size.sp, modifier = modifier)
}

@Composable
fun Body(text: String, color: Color = Palette.text, size: Int = 15) {
    Text(text, color = color, fontSize = size.sp)
}

/** Text field. */
@Composable
fun TvTextField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onDone: () -> Unit = {},
    big: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    editRequests: Int = 0,
) {
    var focused by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    val bar = remember { androidx.compose.ui.focus.FocusRequester() }
    val field = remember { androidx.compose.ui.focus.FocusRequester() }
    val shape = if (big) RoundedCornerShape(50) else RoundedCornerShape(12.dp)
    val size = if (big) 26.sp else 18.sp
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val style = TextStyle(
        color = Palette.text, fontSize = size, fontFamily = Lexend, fontWeight = FontWeight.Medium, lineHeight = size * 1.25f,
        lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
            androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.None,
        ),
        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
    )
    val turn = androidx.compose.animation.core.rememberInfiniteTransition(label = "outline").animateFloat(
        0f, 360f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(3200, easing = androidx.compose.animation.core.LinearEasing)),
        label = "angle",
    )
    fun stopEditing() { editing = false; keyboard?.hide(); runCatching { bar.requestFocus() } }
    androidx.activity.compose.BackHandler(enabled = editing) { stopEditing() }
    androidx.compose.runtime.LaunchedEffect(editRequests) { if (editRequests > 0) editing = true }
    androidx.compose.runtime.LaunchedEffect(editing) {
        if (editing) { kotlinx.coroutines.delay(50); runCatching { field.requestFocus() }; keyboard?.show() }
    }
    fun isOk(e: androidx.compose.ui.input.key.KeyEvent) = e.key == androidx.compose.ui.input.key.Key.DirectionCenter ||
        e.key == androidx.compose.ui.input.key.Key.Enter || e.key == androidx.compose.ui.input.key.Key.NumPadEnter

    Box(
        modifier
            .focusRequester(bar)
            .tappable { if (editing) keyboard?.show() else editing = true }
            .onFocusChanged { focused = it.hasFocus }
            .onPreviewKeyEvent { e ->
                if (!isOk(e)) return@onPreviewKeyEvent false
                if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyUp) { if (editing) keyboard?.show() else editing = true }
                true
            }
            .focusable()
            .background(Color(0xCC1B1B22), shape)
            .then(
                if (focused) Modifier.border(3.dp, RotatingSweep(turn.value), shape)
                else Modifier.border(1.dp, SolidColor(Palette.cardBorder), shape),
            )
            .padding(horizontal = if (big) 28.dp else 14.dp, vertical = if (big) 20.dp else 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            leading?.invoke()
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (editing) {
                    var had by remember { mutableStateOf(false) }
                    BasicTextField(
                        value = value,
                        onValueChange = onChange,
                        singleLine = true,
                        textStyle = style,
                        cursorBrush = SolidColor(Palette.cyan),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { onDone(); stopEditing() }, onDone = { onDone(); stopEditing() },
                        ),
                        modifier = Modifier.fillMaxWidth().focusRequester(field).onFocusChanged {
                            if (it.isFocused) had = true else if (had) editing = false
                        },
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) { if (value.isEmpty()) Text(placeholder, color = Palette.muted, style = style, maxLines = 1); inner() }
                        },
                    )
                } else {
                    Text(value.ifEmpty { placeholder }, color = if (value.isEmpty()) Palette.muted else Palette.text, style = style, maxLines = 1)
                }
            }
        }
    }
}

/** Spinning angle. */
@Composable
fun spinAngle(periodMs: Int = 3200): Float =
    androidx.compose.animation.core.rememberInfiniteTransition(label = "spin").animateFloat(
        0f, 360f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(periodMs, easing = androidx.compose.animation.core.LinearEasing)),
        label = "angle",
    ).value

/** Edge fade. */
fun Modifier.fadedEdges(fade: androidx.compose.ui.unit.Dp, bleed: androidx.compose.ui.unit.Dp = 0.dp): Modifier = this
    .layout { m, c ->
        val b = bleed.roundToPx()
        val inner = if (c.hasBoundedWidth) c.copy(minWidth = c.minWidth + 2 * b, maxWidth = c.maxWidth + 2 * b) else c
        val p = m.measure(inner)
        layout((p.width - 2 * b).coerceAtLeast(0), p.height) { p.place(-b, 0) }
    }
    .graphicsLayer(compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        val f = (fade.toPx() / size.width).coerceIn(0f, 0.5f)
        drawRect(
            Brush.horizontalGradient(0f to Color.Transparent, f to Color.Black, (1f - f) to Color.Black, 1f to Color.Transparent),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
        )
    }

/** Logo sweep gradient. */
internal class RotatingSweep(private val degrees: Float) : androidx.compose.ui.graphics.ShaderBrush() {
    override fun createShader(size: androidx.compose.ui.geometry.Size): androidx.compose.ui.graphics.Shader {
        val cx = size.width / 2; val cy = size.height / 2
        val cols = (Palette.logo + Palette.magenta).map { it.toArgb() }.toIntArray()
        return android.graphics.SweepGradient(cx, cy, cols, null).apply {
            setLocalMatrix(android.graphics.Matrix().apply { postRotate(degrees, cx, cy) })
        }
    }
    override fun equals(other: Any?) = other is RotatingSweep && other.degrees == degrees
    override fun hashCode() = degrees.hashCode()
}

@Composable
fun Chip(text: String, color: Color = Palette.muted) {
    Text(
        text, color = color, fontSize = 13.sp,
        modifier = Modifier.border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

@Composable
fun QrCode(content: String, size: Dp = 220.dp) {
    val bitmap = remember(content) {
        val m = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 512, 512, mapOf(EncodeHintType.MARGIN to 1))
        Bitmap.createBitmap(m.width, m.height, Bitmap.Config.RGB_565).apply {
            for (x in 0 until m.width) for (y in 0 until m.height) setPixel(x, y, if (m[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        }.asImageBitmap()
    }
    Image(bitmap, contentDescription = "QR code", modifier = Modifier.size(size).background(Color.White, RoundedCornerShape(8.dp)).padding(6.dp))
}

@Composable
fun KeyValue(key: String, value: String, valueColor: Color = Palette.text) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Muted(key, Modifier.padding(end = 12.dp))
        Text(value, color = valueColor, fontSize = 15.sp)
    }
}
