package dev.red74.prismplayer.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The smoothness readout: average, worst and late frames of a window. */
class FrameWindowTest {
    private val ms = 1_000_000L

    @Test
    fun noFramesGiveNoReadout() {
        assertNull(FrameWindow().summary())
        assertNull(FrameWindow().apply { add(0); add(-5) }.summary())
    }

    @Test
    fun steadySixtyHertzHasNoLateFrames() {
        val w = FrameWindow()
        repeat(120) { w.add(16_667_000L) }
        assertEquals("16.7 ms · max 16 ms · 0% slow", w.summary())
    }

    @Test
    fun framesOver25MsCountAsLate() {
        val w = FrameWindow()
        repeat(3) { w.add(16 * ms) }
        w.add(100 * ms)
        assertEquals("37.0 ms · max 100 ms · 25% slow", w.summary())
    }
}
