package dev.red74.prismplayer.player

import android.content.Context
import android.content.SharedPreferences
import android.view.Choreographer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Frame times of one window of a few seconds: average, worst, and how many frames took longer than 25 ms (a missed beat at 60 Hz). */
class FrameWindow {
    private var count = 0
    private var totalNs = 0L
    private var worstNs = 0L
    private var slow = 0

    fun add(deltaNs: Long) {
        if (deltaNs <= 0) return
        count++
        totalNs += deltaNs
        if (deltaNs > worstNs) worstNs = deltaNs
        if (deltaNs > SLOW_NS) slow++
    }

    /** "avg ms · worst ms · slow %", or null when no frame has been seen. */
    fun summary(): String? {
        if (count == 0) return null
        val avg = totalNs / count / 1_000_000.0
        val worst = worstNs / 1_000_000L
        val slowPct = slow * 100 / count
        return String.format(java.util.Locale.ROOT, "%.1f ms · max %d ms · %d%% slow", avg, worst, slowPct)
    }

    companion object {
        const val SLOW_NS = 25_000_000L
    }
}

/**
 * An optional on-screen readout of how smoothly the app draws on the real device. Off by default: while it is off nothing is
 * registered with the Choreographer, so it costs nothing; while on it adds one light callback per frame.
 */
object FrameMeter {
    private const val WINDOW_MS = 2_000L
    private var prefs: SharedPreferences? = null
    private var window = FrameWindow()
    private var last = 0L
    private var windowStart = 0L
    private var running = false

    var enabled by mutableStateOf(false)
        private set

    var text by mutableStateOf<String?>(null)
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val store = context.applicationContext.getSharedPreferences("playback_prefs", Context.MODE_PRIVATE)
        prefs = store
        enabled = store.getBoolean("frame_meter", false)
    }

    fun set(value: Boolean) {
        enabled = value
        prefs?.edit()?.putBoolean("frame_meter", value)?.apply()
        if (value) start() else { stop(); text = null }
    }

    private val callback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            if (last != 0L) window.add(frameTimeNanos - last)
            last = frameTimeNanos
            if (windowStart == 0L) windowStart = frameTimeNanos
            if ((frameTimeNanos - windowStart) / 1_000_000L >= WINDOW_MS) {
                window.summary()?.let { text = it }
                window = FrameWindow()
                windowStart = frameTimeNanos
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    /** Called while the app is in front: measures only if the viewer switched the readout on. */
    fun start() {
        if (!enabled || running) return
        running = true
        last = 0L
        windowStart = 0L
        window = FrameWindow()
        Choreographer.getInstance().postFrameCallback(callback)
    }

    fun stop() {
        running = false
        Choreographer.getInstance().removeFrameCallback(callback)
    }
}
