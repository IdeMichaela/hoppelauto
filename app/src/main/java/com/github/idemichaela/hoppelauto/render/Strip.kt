package com.github.idemichaela.hoppelauto.render

import android.graphics.Canvas
import android.graphics.Path
import android.os.Build
import kotlin.math.floor

/**
 * Fläche zwischen zwei Kurven, für Boden und Hügel. Als Dreiecke gezeichnet, denn große, krumme Pfade
 * muss Android in jedem Bild neu berechnen, und das ist auf älteren Geräten langsam.
 */
class Strip {
    val x = FloatArray(MAX)
    val top = FloatArray(MAX)
    val bottom = FloatArray(MAX)

    /** Letzter benutzter Index. */
    var last = 0
        private set

    private val corners = FloatArray(MAX * 4)
    private val lines = FloatArray(MAX * 4)
    private val path = Path()

    /**
     * Verteilt die Stützstellen von [from] bis [to] im Abstand [step]. Dazwischen liegen sie auf festen Stellen der Strecke,
     * sonst flackern spitze Kuppen beim Fahren. Danach [top] und [bottom] bis [last] füllen.
     */
    fun sample(from: Float, to: Float, step: Float) {
        val wide = maxOf(step, (to - from) / (MAX - 4))
        val before = floor(from / wide).toInt()
        last = 0
        x[0] = from
        while ((before + last + 1) * wide < to) {
            last++
            x[last] = (before + last) * wide
        }
        x[++last] = to
    }

    /** Malt die Fläche zwischen [top] und [bottom]. */
    fun fill(c: Canvas, color: Int) {
        // Dreiecke zeichnet die Grafikkarte erst ab Android 10.
        if (Build.VERSION.SDK_INT >= 29) {
            for (i in 0..last) {
                corners[i * 4] = x[i]
                corners[i * 4 + 1] = top[i]
                corners[i * 4 + 2] = x[i]
                corners[i * 4 + 3] = bottom[i]
            }
            c.drawVertices(
                Canvas.VertexMode.TRIANGLE_STRIP, (last + 1) * 4, corners, 0,
                null, 0, null, 0, null, 0, 0, Pen.fill(color),
            )
        } else {
            path.rewind()
            path.moveTo(x[0], top[0])
            for (i in 1..last) path.lineTo(x[i], top[i])
            for (i in last downTo 0) path.lineTo(x[i], bottom[i])
            path.close()
            c.drawPath(path, Pen.fill(color))
        }
    }

    /** Linie entlang von [ys], um [shift] nach unten versetzt. */
    fun line(c: Canvas, ys: FloatArray, shift: Float, color: Int, width: Float) {
        for (i in 0 until last) {
            lines[i * 4] = x[i]
            lines[i * 4 + 1] = ys[i] + shift
            lines[i * 4 + 2] = x[i + 1]
            lines[i * 4 + 3] = ys[i + 1] + shift
        }
        c.drawLines(lines, 0, last * 4, Pen.line(color, width))
    }

    /** Senkrechte Kanten links und rechts. */
    fun sides(c: Canvas, color: Int) {
        for (i in intArrayOf(0, last)) c.drawLine(x[i], top[i], x[i], bottom[i], Pen.line(color, 5f))
    }

    companion object {
        const val MAX = 400
    }
}
