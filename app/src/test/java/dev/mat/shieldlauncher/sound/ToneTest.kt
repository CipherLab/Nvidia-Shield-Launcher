package dev.mat.shieldlauncher.sound

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ToneTest {
    @Test fun wavHasAHeaderAndOneSamplePerFrame() {
        val samples = Tone.synth(listOf(Tone.Note(1000.0, 10)), rate = 8000)
        assertEquals(80, samples.size)
        val wav = Tone.wav(samples, rate = 8000)
        assertEquals(44 + 80 * 2, wav.size)
        assertEquals("RIFF", String(wav, 0, 4))
        assertEquals("WAVE", String(wav, 8, 4))
    }

    @Test fun fadesOutToSilence() {
        val samples = Tone.synth(listOf(Tone.Note(1000.0, 20)), rate = 8000)
        assertTrue(samples.take(40).maxOf { kotlin.math.abs(it.toInt()) } > 1000)
        assertTrue(kotlin.math.abs(samples.last().toInt()) < 200)
    }
}
