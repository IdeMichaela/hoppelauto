package com.github.idemichaela.hoppelauto.sound

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/** Alle Geräusche der App. */
enum class Sound { TAP, COIN, RIGHT, WRONG, FUEL, JUMP, LAND, CRASH, FALL, BUY, NOPE, GAME_OVER, ENGINE }

/** Berechnet alle Geräusche selbst: keine Tondateien, keine fremden Lizenzen. Ohne Android-Abhängigkeiten. */
object Synth {
    /** Werte je Sekunde. */
    const val RATE = 22_050

    /** Berechnet ein Geräusch als 16-Bit-Werte. */
    fun render(sound: Sound): ShortArray = when (sound) {
        Sound.TAP -> notes(0.05f, 660f)
        Sound.COIN -> notes(0.07f, 988f, 1319f, tail = 0.22f)
        // Bonus-Aufgabe: heller Dreiklang „pling“ und tiefes „dö-döm“, beide klar anders als Münzen.
        Sound.RIGHT -> notes(0.06f, 1047f, 1568f, 2093f, tail = 0.4f)
        Sound.WRONG -> notes(0.15f, 262f, 185f, tail = 0.3f)
        Sound.FUEL -> notes(0.09f, 392f, 523f, 659f, 784f, tail = 0.2f)
        Sound.JUMP -> sweep(0.28f, 240f, 720f)
        Sound.LAND -> noise(0.14f, 90f, 0.25f)
        Sound.CRASH -> noise(0.4f, 120f, 0.7f)
        Sound.FALL -> sweep(0.7f, 900f, 180f)
        Sound.BUY -> notes(0.09f, 523f, 659f, 784f, 1047f, tail = 0.35f)
        Sound.NOPE -> notes(0.12f, 220f, 175f, tail = 0.1f)
        Sound.GAME_OVER -> notes(0.2f, 523f, 440f, 349f, 262f, tail = 0.4f)
        Sound.ENGINE -> engine()
    }

    /** Glockige Töne nacheinander, der letzte klingt aus. */
    private fun notes(length: Float, vararg pitches: Float, tail: Float = 0f): ShortArray {
        val total = length * pitches.size + tail
        return samples(total) { t ->
            val i = min((t / length).toInt(), pitches.size - 1)
            val local = t - i * length
            val decay = if (i == pitches.lastIndex) exp(-local * 9f) else exp(-local * 5f)
            val w = turn(pitches[i] * local)
            0.55f * decay * attack(local) * (sin(w) + 0.35f * sin(2 * w) + 0.12f * sin(3 * w))
        }
    }

    /** Ton, der von [from] nach [to] gleitet. */
    private fun sweep(length: Float, from: Float, to: Float) = samples(length) { t ->
        val phase = from * t + (to - from) * t * t / (2 * length)
        0.5f * attack(t) * (1 - t / length) * (sin(turn(phase)) + 0.3f * sin(turn(2 * phase)))
    }

    /** Dumpfer Schlag mit Rauschen. */
    private fun noise(length: Float, pitch: Float, noise: Float): ShortArray {
        val random = Random(7)
        var smooth = 0f
        return samples(length) { t ->
            smooth += (random.nextFloat() * 2 - 1 - smooth) * 0.35f
            exp(-t * 4f / length) * attack(t) * (0.6f * sin(turn(pitch * t * (1 - 0.3f * t / length))) + noise * smooth)
        }
    }

    /** Weiches Tuckern. Nur ganze Schwingungen, damit die Schleife nicht knackt. */
    private fun engine() = samples(0.5f) { t ->
        val puls = 0.65f + 0.35f * sin(turn(18f * t))
        val w = turn(90f * t)
        0.5f * tanh(puls * (sin(w) + 0.6f * sin(2 * w) + 0.35f * sin(3 * w) + 0.2f * sin(5 * w)))
    }

    private fun turn(cycles: Float) = 2 * PI.toFloat() * cycles

    private fun attack(t: Float) = min(1f, t / 0.004f)

    private inline fun samples(seconds: Float, wave: (Float) -> Float): ShortArray {
        val n = (seconds * RATE).toInt()
        return ShortArray(n) { (wave(it / RATE.toFloat()).coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort() }
    }

    /** Verpackt die Töne als WAV-Datei (16 Bit, mono). */
    fun wav(samples: ShortArray): ByteArray {
        val size = samples.size * 2
        val b = ByteBuffer.allocate(44 + size).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + size).put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
        b.putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16)
        b.put("data".toByteArray()).putInt(size)
        samples.forEach(b::putShort)
        return b.array()
    }
}
