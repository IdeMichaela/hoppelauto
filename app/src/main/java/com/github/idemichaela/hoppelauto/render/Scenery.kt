package com.github.idemichaela.hoppelauto.render

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.Shader
import com.github.idemichaela.hoppelauto.model.World
import com.github.idemichaela.hoppelauto.render.Pen.blossom
import com.github.idemichaela.hoppelauto.render.Pen.box
import com.github.idemichaela.hoppelauto.render.Pen.circle
import com.github.idemichaela.hoppelauto.render.Pen.darker
import com.github.idemichaela.hoppelauto.render.Pen.fill
import com.github.idemichaela.hoppelauto.render.Pen.line
import com.github.idemichaela.hoppelauto.render.Pen.noise
import com.github.idemichaela.hoppelauto.render.Pen.sprite
import kotlin.math.floor
import kotlin.math.sin

/**
 * Landschaft: Himmel, Hügel, Boden und Deko. Ränder sind hier dunkler in der eigenen Farbe ([edge]). Schwarz umrandet
 * ist nur, worauf es beim Spielen ankommt: Auto, Hindernisse, Münzen und Sammelsachen.
 */
object Scenery {
    /** Gewählte Landschaft. */
    var world = World.MEADOW
    private val theme get() = Theme.of(world)

    /** Farbe des Staubs hinter den Reifen. */
    val dust get() = theme.dust

    /** Bestimmt, welche Tiere unter Wasser vorbeikommen. Jede Fahrt bekommt eine neue Zahl. */
    var shoal = 0
    private val skies = HashMap<Pair<World, Float>, Paint>()
    private val rect = RectF()

    /** Randfarbe zu [color]. */
    private fun edge(color: Int) = darker(color, 0.4f)

    /** Kasten mit Rand in der eigenen Farbe. */
    private fun softBox(c: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int, outline: Float = 5f) =
        box(c, l, t, r, b, radius, color, outline, edge(color))

    /** Himmel und Hügel. Je weiter weg, desto langsamer ziehen sie mit der Kamera [camX] vorbei. */
    fun backdrop(c: Canvas, w: Float, h: Float, camX: Float, time: Float) {
        val sky = skies.getOrPut(world to h) {
            if (skies.size > 20) skies.clear()
            Paint().apply { shader = LinearGradient(0f, 0f, 0f, h * 0.75f, theme.skyTop, theme.skyLow, Shader.TileMode.CLAMP) }
        }
        c.drawRect(0f, 0f, w, h, sky)
        when (world) {
            World.NIGHT -> night(c, w, h, time)
            World.UNDERWATER -> sunbeams(c, w, h, time)
            else -> sun(c, w * 0.74f, h * 0.27f, time)
        }

        val span = w + 500f
        if (world == World.UNDERWATER) for (i in 0 until 7) swimmer(c, w, h, i, camX * (0.12f + 0.02f * i), time)
        else for (i in 0 until 5) {
            val x = wrap(i * span / 5 + noise(i) * 120f - camX * 0.08f + time * 5f, span) - 250f
            val y = h * (0.10f + 0.24f * noise(i, 7))
            cloud(c, x, y, 0.75f + 0.5f * noise(i, 3))
        }
        hills(c, w, h, camX * 0.15f, h * 0.56f, 46f, 260f, theme.far, theme.farInk)
        if (world == World.CITY || world == World.CLOUDS) skyline(c, w, h, camX * 0.22f)
        hills(c, w, h, camX * 0.32f, h * 0.64f, 36f, 190f, theme.near, theme.nearInk)
        if (world == World.SNOW) snowfall(c, w, h, camX, time)
        if (world == World.UNDERWATER) {
            // Zwei Tiere schwimmen näher am Weg, vor den Hügeln.
            for (i in 7 until 9) swimmer(c, w, h, i, camX * (0.05f * i + 0.05f), time)
            bubbles(c, w, h, camX, time)
        }
    }

    private fun sun(c: Canvas, x: Float, y: Float, time: Float) {
        c.save()
        c.rotate(time * 8f, x, y)
        repeat(8) {
            c.drawLine(x, y - 56f, x, y - 74f, line(0xFFFFE480.toInt(), 7f))
            c.rotate(45f, x, y)
        }
        c.restore()
        circle(c, x, y, 42f, 0xFFFFE98F.toInt(), 5f, 0xFFF7CB4D.toInt())
    }

    private fun night(c: Canvas, w: Float, h: Float, time: Float) {
        for (i in 0 until 26) {
            val r = 2.5f + 2f * noise(i, 41) + sin(time * 2f + i)
            c.drawCircle(w * noise(i, 42), h * 0.5f * noise(i, 43), r, fill(0xFFFFF3B8.toInt()))
        }
        val x = w * 0.74f
        val y = h * 0.27f
        c.drawCircle(x, y, 68f, fill(0x22FFF3B8))
        circle(c, x, y, 46f, 0xFFFFF3C4.toInt(), 5f, 0xFFE5CF82.toInt())
        c.drawCircle(x - 15f, y - 12f, 10f, fill(0xFFEBDA98.toInt()))
        c.drawCircle(x + 14f, y + 6f, 13f, fill(0xFFEBDA98.toInt()))
        c.drawCircle(x - 12f, y + 20f, 6f, fill(0xFFEBDA98.toInt()))
    }

    private fun skyline(c: Canvas, w: Float, h: Float, off: Float) {
        for (cell in floor(off / HOUSE).toInt()..floor((off + w) / HOUSE).toInt()) {
            val kind = (noise(cell, 31) * 4).toInt()
            c.save()
            c.translate(cell * HOUSE - off, h * 0.74f)
            if (world == World.CLOUDS) {
                if (kind < 2) sprite(c, "castle$kind", -14f, -330f, HOUSE + 14f, 4f) { castle(it, kind) }
            } else sprite(c, "house$kind", -4f, -340f, HOUSE + 4f, 4f) { house(it, kind) }
            c.restore()
        }
    }

    private fun house(c: Canvas, kind: Int) {
        val colors = intArrayOf(0xFFF0B27A.toInt(), 0xFF9FC5E8.toInt(), 0xFFE79A9A.toInt(), 0xFFC9B6E4.toInt())
        val floors = 3 + kind
        val top = -floors * 46f - 24f
        if (kind == 2) c.drawLine(HOUSE / 2, top, HOUSE / 2, top - 40f, line(0xFF8A8FA0.toInt(), 6f))
        box(c, 6f, top, HOUSE - 6f, 0f, 6f, colors[kind], 5f, 0xFF8A8FA0.toInt())
        for (row in 0 until floors) for (i in 0..2) {
            val x = 24f + i * 36f
            val y = top + 18f + row * 46f
            box(c, x, y, x + 22f, y + 26f, 3f, if ((row * 3 + i + kind) % 4 == 0) 0xFFFFE98F.toInt() else 0xFFE9F6FC.toInt(), 3f, 0xFF8A8FA0.toInt())
        }
    }

    /** Schloss der Wolkenstadt. */
    private fun castle(c: Canvas, kind: Int) {
        val ink = 0xFF9A8CC4.toInt()
        val wall = if (kind == 0) 0xFFFBE3F0.toInt() else 0xFFE6E0FF.toInt()
        val roof = if (kind == 0) 0xFFF58FBC.toInt() else 0xFF8FA8F5.toInt()
        for ((x, half, high) in listOf(Triple(24f, 20f, 150f), Triple(106f, 20f, 170f), Triple(65f, 26f, 215f))) {
            box(c, x - half, -high, x + half, 4f, 4f, wall, 5f, ink)
            path.rewind()
            path.moveTo(x - half - 8f, -high)
            path.lineTo(x, -high - 78f)
            path.lineTo(x + half + 8f, -high)
            path.close()
            Pen.shape(c, path, roof, 5f, ink)
            box(c, x - 8f, -high + 22f, x + 8f, -high + 50f, 8f, 0xFFFFE98F.toInt(), 4f, ink)
        }
        box(c, 6f, -84f, 124f, 4f, 4f, wall, 5f, ink)
        box(c, 48f, -56f, 82f, 4f, 16f, 0xFFB98BD6.toInt(), 5f, ink)
    }

    private fun sunbeams(c: Canvas, w: Float, h: Float, time: Float) {
        for (i in 0..3) {
            val x = w * (0.12f + 0.26f * i) + 22f * sin(time * 0.6f + i)
            path.rewind()
            path.moveTo(x, -10f)
            path.lineTo(x + 70f, -10f)
            path.lineTo(x - 60f, h * 0.8f)
            path.lineTo(x - 210f, h * 0.8f)
            path.close()
            c.drawPath(path, fill(0x1EFFFFFF))
        }
    }

    /**
     * Tier Nummer [i] schwimmt in eigenem Tempo durchs Bild und bleibt um [passed] zurück, wenn das Auto fährt.
     * Ist es hinausgeschwommen, kommt das nächste in anderer Höhe: ein anderes oder eine Weile gar keins.
     */
    private fun swimmer(c: Canvas, w: Float, h: Float, i: Int, passed: Float, time: Float) {
        val span = w + 300f + 260f * noise(i, 61)
        val direction = if (i % 3 == 1) 1f else -1f
        val way = span * noise(i + shoal, 62) + direction * (24f + 46f * noise(i, 63)) * time - passed
        val animal = i + 16 * floor(way / span).toInt() + 977 * shoal
        if (noise(animal, 64) < 0.2f) return
        val x = wrap(way, span) - 150f
        val near = i >= 7
        val y = h * (if (near) 0.44f + 0.14f * noise(animal, 65) else 0.14f + 0.36f * noise(animal, 65)) + 10f * sin(time * 1.4f + i)
        val s = (if (near) 0.95f else 0.5f + 0.06f * i) + 0.25f * noise(animal, 66)
        c.save()
        c.translate(x, y)
        c.scale(s * direction, s)
        when (val kind = (noise(animal, 67) * 10).toInt()) {
            in 0..5 -> {
                c.rotate(3f * sin(time * 5f + i))
                fish(c, kind)
            }
            6 -> for (k in 0 until 6) {
                // Ein kleiner Schwarm
                c.save()
                c.translate(-46f * (k % 3) + 18f * (k / 3), 34f * (k / 3) + 7f * sin(time * 3f + k))
                c.scale(0.42f, 0.42f)
                fish(c, 4)
                c.restore()
            }
            7 -> turtle(c, time)
            else -> jellyfish(c, time)
        }
        c.restore()
    }

    private fun turtle(c: Canvas, time: Float) {
        val flap = 14f * sin(time * 2.6f)
        for ((x, angle) in listOf(-24f to 40f - flap * 0.6f, 20f to 30f + flap)) {
            c.save()
            c.translate(x, 8f)
            c.rotate(angle)
            softBox(c, -9f, 0f, 9f, 34f, 9f, 0xFF7CCB52.toInt())
            c.restore()
        }
        sprite(c, "turtle", -56f, -38f, 70f, 24f) {
            circle(it, 50f, -4f, 14f, 0xFF7CCB52.toInt(), ink = edge(0xFF7CCB52.toInt()))
            it.drawCircle(55f, -8f, 3.5f, fill(INK))
            rect.set(-46f, -34f, 42f, 46f)
            it.drawArc(rect, 180f, 180f, true, fill(0xFF3E9C57.toInt()))
            for (x in intArrayOf(-22, 0, 22)) it.drawCircle(x - 2f, -12f, 8f, fill(0xFF7CCB52.toInt()))
            it.drawArc(rect, 180f, 180f, true, line(edge(0xFF3E9C57.toInt()), 5f))
        }
    }

    private fun jellyfish(c: Canvas, time: Float) {
        for (i in -2..2) {
            path.rewind()
            path.moveTo(i * 11f, 0f)
            val sway = 7f * sin(time * 2.4f + i)
            path.cubicTo(i * 11f + sway, 14f, i * 11f - sway, 28f, i * 11f + sway, 44f)
            c.drawPath(path, line(0xCCE9B8F5.toInt(), 6f))
        }
        c.scale(1f + 0.05f * sin(time * 2.4f), 1f)
        sprite(c, "jellyfish", -38f, -40f, 38f, 12f) {
            path.rewind()
            path.moveTo(-32f, 4f)
            path.cubicTo(-36f, -46f, 36f, -46f, 32f, 4f)
            path.quadTo(16f, 10f, 0f, 4f)
            path.quadTo(-16f, 10f, -32f, 4f)
            path.close()
            Pen.shape(it, path, 0xFFD58BEB.toInt(), 5f, edge(0xFFD58BEB.toInt()))
            for (x in intArrayOf(-10, 10)) it.drawCircle(x.toFloat(), -10f, 3.5f, fill(INK))
            rect.set(-7f, -11f, 7f, 0f)
            it.drawArc(rect, 20f, 140f, false, line(INK, 3f))
        }
    }

    private fun fish(c: Canvas, kind: Int) {
        val color = intArrayOf(
            0xFFFF9A3D.toInt(), 0xFFFFD84D.toInt(), 0xFFF58FBC.toInt(), 0xFF7FE0A0.toInt(), 0xFFFF6F61.toInt(), 0xFFB79CF2.toInt(),
        )[kind]
        c.save()
        // Manche sind rundlich, manche lang.
        if (kind % 3 == 1) c.scale(0.9f, 1.25f) else if (kind % 3 == 2) c.scale(1.2f, 0.85f)
        sprite(c, "fish$kind", -56f, -34f, 46f, 34f) {
            path.rewind()
            path.moveTo(-26f, 0f)
            path.lineTo(-50f, -20f)
            path.lineTo(-50f, 20f)
            path.close()
            Pen.shape(it, path, color, 5f, edge(color))
            rect.set(-32f, -23f, 40f, 23f)
            it.drawOval(rect, fill(color))
            it.drawOval(rect, line(edge(color), 5f))
            if (kind < 3) it.drawLine(-4f, -16f, -4f, 16f, line(WHITE, 8f))
            else for (x in intArrayOf(-16, -4, 8)) it.drawCircle(x.toFloat(), 4f - 8f * ((x + 16) / 12 % 2), 4f, fill(WHITE))
            circle(it, 20f, -5f, 7f, WHITE, 3f, edge(color))
            it.drawCircle(22f, -5f, 3f, fill(INK))
        }
        c.restore()
    }

    private fun bubbles(c: Canvas, w: Float, h: Float, camX: Float, time: Float) {
        for (i in 0 until 22) {
            val x = wrap(w * noise(i, 52) * 1.2f - camX * 0.4f + 14f * sin(time * 1.5f + i), w + 20f) - 10f
            val y = h - wrap(h * noise(i, 53) + time * (50f + 60f * noise(i, 51)), h + 20f)
            c.drawCircle(x, y, 4f + 7f * noise(i, 54), line(0x99FFFFFF.toInt(), 3f))
        }
    }

    /** Wetter vor der Landschaft. */
    private fun snowfall(c: Canvas, w: Float, h: Float, camX: Float, time: Float) {
        for (i in 0 until 34) {
            val speed = 60f + 60f * noise(i, 51)
            val x = wrap(w * noise(i, 52) * 1.2f - camX * 0.4f + 20f * sin(time + i), w + 20f) - 10f
            c.drawCircle(x, wrap(h * noise(i, 53) + time * speed, h + 20f) - 10f, 3f + 4f * noise(i, 54), fill(0xE6FFFFFF.toInt()))
        }
    }

    private fun wrap(v: Float, span: Float) = v - floor(v / span) * span

    private fun hills(c: Canvas, w: Float, h: Float, off: Float, base: Float, amp: Float, len: Float, color: Int, ink: Int) {
        strip.sample(-20f, w + 30f, 20f)
        for (i in 0..strip.last) {
            val u = (strip.x[i] + off) / len
            strip.top[i] = base + amp * sin(u) + amp * 0.5f * sin(u * 2.3f + 1f)
            strip.bottom[i] = h + 20f
        }
        strip.fill(c, color)
        strip.line(c, strip.top, 0f, ink, 4f)
    }

    /** Wolke mit der Vergrößerung [s]. */
    fun cloud(c: Canvas, x: Float, y: Float, s: Float) {
        c.save()
        c.translate(x, y)
        c.scale(s, s)
        sprite(c, "cloud$world", -90f, -64f, 94f, 42f) { paintCloud(it) }
        c.restore()
    }

    private fun paintCloud(c: Canvas) {
        // Erst alle Umrisse, dann alle Flächen: so entsteht eine gemeinsame Kontur.
        for (pass in 0..1) {
            val p = if (pass == 0) line(theme.cloudInk, 9f) else fill(theme.cloud)
            c.drawCircle(-52f, 6f, 26f, p)
            c.drawCircle(-14f, -16f, 38f, p)
            c.drawCircle(32f, -4f, 30f, p)
            c.drawCircle(64f, 12f, 19f, p)
            rect.set(-76f, 4f, 82f, 32f)
            c.drawRoundRect(rect, 14f, 14f, p)
        }
    }

    /** Erde und Gras von [from] bis [to]; [top] liefert die Bodenhöhe. */
    fun ground(c: Canvas, from: Float, to: Float, bottom: Float, top: (Float) -> Float) {
        val s = strip
        s.sample(from, to, 12f)
        for (i in 0..s.last) {
            heights[i] = top(s.x[i])
            s.top[i] = heights[i] + 10f
            s.bottom[i] = bottom
        }
        s.fill(c, theme.soil)
        for (i in 0..s.last) s.top[i] = heights[i] + 105f + 16f * sin(s.x[i] / 130f)
        s.fill(c, theme.soilDark)
        s.line(c, s.top, 0f, theme.soilDark, 3f)
        s.sides(c, theme.soilInk)
        for (i in 0..s.last) {
            s.top[i] = heights[i]
            s.bottom[i] = heights[i] + 32f + 7f * sin(s.x[i] / 17f) + 5f * sin(s.x[i] / 41f)
        }
        s.fill(c, theme.grass)
        s.line(c, s.top, 8f, theme.grassLight, 7f)
        s.line(c, s.top, 0f, theme.grassInk, 5f)
        s.line(c, s.bottom, 0f, theme.grassInk, 5f)
        s.sides(c, theme.grassInk)
    }

    /** So tief stecken Stiele im Boden. */
    private const val ROOT = 60f
    private val strip = Strip()
    private val heights = FloatArray(Strip.MAX)

    const val DECO_CELL = 230

    /** Baum, Busch, Blumen oder Steinchen für eine Deko-Zelle.
     * Vor dem Boden zeichnen: Stiele und Einsinken reichen unter die Oberfläche, damit an Kuppen nichts schwebt. */
    fun deco(c: Canvas, cell: Int, ground: (Float) -> Float) {
        val x = decoX(cell)
        val y = ground(x)
        val sink = (maxOf(ground(x - 45f), ground(x + 45f)) - y).coerceIn(0f, 34f)
        val kind = noise(cell, 5)
        val s = 0.85f + 0.4f * noise(cell, 9)
        c.save()
        c.translate(x, y + 6f)
        c.scale(s, s)
        when (world) {
            World.SNOW -> when {
                kind < 0.4f -> plant(c, "fir", -80f, -196f, 80f, 12f, ::fir)
                kind < 0.6f -> plant(c, "snowman", -60f, -130f, 60f, 12f, sink, ::snowman)
                else -> plant(c, "drift", -68f, -40f, 68f, 18f, sink, ::drift)
            }
            World.MUD -> when {
                kind < 0.25f -> plant(c, "tree", -80f, -196f, 80f, 12f, ::tree)
                kind < 0.6f -> plant(c, "reed", -44f, -110f, 44f, ROOT + 4f, ::reed)
                else -> plant(c, "puddle", -70f, -20f, 70f, 24f, ::puddle)
            }
            World.CITY -> when {
                kind < 0.35f -> plant(c, "lamp", -40f, -210f, 70f, 10f, ::lamp)
                kind < 0.55f -> plant(c, "tree", -80f, -196f, 80f, 12f, ::tree)
                kind < 0.75f -> plant(c, "hydrant", -34f, -74f, 34f, 10f, ::hydrant)
                else -> plant(c, "bush", -68f, -70f, 68f, 18f, sink, ::bush)
            }
            World.UNDERWATER -> when {
                kind < 0.35f -> plant(c, "seaweed", -50f, -150f, 50f, ROOT + 12f, ::seaweed)
                kind < 0.65f -> plant(c, "coral", -60f, -110f, 60f, 10f, ::coral)
                kind < 0.88f -> plant(c, "starfish", -30f, -40f, 30f, 14f) { Pen.star(it, 0f, -10f, 23f, 0xFFFF8A5C.toInt(), 5f, edge(0xFFFF8A5C.toInt())) }
                else -> plant(c, "chest", -46f, -70f, 46f, 10f, sink, ::chest)
            }
            World.CLOUDS -> when {
                kind < 0.15f -> plant(c, "rainbow", -110f, -120f, 110f, 14f, sink, ::rainbow)
                kind < 0.48f -> plant(c, "candy tree", -80f, -196f, 80f, 12f) { tree(it, 0xFFF7A8CF.toInt(), 0xFFFFD0E6.toInt(), 0xFFB9659A.toInt()) }
                kind < 0.8f -> plant(c, "drift", -68f, -40f, 68f, 18f, sink, ::drift)
                else -> plant(c, "wand", -40f, -120f, 40f, 10f) {
                    it.drawLine(0f, 4f, 0f, -70f, line(0xFFB4A8D8.toInt(), 7f))
                    Pen.star(it, 0f, -86f, 28f, 0xFFFFDC5E.toInt(), 5f, edge(0xFFFFDC5E.toInt()))
                }
            }
            else -> when {
                kind < 0.26f -> plant(c, "tree", -80f, -196f, 80f, 12f, ::tree)
                kind < 0.42f -> plant(c, "bush", -68f, -70f, 68f, 18f, sink, ::bush)
                kind < 0.85f -> plant(c, "flowers", -44f, -76f, 52f, ROOT + 4f) {
                    flower(it, -22f, 54f, WHITE)
                    flower(it, 6f, 40f, 0xFFFFB02E.toInt())
                    flower(it, 30f, 48f, 0xFFFF8FC0.toInt())
                }
                else -> plant(c, "tuft", -24f, -36f, 28f, 8f, ::tuft)
            }
        }
        c.restore()
    }

    /** Deko als vorgezeichnetes Bild; in der Nacht ist sie dunkel getönt. */
    private fun plant(c: Canvas, name: String, l: Float, t: Float, r: Float, b: Float, sink: Float, paint: (Canvas) -> Unit) {
        c.translate(0f, sink)
        val dark = world == World.NIGHT
        sprite(c, if (dark) "$name-night" else name, l, t, r, b) {
            paint(it)
            if (dark) it.drawColor(0x88142250.toInt(), PorterDuff.Mode.SRC_ATOP)
        }
    }

    private fun plant(c: Canvas, name: String, l: Float, t: Float, r: Float, b: Float, paint: (Canvas) -> Unit) =
        plant(c, name, l, t, r, b, 0f, paint)

    private fun seaweed(c: Canvas) {
        for ((x, h) in listOf(-22f to 90f, 4f to 134f, 28f to 76f)) {
            path.rewind()
            path.moveTo(x, ROOT)
            path.lineTo(x, 6f)
            path.cubicTo(x - 26f, -h * 0.35f, x + 26f, -h * 0.65f, x, -h)
            c.drawPath(path, line(0xFF1F6B4A.toInt(), 19f))
            c.drawPath(path, line(0xFF4CB878.toInt(), 10f))
        }
    }

    private fun coral(c: Canvas) {
        for ((color, width) in listOf(0xFF9C2F5C.toInt() to 23f, 0xFFF2709C.toInt() to 13f)) {
            val p = line(color, width)
            c.drawLine(0f, 4f, 0f, -84f, p)
            c.drawLine(0f, -28f, -36f, -58f, p)
            c.drawLine(-36f, -58f, -36f, -78f, p)
            c.drawLine(0f, -44f, 34f, -66f, p)
            c.drawLine(34f, -66f, 36f, -90f, p)
        }
    }

    private fun chest(c: Canvas) {
        softBox(c, -36f, -36f, 36f, 4f, 5f, 0xFFA8692F.toInt())
        softBox(c, -36f, -60f, 36f, -32f, 14f, 0xFFC27E3C.toInt())
        c.drawLine(-22f, -56f, -22f, 0f, line(GOLD, 7f))
        c.drawLine(22f, -56f, 22f, 0f, line(GOLD, 7f))
        softBox(c, -8f, -42f, 8f, -24f, 3f, GOLD, 4f)
    }

    private fun rainbow(c: Canvas) {
        val colors = intArrayOf(0xFFF27C7C.toInt(), 0xFFFFC27A.toInt(), 0xFFFFEB8A.toInt(), 0xFF9BDC9B.toInt(), 0xFF8FC0F5.toInt())
        colors.forEachIndexed { i, color ->
            val r = 94f - i * 12f
            rect.set(-r, -r, r, r)
            c.drawArc(rect, 180f, 180f, false, line(color, 13f))
        }
        for (x in floatArrayOf(-70f, 70f)) c.drawCircle(x, 0f, 26f, fill(WHITE))
    }

    private fun fir(c: Canvas) {
        softBox(c, -9f, -40f, 9f, 4f, 4f, 0xFF9A6539.toInt())
        for ((y, w) in listOf(-20f to 62f, -68f to 50f, -114f to 36f)) {
            path.rewind()
            path.moveTo(-w, y)
            path.lineTo(0f, y - 72f)
            path.lineTo(w, y)
            path.close()
            Pen.shape(c, path, 0xFF4E9A6B.toInt(), 5f, 0xFF2F6B4A.toInt())
            path.rewind()
            path.moveTo(-w * 0.42f, y - 42f)
            path.lineTo(0f, y - 72f)
            path.lineTo(w * 0.42f, y - 42f)
            path.lineTo(w * 0.14f, y - 50f)
            path.lineTo(-w * 0.14f, y - 40f)
            path.close()
            Pen.shape(c, path, WHITE, 3f, 0xFF9CC4DC.toInt())
        }
    }

    private fun snowman(c: Canvas) {
        val ink = 0xFF7FA9C4.toInt()
        c.drawLine(-24f, -56f, -48f, -76f, line(0xFF7A4E2B.toInt(), 5f))
        c.drawLine(24f, -56f, 48f, -76f, line(0xFF7A4E2B.toInt(), 5f))
        circle(c, 0f, -26f, 32f, WHITE, 5f, ink)
        circle(c, 0f, -76f, 24f, WHITE, 5f, ink)
        softBox(c, -20f, -60f, 20f, -50f, 5f, 0xFFE5382E.toInt(), 3f)
        softBox(c, -17f, -124f, 17f, -98f, 3f, 0xFF6F7F9A.toInt(), 4f)
        c.drawLine(-25f, -97f, 25f, -97f, line(edge(0xFF6F7F9A.toInt()), 7f))
        c.drawCircle(-8f, -82f, 3.5f, fill(INK))
        c.drawCircle(8f, -82f, 3.5f, fill(INK))
        c.drawLine(2f, -74f, 18f, -71f, line(0xFFFF8A2B.toInt(), 7f))
        for (y in intArrayOf(-38, -22)) c.drawCircle(0f, y.toFloat(), 3.5f, fill(INK))
    }

    private fun drift(c: Canvas) {
        for (pass in 0..1) {
            val p = if (pass == 0) line(0xFFA9CFE4.toInt(), 8f) else fill(WHITE)
            c.drawCircle(-30f, 4f, 20f, p)
            c.drawCircle(4f, -4f, 28f, p)
            c.drawCircle(36f, 5f, 18f, p)
        }
    }

    private fun reed(c: Canvas) {
        for ((x, h) in listOf(-22f to 66f, 2f to 92f, 24f to 74f)) {
            c.drawLine(x, ROOT, x + 3f, -h, line(0xFF6F8A3A.toInt(), 5f))
            c.drawLine(x + 2f, -h + 26f, x + 3f, -h + 2f, line(0xFF4E3119.toInt(), 15f))
            c.drawLine(x + 2f, -h + 26f, x + 3f, -h + 2f, line(0xFF8B5A2F.toInt(), 8f))
        }
        c.drawLine(-8f, 4f, -30f, -34f, line(0xFF6F8A3A.toInt(), 6f))
        c.drawLine(12f, 4f, 36f, -32f, line(0xFF6F8A3A.toInt(), 6f))
    }

    private fun puddle(c: Canvas) {
        rect.set(-62f, -8f, 62f, 16f)
        c.drawOval(rect, fill(0xFF5F3F24.toInt()))
        c.drawOval(rect, line(0xFF452B16.toInt(), 5f))
        c.drawLine(-28f, 1f, 6f, 1f, line(0xFF94704A.toInt(), 5f))
    }

    private fun lamp(c: Canvas) {
        for ((color, width) in listOf(edge(0xFF6E7C8C.toInt()) to 15f, 0xFF6E7C8C.toInt() to 6f)) {
            c.drawLine(0f, 2f, 0f, -190f, line(color, width))
            c.drawLine(0f, -190f, 40f, -190f, line(color, width))
        }
        softBox(c, 22f, -192f, 58f, -174f, 8f, 0xFFFFE98F.toInt())
    }

    private fun hydrant(c: Canvas) {
        val red = 0xFFE5382E.toInt()
        softBox(c, -26f, -42f, 26f, -28f, 5f, GOLD)
        softBox(c, -15f, -54f, 15f, 2f, 5f, red)
        softBox(c, -20f, -4f, 20f, 6f, 3f, red)
        softBox(c, -11f, -66f, 11f, -54f, 6f, red)
    }

    /** Kleines Bild einer Landschaft für die Auswahl. */
    fun preview(c: Canvas, of: World, area: RectF) {
        val w = area.width()
        val h = area.height()
        c.save()
        c.translate(area.left, area.top)
        sprite(c, "preview$of${w.toInt()}x${h.toInt()}", 0f, 0f, w, h) {
            val before = world
            world = of
            path.rewind()
            path.addRoundRect(3f, 3f, w - 3f, h - 3f, 16f, 16f, Path.Direction.CW)
            val frame = Path(path)
            it.save()
            it.clipPath(frame)
            val s = h / 460f
            it.scale(s, s)
            backdrop(it, w / s, 460f, 300f, 1f)
            val top = { x: Float -> 350f + 14f * sin(x / 90f) }
            val cells = when (of) { World.SNOW, World.MUD, World.UNDERWATER, World.CLOUDS -> 0..3; else -> 0..2 }
            for (cell in cells) deco(it, cell, top)
            ground(it, -20f, w / s + 20f, 480f, top)
            it.restore()
            it.drawPath(frame, line(INK, 4f))
            world = before
        }
        c.restore()
    }

    private const val HOUSE = 130f
    private val path = Path()

    /** Stelle der Deko in einem Abschnitt der Strecke. */
    fun decoX(cell: Int) = cell * DECO_CELL + 150f * noise(cell, 1)

    private fun tree(c: Canvas) = tree(c, 0xFF67B441.toInt(), 0xFF8CCF5B.toInt(), 0xFF3C6E25.toInt())

    private fun tree(c: Canvas, leaf: Int, light: Int, ink: Int) {
        softBox(c, -11f, -80f, 11f, 4f, 6f, 0xFF9A6539.toInt())
        for (pass in 0..1) {
            val p = if (pass == 0) line(ink, 10f) else fill(leaf)
            c.drawCircle(-36f, -104f, 32f, p)
            c.drawCircle(36f, -104f, 32f, p)
            c.drawCircle(0f, -142f, 42f, p)
            c.drawCircle(0f, -98f, 34f, p)
        }
        c.drawCircle(-10f, -152f, 15f, fill(light))
        c.drawCircle(-40f, -112f, 10f, fill(light))
    }

    private fun bush(c: Canvas) {
        for (pass in 0..1) {
            val p = if (pass == 0) line(0xFF3C6E25.toInt(), 10f) else fill(0xFF5DA83C.toInt())
            c.drawCircle(-34f, -16f, 24f, p)
            c.drawCircle(0f, -28f, 32f, p)
            c.drawCircle(34f, -16f, 24f, p)
        }
        c.drawCircle(-8f, -36f, 10f, fill(0xFF82C957.toInt()))
    }

    private fun tuft(c: Canvas) {
        val p = line(0xFF4B7F22.toInt(), 5f)
        c.drawLine(0f, 0f, -14f, -20f, p)
        c.drawLine(2f, 0f, 2f, -28f, p)
        c.drawLine(4f, 0f, 18f, -20f, p)
    }

    private fun flower(c: Canvas, x: Float, h: Float, color: Int) {
        c.drawLine(x, ROOT, x, -h, line(0xFF4B7F22.toInt(), 5f))
        blossom(c, x, -h, 8f, color, 3f, edge(color))
    }

    /** Höhe der Wasseroberfläche in einer Schlucht. */
    fun water(ground: Float, bottom: Float) = ground + (bottom - ground) * 0.5f

    /** Schlucht mit Wasser, hinter die beiden Bodenkanten gezeichnet. Das Wasser reicht bis [deep]. */
    fun gorge(c: Canvas, from: Float, to: Float, ground: Float, bottom: Float, time: Float, deep: Float = bottom) {
        c.drawRect(from, ground + 14f, to, bottom, fill(theme.gorge))
        val water = water(ground, bottom)
        c.drawRect(from, water, to, deep, fill(theme.water))
        val n = 5
        val step = (to - from) / n
        for (i in 0 until n) {
            val y = water + 3f * sin(time * 3f + i)
            c.drawLine(from + i * step + 5f, y, from + (i + 1) * step - 5f, y, line(0xFFD6F1FF.toInt(), 6f))
        }
    }

    /** Kiesel im Erdreich, [y] ist die Höhe des Bodens darüber. */
    fun pebbles(c: Canvas, cell: Int, y: Float) {
        val x = cell * 90f + 60f * noise(cell, 21)
        val r = 4f + 7f * noise(cell, 22)
        rect.set(x - r * 1.4f, y + 60f + 130f * noise(cell, 23) - r, x + r * 1.4f, y + 60f + 130f * noise(cell, 23) + r)
        c.drawOval(rect, fill(theme.pebble))
        c.drawOval(rect, line(theme.soilInk, 3f))
    }
}
