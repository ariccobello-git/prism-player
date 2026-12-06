package dev.red74.prismplayer.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.input.key.Key
import dev.red74.prismplayer.Notice
import dev.red74.prismplayer.data.PlaylistStatus
import dev.red74.prismplayer.data.SavedPlaylist
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The cursor stays with the list it was on while "Verify" runs, and starts on a list just added. */
@OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp")
class HomeVerifyFocusTest {
    @get:Rule
    val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun list(id: String, status: PlaylistStatus) =
        SavedPlaylist(id = id, name = "Lista $id", url = "http://x/$id", addedAtEpochMs = 0L, status = status, channelCount = 5)

    @Test
    fun verifyingKeepsTheCursorOnTheList() {
        var playlists by mutableStateOf(listOf(list("a", PlaylistStatus.UNVERIFIED)))
        var verifying by mutableStateOf(emptySet<String>())
        rule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalFocusMemory provides FocusMemory()) {
                HomeScreen(
                    playlists = playlists, verifying = verifying, removedCount = 0, notice = null,
                    onOpen = {}, onVerify = { verifying = setOf(it) }, onVerifyLists = {}, onDelete = {}, onAddUrl = {},
                    onPair = {}, onShortcuts = {}, onRemoved = {}, onSettings = {}, onNoticeShown = {},
                )
            }
        }
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        rule.onNodeWithTag("open:a").assertIsFocused()
        rule.onNodeWithTag("open:a").performKeyInput { pressKey(Key.DirectionRight) }
        rule.waitForIdle()
        rule.onNodeWithTag("verify:a").assertIsFocused()
        // OK on Verify: the button leaves while the check runs, then the list turns fine.
        rule.runOnUiThread { verifying = setOf("a") }
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        rule.onNodeWithTag("open:a").assertIsFocused()
        rule.runOnUiThread { verifying = emptySet(); playlists = listOf(list("a", PlaylistStatus.OK)) }
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        rule.onNodeWithTag("open:a").assertIsFocused()
    }

    @Test
    fun aListJustPairedTakesTheCursor() {
        rule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalFocusMemory provides FocusMemory()) {
                HomeScreen(
                    playlists = listOf(list("a", PlaylistStatus.OK), list("b", PlaylistStatus.UNVERIFIED)),
                    verifying = emptySet(), removedCount = 0, notice = Notice.PAIRED,
                    onOpen = {}, onVerify = {}, onVerifyLists = {}, onDelete = {}, onAddUrl = {}, onPair = {},
                    onShortcuts = {}, onRemoved = {}, onSettings = {}, onNoticeShown = {},
                )
            }
        }
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        rule.onNodeWithTag("open:b").assertIsFocused()
    }
}
