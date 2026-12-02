package dev.red74.prismplayer.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import dev.red74.prismplayer.data.PlaylistStatus
import dev.red74.prismplayer.data.SavedPlaylist
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The main pages drawn for real and saved with the test reports, in the pages folder, to review the look without a TV. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp")
class PagesShotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shoot(name: String, content: @Composable () -> Unit) {
        rule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalFocusMemory provides FocusMemory()) { content() }
        }
        rule.mainClock.advanceTimeBy(1_500)
        rule.waitForIdle()
        var bitmap: android.graphics.Bitmap? = null
        rule.runOnUiThread {
            val view = rule.activity.window.decorView
            bitmap = android.graphics.Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), android.graphics.Bitmap.Config.ARGB_8888)
                .also { view.draw(android.graphics.Canvas(it)) }
        }
        val out = File("build/test-results/testDebugUnitTest/pages/$name.png")
        out.parentFile?.mkdirs()
        out.outputStream().use { bitmap!!.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(out.length() > 1000)
    }

    private fun list(id: String, name: String, count: Int, status: PlaylistStatus = PlaylistStatus.OK) =
        SavedPlaylist(id = id, name = name, url = "http://x/$id", addedAtEpochMs = 0L, status = status, channelCount = count)

    @Test
    fun home() = shoot("home") {
        HomeScreen(
            playlists = listOf(list("a", "Lista di casa", 48_210), list("b", "Sport e cinema", 12_904), list("c", "Lista vecchia", 0, PlaylistStatus.FAILED)),
            verifying = emptySet(), removedCount = 3, notice = null,
            onOpen = {}, onVerify = {}, onVerifyLists = {}, onDelete = {}, onAddUrl = {}, onPair = {},
            onShortcuts = {}, onRemoved = {}, onSettings = {}, onNoticeShown = {},
        )
    }

    @Test
    fun settings() = shoot("settings") {
        SettingsScreen(onBack = {}, onAppearance = {}, onCheckUpdates = {}, onUpdates = {}, onPin = {})
    }

    @Test
    fun homeRoma() {
        val roma = Appearance.palettes.indexOfFirst { it.arches }
        Appearance.setPalette(roma)
        try {
            shoot("home-roma") {
                HomeScreen(
                    playlists = listOf(list("a", "Lista di casa", 48_210), list("b", "Sport e cinema", 12_904)),
                    verifying = emptySet(), removedCount = 0, notice = null,
                    onOpen = {}, onVerify = {}, onVerifyLists = {}, onDelete = {}, onAddUrl = {}, onPair = {},
                    onShortcuts = {}, onRemoved = {}, onSettings = {}, onNoticeShown = {},
                )
            }
        } finally {
            Appearance.setPalette(0)
        }
    }
}
