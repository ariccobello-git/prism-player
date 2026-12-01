package dev.red74.prismplayer.tv

import android.content.Context
import android.os.PowerManager

/**
 * Leaving the app must leave the stick in its normal state. While Prism is open it keeps the screen on, so the
 * system's inactivity timer (screensaver, standby) is not restarted by the viewer: when the app closes after a long
 * film or an automatic exit, that timer can already be past its limit and the stick switches off at once.
 * A screen hold of [HOLD_MS] released with ON_AFTER_RELEASE makes the system count a fresh moment of use.
 * It never runs when the screen is already off (TV standby), so it can never wake a sleeping stick.
 */
object ExitPulse {
    const val HOLD_MS = 1_000L

    /** Only an awake, interactive screen gets the pulse. */
    fun shouldFire(interactive: Boolean): Boolean = interactive

    @Suppress("DEPRECATION")
    fun fire(context: Context) {
        runCatching {
            val power = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            if (!shouldFire(power.isInteractive)) return
            val hold = power.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ON_AFTER_RELEASE,
                "prism:exit-pulse",
            )
            hold.acquire(HOLD_MS)
        }
    }
}
