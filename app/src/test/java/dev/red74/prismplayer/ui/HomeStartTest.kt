package dev.red74.prismplayer.ui

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import dev.red74.prismplayer.Notice
import dev.red74.prismplayer.data.PlaylistStatus
import dev.red74.prismplayer.data.SavedPlaylist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Where the cursor starts on Home, how long notices stay, and when the full opening plays. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp")
class HomeStartTest {
    @get:Rule
    val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun show(playlists: List<SavedPlaylist>) {
        rule.setContent {
            // A fresh cursor memory: the default one is shared by every test in the process.
            androidx.compose.runtime.CompositionLocalProvider(LocalFocusMemory provides FocusMemory()) {
                HomeScreen(
                    playlists = playlists, verifying = emptySet(), removedCount = 0, notice = null,
                    onOpen = {}, onVerify = {}, onVerifyLists = {}, onDelete = {}, onAddUrl = {}, onPair = {},
                    onShortcuts = {}, onRemoved = {}, onSettings = {}, onNoticeShown = {},
                )
            }
        }
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
    }

    private fun list(id: String) =
        SavedPlaylist(id = id, name = "Lista $id", url = "http://x/$id", addedAtEpochMs = 0L, status = PlaylistStatus.OK, channelCount = 5)

    @Test
    fun withPlaylistsTheCursorStartsOnTheFirstOne() {
        show(listOf(list("a"), list("b")))
        rule.onNodeWithTag("open:a").assertIsFocused()
    }

    @Test
    fun backFromThePlaylistsGoesToTheMenu() {
        show(listOf(list("a")))
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.mainClock.advanceTimeBy(300)
        rule.waitForIdle()
        rule.onNodeWithTag("add_url").assertIsFocused()
    }

    @Test
    fun withNoPlaylistTheCursorStartsOnAdd() {
        show(emptyList())
        rule.onNodeWithTag("add_url").assertIsFocused()
    }

    @Test
    fun onlyFailuresAreErrors() {
        val errors = Notice.entries.filter { it.isError }.toSet()
        assertEquals(setOf(Notice.SAVE_FAILED, Notice.DUPLICATE, Notice.VERIFY_FAILED, Notice.VERIFY_SOME_FAILED), errors)
    }

    @Test
    fun theFullOpeningPlaysOncePerBuild() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("prism_rituals", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        assertTrue(Rituals.takeFullIntro(context))
        assertFalse(Rituals.takeFullIntro(context))
    }

    @Test
    fun animationsOffSkipsTheOpening() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("prism_rituals", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        android.provider.Settings.Global.putFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        try {
            assertTrue(Rituals.animationsOff(context))
            assertFalse(Rituals.takeFullIntro(context))
        } finally {
            android.provider.Settings.Global.putFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }
    }
}
