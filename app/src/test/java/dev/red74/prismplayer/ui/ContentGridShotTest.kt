package dev.red74.prismplayer.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import dev.red74.prismplayer.LibraryNav
import dev.red74.prismplayer.LibraryState
import dev.red74.prismplayer.LibraryTab
import dev.red74.prismplayer.data.Catalog
import dev.red74.prismplayer.data.CatalogBuilder
import dev.red74.prismplayer.data.Channel
import dev.red74.prismplayer.data.ContentType
import dev.red74.prismplayer.data.EpgData
import dev.red74.prismplayer.data.HighlightEvent
import dev.red74.prismplayer.data.HighlightKind
import dev.red74.prismplayer.data.HighlightsData
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The content grids drawn at the real TV canvas, to check the cards are a sensible size and fully visible in the pane. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp")
class ContentGridShotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val movies = (1..22).map { Channel("Film di prova numero $it", "http://x/m/$it.mp4", "Azione", type = ContentType.MOVIE) }
    private val series = (1..18).flatMap { s -> (1..2).map { e -> Channel("Serie di prova $s S1E$e", "http://x/s/$s-$e.mp4", "Serie TV", type = ContentType.SERIES, seriesTitle = "Serie di prova $s", season = 1, episode = e) } }
    private val catalog: Catalog = CatalogBuilder.build(movies + series, null, false)
    private val liveChannels = (1..30).map { Channel("Canale di prova numero $it", "http://x/l/$it.ts", "Sport", type = ContentType.LIVE) }
    private val liveCatalog: Catalog = CatalogBuilder.build(liveChannels, null, false)

    private val now = System.currentTimeMillis()
    private val cinema = Channel("Sky Cinema Uno", "http://x/c/1.ts", "Cinema", type = ContentType.LIVE, tvgId = "c1")
    private val filmHighlights = HighlightsData(
        mapOf(
            HighlightKind.FILM to (1..9).map { i ->
                HighlightEvent(HighlightKind.FILM, "Film in evidenza numero $i", null, now - 87 * 60_000L, now + 60 * 60_000L, 90 - i, listOf(cinema))
            },
        ),
    )

    private var nav by mutableStateOf(LibraryNav())

    private fun shoot(name: String, start: LibraryNav, cat: Catalog = catalog, hl: HighlightsData = HighlightsData.Empty) {
        nav = start
        rule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalFocusMemory provides FocusMemory()) {
                LibraryScreen(
                    state = LibraryState(playlistId = "p", playlistName = "Lista", loading = false, catalog = cat),
                    nav = nav, epg = EpgData.Empty, favorites = emptySet(),
                    onNav = { change -> nav = change(nav) },
                    onPlay = { _, _, _ -> }, onToggleFavorite = {}, onRetry = {}, onBack = {}, highlights = hl,
                )
            }
        }
        rule.mainClock.advanceTimeBy(800)
        rule.waitForIdle()
        var bitmap: android.graphics.Bitmap? = null
        rule.runOnUiThread {
            val view = rule.activity.window.decorView
            bitmap = android.graphics.Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), android.graphics.Bitmap.Config.ARGB_8888)
                .also { view.draw(android.graphics.Canvas(it)) }
        }
        val out = File("build/test-results/testDebugUnitTest/grids/$name.png")
        out.parentFile?.mkdirs()
        out.outputStream().use { bitmap!!.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(out.length() > 1000)
    }

    @Test fun moviesGrid() = shoot("movies", LibraryNav(tab = LibraryTab.MOVIES, category = 0, level = 2))
    @Test fun moviesScrolled() = shoot("movies-scrolled", LibraryNav(tab = LibraryTab.MOVIES, category = 0, level = 2, itemIndex = 15, resume = true))
    @Test fun seriesGrid() = shoot("series", LibraryNav(tab = LibraryTab.SERIES, category = 0, level = 2))
    @Test fun liveList() = shoot("live", LibraryNav(tab = LibraryTab.LIVE, category = 0, level = 2), liveCatalog)
    @Test fun showcaseFilm() = shoot("showcase-film", LibraryNav(tab = LibraryTab.HIGHLIGHTS, highlightKind = 0), catalog, filmHighlights)
}
