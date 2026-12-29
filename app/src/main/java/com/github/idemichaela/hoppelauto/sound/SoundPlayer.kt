package com.github.idemichaela.hoppelauto.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import com.github.idemichaela.hoppelauto.model.World
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import kotlin.math.abs

/** Spielt Geräusche und Musik ab. [enabled] und [musicEnabled] werden jedes Mal gefragt, die Schalter wirken also sofort. */
class SoundPlayer(context: Context, private val enabled: () -> Boolean, private val musicEnabled: () -> Boolean) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val ready = ConcurrentHashMap<Sound, Int>()
    private var engineStream = 0
    private var engineRate = 0f

    /** Was gerade geladen wird. Zugleich das Schloss, damit [release] nicht mitten ins Laden platzt. */
    private val loading = HashMap<Int, Pair<Sound, File>>()
    private var released = false

    init {
        // Meldet sich erst, wenn der Haupt-Thread wieder frei ist; der Lade-Thread trägt vorher ein.
        pool.setOnLoadCompleteListener { _, id, status ->
            synchronized(loading) {
                val (sound, file) = loading.remove(id) ?: return@setOnLoadCompleteListener
                if (status == 0) ready[sound] = id
                file.delete()
            }
        }
        val folder = context.cacheDir
        thread(name = "sounds") {
            for (sound in Sound.entries) {
                val file = File(folder, "${sound.name}.wav")
                try {
                    file.writeBytes(Synth.wav(Synth.render(sound)))
                } catch (_: IOException) {
                    continue // Speicher voll: lieber ohne diesen Ton als abstürzen.
                }
                synchronized(loading) {
                    if (released) {
                        file.delete()
                        return@thread
                    }
                    loading[pool.load(file.path, 1)] = sound to file
                }
            }
        }
    }

    /** Spielt ein Geräusch. Solange es noch berechnet wird, bleibt es still. */
    fun play(sound: Sound, volume: Float = 0.7f) {
        val id = ready[sound] ?: return
        if (enabled()) pool.play(id, volume, volume, 1, 0, 1f)
    }

    /** Motorgeräusch mit Drehzahl 0..1, wird in jedem Bild aufgerufen. */
    fun engine(revs: Float) {
        val rate = 0.75f + 0.75f * revs.coerceIn(0f, 1f)
        if (engineStream == 0) {
            val id = ready[Sound.ENGINE] ?: return
            if (!enabled()) return
            engineStream = pool.play(id, ENGINE_VOLUME, ENGINE_VOLUME, 2, -1, rate)
            engineRate = rate
        } else if (abs(rate - engineRate) > 0.02f) {
            pool.setRate(engineStream, rate)
            engineRate = rate
        }
    }

    fun engineOff() {
        if (engineStream != 0) pool.stop(engineStream)
        engineStream = 0
    }

    private val main = Handler(Looper.getMainLooper())

    /** Laufende Musik. */
    private var track: AudioTrack? = null

    /** Landschaft, deren Musik läuft oder gerade berechnet wird. */
    private var tune: World? = null

    /** Zuletzt berechnete Musik, damit „Nochmal“ nicht neu rechnet. */
    private var rendered: Pair<World, ShortArray>? = null

    /** Leise Hintergrundmusik der Landschaft. Der Aufruf kommt in jedem Bild. */
    fun music(world: World) {
        if (!musicEnabled()) return musicOff()
        if (tune == world) return
        musicOff()
        tune = world
        rendered?.let { (of, samples) -> if (of == world) return start(samples) }
        thread(name = "music") {
            val samples = Music.render(world)
            main.post {
                rendered = world to samples
                // Inzwischen beendet oder schon von einem anderen Aufruf gestartet?
                if (tune == world && track == null) start(samples)
            }
        }
    }

    fun musicOff() {
        tune = null
        track?.release()
        track = null
    }

    private fun start(samples: ShortArray) {
        val format = AudioFormat.Builder().setSampleRate(Synth.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
        val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
        val next = try {
            AudioTrack.Builder().setAudioAttributes(attributes).setAudioFormat(format)
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(samples.size * 2).build()
        } catch (_: UnsupportedOperationException) {
            return // Kein Platz im Audiosystem: lieber ohne Musik als abstürzen.
        }
        if (next.write(samples, 0, samples.size) != samples.size) return next.release()
        next.setLoopPoints(0, samples.size, -1)
        next.setVolume(MUSIC_VOLUME)
        next.play()
        track = next
    }

    /** Gibt alles frei. Danach ist der Spieler nicht mehr zu gebrauchen. */
    fun release() {
        musicOff()
        synchronized(loading) {
            released = true
            pool.release()
            loading.values.forEach { (_, file) -> file.delete() }
            loading.clear()
        }
    }

    private companion object {
        const val ENGINE_VOLUME = 0.22f
        const val MUSIC_VOLUME = 0.3f
    }
}
