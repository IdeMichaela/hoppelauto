package com.github.idemichaela.hoppelauto.ui

import android.graphics.Canvas
import android.graphics.RectF
import android.view.KeyEvent
import com.github.idemichaela.hoppelauto.R
import com.github.idemichaela.hoppelauto.render.Controls

/** Links/rechts-Pedale. Gedrückt wird mit der ganzen Bildschirmhälfte, die Pedale zeigen nur wo. */
class Pedals(private val game: GameView, private val press: (Int) -> Unit) {
    /** Gedrückte Finger und ihre Richtung; der zuletzt aufgesetzte gewinnt. */
    private val fingers = LinkedHashMap<Int, Int>()

    /** -1 zurück, 0 nichts, 1 vor. */
    val direction get() = fingers.values.lastOrNull() ?: 0

    /** Finger [id] aufgesetzt. */
    fun down(id: Int, x: Float) {
        fingers[id] = if (x > game.vw / 2) 1 else -1
        press(direction)
    }

    /** Finger [id] losgelassen. */
    fun up(id: Int) {
        if (fingers.remove(id) != null) press(direction)
    }

    /** Pfeiltasten, Leertaste oder Taster gibt Gas; sie zählen wie zusätzliche Finger. */
    fun key(code: Int, down: Boolean): Boolean {
        val side = when (code) {
            KeyEvent.KEYCODE_DPAD_LEFT -> -1
            KeyEvent.KEYCODE_DPAD_RIGHT, in GameView.PRESS_KEYS -> 1
            else -> return false
        }
        // Je Taste ein eigener „Finger“: Lässt man eine los, gelten die anderen weiter.
        val id = -1 - code
        if (down) {
            fingers[id] = side
            press(direction)
        } else up(id)
        return true
    }

    val targets: List<Target>
        get() {
            val middle = game.vw / 2
            val top = game.top + 120f
            return listOf(
                Target(RectF(0f, top, middle, game.vh), game.str(R.string.backward)) { nudge(-1) },
                Target(RectF(middle, top, game.vw, game.vh), game.str(R.string.forward)) { nudge(1) },
            )
        }

    /** Kurz antippen: Das Auto fährt ein Stück. */
    private fun nudge(side: Int) {
        press(side)
        press(0)
    }

    /** Alle Finger loslassen. */
    fun release() {
        fingers.clear()
        press(0)
    }

    /** Zeichnet beide Pedale, [shown] ist gedrückt. */
    fun draw(c: Canvas, shown: Int = direction) {
        val s = Controls.pedalScale(game.vw)
        val y = game.bottom - 18f - 66f * s
        Controls.pedal(c, game.left + 24f + 58f * s, y, s, -1, shown < 0)
        Controls.pedal(c, game.right - 24f - 58f * s, y, s, 1, shown > 0)
    }
}
