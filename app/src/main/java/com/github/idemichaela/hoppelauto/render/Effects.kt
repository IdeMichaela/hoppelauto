package com.github.idemichaela.hoppelauto.render

import android.graphics.Canvas
import kotlin.random.Random

/** Kleine Effekte: Staubwolken, Sternchen und Münzen, die zum Zähler fliegen. */
class Effects {
    private class Puff(var x: Float, var y: Float, val vx: Float, val vy: Float, val size: Float, val color: Int, val star: Boolean) {
        var age = 0f
    }

    private class Flying(val x: Float, val y: Float) {
        var age = 0f
    }

    private val puffs = ArrayList<Puff>()
    private val flying = ArrayList<Flying>()

    /** Staub, Wasser oder Rauch, in Weltkoordinaten. */
    fun puff(x: Float, y: Float, color: Int = Scenery.dust, size: Float = 12f) {
        if (puffs.size < 80) puffs += Puff(x, y, Random.nextFloat() * 60f - 30f, -20f - Random.nextFloat() * 50f, size, color, false)
    }

    /** Fliegende Sternchen, in Weltkoordinaten. */
    fun stars(x: Float, y: Float, n: Int = 7) = repeat(n) {
        puffs += Puff(x, y, Random.nextFloat() * 420f - 210f, -80f - Random.nextFloat() * 260f, 25f, 0xFFFFD43B.toInt(), true)
    }

    /** Eingesammelte Münze, die zum Zähler fliegt, in Bildschirmkoordinaten. */
    fun coin(x: Float, y: Float) {
        flying += Flying(x, y)
    }

    /** Lässt alles [dt] Sekunden altern und räumt Fertiges weg. */
    fun update(dt: Float) {
        for (p in puffs) {
            p.age += dt / 0.8f
            p.x += p.vx * dt
            p.y += p.vy * dt
        }
        for (f in flying) f.age += dt / 0.45f
        puffs.removeAll { it.age >= 1f }
        flying.removeAll { it.age >= 1f }
    }

    /** Staub und Sternchen, in Weltkoordinaten. */
    fun drawWorld(c: Canvas) {
        for (p in puffs) {
            if (p.star) star(c, p)
            else {
                val alpha = ((p.color ushr 24) * (1f - p.age)).toInt()
                c.drawCircle(p.x, p.y, p.size * (0.6f + p.age), Pen.fill((alpha shl 24) or (p.color and 0xFFFFFF)))
            }
        }
    }

    private fun star(c: Canvas, p: Puff) {
        val s = 1f - p.age * 0.7f
        c.save()
        c.translate(p.x, p.y)
        c.scale(s, s)
        Pen.sprite(c, "spark" to p.color, -p.size - 4f, -p.size - 4f, p.size + 4f, p.size + 4f) { Pen.star(it, 0f, 0f, p.size, p.color, 3f) }
        c.restore()
    }

    /** Münzen auf dem Weg zum Zähler bei [targetX], [targetY]. */
    fun drawCoins(c: Canvas, targetX: Float, targetY: Float, time: Float) {
        for (f in flying) {
            val t = f.age * f.age
            Props.coin(c, f.x + (targetX - f.x) * t, f.y + (targetY - f.y) * t, 25f, time)
        }
    }
}
