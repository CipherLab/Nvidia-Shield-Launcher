package dev.mat.shieldlauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SlowMarqueeTest {
    // 100 px at 50 px a second: waits 2.5 s, travels for 2 s.
    private fun at(ms: Long) = SlowMarquee.offset(ms, 100f, 50f)

    @Test fun waitsThenTravelsThenStartsAgain() {
        assertEquals(0f, at(0), 0.01f)
        assertEquals(0f, at(2500), 0.01f)
        assertEquals(50f, at(3500), 0.01f)
        assertEquals(99.95f, at(4499), 0.01f)
        assertEquals(0f, at(4500), 0.01f)
        assertEquals(50f, at(4500 + 3500), 0.01f)
    }
}
