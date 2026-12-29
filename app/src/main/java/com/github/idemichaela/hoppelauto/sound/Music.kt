package com.github.idemichaela.hoppelauto.sound

import com.github.idemichaela.hoppelauto.model.World
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Berechnet je Landschaft eine ruhige Schleife, die nach ihr klingt: eigene Tonleiter, eigene Instrumente
 * und eigene Geräusche wie Vögel, Schellen oder Blubberblasen. Eigene Melodien, keine fremden Rechte.
 */
object Music {
    /**
     * Klangfarbe eines Instruments.
     * @param overtones Lautstärke der Obertöne ab dem zweiten
     * @param attack Sekunden bis zur vollen Lautstärke
     * @param ring So schnell verklingt der Ton, 0 = er klingt so lange, wie die Note dauert
     * @param vibrato Schwanken der Tonhöhe
     */
    private enum class Voice(val attack: Float, val ring: Float, val vibrato: Float, vararg val overtones: Float) {
        MUSIC_BOX(0.004f, 2.6f, 0f, 0.25f, 0f, 0.12f),
        CELESTA(0.004f, 2.2f, 0f, 0.1f, 0f, 0.22f),
        GUITAR(0.004f, 4.5f, 0f, 0.5f, 0.3f, 0.12f, 0.06f),
        HARP(0.006f, 2.2f, 0f, 0.35f, 0.1f),
        E_PIANO(0.006f, 3.2f, 0.002f, 0.3f, 0.08f, 0.18f),
        WHISTLE(0.05f, 0f, 0.005f, 0.06f),
        FLUTE(0.09f, 0f, 0.004f, 0.22f, 0.08f),
        CLARINET(0.03f, 0f, 0.003f, 0.05f, 0.4f, 0.03f, 0.18f),
        TUBA(0.03f, 6f, 0f, 0.7f, 0.5f, 0.3f, 0.15f),
        PAD(0.5f, 0f, 0.003f, 0.25f, 0.12f),
        DEEP(0.12f, 1.1f, 0.012f, 0.18f);

        /** Eine Schwingung zum Nachschlagen, das ist viel schneller als sin() für jeden Oberton. */
        val wave = FloatArray(WAVE + 1) { i ->
            val w = 2 * PI.toFloat() * i / WAVE
            var v = sin(w)
            overtones.forEachIndexed { k, loud -> v += loud * sin((k + 2) * w) }
            v / (1f + 0.5f * overtones.sum())
        }
    }

    /** Geräusche der Landschaft. */
    private enum class Effect { BIRD, JINGLE, PLOP, STOMP, CRICKET, CYMBAL, BRUSH, HORN, WIND, BUBBLE, WHALE }

    /**
     * Alle Muster sind in Achteln notiert, ein Takt hat [beats] Schläge. Ziffern sind Stufen der Tonleiter,
     * z, y, x die drei Stufen unter dem Grundton, _ hält den Ton, Punkt = Pause.
     * @param root Grundton der Melodie als MIDI-Nummer
     * @param chords Grundstufe des Akkords je Takt
     * @param bass Bass je Takt, gezählt ab der Grundstufe des Akkords
     * @param comp Begleitung je Takt, ebenso gezählt, # = ganzer Akkord
     * @param swing Um so viel Achtel kommen die Töne zwischen den Schlägen später
     * @param echo Lautstärke des Nachhalls
     * @param muffle Dämpft die Höhen, 0 = gar nicht
     */
    private class Tune(
        val beatsPerMinute: Float, val beats: Int, val scale: IntArray, val root: Int, val chords: String,
        val lead: Voice, val melody: String,
        val low: Voice, val bass: String,
        val chime: Voice, val comp: String,
        val effects: Map<Effect, String>,
        val pad: Boolean = false, val swing: Float = 0f, val echo: Float = 0f, val muffle: Float = 0f,
    )

    private fun tune(world: World) = when (world) {
        // Fröhlich gepfiffenes Wanderlied mit Gitarre, dazwischen zwitschern Vögel.
        World.MEADOW -> Tune(
            112f, 4, MAJOR, 72, "0040304053043040",
            Voice.WHISTLE, "4.424.2." + "0.2.4___" + "6.656.4." + "4_2_0___" + "5.535.7." + "4.2.4___" + "1.214.6." + "7___..4." +
                "7_5_7_9_" + "7_5_3___" + "4_2_4_7_" + "6_4_1___" + "5.535.7." + "4.2.4_2_" + "1.2.z.1." + "0___....",
            Voice.GUITAR, "0...4...", Voice.GUITAR, "..#...#.",
            mapOf(Effect.BIRD to ".".repeat(24) + "x.x....." + ".".repeat(28) + "x..."),
        )
        // Schlittenfahrt: glitzernde Celesta und Schellen im Takt.
        World.SNOW -> Tune(
            100f, 4, MAJOR, 79, "053405143040",
            Voice.CELESTA, "0_4_3_2_" + "2_5_4_2_" + "3_5_7_5_" + "6___4___" + "7_4_3_2_" + "5_4_2_0_" +
                "1_3_5_3_" + "4___..4." + "7_5_3_5_" + "4_2_0_2_" + "1_4_1_z_" + "0_______",
            Voice.HARP, "0...4...", Voice.HARP, "0.4.2.4.",
            mapOf(Effect.JINGLE to "x.oox.oo"), echo = 0.18f,
        )
        // Plumpes Stapfen: Tuba, Klarinette und platschender Matsch.
        World.MUD -> Tune(
            96f, 4, MAJOR, 65, "003033004304",
            Voice.CLARINET, "0.0.2.4." + "2.0.x..." + "3.3.5.7." + "4.2.0..." + "7.7.5.3." + "5_3_5..." +
                "4.4.2.0." + "2_0_2..." + "1.1.4.6." + "5.5.3.0." + "4.2.0.2." + "x...z...",
            Voice.TUBA, "0...x...", Voice.GUITAR, "..#...#.",
            mapOf(Effect.STOMP to "x...x...", Effect.PLOP to "......x." + "..x...xx"), swing = 0.3f,
        )
        // Wiegenlied im Dreivierteltakt mit Spieluhr, leise zirpen Grillen.
        World.NIGHT -> Tune(
            88f, 3, MAJOR, 67, "0304034052303040",
            Voice.MUSIC_BOX, "4___2_" + "5___3_" + "4_2_0_" + "1_____" + "4___2_" + "7___5_" + "6_4_1_" + "2_____" +
                "7___5_" + "6___4_" + "5_3_5_" + "4_____" + "5___7_" + "4_2_0_" + "1___z_" + "0_____",
            Voice.DEEP, "0.....", Voice.HARP, "..2.4.",
            mapOf(Effect.CRICKET to "x....." + "......" + "..x..." + "......"), pad = true, echo = 0.22f,
        )
        // Swing-Blues zum Bummeln: laufender Bass, Becken, Besen und ein freundliches Hupen.
        World.CITY -> Tune(
            120f, 4, BLUES, 65, "000033004304",
            Voice.CLARINET, "..024.54" + "..4.2.0." + "..024.54" + "6___4..." + "..357.87" + "..5.3.5." +
                "..024.54" + "2___0..." + "..468.64" + "..357.53" + "4.2.0..." + "..x.z...",
            Voice.GUITAR, "0.2.4.5.", Voice.E_PIANO, "...#..#.",
            mapOf(Effect.CYMBAL to "x.xxx.xx", Effect.BRUSH to "..x...x.", Effect.HORN to ".".repeat(28) + "x.x." + ".".repeat(60) + "x.x."),
            swing = 0.34f,
        )
        // Schwebend: Harfe perlt nach oben, Flöte darüber, sanfter Wind.
        World.CLOUDS -> Tune(
            76f, 4, LYDIAN, 72, "01540140",
            Voice.FLUTE, "4_____2_" + "5___3___" + "7_____9_" + "8___6___" + "9_____7_" + "8___5_3_" + "4___6_8_" + "7_______",
            Voice.DEEP, "0.......", Voice.HARP, "02479742",
            mapOf(Effect.WIND to "x......." + "........"), pad = true, echo = 0.3f,
        )
        // Tief unten: alles klingt gedämpft und schwankt, Blasen steigen auf, in der Ferne singt ein Wal.
        World.UNDERWATER -> Tune(
            66f, 4, DORIAN, 62, "03062300",
            Voice.MUSIC_BOX, "4___2_0_" + "5_____3_" + "4_2_4_7_" + "6_____3_" + "6___4_2_" + "5___7___" + "4___2___" + "0_______",
            Voice.DEEP, "0...4...", Voice.DEEP, "0.4.7.4.",
            mapOf(Effect.BUBBLE to "..x....." + "......xx" + "........", Effect.WHALE to ".".repeat(24) + "x......." + ".".repeat(24) + "x......."),
            pad = true, echo = 0.4f, muffle = 0.62f,
        )
    }

    /** Eine Runde der Schleife mit [Synth.RATE] Werten je Sekunde. Dauert etwas, also nicht im Haupt-Thread aufrufen. */
    fun render(world: World): ShortArray {
        val tune = tune(world)
        val eighth = 30f / tune.beatsPerMinute
        val perBar = tune.beats * 2
        val steps = tune.chords.length * perBar
        check(tune.melody.length == steps) { "$world: ${tune.melody.length} statt $steps Achtel" }
        val out = FloatArray((steps * eighth * Synth.RATE).toInt())
        fun time(step: Int) = (step + if (step % 2 == 1) tune.swing else 0f) * eighth
        fun pitch(step: Int, octave: Int = 0): Float {
            val note = tune.root + 12 * (octave + Math.floorDiv(step, 7)) + tune.scale[Math.floorMod(step, 7)]
            return 440f * 2f.pow((note - 69) / 12f)
        }

        tune.melody.forEachIndexed { i, sign ->
            if (sign == '.' || sign == '_') return@forEachIndexed
            val held = tune.melody.drop(i + 1).takeWhile { it == '_' }.length
            out.note(tune.lead, time(i), (held + 0.85f) * eighth, pitch(degree(sign)), 0.42f)
        }
        tune.chords.forEachIndexed { bar, chord ->
            val base = chord.digitToInt()
            for (i in 0 until perBar) {
                val at = time(bar * perBar + i)
                if (tune.bass[i] != '.') out.note(tune.low, at, eighth, pitch(base + degree(tune.bass[i]), -2), 0.42f)
                when (val sign = tune.comp[i]) {
                    '.' -> Unit
                    '#' -> for (k in 0..4 step 2) out.note(tune.chime, at, eighth, pitch(base + k, -1), 0.12f)
                    else -> out.note(tune.chime, at, eighth, pitch(base + degree(sign), -1), 0.17f)
                }
            }
            if (tune.pad) for (k in 0..4 step 2) out.note(Voice.PAD, bar * perBar * eighth, perBar * eighth, pitch(base + k, -1), 0.07f)
        }
        for ((effect, pattern) in tune.effects) for (i in 0 until steps) {
            val sign = pattern[i % pattern.length]
            if (sign != '.') out.effect(effect, time(i), if (sign == 'x') 1f else 0.45f, i)
        }
        if (tune.muffle > 0f) out.muffle(tune.muffle)
        if (tune.echo > 0f) out.echo((eighth * 3 * Synth.RATE).toInt(), tune.echo)

        // Alle Lieder klingen gleich laut, und keins übersteuert.
        val average = sqrt(out.sumOf { (it * it).toDouble() } / out.size).toFloat()
        val gain = min(PEAK / out.maxOf { abs(it) }, LOUDNESS / average) * Short.MAX_VALUE
        return ShortArray(out.size) { (out[it] * gain).toInt().toShort() }
    }

    private fun degree(sign: Char) = if (sign in 'x'..'z') sign - 'z' - 1 else sign.digitToInt()

    /** Fügt einen Ton hinzu. Was über das Ende hinaus klingt, kommt am Anfang wieder: So hört man die Schleife nicht. */
    private fun FloatArray.note(voice: Voice, start: Float, seconds: Float, pitch: Float, volume: Float) {
        val release = if (voice.ring > 0f) 0.09f else 0.05f + voice.attack
        val length = min((if (voice.ring > 0f) 4.5f / voice.ring else seconds + release).times(Synth.RATE).toInt(), size)
        val decay = exp(-voice.ring / Synth.RATE)
        val rise = 1f / (voice.attack * Synth.RATE)
        val fall = 1f / (release * Synth.RATE)
        val wave = voice.wave
        var step = pitch * WAVE / Synth.RATE
        val steady = step
        var phase = 0f
        var loud = volume
        var at = (start * Synth.RATE).toInt() % size
        for (i in 0 until length) {
            // Das Schwanken setzt sanft ein und braucht nicht für jeden Wert ein sin().
            if (voice.vibrato > 0f && i % 64 == 0) {
                val t = i / Synth.RATE.toFloat()
                step = steady * (1f + voice.vibrato * min(1f, t * 3f) * sin(2 * PI.toFloat() * VIBRATO * t))
            }
            val k = phase.toInt()
            val envelope = min(1f, min(i * rise, (length - i) * fall))
            this[at] += envelope * loud * (wave[k] + (wave[k + 1] - wave[k]) * (phase - k))
            loud *= decay
            phase += step
            if (phase >= WAVE) phase -= WAVE
            if (++at == size) at = 0
        }
    }

    /** Fügt ein kurzes Geräusch hinzu, [n] macht jedes etwas anders. */
    private fun FloatArray.effect(effect: Effect, start: Float, volume: Float, n: Int) {
        val random = Random(n + 100 * effect.ordinal)
        val vary = random.nextFloat()
        when (effect) {
            // Zwei bis drei kurze Pfiffe, jeder fällt schnell ab
            Effect.BIRD -> for (k in 0..1 + n % 2) sweep(start + k * 0.13f, 0.1f, 3300f + 500f * vary, 2300f + 500f * vary, 0.07f * volume)
            Effect.JINGLE -> hiss(random, start, 0.16f, 0.13f * volume, 22f, bright = true)
            Effect.PLOP -> sweep(start, 0.11f, 190f + 60f * vary, 620f + 160f * vary, 0.2f * volume)
            Effect.STOMP -> sweep(start, 0.16f, 150f, 65f, 0.38f * volume)
            Effect.CRICKET -> for (k in 0..5) sweep(start + k * 0.055f, 0.035f, 3900f, 4000f, 0.03f * volume)
            Effect.CYMBAL -> hiss(random, start, 0.12f, 0.06f * volume, 30f, bright = true)
            Effect.BRUSH -> hiss(random, start, 0.18f, 0.14f * volume, 20f, bright = false)
            Effect.HORN -> for (pitch in floatArrayOf(349f, 440f)) note(Voice.CLARINET, start, 0.14f, pitch, 0.13f * volume)
            Effect.WIND -> wind(random, start, 5f, 0.16f * volume)
            Effect.BUBBLE -> for (k in 0..2 + n % 2) sweep(start + k * 0.12f + 0.05f * vary, 0.09f, 420f + 130f * k, 900f + 220f * k, 0.2f * volume)
            Effect.WHALE -> {
                sweep(start, 1.5f, 210f, 330f, 0.13f * volume)
                sweep(start + 1.4f, 1.8f, 330f, 170f, 0.13f * volume)
            }
        }
    }

    /** Ton, der von [from] nach [to] gleitet und weich an- und abschwillt. */
    private fun FloatArray.sweep(start: Float, seconds: Float, from: Float, to: Float, volume: Float) {
        var phase = 0f
        add(start, seconds) { t ->
            phase += (from + (to - from) * t) / Synth.RATE
            volume * sin(PI.toFloat() * t) * sin(2 * PI.toFloat() * (phase % 1f))
        }
    }

    /** Kurzes Zischen, [bright] nur aus hohen Tönen. */
    private fun FloatArray.hiss(random: Random, start: Float, seconds: Float, volume: Float, ring: Float, bright: Boolean) {
        var before = 0f
        add(start, seconds) { t ->
            val now = random.nextFloat() * 2 - 1
            val v = if (bright) (now - before) / 2 else (now + before) / 2
            before = now
            volume * min(1f, t * 20f) * (1 - t) * exp(-ring * t * seconds) * v
        }
    }

    /** Rauschen, das langsam heller und wieder dunkler wird. */
    private fun FloatArray.wind(random: Random, start: Float, seconds: Float, volume: Float) {
        var smooth = 0f
        add(start, seconds) { t ->
            val swell = sin(PI.toFloat() * t)
            smooth += (random.nextFloat() * 2 - 1 - smooth) * (0.03f + 0.07f * swell)
            volume * swell * smooth * 2f
        }
    }

    /** Rechnet [wave] für 0..1 der Dauer dazu, am Ende der Schleife geht es vorn weiter. */
    private inline fun FloatArray.add(start: Float, seconds: Float, wave: (Float) -> Float) {
        val length = min((seconds * Synth.RATE).toInt(), size)
        val from = (start * Synth.RATE).toInt()
        for (i in 0 until length) this[(from + i) % size] += wave(i / length.toFloat())
    }

    /** Dämpft die Höhen. Der erste Durchgang bringt den Filter nur in Schwung, damit Ende und Anfang zusammenpassen. */
    private fun FloatArray.muffle(amount: Float) {
        var v = 0f
        for (i in size - Synth.RATE / 10 until size) v += (this[i] - v) * (1 - amount)
        for (i in indices) {
            v += (this[i] - v) * (1 - amount)
            this[i] = v
        }
    }

    /** Leiser werdender Nachhall mit Abstand [delay], ebenfalls rund um die Schleife. */
    private fun FloatArray.echo(delay: Int, volume: Float) {
        val dry = copyOf()
        for (i in indices) {
            this[i] += volume * dry[Math.floorMod(i - delay, size)] + volume * volume * dry[Math.floorMod(i - 2 * delay, size)]
        }
    }

    private val MAJOR = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    private val LYDIAN = intArrayOf(0, 2, 4, 6, 7, 9, 11)
    private val DORIAN = intArrayOf(0, 2, 3, 5, 7, 9, 10)

    /** Dur mit kleiner Septime, das klingt nach Blues. */
    private val BLUES = intArrayOf(0, 2, 4, 5, 7, 9, 10)
    private const val WAVE = 2048
    private const val VIBRATO = 5f
    private const val PEAK = 0.7f
    private const val LOUDNESS = 0.125f
}
