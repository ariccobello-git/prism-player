package dev.red74.prismplayer.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.requestFocus
import dev.red74.prismplayer.LibraryNav
import dev.red74.prismplayer.LibraryState
import dev.red74.prismplayer.LibraryTab
import dev.red74.prismplayer.data.CatalogBuilder
import dev.red74.prismplayer.data.Channel
import dev.red74.prismplayer.data.ContentType
import dev.red74.prismplayer.data.EpgData
import dev.red74.prismplayer.data.HighlightsData
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Live list with the preview pane, drawn and saved: the channel's name must sit fully inside the pane, under the video. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp")
class LiveShotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val channels = (1..6).map { Channel("Canale di prova $it", "http://x/live/$it.ts", "Sport", type = ContentType.LIVE) }
    private val catalog = CatalogBuilder.build(channels, null, false)
    private var nav by mutableStateOf(LibraryNav(tab = LibraryTab.LIVE, level = 2))

    @Test
    fun theLivePreviewShowsTheChannelNameInsideItsPane() {
        rule.setContent {
            LibraryScreen(
                state = LibraryState(playlistId = "p", playlistName = "Lista", loading = false, catalog = catalog),
                nav = nav, epg = EpgData.Empty, favorites = emptySet(),
                onNav = { change -> nav = change(nav) },
                onPlay = { _, _, _ -> }, onToggleFavorite = {}, onRetry = {}, onBack = {}, highlights = HighlightsData.Empty,
            )
        }
        rule.waitForIdle()
        rule.onAllNodesWithText("Canale di prova 1")[0].requestFocus()
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(2_000)
        var bitmap: android.graphics.Bitmap? = null
        rule.runOnUiThread {
            val view = rule.activity.window.decorView
            bitmap = android.graphics.Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), android.graphics.Bitmap.Config.ARGB_8888)
                .also { view.draw(android.graphics.Canvas(it)) }
        }
        val out = File("build/test-results/testDebugUnitTest/library/live.png")
        out.parentFile?.mkdirs()
        out.outputStream().use { bitmap!!.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        // Every "Canale di prova 1" node (list row and preview title) must be drawn inside the window, not clipped away.
        val nodes = rule.onAllNodesWithText("Canale di prova 1", useUnmergedTree = true).fetchSemanticsNodes()
        val bounds = nodes.map { it.boundsInRoot }
        println("LIVE-BOUNDS " + bounds.joinToString())
        assertTrue("the name should show in the list and in the preview: $bounds", nodes.size >= 2)
        // The preview pane ends above the build label (y 640 on the 1280x720 canvas): its title must end before that.
        assertTrue("preview title clipped: $bounds", bounds.all { it.bottom <= 640f && it.top >= 0f })
    }
}
