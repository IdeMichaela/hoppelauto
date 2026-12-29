package com.github.idemichaela.hoppelauto.ui

import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import com.github.idemichaela.hoppelauto.R
import com.github.idemichaela.hoppelauto.model.Extra
import com.github.idemichaela.hoppelauto.render.CarPainter
import com.github.idemichaela.hoppelauto.render.Controls
import com.github.idemichaela.hoppelauto.render.Effects
import com.github.idemichaela.hoppelauto.render.Pen
import com.github.idemichaela.hoppelauto.render.Props
import com.github.idemichaela.hoppelauto.render.Scenery
import com.github.idemichaela.hoppelauto.render.WHITE
import com.github.idemichaela.hoppelauto.sound.Sound
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Startbildschirm mit Fahren, Springen und Garage. [fresh]: Münzen der letzten Runde, die noch zum Guthaben fliegen. */
class MenuScreen(game: GameView, private val fresh: Int = 0) : Screen(game) {
    private val drive = RectF()
    private val jump = RectF()
    private val garage = RectF()
    private val roof = Path()
    private val flag = RectF()
    private val info = RectF()
    private var pressed: RectF? = null

    private val effects = Effects()
    private var flown = 0

    /** Zeit für die bewegten Bilder; ohne Animationen ein fester Moment mitten im Sprung. */
    private val moving get() = if (game.calm) 1.3f else time

    /** Die Münzen der letzten Runde fliegen zum Guthaben. */
    override fun update(dt: Float) {
        super.update(dt)
        effects.update(dt)
        val flights = min(fresh, 8)
        while (flown < flights && time > 0.4f + flown * 0.12f) {
            effects.coin(game.vw / 2 + (flown % 3 - 1) * 70f, game.vh * 0.45f)
            game.sounds.play(Sound.COIN, 0.6f)
            flown++
        }
    }

    private fun shownCoins(): Int {
        val open = 1f - ((time - 0.8f) / 1f).coerceIn(0f, 1f)
        return store.coins - (fresh * open).toInt()
    }

    private fun layout() {
        val w = min(game.right - game.left - 60f, 1040f)
        val l = (game.left + game.right - w) / 2
        val gap = 24f
        val tile = min((w - gap) / 2 * 0.72f, 350f)
        val low = 150f
        val t = game.top + 104f + ((game.bottom - game.top - 104f - tile - gap - low) / 2).coerceAtLeast(0f) * 0.8f
        drive.set(l, t, l + (w - gap) / 2, t + tile)
        jump.set(l + (w + gap) / 2, t, l + w, t + tile)
        garage.set(l, t + tile + gap, l + w, t + tile + gap + low)
        info.set(game.right - 92f, game.top + 20f, game.right - 28f, game.top + 84f)
        flag.set(info.left - 122f, game.top + 22f, info.left - 24f, game.top + 82f)
    }

    override fun draw(c: Canvas) {
        layout()
        val w = game.vw
        val h = game.vh
        Scenery.backdrop(c, w, h, 0f, moving)
        val ground = { x: Float -> h * 0.72f + 22f * sin(x / 170f) }
        for (cell in 0..(w / Scenery.DECO_CELL).toInt()) Scenery.deco(c, cell, ground)
        Scenery.ground(c, -20f, w + 20f, h + 20f, ground)

        Controls.tile(c, drive, pressed === drive) { r -> driveScene(c, r) }
        Pen.text(c, game.str(R.string.drive), drive.centerX(), drive.top + 46f, 52f, maxWidth = drive.width() - 50f)
        Controls.tile(c, jump, pressed === jump) { r -> jumpScene(c, r) }
        Pen.text(c, game.str(R.string.jump), jump.centerX(), jump.top + 46f, 52f, maxWidth = jump.width() - 50f)
        Controls.tile(c, garage, pressed === garage) { r -> garageScene(c, r) }

        Controls.flag(c, flag, store.language)
        Pen.circle(c, info.centerX(), info.centerY(), 32f, 0xFF2F86E0.toInt())
        c.drawCircle(info.centerX(), info.centerY() - 14f, 5f, Pen.fill(WHITE))
        c.drawLine(info.centerX(), info.centerY(), info.centerX(), info.centerY() + 16f, Pen.line(WHITE, 9f))
        Controls.coinCounter(c, game.left + 28f, game.top + 52f, shownCoins(), time)
        effects.drawCoins(c, game.left + 60f, game.top + 52f, time)
    }

    private fun driveScene(c: Canvas, r: RectF) {
        val camera = moving * 260f
        Scenery.backdrop(c, r.width(), r.height(), camera, moving)
        val top = { x: Float -> r.height() * 0.80f + 20f * sin(x / 110f) }
        c.save()
        c.translate(-camera, 0f)
        Scenery.ground(c, camera - 20f, camera + r.width() + 20f, r.height() + 30f, top)
        val first = (camera / 190f).toInt()
        for (i in first..first + 3) {
            val x = i * 190f + 120f
            if (x > camera + r.width() * 0.62f) Props.coin(c, x, top(x) - 52f, 19f, moving)
        }
        val x = camera + r.width() * 0.45f
        c.translate(x, top(x) + 3f)
        c.rotate(Math.toDegrees(atan(20f / 110f * cos(x / 110f)).toDouble()).toFloat())
        c.scale(0.86f, 0.86f)
        CarPainter.draw(c, store.car, x, 2.5f * sin(moving * 16f))
        c.restore()
    }

    private fun jumpScene(c: Canvas, r: RectF) {
        val w = r.width()
        val h = r.height()
        Scenery.backdrop(c, w, h, 0f, moving)
        val y = h * 0.82f
        Scenery.gorge(c, w * 0.33f, w * 0.67f, y, h + 10f, moving)
        Scenery.ground(c, -30f, w * 0.33f, h + 30f) { y }
        Scenery.ground(c, w * 0.67f, w + 30f, h + 30f) { y }
        val t = (moving / 2.6f) % 1f
        val x = -130f + (w + 260f) * t
        // Sprungbogen über die Schlucht
        val k = ((t - 0.27f) / 0.46f).coerceIn(0f, 1f)
        val air = 4 * k * (1 - k)
        c.save()
        c.translate(x, y + 3f - 58f * air)
        if (k > 0f && k < 1f) c.rotate(-15f * (1 - 2 * k))
        c.scale(0.7f, 0.7f)
        CarPainter.draw(c, store.car, x * 1.3f)
        c.restore()
    }

    private fun garageScene(c: Canvas, r: RectF) {
        c.drawRect(r, Pen.fill(0xFFFFD36B.toInt()))
        var x = -60f
        while (x < r.width() + 60f) {
            c.drawLine(x, r.height() + 20f, x + 80f, -20f, Pen.line(0xFFFFDC87.toInt(), 26f))
            x += 72f
        }
        val cy = r.height() / 2
        Controls.gear(c, 96f, cy, 52f, 0xFFA9B3BB.toInt(), moving * 25f)
        Pen.text(c, game.str(R.string.garage), r.centerX() - 30f, cy, 58f, maxWidth = r.width() - 460f)
        garage(c, r.width() - 160f, r.height() - 8f)
    }

    /** Garage mit offenem Rolltor, das Auto steht drin; ([x], [y]) ist die Mitte am Boden. */
    private fun garage(c: Canvas, x: Float, y: Float) {
        Pen.box(c, x - 104f, y - 84f, x + 104f, y, 5f, 0xFFF4EDE0.toInt())
        Pen.box(c, x - 80f, y - 78f, x + 80f, y, 5f, 0xFF59636D.toInt())
        for (i in 0..1) Pen.box(c, x - 80f, y - 82f + i * 9f, x + 80f, y - 73f + i * 9f, 3f, 0xFFC9D0D5.toInt(), 3.5f)
        roof.rewind()
        roof.moveTo(x - 126f, y - 80f)
        roof.lineTo(x - 92f, y - 112f)
        roof.lineTo(x + 92f, y - 112f)
        roof.lineTo(x + 126f, y - 80f)
        roof.close()
        Pen.shape(c, roof, 0xFFE5533E.toInt())
        c.save()
        c.clipRect(x - 80f, y - 64f, x + 80f, y + 4f)
        c.translate(x, y + 1f)
        c.scale(0.36f, 0.36f)
        CarPainter.draw(c, store.car.copy(extra = Extra.NONE), scale = 0.36f)
        c.restore()
    }

    override val targets: List<Target>
        get() {
            layout()
            fun button(area: RectF, label: Int) = Target(area, game.str(label), key = label) { choose(area) }
            return listOf(
                button(drive, R.string.drive), button(jump, R.string.jump), button(garage, R.string.garage),
                Target(RectF(game.left + 28f, game.top + 20f, game.left + 200f, game.top + 84f), game.str(R.string.coins_label, store.coins), key = "coins"),
                button(flag, R.string.language_switch), button(info, R.string.parents_title),
            )
        }

    private fun find(x: Float, y: Float): RectF? = when {
        flag.grown(12f).contains(x, y) -> flag
        info.grown(12f).contains(x, y) -> info
        drive.contains(x, y) -> drive
        jump.contains(x, y) -> jump
        garage.contains(x, y) -> garage
        else -> null
    }

    override fun down(id: Int, x: Float, y: Float) {
        // Eine aufliegende Hand soll den Tipp nicht verderben.
        find(x, y)?.let { pressed = it }
    }

    override fun up(id: Int, x: Float, y: Float) {
        val target = pressed
        pressed = null
        if (target != null && find(x, y) === target) choose(target)
    }

    private fun choose(target: RectF) {
        game.sounds.play(Sound.TAP)
        when (target) {
            drive -> game.open(DriveScreen(game))
            jump -> game.open(JumpScreen(game))
            garage -> game.open(GarageScreen(game))
            flag -> game.toggleLanguage()
            info -> game.onParents()
        }
    }

    override fun cancel() {
        super.cancel()
        pressed = null
    }
}
