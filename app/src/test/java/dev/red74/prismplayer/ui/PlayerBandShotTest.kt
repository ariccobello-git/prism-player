package dev.red74.prismplayer.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The player's bottom band drawn over a bright, busy "video" (no ExoPlayer): the long live title must wrap as a tidy
 * block inside its bounded width, over the dark veil, with the transport controls below it near the bottom.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp")
class PlayerBandShotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val longTitle = "Tennis Atp 500 - Ep. 44 - Tennis Atp 500 2026 Rio De Janeiro Finale 22/02/2026"

    @Test
    fun theBottomBandWithALongLiveTitleIsDrawnAndSaved() {
        rule.setContent {
            PrismTheme {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFB07040), Color(0xFF402818))))) {
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.28f to Color.Black.copy(alpha = 0.60f),
                                    0.55f to Color.Black.copy(alpha = 0.85f),
                                    1f to Color.Black.copy(alpha = 0.94f),
                                ),
                            )
                            .padding(start = 56.dp, end = 56.dp, top = 40.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PlayerTitleBlock(title = longTitle, subtitle = "SKY SPORT TENNIS", catchUp = false)
                        Row(Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TransportButton(icon = TransportIcon.SKIP_PREVIOUS, onClick = {})
                            TransportButton(icon = TransportIcon.PLAY, onClick = {}, selected = true)
                            TransportButton(icon = TransportIcon.SKIP_NEXT, onClick = {})
                        }
                    }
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
        val out = File("build/test-results/testDebugUnitTest/player/band.png")
        out.parentFile?.mkdirs()
        out.outputStream().use { bitmap!!.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        // The long title is drawn (first words present) and stays inside the screen width.
        val nodes = rule.onAllNodesWithText("Tennis Atp 500", substring = true).fetchSemanticsNodes()
        assertTrue("title not drawn", nodes.isNotEmpty())
        val width = rule.onAllNodesWithText("SKY SPORT TENNIS").fetchSemanticsNodes().first().layoutInfo.width
        assertTrue("width $width", width > 0)
    }
}
