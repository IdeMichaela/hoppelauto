package com.github.idemichaela.hoppelauto.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.RectF
import com.github.idemichaela.hoppelauto.model.Animal
import com.github.idemichaela.hoppelauto.model.CarConfig
import com.github.idemichaela.hoppelauto.model.Hairstyle
import com.github.idemichaela.hoppelauto.model.Hat
import com.github.idemichaela.hoppelauto.model.Part
import com.github.idemichaela.hoppelauto.render.Pen.darker
import com.github.idemichaela.hoppelauto.render.Pen.mix

/** Zeichnet die Köpfe der Fahrer. Ursprung ist die Kopfmitte, Radius 17, Blick nach rechts. */
object DriverPainter {
    private val oval = RectF()
    private val path = Path()

    /** So weit ragt der Kopf mit [hat] über die Kopfmitte. Die Augen liegen immer unter dem Hutrand. */
    fun top(hat: Hat) = when (hat) {
        Hat.HELMET, Hat.CAP -> 21f
        Hat.PIRATE, Hat.NONE, Hat.HEADPHONES -> 26f
        Hat.BOW -> 29f
        Hat.BEANIE, Hat.COWBOY, Hat.CHEF -> 31f
    }

    /** Kopf des Fahrers von [car] von der Seite, die Mitte des Gesichts liegt bei [x], [y]. */
    fun head(c: Canvas, car: CarConfig, x: Float, y: Float, s: Float = 1f, hat: Hat = car.hat) {
        val hair = car.hair.argb
        c.save()
        c.translate(x, y)
        c.scale(s, s)
        when (car.animal) {
            Animal.HAMSTER -> hamster(c, hair)
            Animal.DOG -> dog(c, hair)
            Animal.DUCK -> duck(c, hair)
            Animal.CAT -> cat(c, hair)
            Animal.ROBOT -> robot(c, hair)
            null -> kid(c, car.hairstyle, car.skin.argb, hair, bare = hat == Hat.NONE || hat == Hat.BOW || hat == Hat.HEADPHONES)
        }
        hat(c, hat)
        c.restore()
    }

    /** Kopf ohne Mütze als Bild für die Werkstatt, samt Zopf oder Schnabel mittig auf ([x], [y]) mit der Kantenlänge [size]. */
    fun icon(c: Canvas, car: CarConfig, x: Float, y: Float, size: Float) {
        val look: Part = car.animal ?: car.hairstyle
        val (left, top, right, bottom) = when (look) {
            Hairstyle.LONG -> listOf(-31f, -24f, 20f, 35f)
            Hairstyle.PONYTAIL -> listOf(-39f, -24f, 20f, 19f)
            Hairstyle.BRAID -> listOf(-23f, -24f, 20f, 42f)
            Animal.DUCK -> listOf(-20f, -20f, 30f, 20f)
            Animal.DOG -> listOf(-21f, -20f, 25f, 20f)
            else -> listOf(-23f, -26f, 21f, 20f)
        }
        val s = size * 0.88f / maxOf(right - left, bottom - top, 46f)
        c.save()
        c.translate(x - (left + right) / 2 * s, y - (top + bottom) / 2 * s)
        c.scale(s, s)
        Pen.sprite(c, Triple(look, car.skin, car.hair), -48f, -34f, 36f, 48f, s) { head(it, car, 0f, 0f, hat = Hat.NONE) }
        c.restore()
    }

    private fun oval(c: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int, outline: Float = 4f) {
        oval.set(l, t, r, b)
        c.drawOval(oval, Pen.fill(color))
        if (outline > 0f) c.drawOval(oval, Pen.line(INK, outline))
    }

    /** Kappe über der oberen Kopfhälfte. */
    private fun dome(c: Canvas, color: Int) {
        oval.set(-19f, -20f, 19f, 16f)
        path.rewind()
        path.addArc(oval, 170f, 185f)
        path.close()
        Pen.shape(c, path, color, 4f)
    }

    private fun eye(c: Canvas, x: Float, y: Float) = c.drawCircle(x, y, 2.8f, Pen.fill(INK))

    private fun smile(c: Canvas) {
        oval.set(1f, 2f, 14f, 13f)
        c.drawArc(oval, 20f, 120f, false, Pen.line(INK, 3f))
    }

    /** Kind mit Frisur. [bare]: Nichts verdeckt die Haare oben, sonst schauen sie nur unter der Mütze hervor. */
    private fun kid(c: Canvas, style: Hairstyle, skin: Int, hair: Int, bare: Boolean) {
        // Hinter dem Kopf
        when (style) {
            Hairstyle.LONG -> {
                path.rewind()
                if (bare) {
                    path.moveTo(2f, -21f)
                    path.cubicTo(-18f, -24f, -27f, -8f, -26f, 10f)
                } else {
                    path.moveTo(-10f, -8f)
                    path.cubicTo(-22f, -8f, -26f, 0f, -26f, 10f)
                }
                path.quadTo(-26f, 24f, -30f, 31f)
                path.quadTo(-14f, 35f, -3f, 27f)
                path.lineTo(0f, 0f)
                path.close()
                strands(c, hair)
            }
            Hairstyle.PONYTAIL -> {
                val y = if (bare) 0f else 9f
                path.rewind()
                path.moveTo(-12f, -14f + y)
                path.cubicTo(-28f, -24f + y, -42f, -8f + y, -35f, 16f + y)
                path.quadTo(-23f, 8f + y, -22f, -2f + y)
                path.quadTo(-19f, -6f + y, -10f, -5f + y)
                path.close()
                strands(c, hair)
            }
            Hairstyle.BUN -> if (bare) lock(c, -14f, -17f, 8f, hair) else lock(c, -21f, 5f, 7f, hair)
            Hairstyle.KID, Hairstyle.SPIKY -> if (!bare) {
                oval.set(-21f, -10f, -4f, 13f)
                c.drawOval(oval, Pen.fill(hair))
                c.drawOval(oval, Pen.line(darker(hair), 2f))
            }
            else -> Unit
        }
        Pen.circle(c, 0f, 0f, 17f, skin, 4f)
        // Vor dem Kopf
        when (style) {
            // Ohne Haare zeigt die Augenbraue die Farbe, mit Rand auch auf ähnlicher Haut.
            Hairstyle.BALD -> {
                c.drawLine(5f, -3f, 13f, -4f, Pen.line(darker(hair), 5f))
                c.drawLine(5f, -3f, 13f, -4f, Pen.line(hair, 2.6f))
            }
            Hairstyle.KID -> if (bare) shortHair(c, hair) else sideHair(c, hair)
            Hairstyle.SPIKY -> if (bare) spikes(c, hair) else sideHair(c, hair)
            Hairstyle.CURLS -> curls(c, hair, bare)
            Hairstyle.LONG -> if (bare) longFront(c, hair) else sideHair(c, hair)
            else -> if (bare) combedBack(c, hair) else sideHair(c, hair)
        }
        when (style) {
            Hairstyle.PONYTAIL -> Pen.circle(c, -18f, if (bare) -9f else 0f, 3.5f, RIBBON, 2.5f)
            Hairstyle.BUN -> if (bare) Pen.circle(c, -10f, -13f, 2.5f, RIBBON, 2f)
            Hairstyle.BRAID -> {
                lock(c, -13f, 9f, 6.5f, hair)
                lock(c, -15f, 18f, 6f, hair)
                lock(c, -16f, 26f, 5.5f, hair)
                lock(c, -17f, 36f, 4f, hair)
                Pen.circle(c, -16.5f, 31.5f, 3f, RIBBON, 2.5f)
            }
            else -> Unit
        }
        eye(c, 9f, 4f)
        smile(c)
    }

    /** Fläche aus [path] als Haare: feiner Rand in dunklerer Haarfarbe, sonst sehen sie wie eine Mütze aus. */
    private fun strands(c: Canvas, hair: Int) {
        c.drawPath(path, Pen.fill(hair))
        c.drawPath(path, Pen.line(darker(hair), 2f))
    }

    private fun lock(c: Canvas, x: Float, y: Float, r: Float, hair: Int) = Pen.circle(c, x, y, r, hair, 2f, darker(hair))

    private fun sideHair(c: Canvas, hair: Int) {
        oval.set(-19f, -8f, -9f, 9f)
        c.drawOval(oval, Pen.fill(hair))
    }

    private fun shortHair(c: Canvas, hair: Int) {
        path.rewind()
        path.moveTo(19f, -5f)
        path.cubicTo(20f, -17f, 11f, -23f, 2f, -21f)
        path.quadTo(-2f, -27f, -9f, -25f)
        path.quadTo(-6f, -22f, -9f, -19f)
        path.cubicTo(-22f, -15f, -25f, 1f, -20f, 14f)
        path.quadTo(-13f, 15f, -9f, 9f)
        path.quadTo(-6f, 3f, -7f, -3f)
        path.quadTo(1f, -4f, 4f, -10f)
        path.quadTo(6f, -5f, 12f, -5f)
        path.quadTo(12f, -8f, 11f, -10f)
        path.quadTo(14f, -5f, 19f, -5f)
        path.close()
        strands(c, hair)
    }

    /** Glatt nach hinten gekämmt: für lange und zusammengebundene Haare. */
    private fun combedBack(c: Canvas, hair: Int) {
        path.rewind()
        path.moveTo(19f, -5f)
        path.cubicTo(19f, -18f, 9f, -22f, 0f, -21f)
        path.cubicTo(-14f, -21f, -22f, -10f, -20f, 4f)
        path.quadTo(-14f, 7f, -10f, 1f)
        path.quadTo(-7f, -7f, 4f, -9f)
        path.quadTo(12f, -11f, 19f, -5f)
        path.close()
        strands(c, hair)
    }

    /** Pony und Strähnen; ohne Naht zu den langen Haaren dahinter, sonst sieht es wie ein Kopftuch aus. */
    private fun longFront(c: Canvas, hair: Int) {
        path.rewind()
        path.moveTo(19f, -4f)
        path.cubicTo(20f, -17f, 11f, -22f, 1f, -21f)
        path.cubicTo(-14f, -20f, -23f, -6f, -22f, 10f)
        path.quadTo(-20f, 22f, -14f, 27f)
        path.quadTo(-6f, 14f, -8f, -1f)
        path.quadTo(0f, -3f, 4f, -10f)
        path.quadTo(6f, -5f, 12f, -5f)
        path.quadTo(12f, -8f, 11f, -10f)
        path.quadTo(14f, -5f, 19f, -4f)
        path.close()
        c.drawPath(path, Pen.fill(hair))
        val edge = Pen.line(darker(hair), 2f)
        path.rewind()
        path.moveTo(1f, -21f)
        path.cubicTo(11f, -22f, 20f, -17f, 19f, -4f)
        path.quadTo(14f, -5f, 11f, -10f)
        path.quadTo(12f, -8f, 12f, -5f)
        path.quadTo(6f, -5f, 4f, -10f)
        path.quadTo(0f, -3f, -8f, -1f)
        path.quadTo(-6f, 14f, -11f, 22f)
        c.drawPath(path, edge)
        path.rewind()
        path.moveTo(-15f, -6f)
        path.quadTo(-19f, 8f, -17f, 24f)
        c.drawPath(path, edge)
    }

    private fun spikes(c: Canvas, hair: Int) {
        path.rewind()
        path.moveTo(19f, -5f)
        val tips = floatArrayOf(
            23f, -17f, 13f, -16f, 12f, -26f, 3f, -19f, -3f, -28f, -8f, -18f, -19f, -24f, -16f, -12f, -27f, -11f, -19f, -2f, -26f, 6f, -16f, 8f,
        )
        for (i in tips.indices step 2) path.lineTo(tips[i], tips[i + 1])
        path.quadTo(-8f, 4f, -8f, -3f)
        path.lineTo(0f, -10f)
        path.lineTo(4f, -5f)
        path.lineTo(9f, -11f)
        path.lineTo(13f, -6f)
        path.close()
        strands(c, hair)
    }

    /** Locken: erst alle Umrisse, dann alle Flächen, so entsteht eine gemeinsame Kontur. */
    private fun curls(c: Canvas, hair: Int, bare: Boolean) {
        for (pass in 0..1) for (i in CURLS.indices step 3) {
            if (!bare && CURLS[i + 1] < 0f) continue
            c.drawCircle(CURLS[i], CURLS[i + 1], CURLS[i + 2], if (pass == 0) Pen.line(darker(hair), 4f) else Pen.fill(hair))
        }
    }

    private val CURLS = floatArrayOf(
        15f, -12f, 5.5f, 8f, -17f, 7f, -1f, -18f, 8f, -10f, -14f, 8f, -17f, -7f, 7.5f, -3f, -11f, 6f, -11f, -4f, 6f, -20f, 3f, 6.5f, -15f, 11f, 6f, -13f, 4f, 5f,
    )
    private const val RIBBON = 0xFFFF6FAE.toInt()

    private fun isDark(color: Int) = Color.red(color) + Color.green(color) + Color.blue(color) < 240

    /** Auge und Striche der Tiere müssen auch auf schwarzem Fell zu sehen sein. */
    private fun furEye(c: Canvas, x: Float, y: Float, fur: Int) {
        if (isDark(fur)) c.drawCircle(x, y, 4.8f, Pen.fill(WHITE))
        eye(c, x, y)
    }

    private fun mark(fur: Int) = if (isDark(fur)) WHITE else INK

    private fun hamster(c: Canvas, fur: Int) {
        oval(c, -17f, -21f, -5f, -8f, 0xFFF4B8A0.toInt())
        oval(c, 3f, -22f, 14f, -10f, 0xFFF4B8A0.toInt())
        Pen.circle(c, 0f, 0f, 17f, fur, 4f)
        oval(c, -2f, 2f, 16f, 15f, 0xFFFFF3E0.toInt(), 0f)
        furEye(c, 7f, 1f, fur)
        c.drawCircle(15f, 5f, 2.8f, Pen.fill(0xFFF06A8A.toInt()))
        c.drawLine(8f, 10f, 13f, 10f, Pen.line(INK, 2.5f))
    }

    private fun dog(c: Canvas, fur: Int) {
        Pen.circle(c, 0f, 0f, 17f, fur, 4f)
        oval(c, 1f, 1f, 22f, 15f, mix(fur, WHITE, 0.65f))
        c.drawCircle(19f, 4f, 4f, Pen.fill(INK))
        furEye(c, 7f, -1f, fur)
        oval(c, -19f, -6f, -7f, 17f, mix(fur, 0xFF3D1E0C.toInt(), 0.5f))
    }

    private fun duck(c: Canvas, fur: Int) {
        Pen.circle(c, 0f, 0f, 17f, fur, 4f)
        oval(c, 9f, 1f, 27f, 11f, 0xFFFF8A2B.toInt())
        c.drawLine(12f, 6f, 24f, 6f, Pen.line(INK, 2f))
        furEye(c, 6f, -1f, fur)
    }

    private fun cat(c: Canvas, fur: Int) {
        for (x in floatArrayOf(-11f, 9f)) {
            path.rewind()
            path.moveTo(x - 8f, -8f)
            path.lineTo(x - 2f, -23f)
            path.lineTo(x + 7f, -10f)
            path.close()
            Pen.shape(c, path, mix(fur, INK, 0.18f), 4f)
        }
        Pen.circle(c, 0f, 0f, 17f, fur, 4f)
        oval(c, 1f, 3f, 16f, 14f, WHITE, 0f)
        furEye(c, 7f, 0f, fur)
        c.drawCircle(14f, 5f, 2.6f, Pen.fill(0xFFF06A8A.toInt()))
        c.drawLine(2f, 7f, -7f, 5f, Pen.line(mark(fur), 1.8f))
        c.drawLine(2f, 10f, -7f, 11f, Pen.line(mark(fur), 1.8f))
    }

    private fun robot(c: Canvas, paint: Int) {
        Pen.box(c, -17f, -17f, 17f, 16f, 7f, paint, 4f)
        Pen.box(c, -5f, -5f, 17f, 5f, 4f, 0xFF35424E.toInt(), 3f)
        c.drawCircle(9f, 0f, 3.2f, Pen.fill(0xFF6CF0E0.toInt()))
        for (x in floatArrayOf(1f, 6f, 11f)) c.drawLine(x, 9f, x, 12f, Pen.line(mark(paint), 2f))
        c.drawCircle(-11f, 3f, 3f, Pen.fill(0xFFE5382E.toInt()))
    }

    fun hat(c: Canvas, hat: Hat) {
        when (hat) {
            Hat.NONE -> Unit
            Hat.HELMET -> dome(c, 0xFF4E8FE8.toInt())
            Hat.CAP -> {
                dome(c, 0xFFE5382E.toInt())
                Pen.box(c, 7f, -9f, 29f, -3f, 3f, 0xFFB92A22.toInt(), 3.5f)
            }
            Hat.BOW -> {
                Pen.bow(c, -1f, -17f, 0.68f, 0xFFFF6FAE.toInt(), 0xFFD9447F.toInt(), 3f)
            }
            Hat.BEANIE -> {
                dome(c, 0xFF43B649.toInt())
                Pen.circle(c, 0f, -23f, 5.5f, WHITE, 3.5f)
                Pen.box(c, -20f, -10f, 20f, -3f, 3f, WHITE, 3.5f)
            }
            Hat.COWBOY -> {
                Pen.box(c, -14f, -29f, 14f, -7f, 8f, 0xFFB5793F.toInt(), 4f)
                oval(c, -27f, -13f, 27f, -4f, 0xFFB5793F.toInt())
                c.drawLine(-12f, -14f, 12f, -14f, Pen.line(0xFFE5382E.toInt(), 3f))
            }
            Hat.CHEF -> {
                for (pass in 0..1) for ((x, y) in listOf(-9f to -20f, 9f to -20f, 0f to -22f)) {
                    c.drawCircle(x, y, 7f, if (pass == 0) Pen.line(INK, 7f) else Pen.fill(WHITE))
                }
                Pen.box(c, -15f, -16f, 15f, -5f, 2f, WHITE, 3.5f)
            }
            Hat.PIRATE -> {
                path.rewind()
                path.moveTo(-25f, -5f)
                path.quadTo(-14f, -24f, 0f, -24f)
                path.quadTo(14f, -24f, 25f, -5f)
                path.quadTo(0f, -13f, -25f, -5f)
                path.close()
                Pen.shape(c, path, 0xFF3A3D42.toInt(), 4f)
                c.drawCircle(1f, -16f, 4f, Pen.fill(WHITE))
            }
            Hat.HEADPHONES -> {
                // Von der Seite: Bügel vom Ohr über den Kopf, große runde Muschel.
                path.rewind()
                path.moveTo(-5f, 2f)
                path.quadTo(-7f, -14f, -1f, -23f)
                c.drawPath(path, Pen.line(INK, 9.5f))
                c.drawPath(path, Pen.line(0xFF19B5B0.toInt(), 4.5f))
                earCup(c, -5f, 3f)
            }
        }
    }

    private fun earCup(c: Canvas, x: Float, y: Float) {
        Pen.circle(c, x, y, 9f, 0xFF19B5B0.toInt(), 3.5f)
        c.drawCircle(x, y, 4f, Pen.fill(0xFFFFE07A.toInt()))
    }

    /** Hut ohne Kopf, für die Auswahl in der Werkstatt. */
    fun hatIcon(c: Canvas, hat: Hat) {
        if (hat != Hat.HEADPHONES) return hat(c, hat)
        oval.set(-19f, -27f, 19f, 13f)
        c.drawArc(oval, 180f, 180f, false, Pen.line(INK, 9.5f))
        c.drawArc(oval, 180f, 180f, false, Pen.line(0xFF19B5B0.toInt(), 4.5f))
        earCup(c, -18f, -4f)
        earCup(c, 18f, -4f)
    }
}
