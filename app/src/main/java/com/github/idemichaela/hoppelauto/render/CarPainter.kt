package com.github.idemichaela.hoppelauto.render

import android.graphics.Canvas
import android.graphics.CornerPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.github.idemichaela.hoppelauto.model.Body
import com.github.idemichaela.hoppelauto.model.CarConfig
import com.github.idemichaela.hoppelauto.model.DriveModel
import com.github.idemichaela.hoppelauto.model.Extra
import com.github.idemichaela.hoppelauto.model.Sticker
import com.github.idemichaela.hoppelauto.model.Wheel
import com.github.idemichaela.hoppelauto.model.World
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Zeichnet die Autos. Ursprung ist der Boden mittig zwischen den Rädern, vorne ist rechts.
 * Die Karosserie-Koordinaten haben ihren Ursprung auf Achshöhe.
 */
object CarPainter {
    const val AXLE = DriveModel.AXLE

    private class Shape(
        val hull: Path,
        val windows: List<Path>,
        val driverX: Float,
        val driverY: Float,
        val stickerX: Float,
        val stickerY: Float,
        val lightX: Float,
        val lightY: Float,
        val tailX: Float,
        val tailY: Float,
        val arches: Boolean = true,
    ) {
        /** Oberkante des Fahrerfensters. */
        val windowTop: Float = windows.map { w -> RectF().also { w.computeBounds(it, true) } }
            .firstOrNull { driverX in it.left..it.right }?.top ?: -200f
    }

    private val shapes: Map<Body, Shape> = mapOf(
        Body.PICKUP to Shape(
            poly(9f, -124f, 10f, -126f, -42f, -42f, -44f, -32f, -100f, 30f, -103f, 60f, -50f, 118f, -40f, 126f, 10f),
            listOf(poly(6f, -23f, -50f, -17f, -91f, 24f, -93f, 46f, -50f)),
            8f, -62f, 8f, -24f, 117f, -23f, -121f, -24f,
        ),
        Body.BEETLE to Shape(
            Path().apply {
                moveTo(-118f, 10f)
                cubicTo(-134f, -44f, -92f, -62f, -74f, -66f)
                cubicTo(-52f, -126f, 38f, -128f, 60f, -64f)
                cubicTo(104f, -60f, 130f, -40f, 122f, 10f)
                close()
            },
            listOf(
                Path().apply {
                    moveTo(-56f, -62f); cubicTo(-46f, -96f, -28f, -103f, -10f, -104f); lineTo(-10f, -62f); close()
                },
                Path().apply {
                    moveTo(2f, -62f); lineTo(2f, -104f); cubicTo(24f, -102f, 38f, -88f, 45f, -62f); close()
                },
            ),
            20f, -72f, 0f, -30f, 112f, -30f, -115f, -28f,
        ),
        Body.JEEP to Shape(
            poly(7f, -122f, 10f, -122f, -52f, 46f, -52f, 52f, -46f, 120f, -42f, 124f, 10f),
            listOf(poly(6f, -98f, -52f, -98f, -98f, -36f, -98f, -36f, -52f), poly(6f, -26f, -52f, -26f, -98f, 26f, -98f, 42f, -52f)),
            2f, -66f, 2f, -24f, 113f, -24f, -117f, -20f,
        ),
        Body.BUS to Shape(
            poly(18f, -130f, 10f, -130f, -128f, 100f, -128f, 128f, -60f, 130f, 10f),
            listOf(
                poly(7f, -116f, -62f, -116f, -110f, -70f, -110f, -70f, -62f),
                poly(7f, -58f, -62f, -58f, -110f, -12f, -110f, -12f, -62f),
                poly(7f, 0f, -62f, 0f, -110f, 46f, -110f, 46f, -62f),
                poly(7f, 58f, -62f, 58f, -110f, 92f, -110f, 112f, -62f),
            ),
            82f, -74f, 0f, -26f, 121f, -24f, -125f, -28f,
        ),
        Body.RACER to Shape(
            poly(12f, -128f, 10f, -132f, -46f, -62f, -52f, -38f, -100f, 22f, -100f, 62f, -48f, 126f, -26f, 138f, 10f),
            listOf(poly(6f, -43f, -50f, -27f, -91f, 18f, -91f, 47f, -50f)),
            4f, -61f, 0f, -22f, 120f, -14f, -125f, -26f,
        ),
        Body.TRACTOR to Shape(
            poly(9f, -88f, 6f, -88f, -58f, 0f, -58f, 100f, -62f, 114f, -50f, 114f, -8f, 50f, 6f),
            listOf(poly(6f, -80f, -58f, -70f, -122f, -4f, -122f, 6f, -58f)),
            -34f, -76f, 58f, -34f, 110f, -40f, -86f, -44f, arches = false,
        ),
        Body.MOTORCYCLE to Shape(
            poly(9f, -80f, -52f, -30f, -46f, -6f, -64f, 34f, -68f, 50f, -52f, 28f, -18f, -26f, -14f, -48f, -36f),
            emptyList(), 0f, -122f, 10f, -40f, 58f, -66f, -78f, -44f, arches = false,
        ),
        Body.POLICE to Shape(
            poly(10f, -126f, 10f, -129f, -46f, -70f, -54f, -46f, -106f, 28f, -106f, 58f, -54f, 118f, -44f, 128f, 10f),
            listOf(poly(6f, -56f, -56f, -39f, -98f, -10f, -98f, -10f, -56f), poly(6f, 0f, -56f, 0f, -98f, 24f, -98f, 46f, -56f)),
            18f, -68f, 0f, -26f, 119f, -26f, -123f, -28f,
        ),
        Body.AMBULANCE to Shape(
            poly(12f, -130f, 10f, -130f, -120f, 60f, -120f, 88f, -110f, 112f, -60f, 130f, -46f, 130f, 10f),
            listOf(poly(6f, 52f, -60f, 52f, -106f, 82f, -106f, 102f, -60f)),
            74f, -72f, 0f, -24f, 121f, -26f, -125f, -26f,
        ),
        Body.EXCAVATOR to Shape(
            poly(9f, -114f, 10f, -114f, -60f, -54f, -60f, -54f, -130f, 12f, -130f, 22f, -52f, 108f, -46f, 118f, 10f),
            listOf(poly(6f, -42f, -58f, -42f, -118f, 4f, -118f, 11f, -58f)),
            -18f, -76f, 0f, -24f, 111f, -24f, -111f, -28f,
        ),
        Body.RIDE_ON to Shape(
            Path().apply {
                moveTo(-104f, 10f)
                cubicTo(-122f, -40f, -84f, -56f, -58f, -44f)
                cubicTo(-36f, -34f, -14f, -34f, 6f, -44f)
                cubicTo(24f, -76f, 62f, -78f, 92f, -60f)
                cubicTo(118f, -46f, 124f, -14f, 116f, 10f)
                close()
            },
            emptyList(), 0f, -122f, 44f, -48f, 113f, -30f, -106f, -22f,
        ),
        Body.TOW to Shape(
            poly(9f, -132f, 10f, -132f, -42f, 6f, -42f, 6f, -114f, 72f, -114f, 96f, -56f, 122f, -48f, 128f, 10f),
            listOf(poly(6f, 20f, -56f, 20f, -102f, 64f, -102f, 82f, -56f)),
            44f, -66f, 0f, -22f, 119f, -24f, -126f, -22f,
        ),
        Body.TRANSPORTER to Shape(cab(), listOf(cabWindow()), 80f, -72f, 4f, -30f, 118f, -24f, -128f, -30f),
        Body.MIXER to Shape(cab(), listOf(cabWindow()), 80f, -72f, -54f, -76f, 118f, -24f, -128f, -4f),
        Body.TRUCK to Shape(cab(), listOf(cabWindow()), 80f, -72f, -54f, -68f, 118f, -24f, -128f, -4f),
        Body.GARBAGE to Shape(cab(), listOf(cabWindow()), 80f, -72f, -46f, -66f, 118f, -24f, -128f, -4f),
        Body.FIRE to Shape(
            poly(9f, -132f, 10f, -132f, -90f, 38f, -90f, 38f, -114f, 102f, -114f, 124f, -60f, 130f, 10f),
            listOf(poly(6f, 56f, -60f, 56f, -102f, 94f, -102f, 110f, -60f)),
            80f, -72f, 0f, -22f, 121f, -24f, -127f, -24f,
        ),
    )

    private val drum = poly(26f, -134f, -44f, -112f, -112f, -40f, -136f, 26f, -104f, 28f, -34f, -40f, -14f, -110f, -18f)

    private fun cab() = poly(10f, 38f, 10f, 38f, -114f, 96f, -114f, 118f, -60f, 128f, 10f)
    private fun cabWindow() = poly(6f, 54f, -60f, 54f, -102f, 88f, -102f, 106f, -60f)

    /** Hier sitzt das Dach-Extra. */
    private val roofs = mapOf(
        Body.PICKUP to (16f to -103f), Body.BEETLE to (-8f to -112f), Body.JEEP to (-40f to -112f), Body.BUS to (-20f to -128f),
        Body.RACER to (-8f to -100f), Body.TRACTOR to (-40f to -134f), Body.MOTORCYCLE to (0f to -144f), Body.POLICE to (-8f to -120f),
        Body.AMBULANCE to (-68f to -120f), Body.EXCAVATOR to (-20f to -130f), Body.RIDE_ON to (0f to -144f), Body.MIXER to (67f to -114f), Body.TRANSPORTER to (67f to -114f), Body.TOW to (40f to -127f), Body.TRUCK to (-50f to -126f), Body.GARBAGE to (-40f to -122f), Body.FIRE to (-60f to -118f),
    )

    /** Beim Motorrad sitzt das Extra auf dem Hut. */
    private fun roofY(car: CarConfig) =
        if (car.body.open) -122f - DriverPainter.top(car.hat) + 1f else roofs.getValue(car.body).second

    /** Genaue Höhe vom Boden bis zum Dach, ohne Extra. */
    fun roofHeight(car: CarConfig) = axleHeight(car) - roofY(car)

    /**
     * Dach-Extra, steht mittig auf ([x], [y]) und ist etwa 60 hoch. Es dreht sich mit dem Weg [roll], bei voller Fahrt
     * auf ebener Strecke höchstens gut dreimal in der Sekunde: Schneller flimmert es, und kleine Kinder können nicht mehr folgen.
     */
    fun extra(c: Canvas, extra: Extra, x: Float, y: Float, s: Float, roll: Float = 0f) {
        c.save()
        c.translate(x, y)
        c.scale(s, s)
        when (extra) {
            Extra.NONE -> Unit
            Extra.FLAG -> {
                val wave = 5f * sin(roll / 28f)
                c.drawLine(8f, 0f, 8f, -62f, Pen.line(INK, 8f))
                tmp.rewind()
                tmp.moveTo(8f, -62f)
                tmp.quadTo(-16f, -66f + wave, -44f, -46f + wave)
                tmp.quadTo(-16f, -40f + wave, 8f, -30f)
                tmp.close()
                Pen.shape(c, tmp, 0xFFFF8A2B.toInt())
            }
            Extra.PROPELLER -> {
                c.drawLine(0f, 0f, 0f, -34f, Pen.line(INK, 9f))
                rotor(c, -40f, 50f, roll / 45f, RED, GOLD, BLUE)
            }
            Extra.PINWHEEL -> {
                c.drawLine(0f, 0f, 0f, -36f, Pen.line(INK, 9f))
                c.save()
                c.translate(0f, -38f)
                c.rotate(roll * 1.1f)
                for (color in intArrayOf(RED, GOLD, BLUE, GREEN)) {
                    tmp.rewind()
                    tmp.moveTo(0f, 0f)
                    tmp.lineTo(0f, -29f)
                    tmp.quadTo(20f, -27f, 17f, -13f)
                    tmp.close()
                    Pen.shape(c, tmp, color, 4f)
                    c.rotate(90f)
                }
                c.restore()
                Pen.circle(c, 0f, -38f, 5f, WHITE, 4f)
            }
            Extra.RADAR -> {
                c.drawLine(0f, 0f, 0f, -18f, Pen.line(INK, 10f))
                Pen.box(c, -14f, -8f, 14f, 0f, 3f, 0xFF7D868E.toInt(), 4f)
                // Die Schüssel dreht sich um den Mast: von vorn sieht man hinein, von hinten auf den Rücken.
                val front = cos(roll / 70f)
                val side = sin(roll / 70f)
                val w = 5f + 23f * kotlin.math.abs(front)
                if (front <= 0f) receiver(c, side)
                oval.set(-w - 5f * side, -66f, w - 5f * side, -16f)
                c.drawOval(oval, Pen.fill(if (front > 0f) WHITE else 0xFF9AA2A9.toInt()))
                c.drawOval(oval, Pen.line(INK, 5f))
                if (front > 0f) {
                    oval.inset(w * 0.4f, 10f)
                    c.drawOval(oval, Pen.line(0xFFB9C1C7.toInt(), 3f))
                    receiver(c, side)
                }
            }
            Extra.ROCKET -> {
                for (x in intArrayOf(-16, 16)) c.drawLine(x.toFloat(), 0f, x.toFloat(), -14f, Pen.line(INK, 8f))
                // Die Flamme flackert beim Fahren.
                val flame = 20f + 7f * sin(roll / 26f) + 4f * sin(roll / 11f)
                for ((color, k) in listOf(0xFFFF8A1F.toInt() to 1f, GOLD to 0.55f)) {
                    tmp.rewind()
                    tmp.moveTo(-34f, -28f - 10f * k)
                    tmp.quadTo(-38f - flame * k, -28f - 6f * k, -40f - flame * k, -28f)
                    tmp.quadTo(-38f - flame * k, -28f + 6f * k, -34f, -28f + 10f * k)
                    tmp.close()
                    Pen.shape(c, tmp, color, if (k == 1f) 4f else 0f)
                }
                for (side in intArrayOf(-1, 1)) {
                    tmp.rewind()
                    tmp.moveTo(-12f, -28f + side * 12f)
                    tmp.lineTo(-38f, -28f + side * 24f)
                    tmp.lineTo(-32f, -28f + side * 8f)
                    tmp.close()
                    Pen.shape(c, tmp, BLUE, 4f)
                }
                tmp.rewind()
                tmp.moveTo(-34f, -40f)
                tmp.lineTo(12f, -42f)
                tmp.quadTo(38f, -40f, 50f, -28f)
                tmp.quadTo(38f, -16f, 12f, -14f)
                tmp.lineTo(-34f, -16f)
                tmp.close()
                Pen.shape(c, tmp, WHITE, 0f)
                c.save()
                c.clipPath(tmp)
                c.drawRect(24f, -50f, 60f, 0f, Pen.fill(RED))
                c.restore()
                c.drawPath(tmp, Pen.line(INK, 5f))
                Pen.circle(c, 6f, -28f, 7f, 0xFF7FD4FF.toInt(), 4f)
            }
            Extra.HELICOPTER -> {
                c.drawLine(-20f, -2f, 26f, -2f, Pen.line(INK, 6f))
                for (x in intArrayOf(-8, 14)) c.drawLine(x.toFloat(), -4f, x.toFloat(), -14f, Pen.line(INK, 5f))
                tmp.rewind()
                tmp.moveTo(-10f, -36f)
                tmp.lineTo(-52f, -36f)
                tmp.lineTo(-52f, -29f)
                tmp.lineTo(-8f, -18f)
                tmp.close()
                Pen.shape(c, tmp, GOLD, 4f)
                oval.set(-20f, -44f, 32f, -8f)
                c.drawOval(oval, Pen.fill(GOLD))
                c.save()
                c.clipRect(9f, -50f, 40f, -22f)
                c.drawOval(oval, Pen.fill(0xFFC8ECFA.toInt()))
                c.restore()
                c.drawLine(9f, -42f, 9f, -22f, Pen.line(INK, 4f))
                c.drawLine(9f, -22f, 29f, -22f, Pen.line(INK, 4f))
                c.drawOval(oval, Pen.line(INK, 5f))
                c.drawLine(4f, -44f, 4f, -54f, Pen.line(INK, 6f))
                c.save()
                c.translate(4f, 0f)
                rotor(c, -56f, 48f, roll / 45f, RED, BLUE)
                c.restore()
                c.save()
                c.translate(-52f, -34f)
                c.rotate(roll * 1.3f)
                c.drawLine(0f, 0f, 0f, -13f, Pen.line(RED, 6f))
                c.drawLine(0f, 0f, 0f, 13f, Pen.line(BLUE, 6f))
                c.restore()
                c.drawCircle(-52f, -34f, 4f, Pen.fill(INK))
            }
            Extra.FERRIS_WHEEL -> {
                c.drawLine(-20f, 0f, 0f, -36f, Pen.line(INK, 7f))
                c.drawLine(20f, 0f, 0f, -36f, Pen.line(INK, 7f))
                val colors = intArrayOf(RED, GOLD, BLUE, GREEN, 0xFFF46BAF.toInt(), 0xFFFF8A2B.toInt())
                val turn = roll / 80f
                c.drawCircle(0f, -38f, 25f, Pen.line(INK, 6f))
                c.drawCircle(0f, -38f, 25f, Pen.line(WHITE, 2.5f))
                for (i in colors.indices) {
                    val a = turn + i * PI.toFloat() / 3
                    c.drawLine(0f, -38f, 25f * cos(a), -38f + 25f * sin(a), Pen.line(INK, 3f))
                }
                // Die Gondeln hängen immer gerade.
                for ((i, color) in colors.withIndex()) {
                    val a = turn + i * PI.toFloat() / 3
                    val gx = 25f * cos(a)
                    val gy = -38f + 25f * sin(a)
                    Pen.box(c, gx - 7f, gy - 1f, gx + 7f, gy + 9f, 4f, color, 3.5f)
                }
                Pen.circle(c, 0f, -38f, 5f, WHITE, 4f)
            }
            Extra.CAROUSEL -> {
                val colors = intArrayOf(RED, BLUE, GREEN, 0xFFFF8A2B.toInt(), 0xFF8E55D6.toInt())
                val turn = roll / 70f
                Pen.box(c, -36f, -7f, 36f, 0f, 4f, 0xFFF46BAF.toInt(), 4f)
                // Erst die Figuren hinten, dann der Mast, dann die vorderen.
                for (near in listOf(false, true)) {
                    for ((i, color) in colors.withIndex()) {
                        val a = turn + i * 2 * PI.toFloat() / colors.size
                        if (sin(a) > 0f != near) continue
                        val px = 28f * cos(a)
                        val py = -21f + 3f * sin(a) + 3f * sin(turn * 2f + i * 2f)
                        c.drawLine(px, -44f, px, -7f, Pen.line(INK, 3f))
                        Pen.circle(c, px, py, if (near) 7.5f else 6f, color, 3.5f)
                    }
                    if (!near) {
                        c.drawLine(0f, -7f, 0f, -46f, Pen.line(INK, 12f))
                        c.drawLine(0f, -7f, 0f, -46f, Pen.line(GOLD, 5f))
                    }
                }
                tmp.rewind()
                tmp.moveTo(-38f, -42f)
                tmp.lineTo(0f, -66f)
                tmp.lineTo(38f, -42f)
                tmp.close()
                Pen.shape(c, tmp, WHITE, 0f)
                c.save()
                c.clipPath(tmp)
                // Die Streifen des Daches wandern mit den Figuren und werden zum Rand hin schmaler.
                for (i in 0 until 6) {
                    val from = turn + i * PI.toFloat() / 3
                    val to = from + PI.toFloat() / 6
                    if (sin((from + to) / 2) < -0.26f) continue
                    val left = if (sin(from) > 0f) 38f * cos(from) else if (cos(from) > 0f) 38f else -38f
                    val right = if (sin(to) > 0f) 38f * cos(to) else if (cos(to) > 0f) 38f else -38f
                    stripe.rewind()
                    stripe.moveTo(0f, -66f)
                    stripe.lineTo(left, -42f)
                    stripe.lineTo(right, -42f)
                    stripe.close()
                    c.drawPath(stripe, Pen.fill(RED))
                }
                c.restore()
                c.drawPath(tmp, Pen.line(INK, 5f))
                Pen.circle(c, 0f, -66f, 4.5f, GOLD, 3.5f)
            }
            Extra.SURFBOARD -> {
                for (px in intArrayOf(-26, 26)) c.drawLine(px.toFloat(), 0f, px.toFloat(), -12f, Pen.line(INK, 8f))
                oval.set(-68f, -30f, 68f, -8f)
                c.drawOval(oval, Pen.fill(0xFF22BFC0.toInt()))
                c.drawLine(-50f, -19f, 50f, -19f, Pen.line(WHITE, 6f))
                c.drawOval(oval, Pen.line(INK, 5f))
            }
            Extra.GIFT -> {
                Pen.box(c, -24f, -40f, 24f, 0f, 5f, 0xFFF46BAF.toInt())
                c.drawLine(0f, -38f, 0f, -2f, Pen.line(GOLD, 9f))
                c.drawLine(-22f, -22f, 22f, -22f, Pen.line(GOLD, 9f))
                // Schleife: zwei Bänder mit Enden, zwei Schlaufen und der Knoten in der Mitte
                for (side in intArrayOf(-1, 1)) {
                    tmp.rewind()
                    tmp.moveTo(0f, -44f)
                    tmp.quadTo(side * 13f, -40f, side * 21f, -25f)
                    tmp.lineTo(side * 13f, -27f)
                    tmp.lineTo(side * 9f, -20f)
                    tmp.quadTo(side * 7f, -34f, 0f, -40f)
                    tmp.close()
                    Pen.shape(c, tmp, GOLD, 3.5f)
                }
                Pen.bow(c, 0f, -44f, 1f, GOLD, 0xFFC98A12.toInt(), 4f)
            }
            Extra.DUCK -> {
                tmp.rewind()
                tmp.moveTo(-40f, -34f)
                tmp.cubicTo(-34f, 6f, 30f, 8f, 32f, -20f)
                tmp.cubicTo(20f, -34f, -14f, -14f, -40f, -34f)
                tmp.close()
                Pen.shape(c, tmp, 0xFFFFD43B.toInt())
                Pen.box(c, 28f, -48f, 48f, -38f, 5f, 0xFFFF8A2B.toInt(), 4f)
                Pen.circle(c, 16f, -44f, 18f, 0xFFFFD43B.toInt())
                c.drawCircle(21f, -49f, 3.5f, Pen.fill(INK))
            }
            Extra.BUNNY -> for (side in intArrayOf(-1, 1)) {
                c.save()
                c.rotate(side * (12f + 4f * sin(roll / 40f)))
                oval.set(side * 13f - 11f, -64f, side * 13f + 11f, 2f)
                c.drawOval(oval, Pen.fill(WHITE))
                c.drawOval(oval, Pen.line(INK, 5f))
                oval.set(side * 13f - 5f, -52f, side * 13f + 5f, -12f)
                c.drawOval(oval, Pen.fill(0xFFFF9CCB.toInt()))
                c.restore()
            }
            Extra.CROWN -> {
                tmp.rewind()
                tmp.moveTo(-30f, 0f)
                tmp.lineTo(-36f, -38f)
                tmp.lineTo(-16f, -20f)
                tmp.lineTo(0f, -48f)
                tmp.lineTo(16f, -20f)
                tmp.lineTo(36f, -38f)
                tmp.lineTo(30f, 0f)
                tmp.close()
                Pen.shape(c, tmp, GOLD)
                for ((px, color) in listOf(-17f to 0xFFE5382E.toInt(), 0f to 0xFF2F86E0.toInt(), 17f to 0xFF43B649.toInt())) Pen.circle(c, px, -10f, 5f, color, 3f)
            }
        }
        c.restore()
    }

    /** Drehflügel in der Höhe [y], von der Seite gesehen: Die Blätter laufen vorn und hinten um die Nabe herum. */
    private fun rotor(c: Canvas, y: Float, length: Float, angle: Float, vararg colors: Int) {
        for (near in listOf(false, true)) {
            for ((i, color) in colors.withIndex()) {
                val a = angle + i * 2 * PI.toFloat() / colors.size
                if (sin(a) > 0f != near) continue
                blade.rewind()
                blade.moveTo(2f, -5f)
                blade.quadTo(length * 0.6f, -17f, length, -8f)
                blade.quadTo(length * 1.06f, 0f, length, 8f)
                blade.quadTo(length * 0.6f, 17f, 2f, 5f)
                blade.close()
                tilt.setRotate(Math.toDegrees(a.toDouble()).toFloat())
                tilt.postScale(1f, 0.34f)
                tilt.postTranslate(0f, y)
                blade.transform(tilt)
                Pen.shape(c, blade, color, 4f)
            }
            if (!near) Pen.circle(c, 0f, y, 6.5f, WHITE, 4f)
        }
    }

    /** Empfänger vor der Satellitenschüssel. */
    private fun receiver(c: Canvas, side: Float) {
        c.drawLine(-5f * side, -41f, 27f * side, -44f, Pen.line(INK, 4f))
        Pen.circle(c, 27f * side, -44f, 6f, RED, 4f)
    }

    /**
     * Lichtkegel der Scheinwerfer ab ([x], [y]). Er wird nach vorn breiter und schwächer und reicht
     * auch auf dem breitesten Bildschirm über den Rand hinaus, hat also nirgends ein Ende.
     */
    private fun beam(c: Canvas, x: Float, y: Float) {
        c.save()
        c.translate(x, y)
        for ((up, down) in BEAMS) {
            tmp.rewind()
            tmp.moveTo(0f, -7f)
            tmp.lineTo(BEAM, -7f - BEAM * up)
            tmp.lineTo(BEAM, 7f + BEAM * down)
            tmp.lineTo(0f, 7f)
            tmp.close()
            c.drawPath(tmp, glow)
        }
        c.restore()
    }

    private const val RED = 0xFFE5382E.toInt()
    private const val BLUE = 0xFF2F86E0.toInt()
    private const val GREEN = 0xFF43B649.toInt()
    private const val BEAM = 3000f

    /** Steigung nach oben und unten: Mehrere Kegel übereinander ergeben eine helle Mitte und weiche Ränder. */
    private val BEAMS = listOf(0.12f to 0.21f, 0.10f to 0.185f, 0.08f to 0.16f, 0.06f to 0.135f, 0.04f to 0.11f)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, BEAM, 0f, intArrayOf(0x28FFF1A0, 0x18FFF1A0, 0x0EFFF1A0, 0x00FFF1A0), floatArrayOf(0f, 0.15f, 0.5f, 1f), Shader.TileMode.CLAMP,
        )
    }
    private val blade = Path()
    private val stripe = Path()
    private val tilt = Matrix()
    private val tmp = Path()
    private val rect = RectF()
    private val oval = RectF()

    private fun rearRadius(car: CarConfig) = if (car.body == Body.TRACTOR) car.wheel.radius * 0.6f + 34f else car.wheel.radius
    private fun frontRadius(car: CarConfig) = if (car.body == Body.TRACTOR) car.wheel.radius * 0.4f + 18f else car.wheel.radius
    private fun axleHeight(car: CarConfig) =
        if (car.body == Body.TRACTOR) rearRadius(car) + 2f else car.wheel.radius + car.wheel.gap

    /** Höhe des Autos über dem Boden, ungefähr. */
    fun height(car: CarConfig) = axleHeight(car) + 128f

    /**
     * @param roll zurückgelegter Weg für die Raddrehung
     * @param bob So weit federt die Karosserie ein (positiv = nach unten)
     * @param pitch Nicken der Karosserie in Grad
     * @param lights Nachts leuchten die Scheinwerfer
     * @param scale Vergrößerung, mit der das Auto zu sehen ist, für scharfe Bilder
     */
    fun draw(c: Canvas, car: CarConfig, roll: Float = 0f, bob: Float = 0f, pitch: Float = 0f, lights: Boolean = false, scale: Float = 1f) {
        val axle = axleHeight(car)
        val rear = rearRadius(car)
        val front = frontRadius(car)

        // Fahrwerk
        if (car.body == Body.MOTORCYCLE) {
            motorcycleFrame(c, -rear, -axle + bob)
        } else if (car.wheel.gap > 0f || car.body == Body.TRACTOR) {
            c.drawLine(-AXLE, -rear, AXLE, -front, Pen.line(INK, 15f))
            c.drawLine(-AXLE, -rear, AXLE, -front, Pen.line(0xFF9AA2A9.toInt(), 6f))
            if (car.wheel.gap > 6f && car.body != Body.TRACTOR) {
                spring(c, -AXLE + 26f, -rear + 4f, -axle + bob - 4f)
                spring(c, AXLE - 26f, -front + 4f, -axle + bob - 4f)
            }
        }
        c.save()
        c.translate(0f, -axle + bob)
        c.rotate(pitch)
        if (lights && Scenery.world == World.NIGHT) {
            val shape = shapes.getValue(car.body)
            beam(c, shape.lightX, shape.lightY)
        }
        if (car.body == Body.MIXER) body(c, car, roll) // Die Trommel dreht sich stufenlos, das lohnt kein Bild.
        else {
            val flash = car.body in FLASHING && flashesLeft(roll)
            // Reifen und Dach-Extra gehören nicht zum Bild, also auch nicht zu seinem Namen.
            val look = car.copy(wheel = Wheel.NORMAL, extra = Extra.NONE)
            Pen.sprite(c, look to flash, -165f, -180f, 165f, 65f, scale) { body(it, car, roll) }
        }
        if (car.body == Body.EXCAVATOR) arm(c, car.color.argb, roll)
        val narrow = car.extra == Extra.SURFBOARD && (car.body.open || car.body == Body.PICKUP || car.body == Body.EXCAVATOR || car.body == Body.MIXER ||
            car.body == Body.TRANSPORTER || car.body == Body.TOW)
        extra(c, car.extra, roofs.getValue(car.body).first, roofY(car), if (narrow) 0.78f else 1f, roll)
        c.restore()
        wheel(c, car.wheel, -AXLE, -rear, rear, roll, scale)
        wheel(c, car.wheel, AXLE, -front, front, roll, scale)
    }

    private fun spring(c: Canvas, x: Float, bottom: Float, top: Float) {
        c.drawLine(x, bottom, x, top, Pen.line(INK, 14f))
        val n = 4
        for (i in 0..n) {
            val y = bottom + (top - bottom) * i / n
            c.drawLine(x - 7f, y, x + 7f, y - 3f, Pen.line(0xFFC9D0D5.toInt(), 4f))
        }
    }

    private val garbageBox = poly(12f, -112f, -12f, -112f, -122f, 32f, -122f, 32f, -12f)
    private val garbageHopper = poly(9f, -108f, -6f, -108f, -116f, -122f, -112f, -142f, -52f, -138f, -6f)

    /** Gabel und Schwinge; [wheelY] ist die Achse, [bodyY] die Höhe der Karosserie. */
    private fun motorcycleFrame(c: Canvas, wheelY: Float, bodyY: Float) {
        for ((color, width) in listOf(INK to 15f, 0xFFB9C1C7.toInt() to 6f)) {
            c.drawLine(-AXLE, wheelY, -14f, bodyY - 22f, Pen.line(color, width))
            c.drawLine(AXLE, wheelY, 44f, bodyY - 76f, Pen.line(color, width))
        }
        Pen.circle(c, 2f, bodyY - 12f, 19f, 0xFF7D868E.toInt())
        c.drawLine(2f, bodyY + 2f, -62f, bodyY - 6f, Pen.line(INK, 14f))
        c.drawLine(2f, bodyY + 2f, -62f, bodyY - 6f, Pen.line(0xFFC9D0D5.toInt(), 6f))
    }

    private fun rider(c: Canvas, headX: Float, headY: Float, car: CarConfig) {
        c.drawLine(44f, -76f, 34f, -88f, Pen.line(INK, 9f))
        for ((color, grow) in listOf(INK to 8f, 0xFF3F6FB5.toInt() to 0f)) {
            c.drawLine(-32f, -56f, 6f, -42f, Pen.line(color, 15f + grow))
            c.drawLine(6f, -42f, 0f, -10f, Pen.line(color, 13f + grow))
        }
        for ((color, grow) in listOf(INK to 8f, 0xFFFF8A3D.toInt() to 0f)) {
            c.drawLine(-30f, -64f, -12f, -96f, Pen.line(color, 24f + grow))
            c.drawLine(-10f, -92f, 32f, -86f, Pen.line(color, 9f + grow))
        }
        DriverPainter.head(c, car.driver, car.hat, car.hair, headX, headY)
    }

    /** Blaulicht, wechselt beim Fahren ruhig ab: höchstens dreimal je Sekunde, schnelles Blitzen kann Anfälle auslösen. */
    private fun flashLight(c: Canvas, from: Float, to: Float, y: Float, roll: Float) {
        val left = flashesLeft(roll)
        val middle = (from + to) / 2
        Pen.box(c, from, y - 14f, middle, y, 5f, if (left) 0xFF7FD4FF.toInt() else 0xFF1F5FD0.toInt(), 4f)
        Pen.box(c, middle, y - 14f, to, y, 5f, if (left) 0xFF1F5FD0.toInt() else 0xFF7FD4FF.toInt(), 4f)
    }

    val FLASHING = setOf(Body.POLICE, Body.AMBULANCE, Body.FIRE)

    /** Nach dieser Strecke wechselt das Blaulicht, auch bergab mit Vollgas höchstens dreimal je Sekunde. */
    const val FLASH_WAY = 400f

    private fun flashesLeft(roll: Float) = Math.floorMod((roll / FLASH_WAY).toInt(), 2) == 0

    private fun ladder(c: Canvas) {
        for ((color, width) in listOf(INK to 11f, 0xFFD5DADD.toInt() to 4f)) {
            for (x in -120..20 step 28) c.drawLine(x.toFloat(), -116f, x.toFloat(), -98f, Pen.line(color, width))
            for (y in intArrayOf(-116, -98)) c.drawLine(-138f, y.toFloat(), 28f, y.toFloat(), Pen.line(color, width))
        }
    }

    private fun body(c: Canvas, car: CarConfig, roll: Float) {
        val shape = shapes.getValue(car.body)
        val color = car.color.argb
        when (car.body) {
            Body.PICKUP -> pipe(c, -48f, -42f, -116f)
            Body.RACER -> {
                c.drawLine(-108f, -44f, -114f, -74f, Pen.line(INK, 11f))
                Pen.box(c, -142f, -86f, -84f, -72f, 6f, color)
            }
            Body.JEEP -> {
                Pen.circle(c, -128f, -30f, 27f, 0xFF45494D.toInt())
                c.drawLine(-104f, -50f, -104f, -106f, Pen.line(INK, 11f))
                c.drawLine(-31f, -50f, -31f, -106f, Pen.line(INK, 11f))
                c.drawLine(28f, -104f, 47f, -50f, Pen.line(INK, 11f))
            }
            Body.TRACTOR -> pipe(c, 62f, -58f, -112f)
            Body.TRUCK -> {
                Pen.box(c, -132f, -14f, 60f, 6f, 4f, 0xFF62676C.toInt())
                Pen.box(c, -136f, -126f, 32f, -12f, 8f, 0xFFF4F1E8.toInt(), 6f)
                c.drawRect(-133f, -32f, 29f, -22f, Pen.fill(color))
            }
            Body.TOW -> {
                // Kran mit Seil und Haken
                for ((ink, width) in listOf(INK to 20f, 0xFFC9D0D5.toInt() to 9f)) {
                    c.drawLine(-52f, -42f, -70f, -82f, Pen.line(ink, width))
                    c.drawLine(-6f, -42f, -112f, -112f, Pen.line(ink, width))
                }
                c.drawLine(-114f, -108f, -114f, -76f, Pen.line(INK, 5f))
                rect.set(-125f, -76f, -103f, -54f)
                c.drawArc(rect, -90f, 250f, false, Pen.line(INK, 10f))
                c.drawArc(rect, -90f, 250f, false, Pen.line(0xFFFFC928.toInt(), 4f))
                Pen.circle(c, -114f, -112f, 8f, 0xFFFFC928.toInt(), 4f)
                Pen.box(c, 28f, -127f, 52f, -112f, 5f, 0xFFFF9A2E.toInt())
            }
            Body.TRANSPORTER -> {
                for (x in floatArrayOf(-130f, -52f, 26f)) c.drawLine(x, -46f, x, -88f, Pen.line(INK, 9f))
                miniCar(c, -92f, -49f, 0xFFFFD43B.toInt())
                miniCar(c, -13f, -49f, 0xFF62C462.toInt())
                miniCar(c, -92f, -92f, 0xFF5AA9F0.toInt())
                miniCar(c, -13f, -92f, 0xFFFF7FB0.toInt())
                Pen.box(c, -138f, -94f, 34f, -84f, 4f, 0xFFC9D0D5.toInt(), 4.5f)
                Pen.box(c, -138f, -50f, 60f, -8f, 7f, color, 6f)
            }
            Body.MIXER -> {
                Pen.box(c, -132f, -14f, 60f, 6f, 4f, 0xFF62676C.toInt())
                Pen.box(c, -138f, -124f, -112f, -96f, 5f, 0xFF7D868E.toInt())
                c.drawPath(drum, Pen.fill(color))
                c.save()
                c.clipPath(drum)
                // Die Trommel dreht sich beim Fahren.
                val shift = Math.floorMod((roll * 0.5f).toInt(), 56)
                for (i in -4..3) c.drawLine(i * 56f + shift, -150f, i * 56f + shift - 60f, 0f, Pen.line(0xB3FFFFFF.toInt(), 15f))
                c.restore()
                c.drawPath(drum, Pen.line(INK, 6f))
            }
            Body.GARBAGE -> {
                Pen.box(c, -132f, -14f, 60f, 6f, 4f, 0xFF62676C.toInt())
                Pen.shape(c, garbageBox, color, 6f)
                for (x in intArrayOf(-92, 0)) c.drawLine(x.toFloat(), -114f, x.toFloat(), -20f, Pen.line(0x40000000, 7f))
                Pen.shape(c, garbageHopper, 0xFF7D868E.toInt())
            }
            else -> Unit
        }

        // Stoßstangen
        if (car.body != Body.TRACTOR && !car.body.open) {
            val nose = if (car.body == Body.RACER) 6f else 0f
            Pen.box(c, -138f, -8f, -108f, 12f, 7f, 0xFFB9C1C7.toInt())
            Pen.box(c, 106f + nose, -8f, 136f + nose, 12f, 7f, 0xFFB9C1C7.toInt())
        }
        val glassBehind = car.body == Body.JEEP || car.body == Body.TRACTOR
        if (glassBehind) windows(c, shape, car)

        c.drawPath(shape.hull, Pen.fill(color))
        c.save()
        c.clipPath(shape.hull)
        c.drawRect(-150f, -12f, 150f, 20f, Pen.fill(0x26000000))
        c.save()
        c.translate(1f, 7f)
        c.drawPath(shape.hull, Pen.line(0x70FFFFFF, 6f))
        c.restore()
        when (car.body) {
            Body.POLICE -> c.drawRect(-34f, -120f, 54f, 20f, Pen.fill(WHITE))
            Body.AMBULANCE -> c.drawRect(-150f, -130f, 40f, -44f, Pen.fill(WHITE))
            Body.FIRE -> c.drawRect(-150f, -46f, 150f, -37f, Pen.fill(WHITE))
            else -> Unit
        }
        if (car.sticker == Sticker.STRIPES) {
            c.drawRect(-150f, shape.stickerY - 13f, 150f, shape.stickerY - 1f, Pen.fill(WHITE))
            c.drawRect(-150f, shape.stickerY + 5f, 150f, shape.stickerY + 11f, Pen.fill(WHITE))
        }
        if (shape.arches) {
            Pen.circle(c, -AXLE, 0f, 40f, 0xFF3A3D42.toInt())
            Pen.circle(c, AXLE, 0f, 40f, 0xFF3A3D42.toInt())
        }
        c.restore()
        c.drawPath(shape.hull, Pen.line(INK, 6f))
        if (!glassBehind) windows(c, shape, car)

        when (car.body) {
            Body.JEEP -> Pen.box(c, -112f, -112f, 36f, -99f, 6f, color)
            Body.TRACTOR -> {
                Pen.box(c, -88f, -134f, 10f, -119f, 7f, color)
                for (x in intArrayOf(82, 94)) c.drawLine(x.toFloat(), -48f, x.toFloat(), -20f, Pen.line(INK, 4f))
                oval.set(-AXLE - 52f, -54f, -AXLE + 52f, 50f)
                c.drawArc(oval, 190f, 150f, false, Pen.line(INK, 20f))
                c.drawArc(oval, 190f, 150f, false, Pen.line(color, 10f))
            }
            Body.MOTORCYCLE -> rider(c, shape.driverX, shape.driverY, car)
            Body.RIDE_ON -> {
                c.drawLine(46f, -66f, 34f, -90f, Pen.line(INK, 11f))
                c.drawLine(28f, -98f, 42f, -80f, Pen.line(INK, 11f))
                rider(c, shape.driverX, shape.driverY, car)
            }
            Body.POLICE -> {
                c.drawLine(-5f, -52f, -5f, 4f, Pen.line(INK, 4f))
                flashLight(c, -36f, 20f, -106f, roll)
            }
            Body.AMBULANCE -> {
                Pen.heart(c, -46f, -82f, 21f, 0xFFE5382E.toInt(), 5f)
                flashLight(c, 0f, 52f, -120f, roll)
            }
            Body.GARBAGE -> Pen.box(c, 56f, -126f, 80f, -114f, 5f, 0xFFFF9A2E.toInt())
            Body.FIRE -> {
                for (x in intArrayOf(-120, -72, -24)) Pen.box(c, x + 0f, -80f, x + 40f, -52f, 5f, 0xFFD5DADD.toInt(), 4f)
                ladder(c)
                flashLight(c, 50f, 92f, -114f, roll)
            }
            Body.PICKUP, Body.BEETLE -> c.drawLine(-14f, -40f, -2f, -40f, Pen.line(INK, 5f))
            else -> Unit
        }

        Pen.box(c, shape.lightX - 8f, shape.lightY - 10f, shape.lightX + 5f, shape.lightY + 9f, 6f, 0xFFFFF1A0.toInt(), 4f)
        Pen.box(c, shape.tailX - 4f, shape.tailY - 9f, shape.tailX + 6f, shape.tailY + 8f, 4f, 0xFFFF9A2E.toInt(), 4f)
        val size = when (car.body) {
            Body.MOTORCYCLE, Body.RIDE_ON -> 0.75f
            Body.TRUCK, Body.GARBAGE, Body.MIXER -> 1.6f
            else -> 1f
        }
        if (car.sticker != Sticker.STRIPES) sticker(c, car.sticker, shape.stickerX, shape.stickerY, size)
    }

    /** Kleines Auto als Ladung, steht mit den Rädern auf ([x], [y]). */
    private fun miniCar(c: Canvas, x: Float, y: Float, color: Int) {
        rect.set(x - 19f, y - 34f, x + 17f, y - 2f)
        c.drawArc(rect, 180f, 180f, true, Pen.fill(0xFFC8ECFA.toInt()))
        c.drawArc(rect, 180f, 180f, true, Pen.line(INK, 4f))
        Pen.box(c, x - 32f, y - 20f, x + 32f, y - 5f, 6f, color, 4f)
        for (dx in floatArrayOf(-18f, 18f)) Pen.circle(c, x + dx, y - 5f, 5f, 0xFFC9D0D5.toInt(), 5f)
    }

    /** Baggerarm mit Schaufel, wippt beim Fahren leicht. */
    private fun arm(c: Canvas, color: Int, roll: Float) {
        c.save()
        c.rotate(2f * sin(roll / 60f), 58f, -46f)
        for ((ink, width) in listOf(INK to 24f, color to 13f)) {
            c.drawLine(58f, -48f, 84f, -122f, Pen.line(ink, width))
            c.drawLine(84f, -122f, 128f, -82f, Pen.line(ink, width))
        }
        Pen.circle(c, 84f, -122f, 6f, 0xFFC9D0D5.toInt(), 4f)
        tmp.rewind()
        tmp.moveTo(114f, -84f)
        tmp.lineTo(144f, -80f)
        tmp.quadTo(150f, -44f, 122f, -42f)
        tmp.lineTo(104f, -56f)
        tmp.close()
        Pen.shape(c, tmp, 0xFF7D868E.toInt())
        c.restore()
    }

    private fun pipe(c: Canvas, x: Float, bottom: Float, top: Float) {
        c.drawLine(x, bottom, x, top, Pen.line(INK, 17f))
        c.drawLine(x, bottom, x, top, Pen.line(0xFFC9D0D5.toInt(), 8f))
        c.drawLine(x, top, x - 9f, top - 9f, Pen.line(INK, 17f))
        c.drawLine(x, top, x - 9f, top - 9f, Pen.line(0xFFC9D0D5.toInt(), 8f))
    }

    private fun windows(c: Canvas, shape: Shape, car: CarConfig) {
        for (w in shape.windows) {
            c.drawPath(w, Pen.fill(0xFFC8ECFA.toInt()))
            c.save()
            c.clipPath(w)
            driver(c, shape, car)
            c.restore()
            c.drawPath(w, Pen.line(INK, 5f))
        }
    }

    /** Kopf und Hut passen in jedes Fenster: Bei wenig Platz sitzt der Fahrer tiefer und wird etwas kleiner. */
    private fun driver(c: Canvas, shape: Shape, car: CarConfig) {
        val x = shape.driverX
        val needed = DriverPainter.top(car.hat) + 4f
        val room = shape.driverY - shape.windowTop
        val lower = (needed - room).coerceIn(0f, 4f)
        val s = ((room + lower) / needed).coerceIn(0.7f, 1f)
        val y = shape.driverY + lower
        Pen.box(c, x - 19f, y + 14f, x + 15f, y + 50f, 12f, 0xFFFF8A3D.toInt(), 4f)
        DriverPainter.head(c, car.driver, car.hat, car.hair, x, y, s)
    }

    /** Aufkleber mit der Mitte bei [x], [y] und der Vergrößerung [s]. */
    fun sticker(c: Canvas, sticker: Sticker, x: Float, y: Float, s: Float) {
        c.save()
        c.translate(x, y)
        c.scale(s, s)
        when (sticker) {
            Sticker.NONE -> Unit
            Sticker.FLAMES -> {
                flames(c, 1f, 0xFFFF8A1F.toInt(), 3f)
                c.translate(5f, 1f)
                flames(c, 0.62f, 0xFFFFD43B.toInt(), 0f)
            }
            Sticker.HEART -> Pen.heart(c, 0f, 0f, 15f, 0xFFFF4F7B.toInt(), 4f)
            Sticker.STAR -> Pen.star(c, 0f, 1f, 19f, 0xFFFFD43B.toInt(), 4f)
            Sticker.STRIPES -> {
                Pen.box(c, -26f, -14f, 26f, -2f, 2f, WHITE, 3f)
                Pen.box(c, -26f, 5f, 26f, 12f, 2f, WHITE, 3f)
            }
            Sticker.FLOWER -> Pen.blossom(c, 0f, 0f, 11f, WHITE, 3f)
            Sticker.LIGHTNING -> {
                tmp.rewind()
                tmp.moveTo(5f, -21f)
                tmp.lineTo(-13f, 4f)
                tmp.lineTo(-2f, 4f)
                tmp.lineTo(-6f, 21f)
                tmp.lineTo(13f, -5f)
                tmp.lineTo(2f, -5f)
                tmp.close()
                Pen.shape(c, tmp, 0xFFFFD43B.toInt(), 4f)
            }
            Sticker.NUMBER -> {
                Pen.circle(c, 0f, 0f, 18f, WHITE, 4f)
                c.drawLine(2f, -9f, 2f, 9f, Pen.line(INK, 6f))
                c.drawLine(2f, -9f, -5f, -4f, Pen.line(INK, 5f))
            }
            Sticker.SMILEY -> smiley(c, 18f)
            Sticker.PAW -> {
                Pen.circle(c, 0f, 7f, 9f, 0xFF9A6539.toInt(), 3f)
                for ((px, py) in listOf(-14f to -2f, -5f to -12f, 6f to -12f, 15f to -2f)) Pen.circle(c, px, py, 4.5f, 0xFF9A6539.toInt(), 3f)
            }
            Sticker.RAINBOW -> {
                val colors = intArrayOf(INK, 0xFFE5382E.toInt(), 0xFFFFD43B.toInt(), 0xFF43B649.toInt(), 0xFF2F86E0.toInt(), INK)
                val radii = floatArrayOf(22f, 19f, 15f, 11f, 7f, 4f)
                for (i in colors.indices) {
                    val r = radii[i]
                    oval.set(-r, 10f - r, r, 10f + r)
                    c.drawArc(oval, 180f, 180f, false, Pen.line(colors[i], if (i == 0 || i == 5) 4f else 5f))
                }
            }
        }
        c.restore()
    }

    private fun smiley(c: Canvas, r: Float) {
        Pen.circle(c, 0f, 0f, r, 0xFFFFD43B.toInt(), 4f)
        c.drawCircle(-r * 0.36f, -r * 0.24f, r * 0.13f, Pen.fill(INK))
        c.drawCircle(r * 0.36f, -r * 0.24f, r * 0.13f, Pen.fill(INK))
        oval.set(-r * 0.55f, -r * 0.5f, r * 0.55f, r * 0.58f)
        c.drawArc(oval, 25f, 130f, false, Pen.line(INK, r * 0.16f))
    }

    private fun flames(c: Canvas, s: Float, color: Int, outline: Float) {
        tmp.rewind()
        tmp.moveTo(30f * s, 13f * s)
        tmp.cubicTo(5f * s, 18f * s, -12f * s, 13f * s, -30f * s, 15f * s)
        tmp.cubicTo(-20f * s, 9f * s, -14f * s, 7f * s, -10f * s, 4f * s)
        tmp.cubicTo(-22f * s, 4f * s, -30f * s, 1f * s, -36f * s, -4f * s)
        tmp.cubicTo(-22f * s, -3f * s, -14f * s, -3f * s, -6f * s, -5f * s)
        tmp.cubicTo(-14f * s, -8f * s, -18f * s, -12f * s, -21f * s, -17f * s)
        tmp.cubicTo(-2f * s, -10f * s, 14f * s, -14f * s, 30f * s, -9f * s)
        tmp.close()
        Pen.shape(c, tmp, color, outline)
    }

    /** Reifen mit Radius [r], nach [roll] Einheiten Strecke entsprechend gedreht. */
    fun wheel(c: Canvas, type: Wheel, x: Float, y: Float, r: Float, roll: Float, scale: Float = 1f) {
        c.save()
        c.translate(x, y)
        c.rotate(roll / r * 180f / PI.toFloat())
        val edge = r + 5f
        Pen.sprite(c, type to r, -edge, -edge, edge, edge, scale) { paintWheel(it, type, r) }
        c.restore()
    }

    private fun paintWheel(c: Canvas, type: Wheel, r: Float) {
        if (type == Wheel.MONSTER) {
            // Grobe Stollen
            for (i in 0 until 14) {
                Pen.box(c, r - 9f, -5f, r + 1f, 5f, 2f, 0xFF45494D.toInt(), 5f)
                c.rotate(360f / 14)
            }
        }
        val inner = if (type == Wheel.MONSTER) r - 5f else r - 2f
        Pen.circle(c, 0f, 0f, inner, 0xFF45494D.toInt())
        c.drawCircle(0f, 0f, inner * 0.8f, Pen.line(0xFF62676C.toInt(), 3f))
        val hub = r * 0.56f
        when (type) {
            Wheel.MONSTER, Wheel.NORMAL -> {
                Pen.circle(c, 0f, 0f, hub, 0xFFC9D0D5.toInt(), 4f)
                bolts(c, hub * 0.66f, r * 0.065f)
                Pen.circle(c, 0f, 0f, r * 0.15f, 0xFFEEF1F3.toInt(), 3f)
            }
            Wheel.SPORT -> {
                Pen.circle(c, 0f, 0f, r * 0.66f, 0xFF2A2C2F.toInt(), 4f)
                for (i in 0 until 5) {
                    val a = i * 2 * PI.toFloat() / 5
                    c.drawLine(0f, 0f, cos(a) * r * 0.58f, sin(a) * r * 0.58f, Pen.line(0xFFFFC928.toInt(), r * 0.17f))
                }
                Pen.circle(c, 0f, 0f, r * 0.17f, 0xFFFFE07A.toInt(), 3f)
            }
            Wheel.STAR -> {
                Pen.circle(c, 0f, 0f, hub + 3f, 0xFF4E8FE8.toInt(), 4f)
                Pen.star(c, 0f, 0f, hub, 0xFFFFD43B.toInt(), 3f)
            }
            Wheel.FLOWER -> {
                Pen.circle(c, 0f, 0f, hub + 3f, 0xFF7CCB52.toInt(), 4f)
                Pen.blossom(c, 0f, 0f, hub * 0.55f, 0xFFFF9CCB.toInt(), 2.5f)
            }
            Wheel.DONUT -> {
                Pen.circle(c, 0f, 0f, r * 0.8f, 0xFFF48FC0.toInt(), 4f)
                val sprinkles = intArrayOf(WHITE, 0xFFFFD43B.toInt(), 0xFF6CC3F5.toInt())
                for (i in 0 until 9) {
                    val a = i * 2 * PI.toFloat() / 9
                    val d = r * if (i % 2 == 0) 0.5f else 0.62f
                    c.drawLine(cos(a) * d, sin(a) * d, cos(a + 0.2f) * d, sin(a + 0.2f) * d, Pen.line(sprinkles[i % 3], r * 0.1f))
                }
                Pen.circle(c, 0f, 0f, r * 0.24f, 0xFF45494D.toInt(), 4f)
            }
            Wheel.BALL -> {
                Pen.circle(c, 0f, 0f, r * 0.84f, WHITE, 4f)
                for (i in 0 until 5) {
                    val a = i * 2 * PI.toFloat() / 5
                    c.drawLine(cos(a) * r * 0.3f, sin(a) * r * 0.3f, cos(a) * r * 0.62f, sin(a) * r * 0.62f, Pen.line(INK, r * 0.08f))
                    c.drawCircle(cos(a) * r * 0.68f, sin(a) * r * 0.68f, r * 0.14f, Pen.fill(INK))
                }
                c.drawCircle(0f, 0f, r * 0.3f, Pen.fill(INK))
            }
            Wheel.SMILEY -> smiley(c, r * 0.76f)
            Wheel.RAINBOW -> {
                val colors = intArrayOf(
                    0xFFE5382E.toInt(), 0xFFFF9A2E.toInt(), 0xFFFFD43B.toInt(),
                    0xFF43B649.toInt(), 0xFF2F86E0.toInt(), 0xFF8E55D6.toInt(),
                )
                val big = r * 0.68f
                oval.set(-big, -big, big, big)
                colors.forEachIndexed { i, color -> c.drawArc(oval, i * 60f, 60f, true, Pen.fill(color)) }
                c.drawCircle(0f, 0f, big, Pen.line(INK, 4f))
                Pen.circle(c, 0f, 0f, r * 0.2f, WHITE, 3f)
            }
        }
    }

    private fun bolts(c: Canvas, distance: Float, r: Float) {
        for (i in 0 until 6) {
            val a = i * PI.toFloat() / 3
            c.drawCircle(cos(a) * distance, sin(a) * distance, r, Pen.fill(INK))
        }
    }

    /** Geschlossenes Vieleck mit abgerundeten Ecken. */
    private fun poly(radius: Float, vararg p: Float): Path {
        val raw = Path()
        raw.moveTo(p[0], p[1])
        for (i in 2 until p.size step 2) raw.lineTo(p[i], p[i + 1])
        raw.close()
        val paint = Paint().apply { pathEffect = CornerPathEffect(radius) }
        return Path().also { paint.getFillPath(raw, it) }
    }
}
