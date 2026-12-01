package dev.red74.prismplayer.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.red74.prismplayer.R

/**
 * The few facts of a film split for the big-number row: rating, length and year become numbers with a label,
 * the genre stays a word. Takes the strings [dev.red74.prismplayer.data.FilmMeta] already formats, so nothing is parsed twice
 * from the panel. Pure, tested without Android.
 */
object FilmFacts {
    enum class Kind { RATING, DURATION, YEAR }

    data class Split(val numbers: List<Pair<Kind, String>>, val genre: String?)

    private val duration = Regex("""^\d{1,2}h \d{2}m$|^\d{1,3}m$""")
    private val year = Regex("""^(19|20|21)\d{2}$""")

    fun of(meta: List<String>): Split {
        val numbers = ArrayList<Pair<Kind, String>>(3)
        var genre: String? = null
        for (raw in meta) {
            val m = raw.trim()
            when {
                m.startsWith("★") -> numbers += Kind.RATING to m.removePrefix("★").trim()
                duration.matches(m) -> numbers += Kind.DURATION to m
                year.matches(m) -> numbers += Kind.YEAR to m
                m.isNotEmpty() && genre == null -> genre = m
            }
        }
        return Split(numbers.sortedBy { it.first.ordinal }, genre)
    }
}

/**
 * The film's own poster as the material of the page: drawn large behind everything, darkened by two veils so the text on
 * the left always sits on a dark ground. No blur (too heavy for the TV stick): the size and the veils do the work.
 * Fades in when the image arrives; with no poster nothing is drawn and the page keeps its usual background.
 */
@Composable
fun FilmMateria(url: String?, modifier: Modifier = Modifier) {
    if (url.isNullOrBlank()) return
    var loaded by remember(url) { mutableStateOf(false) }
    val shown by animateFloatAsState(if (loaded) MATERIA_ALPHA else 0f, tween(700), label = "materia")
    Box(modifier.fillMaxSize()) {
        coil.compose.AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onState = { loaded = it is coil.compose.AsyncImagePainter.State.Success },
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = shown },
        )
        // Left veil: the text column always reads on the page colour; the poster shows on the right.
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0f to PrismColors.Bg0,
                    0.42f to PrismColors.Bg0.copy(alpha = 0.86f),
                    0.78f to PrismColors.Bg0.copy(alpha = 0.35f),
                    1f to PrismColors.Bg0.copy(alpha = 0.2f),
                ),
            ),
        )
        // Bottom veil: the version line and the plot never sit on a bright part of the poster.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.55f to PrismColors.Bg0.copy(alpha = 0f), 1f to PrismColors.Bg0.copy(alpha = 0.9f)),
            ),
        )
    }
}

/** Rating, length and year as big light numbers with a small label under each, as the hero facts of the film. */
@Composable
fun FilmNumbers(numbers: List<Pair<FilmFacts.Kind, String>>, modifier: Modifier = Modifier) {
    if (numbers.isEmpty()) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(40.dp)) {
        for ((kind, value) in numbers) {
            Column {
                PrismText(text = if (kind == FilmFacts.Kind.RATING) "★ $value" else value, size = 34.sp, weight = FontWeight.Normal, maxLines = 1)
                PrismText(
                    text = stringResource(
                        when (kind) {
                            FilmFacts.Kind.RATING -> R.string.fact_rating
                            FilmFacts.Kind.DURATION -> R.string.fact_duration
                            FilmFacts.Kind.YEAR -> R.string.fact_year
                        },
                    ),
                    size = 15.sp,
                    color = PrismColors.TextSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

private const val MATERIA_ALPHA = 0.6f
