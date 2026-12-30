package com.github.idemichaela.hoppelauto.ui

import android.graphics.Canvas
import android.graphics.RectF
import android.os.SystemClock
import com.github.idemichaela.hoppelauto.R
import com.github.idemichaela.hoppelauto.model.Animal
import com.github.idemichaela.hoppelauto.model.Body
import com.github.idemichaela.hoppelauto.model.CarColor
import com.github.idemichaela.hoppelauto.model.CarConfig
import com.github.idemichaela.hoppelauto.model.Extra
import com.github.idemichaela.hoppelauto.model.Hair
import com.github.idemichaela.hoppelauto.model.Hairstyle
import com.github.idemichaela.hoppelauto.model.Hat
import com.github.idemichaela.hoppelauto.model.Part
import com.github.idemichaela.hoppelauto.model.Skin
import com.github.idemichaela.hoppelauto.model.Sticker
import com.github.idemichaela.hoppelauto.model.Wheel
import com.github.idemichaela.hoppelauto.model.World
import com.github.idemichaela.hoppelauto.render.CarPainter
import com.github.idemichaela.hoppelauto.render.Controls
import com.github.idemichaela.hoppelauto.render.DriverPainter
import com.github.idemichaela.hoppelauto.render.Effects
import com.github.idemichaela.hoppelauto.render.GOLD
import com.github.idemichaela.hoppelauto.render.INK
import com.github.idemichaela.hoppelauto.render.Pen
import com.github.idemichaela.hoppelauto.render.Props
import com.github.idemichaela.hoppelauto.render.Scenery
import com.github.idemichaela.hoppelauto.render.WHITE
import com.github.idemichaela.hoppelauto.sound.Sound
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/** Werkstatt: links das Auto, rechts die Teile. Ein Tipp probiert an, der zweite kauft. */
class GarageScreen(game: GameView) : Screen(game) {
    private val tabs: List<List<Part>> = listOf(
        Body.entries, CarColor.entries, Wheel.entries, Sticker.entries, Extra.entries,
        Skin.entries + Animal.entries, Hairstyle.entries, Hair.entries, Hat.entries, World.entries,
    )
    /** Namen der Teile zum Vorlesen, gleiche Reihenfolge wie [tabs]. */
    private val names = listOf(
        R.array.bodies, R.array.car_colors, R.array.wheels, R.array.stickers, R.array.extras,
        R.array.heads, R.array.hairstyles, R.array.hair, R.array.hats, R.array.worlds,
    )
    private var tab = 0
    private val tabAreas = List(tabs.size) { RectF() }
    private val options = List(tabs.maxOf { it.size }) { RectF() }
    private val panel = RectF()

    /** Reiter oben, zum seitlichen Wischen. */
    private val strip = RectF()
    private var tabScroll = 0f
    private var tabScrollMax = 0f
    private var tabScrollV = 0f
    private var pressedTab = -1
    private var fingerX = 0f

    /** Sichtbarer Ausschnitt der Auswahl; mehr als zwei Reihen lassen sich hochwischen. */
    private val grid = RectF()
    private var scroll = 0f
    private var scrollMax = 0f
    private var scrollV = 0f
    private var finger = -1
    private var fingerY = 0f
    private var inStrip = false
    private var pressed = -1
    private var dragged = false
    private var dragStart = 0f
    private var movedAt = 0L

    /** Stand beider Listen, den die Vorlesehilfe kennt. */
    private var toldScroll = 0f
    private var toldTabScroll = 0f
    private val effects = Effects()
    private var bounce = 0f
    private var bounceV = 0f
    private var shakeIndex = -1

    /** Noch nicht gekauftes Teil, das gerade am Auto anprobiert wird. */
    private var trying: Part? = null
    private val shownCar get() = trying?.let { store.car.with(it) } ?: store.car
    private var shake = 0f

    /** Auch eine Landschaft, die nur anprobiert wird, ist gleich zu sehen und zu hören. */
    override val music get() = trying as? World ?: store.world

    init {
        openTab(0)
    }

    private val stageX get() = (game.left + panel.left) / 2
    private val stageY get() = game.vh * 0.74f

    private fun layout() {
        val w = min((game.right - game.left) * 0.52f, 700f)
        val h = min(game.bottom - game.top - 48f, 780f)
        val t = game.top + (game.bottom - game.top - h) / 2
        panel.set(game.right - w - 28f, t, game.right - 28f, t + h)
        val pad = 22f
        val tabGap = 12f
        strip.set(panel.left + 8f, t + 10f, panel.right - 8f, t + pad + 118f + 10f)
        // Ein halber Reiter am Rand zeigt, dass es weitergeht.
        val tabW = (w - pad) / (if (w < 600f) 4.5f else 5.5f) - tabGap
        tabScrollMax = (pad * 2 + tabs.size * (tabW + tabGap) - tabGap - w).coerceAtLeast(0f)
        tabScroll = tabScroll.coerceIn(0f, tabScrollMax)
        tabAreas.forEachIndexed { i, r ->
            val l = panel.left + pad + i * (tabW + tabGap) - tabScroll
            r.set(l, t + pad, l + tabW, t + pad + 118f)
        }
        val gridTop = t + pad * 2 + 118f
        grid.set(panel.left + 8f, gridTop - 8f, panel.right - 8f, panel.bottom - 10f)
        val rows = (tabs[tab].size + COLUMNS - 1) / COLUMNS
        val scrollable = rows > 2
        val gap = 18f
        val cellW = (w - pad * 2 - gap * (COLUMNS - 1) - if (scrollable) 14f else 0f) / COLUMNS
        // Bei mehr Reihen schaut die dritte schon ein Stück hervor.
        val visible = panel.bottom - gridTop - pad
        val cellH = if (scrollable) (visible - gap) / 2.2f else (visible - gap) / 2f
        scrollMax = (rows * (cellH + gap) - gap - visible).coerceAtLeast(0f)
        scroll = scroll.coerceIn(0f, scrollMax)
        options.forEachIndexed { i, r ->
            val l = panel.left + pad + (i % COLUMNS) * (cellW + gap)
            val y = gridTop + (i / COLUMNS) * (cellH + gap) - scroll
            r.set(l, y, l + cellW, y + cellH)
        }
    }

    private fun openTab(index: Int) {
        tab = index
        trying = null
        scroll = 0f
        scrollV = 0f
        // Ein aufliegender Finger meint noch ein Teil des alten Reiters.
        finger = -1
        pressed = -1
        pressedTab = -1
        layout()
        // Das gewählte Teil soll zu sehen sein.
        val selected = tabs[tab].indexOfFirst(::isSelected)
        if (selected >= 0) scroll = (options[selected].bottom - grid.bottom + 40f).coerceIn(0f, scrollMax)
    }

    private fun showTab(index: Int) {
        openTab(index)
        // Den neuen Reiter ganz ins Bild holen.
        val r = tabAreas[index]
        tabScroll += (r.right + 40f - strip.right).coerceAtLeast(0f) - (strip.left + 40f - r.left).coerceAtLeast(0f)
        game.sounds.play(Sound.TAP)
        game.targetsChanged()
    }

    /** Alles Sichtbare; Pfeil-Ziele blättern weiter, weil Wischen mit Vorlesehilfe oder Tastatur nicht geht. */
    override val targets: List<Target>
        get() {
            layout()
            val list = arrayListOf(
                homeTarget,
                Target(RectF(game.left + 116f, game.top + 20f, game.left + 290f, game.top + 92f), game.str(R.string.coins_label, store.coins), key = "coins"),
            )
            val tabNames = game.list(R.array.garage_tabs)
            tabAreas.forEachIndexed { i, r ->
                val shown = RectF(r)
                if (shown.intersect(strip)) list += Target(shown, tabNames[i], selected = i == tab, key = "tab$i") { showTab(i) }
            }
            val partNames = game.list(names[tab])
            tabs[tab].forEachIndexed { i, part ->
                val shown = RectF(options[i])
                if (!shown.intersect(grid) || shown.height() < 40f) return@forEachIndexed
                val price = game.count(R.plurals.coins, part.price)
                val label = when {
                    store.isUnlocked(part) -> partNames[i]
                    part == trying -> game.str(R.string.part_buy, partNames[i], price)
                    else -> game.str(R.string.part_price, partNames[i], price)
                }
                // Erst anprobieren, beim zweiten Mal kaufen.
                list += Target(shown, label, isSelected(part), key = part) { choose(i, onPrice = part == trying) }
            }
            val page = grid.height() * 0.8f
            if (scroll < scrollMax - 1f) list += Target(RectF(panel.right - 80f, grid.bottom - 60f, panel.right, grid.bottom), game.str(R.string.more)) { scroll += page }
            if (scroll > 1f) list += Target(RectF(panel.right - 80f, grid.top, panel.right, grid.top + 60f), game.str(R.string.less)) { scroll -= page }
            return list
        }

    private fun isSelected(part: Part) = part == store.world || store.car.has(part)

    override fun update(dt: Float) {
        super.update(dt)
        effects.update(dt)
        bounceV += (-bounce * 260f - bounceV * 9f) * dt
        bounce += bounceV * dt
        if (finger < 0) {
            scroll += scrollV * dt
            scrollV *= (1f - 4f * dt).coerceAtLeast(0f)
            tabScroll += tabScrollV * dt
            tabScrollV *= (1f - 4f * dt).coerceAtLeast(0f)
            // Erst wenn die Listen stehen, sonst käme in jedem Bild eine Meldung.
            if (abs(scrollV) < 5f && abs(tabScrollV) < 5f && (abs(scroll - toldScroll) > 1f || abs(tabScroll - toldTabScroll) > 1f)) {
                layout()
                toldScroll = scroll
                toldTabScroll = tabScroll
                game.targetsChanged()
            }
        }
        shake = (shake - dt * 2.2f).coerceAtLeast(0f)
    }

    override fun draw(c: Canvas) {
        layout()
        Scenery.world = music
        val w = game.vw
        val h = game.vh
        Scenery.backdrop(c, w, h, 0f, time)
        val ground = { x: Float -> stageY + 10f * sin(x / 210f) }
        for (cell in 0..(w / Scenery.DECO_CELL).toInt()) Scenery.deco(c, cell, ground)
        Scenery.ground(c, -20f, w + 20f, h + 20f, ground)

        c.save()
        c.translate(stageX, ground(stageX) + 8f)
        val s = min((panel.left - game.left - 40f) / 290f, 1.9f)
        c.scale(s, s)
        CarPainter.draw(c, shownCar, time * 60f, bounce.coerceIn(-12f, 12f) + sin(time * 5f), lights = true, scale = s)
        c.restore()
        effects.drawWorld(c)

        Pen.box(c, panel.left, panel.top, panel.right, panel.bottom, 36f, 0xFFFFF6DF.toInt(), 6f)
        c.save()
        c.clipRect(strip)
        tabAreas.forEachIndexed { i, r -> if (r.right > strip.left && r.left < strip.right) drawTab(c, i, r) }
        c.restore()
        if (tabScroll > 4f) more(c, strip.left + 16f, -1)
        if (tabScroll < tabScrollMax - 4f) more(c, strip.right - 16f, 1)
        c.save()
        c.clipRect(grid)
        for (i in tabs[tab].indices) if (options[i].bottom > grid.top && options[i].top < grid.bottom) drawOption(c, i, options[i])
        c.restore()
        if (scrollMax > 0f) {
            val x = panel.right - 17f
            val top = grid.top + 10f
            val length = grid.bottom - 14f - top
            val thumb = length * length / (length + scrollMax)
            val y = top + (length - thumb) * scroll / scrollMax
            Pen.box(c, x - 6f, top, x + 6f, top + length, 6f, 0xFFE7DEC6.toInt(), 0f)
            Pen.box(c, x - 6f, y, x + 6f, y + thumb, 6f, 0xFFFF8A3D.toInt(), 3f)
        }

        drawHome(c, arrow = true)
        Controls.coinCounter(c, game.left + 116f, game.top + 56f, store.coins, time)
    }

    private fun drawTab(c: Canvas, i: Int, r: RectF) {
        val active = i == tab
        Pen.box(c, r.left, r.top, r.right, r.bottom, 24f, if (active) 0xFFFFC94A.toInt() else 0xFFE7DEC6.toInt(), if (active) 6f else 4f)
        val x = r.centerX()
        val y = r.centerY()
        when (i) {
            1 -> CarColor.entries.take(6).forEachIndexed { k, color ->
                Pen.circle(c, x + (k % 3 - 1) * 26f, y + (k / 3) * 30f - 15f, 11f, color.argb, 4f)
            }
            0 -> fitCar(c, store.car.copy(wheel = Wheel.NORMAL, sticker = Sticker.NONE, extra = Extra.NONE), r)
            2 -> CarPainter.wheel(c, store.car.wheel, x, y, 34f, time * 40f)
            3 -> Pen.star(c, x, y + 3f, 36f, GOLD, 5f)
            4 -> CarPainter.extra(c, if (store.car.extra == Extra.NONE) Extra.CROWN else store.car.extra, x, y + 26f, 0.95f, time * 60f)
            5 -> DriverPainter.icon(c, store.car, x, y, 94f)
            6 -> Controls.comb(c, x, y)
            7 -> Controls.brush(c, x, y, store.car.hair.argb)
            8 -> hat(c, if (store.car.hat == Hat.NONE) Hat.CAP else store.car.hat, x, y, 1.6f)
            9 -> Scenery.preview(c, store.world, RectF(r.left + 9f, r.top + 20f, r.right - 9f, r.bottom - 20f))
        }
    }

    /** Kleiner Pfeil am Rand der Reiter. */
    private fun more(c: Canvas, x: Float, direction: Int) {
        val y = tabAreas[0].centerY()
        Pen.circle(c, x, y, 19f, 0xFFFF8A3D.toInt(), 4f)
        c.drawLine(x - 4f * direction, y - 8f, x + 5f * direction, y, Pen.line(WHITE, 6f))
        c.drawLine(x - 4f * direction, y + 8f, x + 5f * direction, y, Pen.line(WHITE, 6f))
    }

    /** Nur der Hut, mittig auf ([x], [y]). */
    private fun hat(c: Canvas, hat: Hat, x: Float, y: Float, s: Float) {
        c.save()
        c.translate(x, y + 13f * s)
        c.scale(s, s)
        DriverPainter.hatIcon(c, hat)
        c.restore()
    }

    private fun fitCar(c: Canvas, car: CarConfig, r: RectF) {
        val s = min((r.width() - 18f) / 290f, (r.height() - 20f) / 172f)
        c.save()
        c.translate(r.centerX(), r.centerY() + 74f * s)
        c.scale(s, s)
        CarPainter.draw(c, car, scale = s)
        c.restore()
    }

    private fun drawOption(c: Canvas, i: Int, r: RectF) {
        val part = tabs[tab][i]
        val car = store.car
        val selected = isSelected(part)
        val locked = !store.isUnlocked(part)
        c.save()
        if (i == shakeIndex && shake > 0f) c.translate(12f * shake * sin(shake * 40f), 0f)
        Pen.box(
            c, r.left, r.top, r.right, r.bottom, 26f,
            if (selected) 0xFFC9F0A4.toInt() else if (part == trying) 0xFFFFF0B8.toInt() else WHITE,
            if (selected || part == trying) 8f else 4f,
            if (selected) 0xFF4FA02B.toInt() else if (part == trying) 0xFFFF8A3D.toInt() else INK,
        )
        val x = r.centerX()
        val k = (r.width() / 190f).coerceIn(0.72f, 1f)
        val room = if (locked) 50f * k else 0f
        val area = RectF(r.left + 6f, r.top + 6f, r.right - 6f, r.bottom - 6f - room)
        val size = min(area.width(), area.height())
        when (part) {
            is CarColor -> Pen.circle(c, x, area.centerY(), size * 0.34f, part.argb, 6f).also {
                c.drawCircle(x - size * 0.11f, area.centerY() - size * 0.13f, size * 0.06f, Pen.fill(0x99FFFFFF.toInt()))
            }
            is Body -> fitCar(
                c, car.copy(body = part, wheel = Wheel.NORMAL, sticker = Sticker.NONE, extra = Extra.NONE), area,
            )
            is Wheel -> CarPainter.wheel(c, part, x, area.centerY(), size * 0.38f, 0f)
            is Sticker -> if (part == Sticker.NONE) nothing(c, x, area.centerY(), size) else CarPainter.sticker(c, part, x, area.centerY(), size / 72f)
            is Extra -> if (part == Extra.NONE) nothing(c, x, area.centerY(), size) else CarPainter.extra(c, part, x, area.centerY() + size * if (part == Extra.SURFBOARD) 0.15f else 0.3f, size / if (part == Extra.SURFBOARD) 150f else if (part == Extra.ROCKET || part == Extra.HELICOPTER) 118f else 100f, time * 60f)
            is Skin, is Animal, is Hairstyle, is Hair -> DriverPainter.icon(c, car.with(part), x, area.centerY(), size)
            is Hat -> if (part == Hat.NONE) nothing(c, x, area.centerY(), size) else hat(c, part, x, area.centerY(), size / 56f)
            is World -> Scenery.preview(c, part, RectF(area.left + 6f, area.top + 6f, area.right - 6f, area.bottom - 4f))
        }
        if (locked) {
            // Der Münzbereich ist der Kaufen-Knopf; beim Anprobieren pulsiert er.
            if (part == trying && store.coins >= part.price) (1.06f + 0.06f * sin(time * 7f)).let { c.scale(it, it, x, r.bottom - 8f - 23f * k) }
            val s = part.price.toString()
            val half = (56f + Pen.textWidth(s, 34f)) / 2 * k
            val y = r.bottom - 8f - 23f * k
            val color = if (store.coins >= part.price) 0xFF6CC43A.toInt() else 0xFFA39C8B.toInt()
            Pen.box(c, x - half - 6f, y - 21f * k, x + half + 6f, y + 21f * k, 21f, color, 4f)
            Props.coin(c, x - half + 17f * k, y, 16f * k, 0f)
            Pen.text(c, s, x - half + 40f * k, y, 34f * k, align = android.graphics.Paint.Align.LEFT)
        }
        c.restore()
    }

    /** Durchgestrichener Kreis: ohne. */
    private fun nothing(c: Canvas, x: Float, y: Float, size: Float) {
        val q = size * 0.2f
        c.drawCircle(x, y, size * 0.3f, Pen.line(0xFFB5AE9C.toInt(), 10f))
        c.drawLine(x - q, y + q, x + q, y - q, Pen.line(0xFFB5AE9C.toInt(), 10f))
    }

    override fun down(id: Int, x: Float, y: Float) {
        if (hitsHome(x, y)) {
            game.openMenu()
            return
        }
        // Der neueste Finger gilt: Eine aufliegende Hand soll den Tipp nicht verderben.
        if (!panel.contains(x, y)) return
        finger = id
        fingerX = x
        fingerY = y
        dragged = false
        inStrip = strip.contains(x, y)
        dragStart = if (inStrip) x else y
        movedAt = SystemClock.uptimeMillis()
        if (inStrip) tabScrollV = 0f else scrollV = 0f
        pressedTab = if (inStrip) tabAreas.indexOfFirst { it.contains(x, y) } else -1
        pressed = if (grid.contains(x, y)) tabs[tab].indices.indexOfFirst { options[it].contains(x, y) } else -1
    }

    override fun move(id: Int, x: Float, y: Float) {
        if (id != finger) return
        if (inStrip) {
            if (abs(x - dragStart) > 18f && tabScrollMax > 0f) dragged = true
            if (dragged) {
                tabScroll = (tabScroll + fingerX - x).coerceIn(0f, tabScrollMax)
                tabScrollV = swing(tabScrollV, fingerX - x)
            }
            fingerX = x
            return
        }
        if (abs(y - dragStart) > 18f && scrollMax > 0f) dragged = true
        if (dragged) {
            scroll = (scroll + fingerY - y).coerceIn(0f, scrollMax)
            scrollV = swing(scrollV, fingerY - y)
        }
        fingerY = y
    }

    /** Geglättete Geschwindigkeit des Fingers, mit der die Liste nach dem Loslassen ausrollt. */
    private fun swing(before: Float, way: Float): Float {
        val now = SystemClock.uptimeMillis()
        val seconds = (now - movedAt).coerceAtLeast(4) / 1000f
        movedAt = now
        return before * 0.6f + way / seconds * 0.4f
    }

    override fun up(id: Int, x: Float, y: Float) {
        if (id != finger) return
        finger = -1
        // Der Finger lag zuletzt still: nicht weiterrollen.
        if (SystemClock.uptimeMillis() - movedAt > 60) {
            scrollV = 0f
            tabScrollV = 0f
        }
        if (dragged) return
        if (pressedTab >= 0) {
            if (tabAreas[pressedTab].grown(20f).contains(x, y)) showTab(pressedTab)
        } else if (pressed >= 0 && options[pressed].grown(20f).contains(x, y)) choose(pressed, onPrice = y > options[pressed].bottom - PRICE_AREA)
    }

    override fun cancel() {
        super.cancel()
        finger = -1
    }

    /** Freie Teile gleich anbauen, andere nur anprobieren. Gekauft wird mit einem Tipp auf den Preis ([onPrice]). */
    private fun choose(i: Int, onPrice: Boolean) {
        val part = tabs[tab][i]
        val isNew = !store.isUnlocked(part)
        if (isNew && !onPrice) {
            trying = part
            bounceV = 90f
            game.sounds.play(Sound.TAP)
            return
        }
        if (!store.buy(part)) {
            trying = part
            shakeIndex = i
            shake = 1f
            game.sounds.play(Sound.NOPE)
            return
        }
        trying = null
        game.targetsChanged()
        if (part is World) store.world = part else store.car = store.car.with(part)
        bounceV = 130f
        game.sounds.play(if (isNew) Sound.BUY else Sound.TAP)
        effects.stars(stageX, stageY - 170f, if (isNew) 22 else 6)
    }

    private companion object {
        const val COLUMNS = 3

        /** Höhe des Münzbereichs unten im Feld, großzügig für kleine Finger. */
        const val PRICE_AREA = 84f
    }
}
