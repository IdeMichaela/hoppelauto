package com.github.idemichaela.hoppelauto.ui

import android.graphics.Canvas
import android.graphics.RectF
import com.github.idemichaela.hoppelauto.R
import com.github.idemichaela.hoppelauto.model.Extra
import com.github.idemichaela.hoppelauto.render.CarPainter
import com.github.idemichaela.hoppelauto.render.Controls
import com.github.idemichaela.hoppelauto.render.GOLD
import com.github.idemichaela.hoppelauto.render.Pen
import com.github.idemichaela.hoppelauto.render.Scenery
import com.github.idemichaela.hoppelauto.sound.Sound
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * Auswahl beim ersten Start: „Ohne Ende“ oder „Mit Ende“. Zwei kleine Filme zeigen ohne Worte,
 * was nach einem Unfall passiert. Später lässt sich das auf der Elternseite ändern.
 */
class ModeScreen(game: GameView) : Screen(game) {
    private val endless = RectF()
    private val ending = RectF()
    private var pressed: RectF? = null
    private val car = store.car.copy(extra = Extra.NONE)

    private fun layout() {
        val w = min(game.right - game.left - 60f, 1160f)
        val l = (game.left + game.right - w) / 2
        val gap = 28f
        // In hohen Fenstern in der Mitte, Überschrift und Hinweis rücken mit.
        val room = game.bottom - 84f - (game.top + 124f)
        val h = min(room, 500f)
        val t = game.top + 124f + (room - h) / 2
        val b = t + h
        endless.set(l, t, l + (w - gap) / 2, b)
        ending.set(l + (w + gap) / 2, t, l + w, b)
    }

    override fun draw(c: Canvas) {
        layout()
        val w = game.vw
        val h = game.vh
        Scenery.backdrop(c, w, h, 0f, time)
        Scenery.ground(c, -20f, w + 20f, h + 20f) { x -> h * 0.72f + 22f * sin(x / 170f) }
        Pen.text(c, game.str(R.string.mode_title), w / 2, endless.top - 62f, 60f, maxWidth = game.right - game.left - 260f)
        tile(c, endless, R.string.mode_endless, R.string.mode_endless_hint)
        tile(c, ending, R.string.mode_ending, R.string.mode_ending_hint)
        Pen.text(c, game.str(R.string.mode_later), w / 2, endless.bottom + 48f, 28f, maxWidth = game.right - game.left - 60f)
    }

    private fun tile(c: Canvas, r: RectF, name: Int, hint: Int) {
        Controls.tile(c, r, pressed === r) { crashScene(c, it, goesOn = r === endless) }
        Pen.text(c, game.str(name), r.centerX(), r.top + 48f, 52f, maxWidth = r.width() - 50f)
        Pen.text(c, game.str(hint), r.centerX(), r.bottom - 40f, 30f, maxWidth = r.width() - 50f)
    }

    /** Anfahren, Überschlag am Hügel, auf dem Dach liegen; dann weiterfahren oder „Fahrt vorbei“. */
    private fun crashScene(c: Canvas, r: RectF, goesOn: Boolean) {
        val w = r.width()
        val h = r.height()
        Scenery.backdrop(c, w, h, 0f, time)
        val hill = w * 0.3f
        val top = { x: Float -> h * 0.74f - 46f * exp(-(x - hill) * (x - hill) / 2600f) }
        Scenery.ground(c, -20f, w + 20f, h + 30f, top)

        val t = time % LOOP
        val crash = w * 0.62f
        val fly = ((t - TAKE_OFF) / (CRASH - TAKE_OFF)).coerceIn(0f, 1f)
        val hop = if (goesOn) ((t - HOP) / 0.6f).coerceIn(0f, 1f) else 0f
        val away = if (goesOn) (t - HOP - 0.7f).coerceAtLeast(0f) else 0f
        val x = if (t < TAKE_OFF) -120f + (hill + 120f) * t / TAKE_OFF else hill + (crash - hill) * fly + 380f * away * away
        val lying = t - CRASH
        val wobble = if (lying > 0f && hop == 0f) 9f * sin(lying * 9f) * exp(-lying * 2.2f) else 0f
        val turn = -180f * fly - 180f * hop + wobble
        val up = (1f - cos(turn * PI.toFloat() / 180f)) / 2f
        c.save()
        c.translate(x, top(x) + 3f - 110f * 4 * fly * (1 - fly) - 70f * 4 * hop * (1 - hop))
        c.scale(0.68f, 0.68f)
        c.translate(0f, -(CarPainter.roofHeight(car) - 120f) * up)
        c.rotate(turn, 0f, -60f)
        CarPainter.draw(c, car, x * 1.4f)
        c.restore()

        if (lying in 0f..0.7f) for (i in 0..5) {
            val a = PI.toFloat() * (1f + (i + 0.5f) / 6f)
            val far = 60f + 150f * lying
            Pen.star(c, crash + cos(a) * far * 1.3f, h * 0.68f + sin(a) * far, 15f * (1f - lying), GOLD, 3f)
        }
        if (!goesOn && t > CARD) {
            val grow = min((t - CARD) / 0.2f, 1f)
            c.save()
            c.scale(grow, grow, w / 2, h * 0.4f)
            Pen.box(c, w / 2 - 135f, h * 0.4f - 82f, w / 2 + 135f, h * 0.4f + 82f, 26f, 0xFFFFF6DF.toInt(), 6f)
            Pen.text(c, game.str(R.string.game_over), w / 2, h * 0.4f - 48f, 36f, maxWidth = 240f)
            Pen.circle(c, w / 2, h * 0.4f + 26f, 44f, 0xFF6CC43A.toInt(), 6f)
            c.scale(0.68f, 0.68f, w / 2, h * 0.4f + 26f)
            Controls.againIcon(c, w / 2, h * 0.4f + 26f)
            c.restore()
        }
    }

    override val targets: List<Target>
        get() {
            layout()
            return listOf(
                Target(RectF(game.left + 130f, endless.top - 104f, game.right - 130f, endless.top - 20f), game.str(R.string.mode_title)),
                Target(endless, game.str(R.string.mode_endless) + ". " + game.str(R.string.mode_endless_hint)) { choose(endless) },
                Target(ending, game.str(R.string.mode_ending) + ". " + game.str(R.string.mode_ending_hint)) { choose(ending) },
                Target(RectF(game.left + 30f, endless.bottom + 18f, game.right - 30f, endless.bottom + 78f), game.str(R.string.mode_later)),
            )
        }

    private fun find(x: Float, y: Float) = listOf(endless, ending).firstOrNull { it.contains(x, y) }

    override fun down(id: Int, x: Float, y: Float) {
        find(x, y)?.let { pressed = it }
    }

    override fun up(id: Int, x: Float, y: Float) {
        val target = pressed
        pressed = null
        if (target != null && find(x, y) === target) choose(target)
    }

    private fun choose(target: RectF) {
        store.chooseMode(endless = target === endless)
        game.sounds.play(Sound.TAP)
        game.openMenu()
    }

    override fun cancel() {
        super.cancel()
        pressed = null
    }

    /** Zeitpunkte des kleinen Films in Sekunden. */
    private companion object {
        const val TAKE_OFF = 1.1f
        const val CRASH = 2f
        const val CARD = 2.7f
        const val HOP = 2.9f
        const val LOOP = 5.2f
    }
}
