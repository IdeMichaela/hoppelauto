package com.github.idemichaela.hoppelauto.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

const val INK = 0xFF33302E.toInt()
const val WHITE = 0xFFFFFFFF.toInt()
const val GOLD = 0xFFFFC928.toInt()

/** Stifte und Grundformen im Comic-Stil. Nur vom UI-Thread benutzen. */
object Pen {
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
        strokeJoin = Paint.Join.ROUND
    }
    private val rect = RectF()
    private val path = Path()

    // ---- Vorgezeichnete Bilder: viel schneller als jedes Mal alle Formen neu zu malen ----

    /** Fertiges Bild und sein Platz in virtuellen Einheiten. */
    private class Sprite(val bitmap: Bitmap, val area: RectF)

    /** Dasselbe Bild kann in mehreren Feinheiten vorliegen, zum Beispiel das Auto in der Garage und auf einer Kachel. */
    private data class SpriteKey(val name: Any, val detail: Float)

    /** Nach letzter Benutzung sortiert: Wird es zu viel, fliegt das älteste Bild zuerst hinaus. */
    private val sprites = LinkedHashMap<SpriteKey, Sprite>(64, 0.75f, true)
    private var spriteBytes = 0
    private val spritePaint = Paint(Paint.FILTER_BITMAP_FLAG)

    /** Pixel pro virtueller Einheit. */
    var resolution = 1f
        set(value) {
            if (field == value) return
            field = value
            sprites.clear()
            spriteBytes = 0
        }

    /**
     * Zeichnet das Bild [name] und malt es beim ersten Mal mit [paint] in den Bereich [l], [t], [r], [b].
     * Alles, was das Aussehen ändert, muss in [name] stecken. Zu sehen ist das Bild mit der Vergrößerung [scale].
     */
    fun sprite(c: Canvas, name: Any, l: Float, t: Float, r: Float, b: Float, scale: Float = 1f, paint: (Canvas) -> Unit) {
        val key = SpriteKey(name, if (scale <= 0.6f) 0.5f else if (scale <= 1.2f) 1f else if (scale <= 2f) 1.6f else 3f)
        val s = sprites[key] ?: paintSprite(l, t, r, b, key.detail, paint).also { keep(key, it) }
        c.drawBitmap(s.bitmap, null, s.area, spritePaint)
    }

    private fun paintSprite(l: Float, t: Float, r: Float, b: Float, detail: Float, paint: (Canvas) -> Unit): Sprite {
        val q = resolution * 1.2f * detail
        val bitmap = Bitmap.createBitmap(ceil((r - l) * q).toInt(), ceil((b - t) * q).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(q, q)
        canvas.translate(-l, -t)
        paint(canvas)
        return Sprite(bitmap, RectF(l, t, l + bitmap.width / q, t + bitmap.height / q))
    }

    private fun keep(key: SpriteKey, sprite: Sprite) {
        sprites[key] = sprite
        spriteBytes += sprite.bitmap.byteCount
        val oldest = sprites.entries.iterator()
        // Nicht recycle() aufrufen: Das laufende Bild kann den Eintrag noch brauchen.
        while (spriteBytes > MAX_SPRITE_BYTES && sprites.size > 1) {
            spriteBytes -= oldest.next().value.bitmap.byteCount
            oldest.remove()
        }
    }

    /** Reicht für mehrere volle Bildschirme samt Garage, auch auf großen Tablets. */
    private const val MAX_SPRITE_BYTES = 48 * 1024 * 1024

    /** Der gemeinsame Füllstift, gültig bis zum nächsten Aufruf. */
    fun fill(color: Int): Paint = fill.also { it.color = color }

    /** Der gemeinsame Linienstift, gültig bis zum nächsten Aufruf. */
    fun line(color: Int, width: Float): Paint = line.also {
        it.color = color
        it.strokeWidth = width
    }

    /** Gefüllte Form mit Umriss. */
    fun shape(c: Canvas, p: Path, color: Int, outline: Float = 5f, ink: Int = INK) {
        c.drawPath(p, fill(color))
        if (outline > 0) c.drawPath(p, line(ink, outline))
    }

    fun circle(c: Canvas, x: Float, y: Float, r: Float, color: Int, outline: Float = 5f, ink: Int = INK) {
        c.drawCircle(x, y, r, fill(color))
        if (outline > 0) c.drawCircle(x, y, r, line(ink, outline))
    }

    fun box(
        c: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float,
        color: Int, outline: Float = 5f, ink: Int = INK,
    ) {
        rect.set(l, t, r, b)
        c.drawRoundRect(rect, radius, radius, fill(color))
        if (outline > 0) c.drawRoundRect(rect, radius, radius, line(ink, outline))
    }

    /** Text mit dunklem Rand, senkrecht mittig bei [y]. Zu langer wird auf [maxWidth] verkleinert. */
    fun text(
        c: Canvas, s: String, x: Float, y: Float, size: Float,
        color: Int = WHITE, align: Paint.Align = Paint.Align.CENTER, maxWidth: Float = Float.MAX_VALUE,
    ) {
        textPaint.textAlign = align
        textPaint.textSize = size
        val width = textPaint.measureText(s)
        if (width > maxWidth) textPaint.textSize = size * maxWidth / width
        val base = y - (textPaint.ascent() + textPaint.descent()) / 2
        textPaint.style = Paint.Style.STROKE
        textPaint.strokeWidth = textPaint.textSize * 0.2f
        textPaint.color = INK
        c.drawText(s, x, base, textPaint)
        textPaint.style = Paint.Style.FILL
        textPaint.color = color
        c.drawText(s, x, base, textPaint)
    }

    fun textWidth(s: String, size: Float): Float {
        textPaint.textSize = size
        return textPaint.measureText(s)
    }

    /** Stabile Zufallszahl 0..1 für Deko. */
    fun noise(n: Int, salt: Int = 0): Float {
        var h = n * 374761393 + salt * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xFFFF) / 65536f
    }

    /** Mischt [share] von [b] in [a]. */
    fun mix(a: Int, b: Int, share: Float): Int {
        fun part(x: Int, y: Int) = (x + (y - x) * share).toInt()
        return Color.rgb(part(Color.red(a), Color.red(b)), part(Color.green(a), Color.green(b)), part(Color.blue(a), Color.blue(b)))
    }

    /** Dieselbe Farbe dunkler, für Ränder. */
    fun darker(color: Int, share: Float = 0.3f) = mix(color, Color.BLACK, share)

    fun blossom(c: Canvas, x: Float, y: Float, r: Float, color: Int, outline: Float, ink: Int = INK) {
        for (pass in 0..1) for (i in 0 until 6) {
            val a = i * PI.toFloat() / 3
            val p = if (pass == 0) line(ink, outline * 2) else fill(color)
            c.drawCircle(x + cos(a) * r, y + sin(a) * r, r * 0.62f, p)
        }
        c.drawCircle(x, y, r * 0.65f, fill(GOLD))
    }

    fun star(c: Canvas, x: Float, y: Float, r: Float, color: Int, outline: Float, ink: Int = INK) {
        path.rewind()
        for (i in 0 until 10) {
            val a = -PI.toFloat() / 2 + i * PI.toFloat() / 5
            val q = if (i % 2 == 0) r else r * 0.48f
            if (i == 0) path.moveTo(x + cos(a) * q, y + sin(a) * q) else path.lineTo(x + cos(a) * q, y + sin(a) * q)
        }
        path.close()
        shape(c, path, color, outline, ink)
    }

    /** Schleife mit dem Knoten bei ([x], [y]): zwei Schlaufen, innen in der Farbe [fold]. */
    fun bow(c: Canvas, x: Float, y: Float, s: Float, color: Int, fold: Int, outline: Float) {
        for (side in intArrayOf(-1, 1)) {
            val k = side * s
            path.rewind()
            path.moveTo(x, y)
            path.cubicTo(x + 8f * k, y - 16f * s, x + 27f * k, y - 24f * s, x + 30f * k, y - 12f * s)
            path.cubicTo(x + 33f * k, y + 2f * s, x + 14f * k, y + 6f * s, x, y)
            path.close()
            shape(c, path, color, outline)
            path.rewind()
            path.moveTo(x + 11f * k, y - 4f * s)
            path.cubicTo(x + 16f * k, y - 11f * s, x + 24f * k, y - 14f * s, x + 24f * k, y - 9f * s)
            path.cubicTo(x + 24f * k, y - 3f * s, x + 17f * k, y - 2f * s, x + 11f * k, y - 4f * s)
            path.close()
            c.drawPath(path, fill(fold))
        }
        box(c, x - 6f * s, y - 7f * s, x + 6f * s, y + 6f * s, 4f * s, color, outline)
    }

    fun heart(c: Canvas, x: Float, y: Float, r: Float, color: Int, outline: Float) {
        path.rewind()
        path.moveTo(x, y + r)
        path.cubicTo(x - r * 1.7f, y - r * 0.1f, x - r * 0.9f, y - r * 1.3f, x, y - r * 0.4f)
        path.cubicTo(x + r * 0.9f, y - r * 1.3f, x + r * 1.7f, y - r * 0.1f, x, y + r)
        path.close()
        shape(c, path, color, outline)
    }
}
