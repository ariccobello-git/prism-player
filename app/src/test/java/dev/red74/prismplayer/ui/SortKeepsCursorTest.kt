package dev.red74.prismplayer.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import dev.red74.prismplayer.data.Channel
import dev.red74.prismplayer.data.ContentType
import dev.red74.prismplayer.data.FavoriteKey
import dev.red74.prismplayer.data.SortMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * On demand: with films marked unavailable the grid used to leave the screen for a moment after every click on
 * "Sort", and the cursor fell to the first button of the page ("Back"). The sort button must keep it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp")
class SortKeepsCursorTest {
    @get:Rule
    val rule = createComposeRule()

    private val films = (1..12).map { Channel("Film $it (200$it)", "http://x/movie/u/p/$it.mkv", "Azione", type = ContentType.MOVIE) }

    @Test
    fun theCursorStaysOnSortAfterEveryClick() {
        var nav by mutableStateOf(dev.red74.prismplayer.LibraryNav())
        val marked = setOf(FavoriteKey.of(films[3]))
        rule.setContent {
            PrismTheme {
                CompositionLocalProvider(LocalReachability provides Reachability(marked) {}) {
                    // A new list every time the order changes, as the real screen gives.
                    val list = remember(nav.sort) { if (nav.sort == SortMode.ZA) films.reversed() else films.toList() }
                    MovieGrid(list, restorable = true, favorites = emptySet(), groupBadges = emptyMap(), nav = nav, onNav = { change -> nav = change(nav) })
                }
            }
        }
        rule.waitForIdle()
        val sortNode = hasText("Sort", substring = true)
        rule.onNode(sortNode).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
        rule.waitForIdle()
        repeat(3) { n ->
            rule.runOnIdle { }
            rule.onNode(sortNode).performClick()
            // Let the list without the marked films be worked out again.
            Thread.sleep(300)
            rule.waitForIdle()
            rule.mainClock.advanceTimeBy(500)
            rule.waitForIdle()
            rule.onNode(isFocused().and(sortNode)).assertExists("click ${n + 1}: the cursor left Sort")
        }
        assertEquals(true, nav.sort != SortMode.STANDARD)
    }
}
