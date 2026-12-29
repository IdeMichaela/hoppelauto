package com.github.idemichaela.hoppelauto.render

import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import com.github.idemichaela.hoppelauto.model.BonusTask
import com.github.idemichaela.hoppelauto.model.JumpModel
import com.github.idemichaela.hoppelauto.render.Pen.box
import com.github.idemichaela.hoppelauto.render.Pen.circle
import com.github.idemichaela.hoppelauto.render.Pen.fill
import com.github.idemichaela.hoppelauto.render.Pen.line
import com.github.idemichaela.hoppelauto.render.Pen.shape
import com.github.idemichaela.hoppelauto.render.Pen.sprite
import com.github.idemichaela.hoppelauto.render.Pen.star
import kotlin.math.cos

/** Dinge, die im Spiel vorkommen: Münzen, Kanister, Hindernisse. */
object Props {
    private val rect = RectF()
    private val path = Path()

    /** Münze, die sich mit [time] dreht. */
    fun coin(c: Canvas, x: Float, y: Float, r: Float, time: Float) {
        c.save()
        c.translate(x, y)
        c.scale((0.72f + 0.28f * cos(time * 3f + x * 0.01f)) * r / 27f, r / 27f)
        sprite(c, "coin", -31f, -31f, 31f, 31f) {
            circle(it, 0f, 0f, 27f, GOLD, 5f, 0xFF9A6410.toInt())
            it.drawCircle(0f, 0f, 18f, line(0xFFE39A12.toInt(), 4f))
            star(it, 0f, 0f, 13f, 0xFFFFF0A8.toInt(), 0f)
        }
        c.restore()
    }

    /** Benzinkanister, Mitte bei [x], [y]. */
    fun fuelCan(c: Canvas, x: Float, y: Float, s: Float) {
        c.save()
        c.translate(x, y)
        c.scale(s, s)
        sprite(c, "fuel", -32f, -58f, 44f, 41f) {
            it.drawLine(16f, -34f, 34f, -48f, line(INK, 15f))
            it.drawLine(16f, -34f, 34f, -48f, line(0xFF8C9298.toInt(), 6f))
            it.drawLine(-16f, -42f, 6f, -42f, line(INK, 13f))
            it.drawLine(-16f, -42f, 6f, -42f, line(0xFFE5382E.toInt(), 5f))
            box(it, -27f, -34f, 27f, 36f, 9f, 0xFFE5382E.toInt())
            it.drawLine(-13f, -17f, 13f, 19f, line(0xFFA82019.toInt(), 7f))
            it.drawLine(13f, -17f, -13f, 19f, line(0xFFA82019.toInt(), 7f))
        }
        c.restore()
    }

    /** Gelbes Schild mit steilem Hügel, [y] ist der Boden. */
    fun warningSign(c: Canvas, x: Float, y: Float) {
        c.save()
        c.translate(x, y)
        sprite(c, "warning", -60f, -170f, 60f, 10f) {
            it.drawLine(0f, 4f, 0f, -70f, line(INK, 15f))
            it.drawLine(0f, 4f, 0f, -70f, line(0xFFC9D0D5.toInt(), 6f))
            it.save()
            it.rotate(45f, 0f, -108f)
            box(it, -36f, -144f, 36f, -72f, 10f, 0xFFFFC93C.toInt())
            it.restore()
            path.rewind()
            path.moveTo(-28f, -92f)
            path.quadTo(2f, -94f, 10f, -132f)
            path.quadTo(14f, -96f, 28f, -92f)
            path.close()
            it.drawPath(path, fill(INK))
        }
        c.restore()
    }

    /** Fallschirm für den Rettungskanister. */
    fun parachute(c: Canvas, x: Float, y: Float) {
        for (dx in intArrayOf(-62, -20, 20, 62)) c.drawLine(x, y + 90f, x + dx, y, line(INK, 3f))
        path.rewind()
        path.moveTo(x - 66f, y + 4f)
        path.cubicTo(x - 62f, y - 84f, x + 62f, y - 84f, x + 66f, y + 4f)
        path.quadTo(x + 44f, y - 14f, x + 22f, y + 4f)
        path.quadTo(x, y - 14f, x - 22f, y + 4f)
        path.quadTo(x - 44f, y - 14f, x - 66f, y + 4f)
        path.close()
        shape(c, path, 0xFFFFB02E.toInt())
    }

    /** Ballon, der das Auto aus der Schlucht hebt. */
    fun balloon(c: Canvas, x: Float, y: Float) {
        for (dx in intArrayOf(-60, 60)) c.drawLine(x + dx * 0.5f, y + 70f, x + dx, y + 175f, line(INK, 4f))
        circle(c, x, y, 82f, 0xFFFF6F61.toInt(), 6f)
        rect.set(x - 38f, y - 82f, x + 38f, y + 82f)
        c.drawOval(rect, fill(0xFFFFD75E.toInt()))
        c.drawOval(rect, line(INK, 4f))
        c.drawCircle(x - 48f, y - 34f, 11f, fill(0x99FFFFFF.toInt()))
    }

    /** Hindernis, linke untere Ecke im Ursprung. */
    fun obstacle(c: Canvas, kind: JumpModel.Kind) =
        sprite(c, kind, -8f, -kind.height - 8f, kind.width + 8f, 12f) { paintObstacle(it, kind) }

    private fun paintObstacle(c: Canvas, kind: JumpModel.Kind) {
        val w = kind.width
        val h = kind.height
        path.rewind()
        when (kind) {
            JumpModel.Kind.STONE -> {
                path.moveTo(0f, 6f)
                path.cubicTo(-4f, -h * 0.7f, w * 0.2f, -h * 1.1f, w * 0.5f, -h)
                path.cubicTo(w * 0.9f, -h * 0.95f, w * 1.05f, -h * 0.4f, w, 6f)
                path.close()
                shape(c, path, 0xFFA3A9AE.toInt())
                c.drawLine(w * 0.3f, -h * 0.7f, w * 0.52f, -h * 0.78f, line(0xFFD5DADD.toInt(), 7f))
            }
            JumpModel.Kind.LOG -> {
                box(c, 0f, -h, w, 6f, 22f, 0xFF9A6539.toInt())
                c.drawLine(38f, -h * 0.68f, w - 18f, -h * 0.68f, line(0xFF70451F.toInt(), 4f))
                c.drawLine(44f, -h * 0.32f, w - 26f, -h * 0.32f, line(0xFF70451F.toInt(), 4f))
                circle(c, 20f, -h / 2 + 3f, h / 2 + 2f, 0xFFE4BE8A.toInt())
                c.drawCircle(20f, -h / 2 + 3f, h / 4, line(0xFFB07A41.toInt(), 4f))
            }
            JumpModel.Kind.HAY -> {
                box(c, 0f, -h, w, 6f, 10f, 0xFFF3CF5B.toInt())
                for (i in 0..3) {
                    val yy = -h + 13f + i * 14f
                    c.drawLine(12f, yy, w - 14f, yy + 3f, line(0xFFD3A42F.toInt(), 4f))
                }
                c.drawLine(w * 0.3f, -h, w * 0.3f, 6f, line(0xFFC4502F.toInt(), 6f))
                c.drawLine(w * 0.7f, -h, w * 0.7f, 6f, line(0xFFC4502F.toInt(), 6f))
            }
            JumpModel.Kind.CONE -> {
                path.moveTo(w * 0.16f, 2f)
                path.lineTo(w * 0.42f, -h)
                path.lineTo(w * 0.58f, -h)
                path.lineTo(w * 0.84f, 2f)
                path.close()
                shape(c, path, 0xFFFF7A2E.toInt())
                c.drawLine(w * 0.32f, -h * 0.45f, w * 0.68f, -h * 0.45f, line(WHITE, 9f))
                box(c, 0f, -5f, w, 7f, 5f, 0xFFFF7A2E.toInt())
            }
            JumpModel.Kind.GAP -> Unit
        }
    }

    /** Sammelding der Bonus-Aufgabe, mittig auf ([x], [y]) mit Radius [r]. */
    fun collectible(c: Canvas, kind: BonusTask.Kind, color: Int, x: Float, y: Float, r: Float) {
        if (r < 1f) return
        val s = r / 36f
        c.save()
        c.translate(x, y)
        c.scale(s, s)
        sprite(c, kind to color, -45f, -45f, 45f, 49f) { paintCollectible(it, kind, color) }
        c.restore()
    }

    private fun paintCollectible(c: Canvas, kind: BonusTask.Kind, color: Int) {
        when (kind) {
            BonusTask.Kind.STAR -> star(c, 0f, 3f, 38f, color, 6f)
            BonusTask.Kind.HEART -> Pen.heart(c, 0f, 4f, 30f, color, 6f)
            BonusTask.Kind.FLOWER -> Pen.blossom(c, 0f, 0f, 22f, color, 5f)
            BonusTask.Kind.BALL -> {
                circle(c, 0f, 0f, 33f, color, 6f)
                c.drawArc(-22f, -22f, 22f, 22f, 190f, 70f, false, line(0xCCFFFFFF.toInt(), 7f))
            }
            BonusTask.Kind.BALLOON -> {
                c.drawLine(0f, 24f, 4f, 44f, line(INK, 4f))
                c.drawOval(-25f, -36f, 25f, 24f, fill(color))
                c.drawOval(-25f, -36f, 25f, 24f, line(INK, 6f))
                c.drawLine(-12f, -20f, -14f, -10f, line(0xCCFFFFFF.toInt(), 7f))
            }
        }
    }
}
