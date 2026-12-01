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
import dev.red74.prismplayer.data.HighlightsData
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The film page drawn for real and saved with the test reports, to look at the layout without a TV. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp")
class FilmPageShotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val film = Channel(
        "Il lungo viaggio di prova [4K] [ITA]", "http://x/m/1.mp4", "Cinema d'autore",
        logo = "android.resource://dev.red74.prismplayer/drawable/galaxy_bg", type = ContentType.MOVIE,
    )
    private val catalog: Catalog = CatalogBuilder.build(listOf(film), null, false)
    private var nav by mutableStateOf(LibraryNav(tab = LibraryTab.MOVIES, movieUrl = film.url))

    @Test
    fun theFilmPageIsDrawnAndSavedAsAPicture() {
        rule.setContent {
            dev.red74.prismplayer.ui.LibraryScreen(
                state = LibraryState(playlistId = "p", playlistName = "Lista", loading = false, catalog = catalog),
                nav = nav, epg = EpgData.Empty, favorites = emptySet(),
                onNav = { change -> nav = change(nav) },
                onPlay = { _, _, _ -> }, onToggleFavorite = {}, onRetry = {}, onBack = {}, highlights = HighlightsData.Empty,
            )
        }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(2_000)
        Thread.sleep(1_500)
        rule.mainClock.advanceTimeBy(1_000)
        var bitmap: android.graphics.Bitmap? = null
        rule.runOnUiThread {
            val view = rule.activity.window.decorView
            bitmap = android.graphics.Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), android.graphics.Bitmap.Config.ARGB_8888)
                .also { view.draw(android.graphics.Canvas(it)) }
        }
        val out = File("build/test-results/testDebugUnitTest/library/film.png")
        out.parentFile?.mkdirs()
        out.outputStream().use { bitmap!!.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(out.length() > 1000)
    }

    @Test
    fun theHeroNumbersAreDrawnAndSavedAsAPicture() {
        rule.setContent {
            PrismTheme {
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.background(PrismColors.Bg0).padding(40.dp),
                ) {
                    FilmNumbers(FilmFacts.of(dev.red74.prismplayer.data.FilmMeta.of("7,4", "2019", "6720", null, "Drama")).numbers)
                }
            }
        }
        rule.waitForIdle()
        var bitmap: android.graphics.Bitmap? = null
        rule.runOnUiThread {
            val view = rule.activity.window.decorView
            bitmap = android.graphics.Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), android.graphics.Bitmap.Config.ARGB_8888)
                .also { view.draw(android.graphics.Canvas(it)) }
        }
        rule.onNodeWithText("★ 7.4").assertExists()
        rule.onNodeWithText("1h 52m").assertExists()
        rule.onNodeWithText("2019").assertExists()
        val out = File("build/test-results/testDebugUnitTest/library/film-numbers.png")
        out.parentFile?.mkdirs()
        out.outputStream().use { bitmap!!.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(out.length() > 1000)
    }
}
