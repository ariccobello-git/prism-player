package dev.red74.prismplayer.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.foundation.focusable
import androidx.activity.compose.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import dev.red74.prismplayer.data.SymbolGlyphs
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme

/**
 * Prism Player's glass look, tuned for a 10-foot UI:
 * translucent gradient panels with a light edge over a soft gradient backdrop, large type,
 * and an unmistakable focus state (scale + white ring + accent fill) for D-pad navigation.
 *
 * Real backdrop blur is deliberately not used: it is unavailable below Android 12 and too heavy for
 * entry-level sticks, so the depth comes from layered translucency instead.
 */
object PrismColors {
    val Bg0: Color get() = Appearance.palette.bg0
    val Bg1: Color get() = Appearance.palette.bg1
    val Bg2: Color get() = Appearance.palette.bg2
    val Accent: Color get() = Appearance.palette.accent
    val AccentAlt: Color get() = Appearance.palette.accentAlt
    val TextPrimary = Color(0xFFF4F6FF)
    val TextSecondary = Color(0xFFB4BBD6)
    val Danger = Color(0xFFFF7C8A)
    val Ok = Color(0xFF6FE3B0)
    val Warn = Color(0xFFFFC857)
    /** Soft gold of the favourites star. */
    val Favorite = Color(0xFFE6C36A)

    /** The seven colours the prism splits white light into (opening and closing scenes only). */
    val Spectrum: List<Color> = listOf(
        Color(0xFFFF3B4E), // red
        Color(0xFFFF9A3D), // orange
        Color(0xFFFFE14D), // yellow
        Color(0xFF4DFF88), // green
        Color(0xFF3FE6FF), // cyan
        Color(0xFF5F7BFF), // blue
        Color(0xFFB765FF), // violet
    )
}

/** The app's typeface (Figtree, OFL, bundled): same width as the TV's Roboto, so no layout loses room. */
val PrismFont: FontFamily = FontFamily(
    Font(dev.red74.prismplayer.R.font.figtree_regular, FontWeight.Normal),
    Font(dev.red74.prismplayer.R.font.figtree_medium, FontWeight.Medium),
    Font(dev.red74.prismplayer.R.font.figtree_semibold, FontWeight.SemiBold),
    Font(dev.red74.prismplayer.R.font.figtree_bold, FontWeight.Bold),
    Font(dev.red74.prismplayer.R.font.figtree_extrabold, FontWeight.ExtraBold),
)

/**
 * Edge of a glass element: a faint light line at rest, a clean white ring with the focus. The focused element is
 * the only bright thing on the screen, so the ring stays (almost) white, with a faint tint of the colour set.
 */
/** The focus ring: white with a breath of the chosen colour, still the brightest thing on screen. */
internal fun ringColor(accent: Color, tint: Float = RING_TINT): Color = androidx.compose.ui.graphics.lerp(Color.White, accent, tint)

internal const val RING_TINT = 0.18f

private fun focusRing(): Color = ringColor(PrismColors.Accent, Appearance.look.ringTint)

/** A corner radius of the glass design, scaled to the chosen look (small for flat looks, large for Apple's). */
internal fun Dp.forLook(): Dp = this * Appearance.look.radius

/** A focus scale of the glass design (e.g. 1.05), with the chosen look's growth applied. */
internal fun Float.forLook(): Float = (1f + (this - 1f) * Appearance.look.focusGrowth).coerceAtMost(MAX_FOCUS_SCALE)

/** No look grows a card past this: the list scroll keeps 20 dp around the focused card, which this still fits. */
internal const val MAX_FOCUS_SCALE = 1.12f

fun Modifier.glassEdge(
    focused: Boolean,
    rest: Color,
    shape: androidx.compose.ui.graphics.Shape,
    focusedWidth: androidx.compose.ui.unit.Dp = 2.5.dp,
    restWidth: androidx.compose.ui.unit.Dp = 1.dp,
): Modifier = border(
    width = if (focused) focusedWidth * Appearance.look.ringWidth else restWidth,
    brush = SolidColor(if (focused) focusRing() else rest),
    shape = shape,
)

/** A glass sheet lit from above: a faint light line along the top edge, between the rounded corners. */
fun Modifier.topSheen(cornerRadius: androidx.compose.ui.unit.Dp): Modifier = drawWithCache {
    val inset = cornerRadius.toPx()
    val y = 1.dp.toPx()
    val brush = Brush.horizontalGradient(
        listOf(Color.Transparent, Color.White.copy(alpha = 0.24f), Color.Transparent),
        startX = inset,
        endX = size.width - inset,
    )
    onDrawBehind {
        if (size.width > inset * 2) drawLine(brush, Offset(inset, y), Offset(size.width - inset, y), strokeWidth = y)
    }
}


/**
 * Depth for the item that holds the cursor: a soft shadow tinted by [glow] under it that grows with [lift] (0..1),
 * and a faint light reflection on its lower half. One focused item at a time, so it costs the stick nothing.
 */
fun Modifier.focusReflection(lift: () -> Float): Modifier = drawWithCache {
    val brush = Brush.verticalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.10f)), startY = size.height * 0.45f, endY = size.height)
    onDrawBehind {
        val l = lift()
        if (l > 0.01f) drawRect(brush, alpha = l)
    }
}

/**
 * The only mark inside a focused content card (a poster): a soft tone-on-tone highlight, a faint lightening of the same
 * tone over the whole card that fades in with [lift] (0..1). No colour and no shadow, so a selected poster never shows
 * a dark rectangle behind its title.
 */
fun Modifier.focusTone(lift: () -> Float): Modifier = drawWithCache {
    val brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.05f)))
    onDrawBehind {
        val l = lift()
        if (l > 0.01f) drawRect(brush, alpha = l)
    }
}

/**
 * A poster that opens into its page: it grows from a smaller, fainter card with a soft spring when the page appears,
 * the way a card opens into its details on Apple TV. Drawn in the graphics layer only, so nothing is laid out again.
 */
@Composable
fun Modifier.expandsIn(): Modifier {
    val progress = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow))
    }
    return graphicsLayer {
        val p = progress.value
        val grow = EXPAND_FROM + (1f - EXPAND_FROM) * p
        scaleX = grow
        scaleY = grow
        alpha = p.coerceIn(0f, 1f)
        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
    }
}

/** How small a poster starts when its page opens (a fraction of its final size). */
const val EXPAND_FROM = 0.78f

/** The height of the shadow of a focused item, in dp. */
const val FOCUS_SHADOW_DP = 22

/** Strength of the two coloured halos behind every page: a tint of the colour set, not a glow. */
const val HALO_ALPHA = 0.20f
const val HALO_ALT_ALPHA = 0.16f

/** One rhythm for the whole app: every focus lift uses the same spring (a hint of overshoot, never a wobble). */
object PrismSprings {
    // Between the stock spring (stiffness 1500, damping 0.72) and the softer one of v1.0.77 (650, 0.8): the cursor glides from card to card without dragging.
    val Focus = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.76f, stiffness = 1000f)

    /** The light and shadow of a focused item, and the depth between sections: one eased curve for all. */
    fun <T> glide(millis: Int = 240): androidx.compose.animation.core.TweenSpec<T> =
        tween(millis, easing = androidx.compose.animation.core.FastOutSlowInEasing)

    /** How a list slides when the cursor reaches a card that is not fully in view: slow start, soft landing. */
    val Scroll: androidx.compose.animation.core.AnimationSpec<Float> = glide(300)

    /** Lists and grids scrolling up and down: quick, so the cursor never waits for the page. */
    val ListScroll: androidx.compose.animation.core.AnimationSpec<Float> = glide(180)
}

/**
 * The scroll of every list, grid and row when the cursor goes to a card at the edge: the stock distance ([stock], which
 * keeps the card well inside the list), worked out for the card plus [marginPx] on each side so that its lift and
 * ring are never cut, and along a short eased curve ([PrismSprings.ListScroll]).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
internal class GlideScroll(
    val stock: androidx.compose.foundation.gestures.BringIntoViewSpec,
    private val marginPx: Float,
) : androidx.compose.foundation.gestures.BringIntoViewSpec {
    override val scrollAnimationSpec: androidx.compose.animation.core.AnimationSpec<Float> get() = PrismSprings.ListScroll

    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        stock.calculateScrollDistance(offset - marginPx, size + 2 * marginPx, containerSize)
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PrismTheme(content: @Composable () -> Unit) {
    // The layouts are drawn for a 1280x720 dp canvas. TV sticks often report a smaller one
    // (a 1080p stick at 320 dpi is 960x540 dp), so scale the whole UI down to fit instead of clipping text.
    // The system font scale is ignored on purpose: on a TV it only pushes text off the screen.
    val configuration = LocalConfiguration.current
    val base = LocalDensity.current
    val fit = minOf(
        configuration.screenWidthDp / DESIGN_WIDTH_DP,
        configuration.screenHeightDp / DESIGN_HEIGHT_DP,
        1f,
    ).coerceAtLeast(0.5f)
    val outer = androidx.compose.foundation.gestures.LocalBringIntoViewSpec.current
    val stock = if (outer is GlideScroll) outer.stock else outer
    CompositionLocalProvider(
        LocalDensity provides Density(base.density * fit, fontScale = 1f),
        androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides GlideScroll(stock, SCROLL_MARGIN_DP * base.density * fit),
    ) {
        ThemedContent(content)
    }
}

/** Room kept around the card under the cursor when a list scrolls to it: its lift, ring and shadow. */
private const val SCROLL_MARGIN_DP = 20f
private const val DESIGN_WIDTH_DP = 1280f
private const val DESIGN_HEIGHT_DP = 720f

@Composable
private fun ThemedContent(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = PrismColors.Accent,
            background = PrismColors.Bg0,
            surface = PrismColors.Bg1,
            onSurface = PrismColors.TextPrimary,
            onBackground = PrismColors.TextPrimary,
        ),
        content = content,
    )
}

@Composable
fun PrismText(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 20.sp,
    weight: FontWeight = FontWeight.Normal,
    color: Color = PrismColors.TextPrimary,
    maxLines: Int = Int.MAX_VALUE,
) {
    // Symbols the TV's fonts lack are drawn with the app's symbol fonts, at the size of the text around them.
    val styled = remember(text) { withSymbolFonts(text) }
    if (styled != null) {
        Text(
            text = styled,
            modifier = modifier,
            color = color,
            fontSize = size,
            fontWeight = weight,
            fontFamily = PrismFont,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
        return
    }
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = size,
        fontWeight = weight,
        fontFamily = PrismFont,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** [text] with its symbols the TV cannot draw set in the bundled symbol fonts, or null when there are none. */
private fun withSymbolFonts(text: String): AnnotatedString? {
    val pieces = SymbolGlyphs.pieces(text)
    if (pieces.isEmpty()) return null
    return buildAnnotatedString {
        append(text)
        for (piece in pieces) addStyle(SpanStyle(fontFamily = SymbolFonts[piece.font]), piece.start, piece.end)
    }
}

/** The bundled symbol fonts, in the order of [SymbolGlyphs]: Noto Sans Symbols, Symbols 2, Math. */
private val SymbolFonts: List<FontFamily> = listOf(
    FontFamily(Font(dev.red74.prismplayer.R.font.symbols_noto)),
    FontFamily(Font(dev.red74.prismplayer.R.font.symbols_noto2)),
    FontFamily(Font(dev.red74.prismplayer.R.font.symbols_noto_math)),
)

internal const val GRAIN_ALPHA = 0.015f
internal const val GRAIN_SIZE = 128

/** Tile of random grey pixels, the same on every launch. */
internal fun grainPixels(size: Int = GRAIN_SIZE, seed: Long = 7L): IntArray {
    val random = java.util.Random(seed)
    return IntArray(size * size) {
        val v = random.nextInt(256)
        (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    }
}

private fun grainBrush(): Brush {
    val bitmap = android.graphics.Bitmap.createBitmap(
        grainPixels(), GRAIN_SIZE, GRAIN_SIZE, android.graphics.Bitmap.Config.ARGB_8888,
    ).asImageBitmap()
    return ShaderBrush(
        androidx.compose.ui.graphics.ImageShader(
            bitmap,
            androidx.compose.ui.graphics.TileMode.Repeated,
            androidx.compose.ui.graphics.TileMode.Repeated,
        ),
    )
}

/** Many TVs crop the picture edge: the build label stays inside the ~2.5% safe margin. */
internal val VERSION_SAFE_BOTTOM = 20.dp

/**
 * Outer margin of a page-filling glass panel: 40 dp at the sides keeps the controls inside the TV's safe area (with
 * the panel's own 24 dp, 64 dp from the edge), and 48 dp below keeps the panel clear of the build label.
 */
internal val PagePanelPadding = androidx.compose.foundation.layout.PaddingValues(start = 40.dp, top = 32.dp, end = 40.dp, bottom = 48.dp)

@Composable
fun PrismBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val grain = remember { grainBrush() }
    val crest = if (Appearance.palette.arches) androidx.compose.ui.graphics.ImageBitmap.imageResource(dev.red74.prismplayer.R.drawable.roma_crest) else null
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(PrismColors.Bg0, PrismColors.Bg1, PrismColors.Bg2))),
    ) {
        // A flat look (Netflix, Sky) has no halos and no grain: a plain page behind the content.
        if (Appearance.look.halos) Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension * 0.6f
            val first = Offset(size.width * 0.15f, size.height * 0.2f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(PrismColors.Accent.copy(alpha = HALO_ALPHA), Color.Transparent),
                    center = first,
                    radius = radius,
                ),
                radius = radius,
                center = first,
            )
            val second = Offset(size.width * 0.9f, size.height * 0.85f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(PrismColors.AccentAlt.copy(alpha = HALO_ALT_ALPHA), Color.Transparent),
                    center = second,
                    radius = radius,
                ),
                radius = radius,
                center = second,
            )
            if (Appearance.palette.arches) drawRome(PrismColors.Accent, crest)
            // A whisper of grain over the wide dark gradients: 8-bit panels otherwise show visible steps.
            drawRect(brush = grain, alpha = GRAIN_ALPHA)
        }
        content()
        // The installed build, always readable at the bottom of the page.
        PrismText(
            text = androidx.compose.ui.res.stringResource(
                dev.red74.prismplayer.R.string.version_label,
                dev.red74.prismplayer.BuildConfig.BUILD_LABEL,
            ),
            size = 14.sp,
            color = PrismColors.TextSecondary,
            modifier = Modifier
                .align(androidx.compose.ui.Alignment.BottomCenter)
                .padding(bottom = VERSION_SAFE_BOTTOM),
        )
    }
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    cornerRadius: androidx.compose.ui.unit.Dp = 28.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val radius = cornerRadius.forLook()
    val shape = RoundedCornerShape(radius)
    val glass = Appearance.look.glass
    Box(
        modifier
            .clip(shape)
            .background(
                // Flat looks: one solid, slightly lighter sheet instead of translucent glass.
                if (glass) Brush.linearGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.05f)))
                else Brush.linearGradient(listOf(Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.06f))),
            )
            .then(if (glass) Modifier.topSheen(radius) else Modifier)
            .border(
                1.dp,
                if (glass) Brush.linearGradient(listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.06f)))
                else SolidColor(Color.White.copy(alpha = 0.08f)),
                shape,
            ),
        content = content,
    )
}

@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    focusRequester: FocusRequester? = null,
    emphasized: Boolean = false,
    danger: Boolean = false,
    tint: Color? = null,
    subtitleColor: Color = PrismColors.TextSecondary,
    onFocused: () -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // iOS-like feel: focus lifts the button with a slight overshoot, a press squeezes it back.
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.96f
            focused -> 1.05f.forLook()
            else -> 1f
        },
        animationSpec = PrismSprings.Focus,
        label = "glassButtonScale",
    )
    val shape = RoundedCornerShape(20.dp.forLook())
    val lift by animateFloatAsState(if (focused) 1f else 0f, PrismSprings.glide(), label = "glassButtonLift")
    val glow = tint ?: if (danger) PrismColors.Danger else PrismColors.Accent
    // Built once per state (not on every recomposition): long lists would otherwise rebuild hundreds of brushes.
    val fill = remember(tint, focused, danger, emphasized, PrismColors.Accent, PrismColors.AccentAlt) {
    when {
        tint != null && focused -> Brush.linearGradient(listOf(tint.copy(alpha = 0.42f), tint.copy(alpha = 0.24f)))
        tint != null -> Brush.linearGradient(listOf(tint.copy(alpha = 0.20f), tint.copy(alpha = 0.08f)))
        focused && danger -> Brush.linearGradient(
            listOf(PrismColors.Danger.copy(alpha = 0.6f), PrismColors.Danger.copy(alpha = 0.35f)),
        )
        focused -> Brush.linearGradient(
            listOf(PrismColors.Accent.copy(alpha = 0.40f), PrismColors.AccentAlt.copy(alpha = 0.26f)),
        )
        emphasized -> Brush.linearGradient(
            listOf(PrismColors.Accent.copy(alpha = 0.22f), PrismColors.AccentAlt.copy(alpha = 0.12f)),
        )
        else -> Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.09f), Color.White.copy(alpha = 0.03f)),
        )
    }
    }

    Column(
        modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                shadowElevation = lift * FOCUS_SHADOW_DP.dp.toPx()
                this.shape = shape
                clip = false
                spotShadowColor = glow
                ambientShadowColor = Color.Black
            }
            .clip(shape)
            .background(fill)
            .then(if (Appearance.look.glass) Modifier.topSheen(20.dp.forLook()) else Modifier)
            .focusReflection { lift }
            .glassEdge(
                focused = focused,
                rest = tint?.copy(alpha = 0.70f) ?: Color.White.copy(alpha = 0.16f),
                shape = shape,
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 28.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        PrismText(text = text, size = 22.sp, weight = FontWeight.SemiBold, maxLines = 1)
        if (subtitle != null) {
            PrismText(text = subtitle, size = 16.sp, color = subtitleColor, maxLines = 1)
        }
    }
}

/**
 * A text field for the remote. With [editOnOk] (the default) reaching it with the arrows only highlights it: OK
 * opens the cursor and the keyboard, and the keyboard's action, Back or moving away with the arrows closes them.
 * So passing over a search field never pops the keyboard up.
 */
@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
    editOnOk: Boolean = true,
) {
    var focused by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(!editOnOk) }
    val boxFocus = remember { FocusRequester() }
    val fieldFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val shape = RoundedCornerShape(16.dp)

    fun stopEditing() {
        if (!editOnOk || !editing) return
        editing = false
        keyboard?.hide()
        runCatching { boxFocus.requestFocus() }
    }

    LaunchedEffect(editing) {
        if (editOnOk && editing) {
            fieldFocus.requestWhenReady()
            keyboard?.show()
        }
    }
    BackHandler(enabled = editOnOk && editing) { stopEditing() }

    Column(modifier) {
        PrismText(text = label, size = 16.sp, color = PrismColors.TextSecondary)
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .focusRequester(boxFocus)
                .onFocusChanged { focused = it.hasFocus }
                .then(
                    if (editOnOk) {
                        Modifier
                            .onKeyEvent { event ->
                                val ok = event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter
                                if (ok && !editing && event.type == KeyEventType.KeyUp) {
                                    editing = true
                                    true
                                } else {
                                    ok && !editing
                                }
                            }
                            .focusable()
                    } else {
                        Modifier
                    },
                )
                .clip(shape)
                .background(Color.White.copy(alpha = if (editing) 0.14f else 0.08f))
                .glassEdge(focused = focused, rest = Color.White.copy(alpha = 0.22f), shape = shape)
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = PrismColors.TextPrimary, fontSize = 22.sp, fontFamily = PrismFont),
                cursorBrush = SolidColor(PrismColors.Accent),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
                keyboardActions = KeyboardActions(
                    onDone = { onDone(); stopEditing() },
                    onSearch = { onDone(); stopEditing() },
                    onGo = { onDone(); stopEditing() },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(fieldFocus)
                    .focusProperties { canFocus = !editOnOk || editing }
                    .onFocusChanged { if (!it.isFocused && editOnOk && editing) editing = false },
            )
        }
    }
}

/**
 * Focuses as soon as the target is on screen: coming back from the player, a long list or an entering screen may
 * need a few frames before the item exists, and a single try would leave the cursor elsewhere.
 */
suspend fun FocusRequester.requestWhenReady(frames: Int = 40) {
    repeat(frames) {
        withFrameNanos { }
        if (runCatching { requestFocus() }.isSuccess) return
    }
}

/** Moves D-pad focus to [requester] once its target is on screen (one frame after composition). */
@Composable
fun RequestFocusOnEnter(requester: FocusRequester, key: Any? = Unit) {
    LaunchedEffect(key) {
        withFrameNanos { }
        runCatching { requester.requestFocus() }
    }
}

/**
 * A focusable glass tile that can hold anything (a channel row, a poster card). It behaves like [GlassButton]:
 * spring lift when focused, a squeeze when pressed, a white ring for the focus, a tint for warnings.
 */
@Composable
fun GlassSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onFocused: () -> Unit = {},
    selected: Boolean = false,
    tint: Color? = null,
    cornerRadius: androidx.compose.ui.unit.Dp = 18.dp,
    contentPadding: androidx.compose.foundation.layout.PaddingValues =
        androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    focusScale: Float = 1.03f,
    glass: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.97f
            focused -> focusScale.forLook()
            else -> 1f
        },
        animationSpec = PrismSprings.Focus,
        label = "glassSurfaceScale",
    )
    val shape = RoundedCornerShape(cornerRadius.forLook())
    val base = tint ?: PrismColors.Accent
    val lift by animateFloatAsState(if (focused) 1f else 0f, PrismSprings.glide(), label = "glassSurfaceLift")
    val fill = remember(base, focused, tint, selected, glass, PrismColors.AccentAlt) {
    when {
        // A content card (a poster, no glass) never draws a fill box behind it. Its focus is shown by the lift, the
        // white ring and a soft tone-on-tone highlight (focusTone below); nothing dark, nothing coloured, no box.
        // Only a favourite (tint) or a selected card keeps a coloured fill.
        !glass && tint == null && !selected -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
        // A favourite content card keeps its own tint, at rest and focused, so the cursor never turns it into a dark box.
        !glass && tint != null -> Brush.linearGradient(listOf(tint.copy(alpha = 0.20f), tint.copy(alpha = 0.08f)))
        focused -> Brush.linearGradient(listOf(base.copy(alpha = 0.38f), PrismColors.AccentAlt.copy(alpha = 0.24f)))
        tint != null -> Brush.linearGradient(listOf(tint.copy(alpha = 0.20f), tint.copy(alpha = 0.08f)))
        selected -> Brush.linearGradient(listOf(base.copy(alpha = 0.22f), PrismColors.AccentAlt.copy(alpha = 0.12f)))
        else -> Brush.linearGradient(listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.03f)))
    }
    }
    Box(
        modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                // Only a glass element casts an elevation shadow. A content card (no glass) never does: its fill is
                // transparent, so a cast shadow would show THROUGH it as a dark rectangle behind the title. A content
                // card is lifted by its scale, its ring and a tone-on-tone highlight alone.
                shadowElevation = if (glass) lift * FOCUS_SHADOW_DP.dp.toPx() else 0f
                this.shape = shape
                clip = false
                spotShadowColor = base
                ambientShadowColor = Color.Black
            }
            .clip(shape)
            .background(fill)
            .then(if (glass && Appearance.look.glass) Modifier.topSheen(cornerRadius.forLook()) else Modifier)
            // A glass element keeps its light reflection; a content card gets only the soft tone-on-tone highlight.
            .then(if (glass) Modifier.focusReflection { lift } else Modifier.focusTone { lift })
            .glassEdge(
                focused = focused,
                rest = tint?.copy(alpha = 0.70f) ?: if (glass) Color.White.copy(alpha = 0.14f) else Color.Transparent,
                shape = shape,
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(contentPadding),
        content = content,
    )
}

/**
 * Poster or channel logo from the playlist. The Prism artwork shows only while the image loads or if it is missing
 * or fails; once it has loaded, the artwork goes away so transparent logos are never muddled by what is behind
 * them. Logos ([fit]) sit on a plain neutral tile, posters fill the box.
 */
@Composable
fun Poster(url: String?, modifier: Modifier = Modifier, fit: Boolean = false) {
    var loaded by remember(url) { mutableStateOf(false) }
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .then(if (loaded && fit) Modifier.background(LogoTile) else Modifier),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        if (!loaded) {
            // While the real image loads, or when the list has none: the Prism artwork (square for channel logos,
            // 2:3 with the name for film and series posters). Decoded once and shared by every tile.
            androidx.compose.foundation.Image(
                bitmap = PrismFallback.get(androidx.compose.ui.platform.LocalContext.current, fit),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (!url.isNullOrBlank()) {
            coil.compose.AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = if (fit) androidx.compose.ui.layout.ContentScale.Fit else androidx.compose.ui.layout.ContentScale.Crop,
                onState = { loaded = it is coil.compose.AsyncImagePainter.State.Success },
                modifier = Modifier.fillMaxSize().then(if (fit) Modifier.padding(4.dp) else Modifier),
            )
        }
    }
}

/** The two small Prism images used when a logo or poster is missing, decoded once for the whole app. */
private object PrismFallback {
    private var logo: androidx.compose.ui.graphics.ImageBitmap? = null
    private var poster: androidx.compose.ui.graphics.ImageBitmap? = null

    fun get(context: android.content.Context, square: Boolean): androidx.compose.ui.graphics.ImageBitmap {
        val cached = if (square) logo else poster
        if (cached != null) return cached
        val id = if (square) dev.red74.prismplayer.R.drawable.prism_logo_fallback else dev.red74.prismplayer.R.drawable.prism_poster_fallback
        val image = android.graphics.BitmapFactory.decodeResource(context.resources, id).asImageBitmap()
        if (square) logo = image else poster = image
        return image
    }
}

/** Neutral graphite tile behind loaded channel logos: no blue tint, readable for both white and coloured logos. */
private val LogoTile = Color(0xFF2E3138)

/**
 * Marks a section of the screen. The D-pad moves between sections the natural way (the nearest focusable item in
 * the direction pressed, as in every TV app), so no arrow is ever blocked. Back goes up one step.
 */
fun Modifier.confineFocus(): Modifier = this.focusGroup()

/**
 * Like [confineFocus], but when the arrow [direction] would leave this section, [action] runs instead (for example
 * going up one group level) and the focus stays where it is. [action] must set an absolute state, so it is safe if
 * it runs more than once for a single key press.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun Modifier.onExitFocus(direction: androidx.compose.ui.focus.FocusDirection, action: () -> Unit): Modifier = this
    .focusProperties {
        exit = { requested ->
            if (requested == direction) {
                action()
                FocusRequester.Cancel
            } else {
                FocusRequester.Default
            }
        }
    }
    .focusGroup()

/**
 * Depth between sections: the section that holds the focus comes forward (full size, full brightness) and the
 * others sit slightly behind (smaller, dimmer). Used on every group of focusable sections, side by side or stacked.
 */
fun Modifier.depthFocus(): Modifier = composed {
    // Moving the cursor between two items of the same section can report "no focus" for a moment. Losing the focus
    // is applied only if it lasts, so the section never dips and comes back (the small jiggle) on every move.
    var has by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(has) {
        if (has) {
            focused = true
        } else {
            kotlinx.coroutines.delay(150)
            focused = false
        }
    }
    val depth by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = PrismSprings.glide(360),
        label = "depth",
    )
    Modifier
        .onFocusChanged { has = it.hasFocus }
        .graphicsLayer {
            val s = 0.94f + 0.06f * depth
            scaleX = s
            scaleY = s
            alpha = 0.55f + 0.45f * depth
            // Opacity applied per element, with no off-screen buffer for the whole section (lighter on the stick).
            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
        }
}
