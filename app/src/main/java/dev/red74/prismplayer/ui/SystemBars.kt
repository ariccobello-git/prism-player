package dev.red74.prismplayer.ui

import android.view.Window
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Prism never shows Android's status bar (clock, notification and wifi icons) or navigation bar, on any screen.
 * Sticky immersive mode: the bars stay hidden and only a deliberate swipe shows them for a moment.
 * Android restores them when the window loses focus (dialogs, pairing, other apps), so this is applied again
 * whenever a window of the app gains focus or the app resumes.
 */
object SystemBars {
    fun hide(window: Window) {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
