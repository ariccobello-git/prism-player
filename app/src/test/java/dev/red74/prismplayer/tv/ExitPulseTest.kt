package dev.red74.prismplayer.tv

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExitPulseTest {
    @Test
    fun pulseOnlyWhileTheScreenIsAwake() {
        assertTrue(ExitPulse.shouldFire(interactive = true))
        assertFalse(ExitPulse.shouldFire(interactive = false))
    }

    @Test
    fun holdIsShort() {
        assertTrue(ExitPulse.HOLD_MS in 500L..3_000L)
    }
}
