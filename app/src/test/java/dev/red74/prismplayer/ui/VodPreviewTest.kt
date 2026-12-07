package dev.red74.prismplayer.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.red74.prismplayer.data.Channel
import dev.red74.prismplayer.data.ContentType
import dev.red74.prismplayer.player.PreviewPlayers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The film page has the preview as its background (right of the poster) and starts nothing before its time. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp")
class VodPreviewTest {
    @get:Rule
    val rule = createComposeRule()

    private val film = Channel("Notte di stelle (2023)", "http://x/movie/u/p/1.mkv", "Azione", type = ContentType.MOVIE)

    @Test
    fun theFilmPageHasTheBackdropFromTheStartAndPlayStillWorks() {
        var played = 0
        rule.setContent {
            PrismTheme {
                MovieDetail(film, emptySet(), onNav = {}, onPlay = { _, _, _ -> played++ }, onToggleFavorite = {})
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("vodPreview", useUnmergedTree = true).assertIsDisplayed()
        assertFalse(PreviewPlayers.anyPlaying())
        rule.mainClock.advanceTimeBy(VOD_PREVIEW_DELAY_MS + 1_000)
        rule.waitForIdle()
        rule.onNodeWithTag("vodPreview", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Play").performClick()
        rule.waitForIdle()
        assertEquals(1, played)
    }
}

/** Film titles take at most two lines at a size that depends on their length; the section is called "Similar films". */
class TitleSizeTest {
    @org.junit.Test
    fun longerTitlesAreSmaller() {
        org.junit.Assert.assertEquals(40, titleSp("8 Mile"))
        org.junit.Assert.assertEquals(34, titleSp("Il signore degli anelli: il ritorno"))
        org.junit.Assert.assertEquals(28, titleSp("x".repeat(60)))
    }
}
