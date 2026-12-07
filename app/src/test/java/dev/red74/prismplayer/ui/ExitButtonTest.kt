package dev.red74.prismplayer.ui

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The exit (closing) screen shows an "Esci" button, like "Salta" on the opening: pressing it ends the app at once,
 * without watching the whole closing animation.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp")
class ExitButtonTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun theExitButtonEndsTheAppWithoutTheFullAnimation() {
        var confirmed = false
        rule.setContent {
            PrismTheme {
                ExitScreen(onConfirm = { confirmed = true }, onDismiss = {})
            }
        }
        // Keep the closing animation frozen so only the button can end it.
        rule.mainClock.autoAdvance = false
        rule.waitForIdle()

        // Confirm closing so the animation (and its "Esci" button) is shown.
        rule.onNode(hasText("Yes")).performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("exitNow").assertExists("the exit screen has no Esci button")
        rule.onNodeWithTag("exitNow").performClick()
        rule.waitForIdle()

        assertTrue("the Esci button did not end the app", confirmed)
    }
}
