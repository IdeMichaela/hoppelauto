package com.github.idemichaela.hoppelauto.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.github.idemichaela.hoppelauto.render.Pen.box
import com.github.idemichaela.hoppelauto.render.Pen.circle
import com.github.idemichaela.hoppelauto.render.Pen.fill
import com.github.idemichaela.hoppelauto.render.Pen.line
import com.github.idemichaela.hoppelauto.render.Pen.shape
import com.github.idemichaela.hoppelauto.render.Pen.sprite
import com.github.idemichaela.hoppelauto.render.Pen.text
import com.github.idemichaela.hoppelauto.render.Pen.textWidth
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Anzeigen und Knöpfe. */
object Controls {
    private val path = Path()
    private val clip = Path()

    /** Zeigefinger in der Hautfarbe [skin], der tippt. */
    fun hand(c: Canvas, x: Float, y: Float, skin: Int, time: Float) {
        val press = 0.5f + 0.5f * sin(time * 12f)
        c.drawCircle(x, y, 28f + 34f * press, line(0xDDFFFFFF.toInt(), 8f))
        c.save()
        c.translate(x, y + 16f * (1 - press))
        c.rotate(-18f)
        box(c, -44f, 58f, 38f, 128f, 24f, skin, 6f)
        box(c, -14f, 0f, 14f, 92f, 14f, skin, 6f)
        c.drawRect(-11f, 62f, 11f, 98f, fill(skin))
        c.restore()
    }

    /** Breite von [coinCounter], zum Ausrichten. */
    fun coinCounterWidth(coins: Int) = 86f + textWidth(coins.toString(), 42f)

    /** Münzzähler, [x] ist der linke Rand, [y] die Mitte. */
    fun coinCounter(c: Canvas, x: Float, y: Float, coins: Int, time: Float) {
        val s = coins.toString()
        box(c, x, y - 30f, x + 86f + textWidth(s, 42f), y + 30f, 30f, 0x55204050, 0f)
        Props.coin(c, x + 32f, y, 25f, time)
        text(c, s, x + 66f, y, 42f, align = Paint.Align.LEFT)
    }

    /** Tankanzeige mit dem rechten Rand bei [right]. Fast leer blinkt sie. */
    fun fuelGauge(c: Canvas, right: Float, y: Float, fuel: Float, time: Float) {
        val l = right - 230f
        val low = fuel < 0.25f
        Props.fuelCan(c, l - 34f, y + 3f, 0.72f + if (low) 0.08f * sin(time * 9f) else 0f)
        box(c, l, y - 21f, right, y + 21f, 12f, 0xFF66727C.toInt())
        val color = if (low) 0xFFF0483E.toInt() else if (fuel < 0.5f) GOLD else 0xFF6CC43A.toInt()
        if (fuel > 0.01f) {
            c.save()
            c.clipRect(l + 4f, y - 17f, l + 4f + 222f * fuel, y + 17f)
            box(c, l + 4f, y - 17f, right - 4f, y + 17f, 9f, color, 0f)
            box(c, l + 10f, y - 13f, right - 10f, y - 5f, 4f, 0x66FFFFFF, 0f)
            c.restore()
        }
    }

    /** Auf Handys rund 2 cm groß, wie für kleine Kinder empfohlen; [w] ist die Bildschirmbreite. */
    fun pedalScale(w: Float) = min(1.9f, w * 0.2f / 116f)

    /** Pedal mit Pfeil nach links (-1) oder rechts (1). */
    fun pedal(c: Canvas, x: Float, y: Float, s: Float, direction: Int, pressed: Boolean) {
        c.save()
        c.translate(x, y)
        c.scale(s, s)
        sprite(c, "pedal" to (direction to pressed), -62f, -70f, 62f, 70f, s) { paintPedal(it, direction, pressed) }
        c.restore()
    }

    private fun paintPedal(c: Canvas, direction: Int, pressed: Boolean) {
        val o = if (pressed) 9f else 0f
        box(c, -58f, -56f, 58f, 66f, 20f, 0xFF7D868E.toInt(), 6f)
        box(c, -58f, -66f + o, 58f, 48f + o, 20f, if (pressed) 0xFFFFE07A.toInt() else 0xFFDDE2E6.toInt(), 6f)
        path.rewind()
        path.moveTo(34f * direction, -9f + o)
        path.lineTo(-20f * direction, -42f + o)
        path.lineTo(-20f * direction, 24f + o)
        path.close()
        shape(c, path, if (direction > 0) 0xFF6CC43A.toInt() else 0xFFFF8A3D.toInt(), 6f)
    }

    /** Großer Bild-Knopf; [scene] zeichnet den Inhalt ab (0, 0). */
    fun tile(c: Canvas, r: RectF, pressed: Boolean, scene: (RectF) -> Unit) {
        c.save()
        if (pressed) c.scale(0.96f, 0.96f, r.centerX(), r.centerY())
        box(c, r.left, r.top + 8f, r.right, r.bottom + 8f, 34f, 0x44000000, 0f)
        box(c, r.left, r.top, r.right, r.bottom, 34f, WHITE, 6f)
        val inner = RectF(r.left + 11f, r.top + 11f, r.right - 11f, r.bottom - 11f)
        clip.rewind()
        clip.addRoundRect(inner, 24f, 24f, Path.Direction.CW)
        c.save()
        c.clipPath(clip)
        c.translate(inner.left, inner.top)
        scene(RectF(0f, 0f, inner.width(), inner.height()))
        c.restore()
        c.drawPath(clip, line(INK, 5f))
        c.restore()
    }

    /** Karierte Zielflagge. */
    fun finishFlag(c: Canvas, x: Float, y: Float, s: Float) {
        c.save()
        c.translate(x, y)
        c.scale(s, s)
        c.drawLine(0f, -22f, 0f, 22f, line(INK, 6f))
        for (row in 0..1) for (col in 0..2) {
            val color = if ((row + col) % 2 == 0) INK else WHITE
            c.drawRect(2f + col * 11f, -22f + row * 12f, 13f + col * 11f, -10f + row * 12f, fill(color))
        }
        c.restore()
    }

    /** Zahl der geschafften Hindernisse, rechtsbündig. */
    fun clearedCounter(c: Canvas, right: Float, y: Float, cleared: Int) {
        val s = cleared.toString()
        val l = right - 92f - textWidth(s, 42f)
        box(c, l, y - 30f, right, y + 30f, 30f, 0x55204050, 0f)
        finishFlag(c, l + 28f, y, 1f)
        text(c, s, right - 18f, y, 42f, align = Paint.Align.RIGHT)
    }

    /** Pinsel mit [color] an der Spitze, für Haar- und Fellfarben. */
    fun brush(c: Canvas, x: Float, y: Float, color: Int) {
        c.save()
        c.translate(x, y)
        c.rotate(38f)
        box(c, -7f, -46f, 7f, 2f, 7f, 0xFFC27E3C.toInt())
        path.rewind()
        path.moveTo(-14f, 12f)
        path.cubicTo(-20f, 28f, -8f, 36f, 2f, 48f)
        path.cubicTo(6f, 36f, 20f, 28f, 14f, 12f)
        path.close()
        shape(c, path, color)
        box(c, -14f, -2f, 14f, 14f, 3f, 0xFFC9D0D5.toInt())
        c.restore()
    }

    /** Kamm, für die Frisuren. */
    fun comb(c: Canvas, x: Float, y: Float) {
        val color = 0xFF19B5B0.toInt()
        c.save()
        c.translate(x, y)
        c.rotate(-22f)
        for (i in 0..4) box(c, -36f + i * 15f, -12f, -24f + i * 15f, 30f, 5f, color)
        box(c, -40f, -28f, 40f, -4f, 10f, color)
        c.restore()
    }

    /** Kreispfeil für „Nochmal“. */
    fun againIcon(c: Canvas, x: Float, y: Float) {
        for ((color, width) in listOf(INK to 22f, WHITE to 11f)) {
            c.drawArc(x - 28f, y - 28f, x + 28f, y + 28f, 0f, 280f, false, line(color, width))
        }
        path.rewind()
        path.moveTo(x + 4f, y - 50f)
        path.lineTo(x + 38f, y - 27f)
        path.lineTo(x + 2f, y - 6f)
        path.close()
        shape(c, path, WHITE, 6f)
    }

    fun gear(c: Canvas, x: Float, y: Float, r: Float, color: Int, angle: Float) {
        path.rewind()
        val teeth = 8
        for (i in 0 until teeth) {
            val a = i * 2 * PI.toFloat() / teeth
            val offsets = floatArrayOf(-0.27f, -0.17f, 0.17f, 0.27f)
            val radii = floatArrayOf(0.76f, 1f, 1f, 0.76f)
            for (k in 0..3) {
                val px = x + cos(a + offsets[k]) * r * radii[k]
                val py = y + sin(a + offsets[k]) * r * radii[k]
                if (i == 0 && k == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
        }
        path.close()
        c.save()
        c.rotate(angle, x, y)
        shape(c, path, color, 6f)
        circle(c, x, y, r * 0.34f, 0xFFF7F3E8.toInt(), 6f)
        c.restore()
    }

    fun backIcon(c: Canvas, x: Float, y: Float) {
        for ((color, width) in listOf(INK to 20f, WHITE to 10f)) {
            c.drawLine(x - 18f, y, x + 19f, y, line(color, width))
            c.drawLine(x - 18f, y, x - 3f, y - 15f, line(color, width))
            c.drawLine(x - 18f, y, x - 3f, y + 15f, line(color, width))
        }
    }

    fun homeIcon(c: Canvas, x: Float, y: Float, s: Float) {
        c.save()
        c.translate(x, y)
        c.scale(s, s)
        path.rewind()
        path.moveTo(0f, -27f)
        path.lineTo(28f, -2f)
        path.lineTo(18f, -2f)
        path.lineTo(18f, 23f)
        path.lineTo(-18f, 23f)
        path.lineTo(-18f, -2f)
        path.lineTo(-28f, -2f)
        path.close()
        shape(c, path, WHITE, 5f)
        box(c, -6f, 5f, 6f, 23f, 2f, 0xFF9A6539.toInt(), 4f)
        c.restore()
    }

    /** Flagge der eingestellten Sprache. */
    fun flag(c: Canvas, r: RectF, language: String) {
        path.rewind()
        path.addRoundRect(r, 12f, 12f, Path.Direction.CW)
        c.save()
        c.clipPath(path)
        val w = r.width()
        val h = r.height()
        if (language == "de") {
            c.drawRect(r.left, r.top, r.right, r.top + h / 3, fill(0xFF1A1A1A.toInt()))
            c.drawRect(r.left, r.top + h / 3, r.right, r.top + 2 * h / 3, fill(0xFFDD1F26.toInt()))
            c.drawRect(r.left, r.top + 2 * h / 3, r.right, r.bottom, fill(0xFFFFCE1F.toInt()))
        } else {
            val red = 0xFFCF1B2B.toInt()
            c.drawRect(r, fill(0xFF1F3A7D.toInt()))
            for ((color, width) in listOf(WHITE to h * 0.2f, red to h * 0.08f)) {
                c.drawLine(r.left, r.top, r.right, r.bottom, line(color, width))
                c.drawLine(r.left, r.bottom, r.right, r.top, line(color, width))
            }
            for ((color, width) in listOf(WHITE to h * 0.34f, red to h * 0.2f)) {
                c.drawRect(r.centerX() - width / 2, r.top, r.centerX() + width / 2, r.bottom, fill(color))
                c.drawRect(r.left, r.centerY() - width / 2, r.left + w, r.centerY() + width / 2, fill(color))
            }
        }
        c.restore()
        c.drawRoundRect(r, 12f, 12f, line(INK, 5f))
    }
}
