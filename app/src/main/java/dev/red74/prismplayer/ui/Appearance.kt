package dev.red74.prismplayer.ui

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.red74.prismplayer.R
import java.util.Locale

/** One base colour set for the whole app: the backdrop gradient and the two accent colours. */
class Palette(
    @StringRes val nameRes: Int,
    val bg0: Color,
    val bg1: Color,
    val bg2: Color,
    val accent: Color,
    val accentAlt: Color,
    /** Adds a faint drawn scene (Roman arches) to the backdrop. */
    val arches: Boolean = false,
)

/**
 * The overall look of the app, chosen before the colours. [PRISM] is the original glass design; the others are
 * inspired by well-known TV apps (no logos, no brand fonts). Every number is a multiplier on what the glass design
 * uses, so one set of components serves all looks and nothing extra is drawn (the stick stays smooth).
 */
enum class Look(
    @StringRes val nameRes: Int,
    /** Corner radius of cards, buttons and panels, relative to the glass design. */
    val radius: Float,
    /** How much a focused card grows, relative to the glass design (1 = same). */
    val focusGrowth: Float,
    /** Width of the focus ring, relative to the glass design. */
    val ringWidth: Float,
    /** How much of the accent colour tints the focus ring (0 = pure white). */
    val ringTint: Float,
    /** True = translucent glass panels with sheen; false = flat solid panels. */
    val glass: Boolean,
    /** True = the soft coloured halos and grain behind the pages; false = a flat or plain gradient backdrop. */
    val halos: Boolean,
    /** Backdrop and colours the look starts with ("original"); null = the first palette of the list. */
    val original: Palette?,
) {
    PRISM(R.string.look_prism, 1f, 1f, 1f, 0.18f, true, true, null),
    NETFLIX(
        R.string.look_netflix, 0.25f, 1.9f, 1.4f, 0f, false, false,
        // Netflix red #E50914 / dark red #B20710 (official brand), near-black page (#141414, as on its site).
        Palette(R.string.look_netflix, Color(0xFF141414), Color(0xFF141414), Color(0xFF0B0B0B), Color(0xFFE50914), Color(0xFFB20710)),
    ),
    SKY(
        R.string.look_sky, 0.35f, 0.6f, 0.9f, 0.5f, false, false,
        // Sky UI primary #000FF5 / dark #000CC4 (Sky's public design system). The accent is the same blue lifted for
        // legibility on a dark page: pure #000FF5 is unreadable as text there.
        Palette(R.string.look_sky, Color(0xFF040B18), Color(0xFF081428), Color(0xFF0B1B38), Color(0xFF4A5CFF), Color(0xFF000FF5)),
    ),
    APPLE(
        R.string.look_apple, 1.5f, 1.7f, 0.8f, 0f, true, false,
        // Apple TV has no brand colour: system neutrals (near black, graphite, white).
        Palette(R.string.look_apple, Color(0xFF0A0A0C), Color(0xFF141418), Color(0xFF1C1C22), Color(0xFFF5F5F7), Color(0xFF8E8E93)),
    ),
}

/** The user's choices of language and colours, kept between launches. Reading them is free (plain memory). */
object Appearance {
    val palettes: List<Palette> = listOf(
        Palette(R.string.palette_blue, Color(0xFF070B14), Color(0xFF111A33), Color(0xFF1C1140), Color(0xFF7C9CFF), Color(0xFFB57CFF)),
        Palette(R.string.palette_violet, Color(0xFF0D0716), Color(0xFF22103A), Color(0xFF3A1250), Color(0xFFB57CFF), Color(0xFFFF7CD8)),
        Palette(R.string.palette_red, Color(0xFF140708), Color(0xFF33121A), Color(0xFF45101C), Color(0xFFFF7C8A), Color(0xFFFFA06B)),
        Palette(R.string.palette_orange, Color(0xFF140C06), Color(0xFF30190A), Color(0xFF3F1F0A), Color(0xFFFFA24D), Color(0xFFFFD37C)),
        Palette(R.string.palette_green, Color(0xFF06130C), Color(0xFF0F2C1D), Color(0xFF0B3A2A), Color(0xFF5FE3A0), Color(0xFF9BE35F)),
        Palette(R.string.palette_teal, Color(0xFF061214), Color(0xFF0E2A33), Color(0xFF0A3A44), Color(0xFF4FD8E8), Color(0xFF5FA8FF)),
        Palette(R.string.palette_pink, Color(0xFF140812), Color(0xFF331430), Color(0xFF44123A), Color(0xFFFF7CC0), Color(0xFFC77CFF)),
        Palette(R.string.palette_gold, Color(0xFF0C0C0E), Color(0xFF1C1C22), Color(0xFF26242A), Color(0xFFE6C36A), Color(0xFFBFC6D6)),
        Palette(R.string.palette_burgundy, Color(0xFF10060A), Color(0xFF2A0F1C), Color(0xFF3A0E26), Color(0xFFE0577F), Color(0xFFFF8FA8)),
        Palette(R.string.palette_lime, Color(0xFF0B1205), Color(0xFF1D2B0B), Color(0xFF2A3A0A), Color(0xFFC4F04D), Color(0xFF7BE35F)),
        Palette(R.string.palette_ice, Color(0xFF070F16), Color(0xFF12263A), Color(0xFF16344A), Color(0xFF9BD8FF), Color(0xFFD0F0FF)),
        Palette(R.string.palette_indigo, Color(0xFF080815), Color(0xFF16164A), Color(0xFF1E1A66), Color(0xFF8A8CFF), Color(0xFF5F7BFF)),
        Palette(R.string.palette_coral, Color(0xFF150A09), Color(0xFF361A16), Color(0xFF47201A), Color(0xFFFF8F6B), Color(0xFFFFB59B)),
        Palette(R.string.palette_mint, Color(0xFF06130F), Color(0xFF0F2E26), Color(0xFF123D33), Color(0xFF8FF0D0), Color(0xFF5FE3C0)),
        Palette(R.string.palette_coffee, Color(0xFF120C08), Color(0xFF2A1D14), Color(0xFF3A271A), Color(0xFFD9A066), Color(0xFFB8845A)),
        Palette(R.string.palette_silver, Color(0xFF0B0D12), Color(0xFF1B202B), Color(0xFF262C3A), Color(0xFFD5DBEA), Color(0xFF9BA8C4)),
        // AS Roma: the club's yellow #FBBA00 and red #970A2C (brandcolorcode.com), over a dark red backdrop.
        Palette(R.string.palette_roma, Color(0xFF0D0507), Color(0xFF2A0A14), Color(0xFF4A0A1E), Color(0xFFFBBA00), Color(0xFFB5123A), arches = true),
    )

    private var prefs: android.content.SharedPreferences? = null

    /** Index in [palettes], or [ORIGINAL] for the colours the current look starts with. */
    private val index = mutableIntStateOf(0)
    private val lookState = mutableStateOf(Look.PRISM)

    /** The palette behind a slot of the picker: an index of [palettes], or [ORIGINAL] for the current look's own colours. */
    fun paletteAt(slot: Int): Palette =
        if (slot == ORIGINAL) look.original ?: palettes[0] else palettes[slot.coerceIn(palettes.indices)]

    const val ORIGINAL = -1

    val look: Look get() = lookState.value
    val paletteIndex: Int get() = index.intValue
    val palette: Palette
        get() = if (index.intValue == ORIGINAL) look.original ?: palettes[0] else palettes[index.intValue.coerceIn(palettes.indices)]

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences("prism_ui", Context.MODE_PRIVATE)
        lookState.value = runCatching { Look.valueOf(prefs?.getString("look", null) ?: "PRISM") }.getOrDefault(Look.PRISM)
        index.intValue = clampIndex(runCatching { prefs?.getInt("palette", 0) }.getOrNull() ?: 0)
    }

    /** A valid palette index for the current look: ORIGINAL only where the look has colours of its own. */
    private fun clampIndex(value: Int): Int =
        if (value == ORIGINAL && look.original != null) ORIGINAL else value.coerceIn(palettes.indices)

    fun setPalette(value: Int) {
        index.intValue = clampIndex(value)
        runCatching { prefs?.edit()?.putInt("palette", index.intValue)?.apply() }
    }

    /** Chooses the look together with its colours (the look's own colours, or the first palette for Prism). */
    fun setLook(value: Look, paletteValue: Int = if (value.original != null) ORIGINAL else 0) {
        lookState.value = value
        index.intValue = clampIndex(paletteValue)
        runCatching { prefs?.edit()?.putString("look", value.name)?.putInt("palette", index.intValue)?.apply() }
    }

    /** The app's languages, in the order of the flags in the Home menu. */
    val languages: List<String> = listOf("it", "en", "fr")

    /** "it", "en" or "fr", or null while the TV's own language is followed. */
    fun savedLanguage(context: Context): String? =
        runCatching { context.applicationContext.getSharedPreferences("prism_ui", Context.MODE_PRIVATE).getString("lang", null) }.getOrNull()

    /** Set when the language was just changed: the restarted Home page puts the cursor back on that flag. */
    @Volatile
    var languageToFocus: String? = null

    fun saveLanguage(context: Context, lang: String) {
        runCatching { context.applicationContext.getSharedPreferences("prism_ui", Context.MODE_PRIVATE).edit().putString("lang", lang).apply() }
    }

    /** [base] with the chosen language applied (the TV's own language when none was chosen). */
    fun localized(base: Context): Context {
        val lang = savedLanguage(base) ?: return base
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale(lang))
        return base.createConfigurationContext(config)
    }

    /** The language shown right now: the chosen one, else the TV's when the app has it, else English. */
    fun currentLanguage(context: Context): String =
        savedLanguage(context) ?: Locale.getDefault().language.takeIf { it in languages } ?: "en"
}

/** A round, focusable button: lifts and gets a white ring on focus, like the glass buttons. */
@Composable
fun RoundButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    selected: Boolean = false,
    focusRequester: FocusRequester? = null,
    onFocused: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.10f else 1f,
        animationSpec = PrismSprings.Focus,
        label = "roundButtonScale",
    )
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
            }
            .size(size)
            .clip(CircleShape)
            .glassEdge(
                focused = focused,
                rest = if (selected) PrismColors.Accent else Color.White.copy(alpha = 0.25f),
                shape = CircleShape,
                focusedWidth = 4.dp,
                restWidth = if (selected) 3.dp else 1.dp,
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * One language of the Home menu as a small, quiet chip with its code (IT, EN, FR): the chosen one is tinted with
 * the accent, the focused one lifts with the white ring like every other control. Same height as a text line of
 * the menu, so the three sit beside the "Look" button without weighing on the page.
 */
@Composable
fun LanguageChip(language: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, focusRequester: FocusRequester? = null) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, PrismSprings.Focus, label = "languageChipScale")
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .size(width = 58.dp, height = 46.dp)
            .clip(shape)
            .background(
                when {
                    focused -> PrismColors.Accent.copy(alpha = 0.40f)
                    selected -> PrismColors.Accent.copy(alpha = 0.18f)
                    else -> Color.White.copy(alpha = 0.06f)
                },
            )
            .glassEdge(
                focused = focused,
                rest = if (selected) PrismColors.Accent.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.14f),
                shape = shape,
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        PrismText(
            text = language.uppercase(Locale.ROOT),
            size = 17.sp,
            weight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
            color = if (selected || focused) PrismColors.TextPrimary else PrismColors.TextSecondary,
        )
    }
}

/** Pick the look of the app (it applies at once, so the page itself is the preview), then its colours; confirm or cancel. */
@Composable
fun AppearanceScreen(onDone: () -> Unit) {
    val startLook = remember { Appearance.look }
    val startPalette = remember { Appearance.paletteIndex }
    var chosen by remember { mutableIntStateOf(Appearance.paletteIndex) }
    val first = remember { FocusRequester() }
    // Up from Confirm lands on the colour it came from. Slots are shifted by one: the look's own colours are -1.
    val colours = remember { ReturnFocus(initial = Appearance.paletteIndex + 1) }
    val confirm = remember { FocusRequester() }
    val crest = androidx.compose.ui.graphics.ImageBitmap.imageResource(R.drawable.roma_crest)
    RequestFocusOnEnter(first)
    val preview = Appearance.paletteAt(chosen)
    val slots = remember(Appearance.look) {
        (if (Appearance.look.original != null) listOf(Appearance.ORIGINAL) else emptyList()) + Appearance.palettes.indices.toList()
    }

    PrismBackground {
        GlassPanel(Modifier.fillMaxSize().padding(PagePanelPadding)) {
            Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                PrismText(text = stringResource(R.string.appearance_title), size = 30.sp, weight = FontWeight.Bold)
                PrismText(text = stringResource(R.string.appearance_look), size = 18.sp, color = PrismColors.TextSecondary)
                // Down from the looks lands on the colour in use, not on whichever swatch is nearest.
                Row(Modifier.returnSection(androidx.compose.ui.focus.FocusDirection.Down to colours), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    for (look in Look.entries) {
                        GlassButton(
                            text = stringResource(look.nameRes),
                            emphasized = Appearance.look == look,
                            focusRequester = if (look == startLook) first else null,
                            onClick = {
                                // The look brings its own colours; the picker below then offers the others.
                                Appearance.setLook(look)
                                chosen = Appearance.paletteIndex
                                colours.last = chosen + 1
                            },
                        )
                    }
                }
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    Column(Modifier.weight(0.42f).fillMaxHeight().returnSection(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrismText(text = stringResource(R.string.appearance_pick), size = 18.sp, color = PrismColors.TextSecondary)
                        for (rowSlots in slots.chunked(6)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(vertical = 2.dp)) {
                                for (i in rowSlots) {
                                    val p = Appearance.paletteAt(i)
                                    RoundButton(
                                        size = 56.dp,
                                        modifier = Modifier.returnItem(colours, i + 1),
                                        onClick = {
                                            chosen = i
                                            // OK on a colour moves the cursor to Confirm, keeping that colour.
                                            runCatching { confirm.requestFocus() }
                                        },
                                        selected = chosen == i,
                                        onFocused = { chosen = i },
                                    ) {
                                        if (p.arches) {
                                            // AS Roma: the supplied crest, small and tinted in the theme's gold, on its dark red.
                                            Box(
                                                Modifier.fillMaxSize().background(Brush.linearGradient(listOf(p.bg1, p.bg2))),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                androidx.compose.foundation.Image(
                                                    bitmap = crest,
                                                    contentDescription = null,
                                                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(p.accent, androidx.compose.ui.graphics.BlendMode.SrcIn),
                                                    modifier = Modifier.fillMaxSize().padding(9.dp),
                                                )
                                            }
                                        } else {
                                            Box(
                                                Modifier.fillMaxSize().background(
                                                    Brush.linearGradient(listOf(p.accent, p.accentAlt)),
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        PrismText(
                            text = stringResource(if (chosen == Appearance.ORIGINAL) R.string.palette_original else preview.nameRes),
                            size = 22.sp, weight = FontWeight.SemiBold, color = preview.accent,
                        )
                    }
                    PalettePreview(preview, Modifier.weight(0.58f).fillMaxHeight())
                }
                Row(Modifier.returnSection(androidx.compose.ui.focus.FocusDirection.Up to colours), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    GlassButton(
                        text = stringResource(R.string.appearance_confirm),
                        emphasized = true,
                        focusRequester = confirm,
                        onClick = {
                            Appearance.setPalette(chosen)
                            onDone()
                        },
                    )
                    GlassButton(
                        text = stringResource(R.string.appearance_cancel),
                        onClick = {
                            Appearance.setLook(startLook, startPalette)
                            onDone()
                        },
                    )
                }
            }
        }
    }
}

/**
 * A faint line drawing of Rome in the accent colour: the Colosseum seen from a little above, so its round shape reads
 * (three tiers of arches around the front half, the whole rim as an ellipse), and the club crest on the left.
 * Plain strokes and one small image, drawn once, never animated.
 */
fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRome(color: Color, crest: androidx.compose.ui.graphics.ImageBitmap?) {
    // The crest the user supplied (white lines on transparent), tinted in the accent colour and kept faint.
    if (crest != null) {
        val ch = size.height * 0.80f
        val cw = ch * crest.width / crest.height
        drawImage(
            crest,
            dstOffset = androidx.compose.ui.unit.IntOffset((size.width * 0.04f).toInt(), (size.height * 0.10f).toInt()),
            dstSize = androidx.compose.ui.unit.IntSize(cw.toInt(), ch.toInt()),
            alpha = 0.16f,
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(color, androidx.compose.ui.graphics.BlendMode.SrcIn),
        )
    }
    val w = size.width
    val h = size.height
    val line = size.minDimension * 0.0028f + 1f
    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = line, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
    // Same treatment as the crest: thin light lines in the accent colour, very faint.
    val ink = color.copy(alpha = 0.16f)
    val fine = color.copy(alpha = 0.10f)

    // Colosseum seen from the front and a little above: the wall is the front half of an ellipse, so the bays get
    // narrower towards the sides and the cornices dip in the middle (that is what makes it read as round).
    // Four storeys on the left; the right side is broken down, as the real ruin is.
    val cx = w * 0.70f
    val r = w * 0.30f
    val tier = h * 0.078f
    val dip = h * 0.04f
    val base = h * 0.90f
    fun rad(deg: Float) = Math.toRadians(deg.toDouble())
    fun px(deg: Float) = cx + r * Math.sin(rad(deg)).toFloat()
    fun level(deg: Float, j: Float) = base + dip * Math.cos(rad(deg)).toFloat() - tier * j
    fun cornice(from: Float, to: Float, j: Float, c: Color) {
        val path = androidx.compose.ui.graphics.Path()
        var d = from
        path.moveTo(px(d), level(d, j))
        while (d < to) {
            d = minOf(d + 4f, to)
            path.lineTo(px(d), level(d, j))
        }
        drawPath(path, c, style = stroke)
    }
    val left = -80f
    val right = 80f
    val atticEnd = 28f   // the attic storey stands up to here
    val thirdEnd = 52f   // the third storey up to here
    cornice(left, right, 0f, ink)
    cornice(left, right, 1f, fine)
    cornice(left, right, 2f, fine)
    cornice(left, thirdEnd, 3f, ink)
    cornice(left, atticEnd, 3.8f, ink)
    // The broken edge: down the slope from the attic to the third storey, then to the second.
    drawLine(ink, Offset(px(atticEnd), level(atticEnd, 3.8f)), Offset(px(atticEnd + 6f), level(atticEnd + 6f, 3.3f)), line)
    drawLine(ink, Offset(px(atticEnd + 6f), level(atticEnd + 6f, 3.3f)), Offset(px(atticEnd + 8f), level(atticEnd + 8f, 3f)), line)
    drawLine(ink, Offset(px(thirdEnd), level(thirdEnd, 3f)), Offset(px(thirdEnd + 8f), level(thirdEnd + 8f, 2.5f)), line)
    drawLine(ink, Offset(px(thirdEnd + 8f), level(thirdEnd + 8f, 2.5f)), Offset(px(right), level(right, 2f)), line)
    drawLine(ink, Offset(px(left), level(left, 0f)), Offset(px(left), level(left, 3.8f)), line)
    drawLine(ink, Offset(px(right), level(right, 0f)), Offset(px(right), level(right, 2f)), line)

    val bays = 16
    val step = (right - left) / bays
    for (i in 0 until bays) {
        val d0 = left + i * step
        val d1 = d0 + step
        val mid = (d0 + d1) / 2f
        val bayW = px(d1) - px(d0)
        val half = bayW * 0.30f
        // The columns between the bays.
        val topJ = when {
            mid < atticEnd -> 3.8f
            mid < thirdEnd -> 3f
            else -> 2f
        }
        drawLine(fine, Offset(px(d1), level(d1, 0f)), Offset(px(d1), level(d1, topJ)), line)
        val storeys = when {
            mid < thirdEnd -> 3
            else -> 2
        }
        for (t in 0 until storeys) {
            val yb = level(mid, t.toFloat())
            val rise = tier * 0.52f
            val x = px(mid)
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(x - half, yb)
                lineTo(x - half, yb - rise)
                arcTo(androidx.compose.ui.geometry.Rect(x - half, yb - rise - half, x + half, yb - rise + half), 180f, 180f, false)
                lineTo(x + half, yb)
            }
            drawPath(path, ink, style = stroke)
        }
        if (mid < atticEnd) {
            // The attic: a small square window in each bay.
            val x = px(mid)
            val yb = level(mid, 3f) - tier * 0.28f
            val wh = half * 0.45f
            drawRect(fine, Offset(x - wh, yb - tier * 0.28f), Size(wh * 2f, tier * 0.28f), style = stroke)
        }
    }
}

/** A small, static picture of the Home page in the colours of [p]. Nothing animates, so it costs nothing. */
@Composable
private fun PalettePreview(p: Palette, modifier: Modifier = Modifier) {
    val crest = if (p.arches) androidx.compose.ui.graphics.ImageBitmap.imageResource(R.drawable.roma_crest) else null
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(p.bg0, p.bg1, p.bg2)))
            .border(1.dp, Color.White.copy(alpha = 0.3f), shape),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.7f
            val a = Offset(size.width * 0.1f, size.height * 0.15f)
            drawCircle(Brush.radialGradient(listOf(p.accent.copy(alpha = HALO_ALPHA), Color.Transparent), a, r), r, a)
            val b = Offset(size.width * 0.95f, size.height * 0.9f)
            drawCircle(Brush.radialGradient(listOf(p.accentAlt.copy(alpha = HALO_ALT_ALPHA), Color.Transparent), b, r), r, b)
            if (p.arches) drawRome(p.accent, crest)
        }
        Row(Modifier.fillMaxSize().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(
                Modifier.weight(0.4f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.10f)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PrismText(text = stringResource(R.string.app_name), size = 18.sp, weight = FontWeight.Bold, maxLines = 1)
                PrismText(text = stringResource(R.string.built_by), size = 11.sp, color = p.accent, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                MockButton(stringResource(R.string.action_check_updates), p, focused = true)
                MockButton(stringResource(R.string.action_add_url), p, focused = false)
                MockButton(stringResource(R.string.action_pair), p, focused = false)
            }
            Column(
                Modifier.weight(0.6f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.10f)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PrismText(text = stringResource(R.string.playlists_title), size = 15.sp, weight = FontWeight.SemiBold, maxLines = 1)
                MockButton("Live TV", p, focused = false, sub = stringResource(R.string.status_ok, 1240), subColor = PrismColors.Ok)
                MockButton("Film", p, focused = false, sub = stringResource(R.string.status_ok, 5300), subColor = PrismColors.Ok)
            }
        }
    }
}

@Composable
private fun MockButton(text: String, p: Palette, focused: Boolean, sub: String? = null, subColor: Color = PrismColors.TextSecondary) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (focused) Brush.linearGradient(listOf(p.accent.copy(alpha = 0.40f), p.accentAlt.copy(alpha = 0.26f)))
                else Brush.linearGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.04f))),
            )
            .glassEdge(focused = focused, rest = Color.White.copy(alpha = 0.22f), shape = shape, focusedWidth = 2.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        PrismText(text = text, size = 13.sp, weight = FontWeight.SemiBold, maxLines = 1)
        if (sub != null) PrismText(text = sub, size = 10.sp, color = subColor, maxLines = 1)
    }
}
