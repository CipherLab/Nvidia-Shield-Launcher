package dev.mat.shieldlauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SlowClockTest {
    @Test fun waveGoesUpAndBackSmoothly() {
        assertEquals(0f, SlowClock.wave(0, 1000), 0.001f)
        assertEquals(0.5f, SlowClock.wave(500, 1000), 0.001f)
        assertEquals(1f, SlowClock.wave(1000, 1000), 0.001f)
        assertEquals(0f, SlowClock.wave(2000, 1000), 0.001f)
        assertEquals(1f, SlowClock.wave(1_000_001_000, 1000), 0.001f)
    }
}
