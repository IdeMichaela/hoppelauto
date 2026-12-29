package com.github.idemichaela.hoppelauto.sound

import com.github.idemichaela.hoppelauto.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt

class MusicTest {
    private val names = mapOf(
        World.MEADOW to "Wiese", World.SNOW to "Eis", World.MUD to "Matsch", World.NIGHT to "Nacht",
        World.CITY to "Stadt", World.CLOUDS to "Wolkenstadt", World.UNDERWATER to "Unterwasser",
    )

    @Test
    fun `every world has a sample to listen to`() {
        val folder = File("../musik")
        for (world in World.entries) {
            val file = File(folder, "${names.getValue(world)}.wav")
            if (System.getProperty("writeMusic") != null) file.writeBytes(Synth.wav(Music.render(world)))
            assertTrue("$file fehlt", file.length() > 100_000)
        }
    }

    @Test
    fun `every world has its own loop without a click at the seam`() {
        val tunes = World.entries.map { it to Music.render(it) }
        for ((world, s) in tunes) {
            val seconds = s.size / Synth.RATE.toFloat()
            assertTrue("$world: $seconds s", seconds in 15f..35f)
            assertTrue("$world übersteuert", s.maxOf { abs(it.toInt()) } < 25_000)
            val loudness = sqrt(s.sumOf { it.toDouble() * it } / s.size)
            assertTrue("$world: Lautstärke $loudness", loudness in 3300.0..4300.0)
            val largest = (1 until s.size).maxOf { abs(s[it] - s[it - 1]) }
            assertTrue("$world knackt", abs(s.first() - s.last()) <= largest)
        }
        assertEquals(World.entries.size, tunes.map { it.second.contentHashCode() }.toSet().size)
    }
}
