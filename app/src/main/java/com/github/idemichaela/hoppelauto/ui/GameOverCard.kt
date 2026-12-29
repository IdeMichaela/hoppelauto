package com.github.idemichaela.hoppelauto.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.github.idemichaela.hoppelauto.R
import com.github.idemichaela.hoppelauto.render.Controls
import com.github.idemichaela.hoppelauto.render.Pen
import com.github.idemichaela.hoppelauto.render.Props
import com.github.idemichaela.hoppelauto.sound.Sound
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** Ergebnis einer Runde mit den Knöpfen „Menü“ und „Nochmal“. Erscheint nur ohne Endlos-Modus. */
class GameOverCard(private val game: GameView, private val coins: Int, private val cleared: Int?, private val delay: Float, private val again: () -> Unit) {
    private var time = 0f
    private var ping = 0f
    private val countSeconds = min(0.4f + coins * 0.04f, 1.6f)
    private val x get() = game.vw / 2
    private val y get() = (game.top + game.bottom) / 2

    /** Erst nach einem Moment, damit man den Unfall sieht und nicht aus Versehen weiterspielt. */
    private val visible get() = time > delay

    fun update(dt: Float) {
        val before = counted()
        val hidden = !visible
        time += dt
        if (hidden && visible) game.targetsChanged()
        ping -= dt
        if (counted() > before && ping <= 0f) {
            ping = 0.11f
            game.sounds.play(Sound.COIN, 0.6f)
        }
    }

    /** Die Münzen der Runde wandern nach und nach ins Gesamtguthaben. */
    private fun counted(): Int {
        val p = ((time - delay - COUNT_AFTER) / countSeconds).coerceIn(0f, 1f)
        return (coins * p).toInt()
    }

    fun draw(c: Canvas) {
        if (!visible) return
        val grow = min((time - delay) / 0.2f, 1f)
        c.drawRect(0f, 0f, game.vw, game.vh, Pen.fill(((grow * 0x88).toInt() shl 24) or 0x203040))
        c.save()
        c.scale(0.6f + 0.4f * grow, 0.6f + 0.4f * grow, x, y)
        Pen.box(c, x - 300f, y - 265f, x + 300f, y + 265f, 40f, 0xFFFFF6DF.toInt(), 7f)
        Pen.text(c, game.str(R.string.game_over), x, y - 200f, 66f, maxWidth = 540f)

        val shift = if (cleared == null) 0f else 125f
        val from = x - shift - 45f
        Props.coin(c, from, y - 112f, 32f, time)
        Pen.text(c, "+$coins", x - shift, y - 112f, 52f, align = Paint.Align.LEFT)
        if (cleared != null) {
            Controls.finishFlag(c, x + 75f, y - 112f, 1.3f)
            Pen.text(c, cleared.toString(), x + 145f, y - 112f, 52f, align = Paint.Align.LEFT)
        }

        val done = counted()
        val total = game.store.coins - coins + done
        val half = Controls.coinCounterWidth(total) / 2
        val busy = done < coins && time - delay > COUNT_AFTER
        val pulse = if (busy) 1.06f + 0.05f * sin(time * 30f) else 1f
        c.save()
        c.scale(1.15f * pulse, 1.15f * pulse, x, y - 24f)
        Controls.coinCounter(c, x - half, y - 24f, total, time)
        c.restore()
        if (busy) for (i in 0..2) {
            val t = (time * 2.4f + i / 3f) % 1f
            Props.coin(c, from + (x - half + 20f - from) * t, y - 112f + 88f * t * t, 22f, time + i)
        }

        Pen.circle(c, x - BUTTON_X, y + BUTTON_Y, RADIUS, 0xFFFF8A3D.toInt(), 7f)
        Controls.homeIcon(c, x - BUTTON_X, y + BUTTON_Y, 1.75f)
        Pen.circle(c, x + BUTTON_X, y + BUTTON_Y, RADIUS, 0xFF6CC43A.toInt(), 7f)
        Controls.againIcon(c, x + BUTTON_X, y + BUTTON_Y)
        c.restore()
    }

    val targets: List<Target>
        get() {
            if (!visible) return emptyList()
            val result = listOfNotNull(
                game.str(R.string.game_over), game.str(R.string.coins_label, coins), cleared?.let { game.str(R.string.cleared_label, it) },
            )
            fun button(cx: Float, label: Int, action: () -> Unit) =
                Target(RectF(cx - RADIUS, y + BUTTON_Y - RADIUS, cx + RADIUS, y + BUTTON_Y + RADIUS), game.str(label), action = action)
            return listOf(
                Target(RectF(x - 300f, y - 265f, x + 300f, y + 40f), result.joinToString(". ")),
                button(x - BUTTON_X, R.string.to_menu) { game.openMenu() },
                button(x + BUTTON_X, R.string.again, again),
            )
        }

    /** Finger aufgesetzt, vielleicht auf einem der beiden Knöpfe. */
    fun down(px: Float, py: Float) {
        if (!visible) return
        if (hypot(px - x + BUTTON_X, py - y - BUTTON_Y) < RADIUS + 12f) game.openMenu()
        else if (hypot(px - x - BUTTON_X, py - y - BUTTON_Y) < RADIUS + 12f) again()
    }

    private companion object {
        const val BUTTON_X = 125f
        const val BUTTON_Y = 143f
        const val RADIUS = 82f
        const val COUNT_AFTER = 0.5f
    }
}
