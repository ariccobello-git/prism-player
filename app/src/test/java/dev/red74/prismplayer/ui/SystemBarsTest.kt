package dev.red74.prismplayer.ui

import androidx.activity.ComponentActivity
import androidx.core.view.WindowInsetsControllerCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Android's status bar must stay hidden: sticky immersive mode applied at start, on resume and on every focus gain. */
@RunWith(RobolectricTestRunner::class)
class SystemBarsTest {
    private fun src(path: String): String =
        listOf(File(path), File("app/$path")).first { it.exists() }.readText()

    @Test
    fun hideSetsTransientBehaviourWithoutCrashing() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        SystemBars.hide(activity.window)
        val c = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
        assertEquals(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE, c.systemBarsBehavior)
    }

    @Test
    fun mainActivityReappliesOnStartResumeAndFocus() {
        val main = src("src/main/java/dev/red74/prismplayer/MainActivity.kt")
        assertTrue(main.contains("override fun onWindowFocusChanged"))
        assertTrue(Regex("onResume\\(\\)[\\s\\S]*?SystemBars\\.hide").containsMatchIn(main))
        assertTrue(Regex("onWindowFocusChanged[\\s\\S]*?hasFocus\\) dev\\.red74\\.prismplayer\\.ui\\.SystemBars\\.hide").containsMatchIn(main))
    }
}
