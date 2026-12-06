package dev.red74.prismplayer.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.red74.prismplayer.data.SearchAllResult
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The empty search page offers the last words searched; OK on one fills the field. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp")
class SearchRecentTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun recentWordsShowWhenEmptyAndFillTheField() {
        val page = SearchPage()
        rule.setContent {
            SearchAllScreen(
                page = page, search = { SearchAllResult.Empty }, dataKey = 1,
                onPlay = { _, _ -> }, onOpenMovie = {}, onOpenShow = {}, onBack = {},
                recent = listOf("dazn", "heat"),
            )
        }
        rule.onNodeWithText("Recent searches").assertIsDisplayed()
        rule.onNodeWithTag("recent:1").performClick()
        rule.waitForIdle()
        assertEquals("heat", page.query)
    }

    @Test
    fun noRecentWordsNoSection() {
        rule.setContent {
            SearchAllScreen(
                page = SearchPage(), search = { SearchAllResult.Empty }, dataKey = 1,
                onPlay = { _, _ -> }, onOpenMovie = {}, onOpenShow = {}, onBack = {},
            )
        }
        rule.onNodeWithText("Recent searches").assertDoesNotExist()
    }
}
