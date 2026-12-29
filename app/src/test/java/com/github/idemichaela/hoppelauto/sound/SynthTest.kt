package com.github.idemichaela.hoppelauto.sound

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SynthTest {
    @Test
    fun `every sound is short, audible and fades out`() {
        for (sound in Sound.entries) {
            val s = Synth.render(sound)
            assertTrue("$sound zu lang", s.size < 1.5f * Synth.RATE)
            assertTrue("$sound zu leise", s.maxOf { abs(it.toInt()) } > 6_000)
            if (sound != Sound.ENGINE) assertTrue("$sound knackt am Ende", abs(s.last().toInt()) < 8_000)
        }
    }

    @Test
    fun `engine loop has no jump at the seam`() {
        val s = Synth.render(Sound.ENGINE)
        val largest = (1 until s.size).maxOf { abs(s[it] - s[it - 1]) }
        assertTrue(abs(s.first() - s.last()) <= largest)
    }

    @Test
    fun `wav header matches the data`() {
        val wav = Synth.wav(ShortArray(100))
        assertEquals(244, wav.size)
        assertEquals("RIFF", String(wav, 0, 4))
        assertEquals("data", String(wav, 36, 4))
        assertEquals(200, wav[40].toInt() and 0xFF)
    }
}
