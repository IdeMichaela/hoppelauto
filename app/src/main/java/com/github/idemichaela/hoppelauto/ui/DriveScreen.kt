package com.github.idemichaela.hoppelauto.ui

import android.graphics.Canvas
import com.github.idemichaela.hoppelauto.model.BonusTask
import com.github.idemichaela.hoppelauto.model.DriveModel
import com.github.idemichaela.hoppelauto.model.Extra
import com.github.idemichaela.hoppelauto.render.CarPainter
import com.github.idemichaela.hoppelauto.render.Controls
import com.github.idemichaela.hoppelauto.render.Effects
import com.github.idemichaela.hoppelauto.render.Props
import com.github.idemichaela.hoppelauto.render.Scenery
import com.github.idemichaela.hoppelauto.sound.Sound
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Spielmodus „Fahren“: verbindet [DriveModel] mit Bild, Ton und Pedalen. */
class DriveScreen(game: GameView) : Screen(game) {
    private val model = DriveModel(store.endless, store.car.handling.on(store.world), CarPainter.roofHeight(store.car))
    private val effects = Effects()
    private var coins = 0

    /** Null, wenn die Bonus-Aufgaben abgeschaltet sind. */
    private val bonus = if (store.bonus) BonusView(game, BonusTask(), { coins }) { DriveModel.groundY(it) } else null
    private val pedals = Pedals(game) { model.press(it) }
    override val earned get() = if (over == null) coins else 0

    /** Beim Überschlag fliegt das Dach-Extra davon: Zeit seitdem und Startpunkt, -1 = sitzt fest. */
    private var lost = -1f
    private var lostX = 0f
    private var lostY = 0f
    private var over: GameOverCard? = null
    private var look = 0f
    private var cameraY = DriveModel.groundY(0f)

    /** Weiche Reifen federn stärker ein. */
    private val softness = 0.12f + 0.3f * store.car.wheel.bounce
    private var bob = 0f
    private var bobV = 0f
    private var lastBounce = 0
    private var pitch = 0f
    private var puffTimer = 0f

    private val cameraX get() = model.x - game.vw * 0.42f + look

    private fun screenY() = game.vh * 0.62f - cameraY

    init {
        Scenery.shoal = Random.nextInt(10_000)
    }

    override fun update(dt: Float) {
        super.update(dt)
        over?.update(dt)
        val oldSpeed = model.speed
        val oldVy = model.vy
        val waiting = model.rescue >= 0f
        val events = model.update(dt)
        collect(events.items)
        val driving = !model.gameOver && model.tumble < 0f && model.onRoof < 0f
        if (waiting && model.rescue < 0f) game.sounds.play(Sound.FUEL)
        if (model.fuel > 0f && driving) game.sounds.engine(abs(model.speed) / DriveModel.MAX_SPEED) else game.sounds.engineOff()
        bonus?.let { b ->
            val found = b.update(dt, model.x, model.y + DriveModel.CENTER, driving)
            found.right?.let { effects.stars(it.x, b.y(it), 8) }
            if (found.wrong != null) model.slowDown()
            if (found.solved) reward()
        }
        if (events.landing > 260f) land()
        if (model.tumble >= 0f) tumble(events)
        if (events.saved) saved()
        if (events.tumbled) {
            lost = 0f
            lostX = model.x
            lostY = model.y - 60f
        }
        if (lost >= 0f) lost = if (model.tumble < 0f && model.onRoof < 0f) -1f else lost + dt
        if (model.gameOver && over == null) {
            game.sounds.play(Sound.GAME_OVER)
            over = GameOverCard(game, coins, null, delay = 0.7f) { game.open(DriveScreen(game)) }
        }
        if (model.gameOver) game.sounds.musicOff() else game.sounds.music(store.world)
        effects.update(dt)

        val ease = (2.2f * dt).coerceAtMost(1f)
        look += (model.speed / DriveModel.MAX_SPEED * game.vw * 0.14f - look) * ease
        // Beim Sprung halb mitgehen, damit Auto und Boden im Bild bleiben.
        val target = DriveModel.groundY(model.x) * 0.55f + (model.y + DriveModel.CENTER) * 0.45f
        cameraY += (target - cameraY) * (5f * dt).coerceAtMost(1f)

        if (dt > 0f) {
            // Federung: Stöße drücken die Karosserie herunter, in der Luft hängen die Räder durch.
            val rest = if (model.airTime > 0.08f) -7f else 0f
            bobV += ((rest - bob) * 260f - bobV * 11f) * dt - (model.vy - oldVy) * softness
            bob = (bob + bobV * dt).coerceIn(-10f, 13f)
            val accel = (model.speed - oldSpeed) / dt
            pitch += (-accel * 0.005f - pitch) * (8f * dt).coerceAtMost(1f)
        }

        puffTimer -= dt
        if (model.throttle != 0 && model.airTime == 0f && puffTimer <= 0f) {
            puffTimer = 0.12f
            val back = model.x - model.throttle * 110f
            effects.puff(back, DriveModel.groundY(back) - 8f)
        }
    }

    private fun collect(items: List<DriveModel.Item>) {
        for (item in items) {
            val y = DriveModel.groundY(item.x) - item.height
            if (item.type == DriveModel.ItemType.COIN) {
                store.coins++
                coins++
                effects.coin(item.x - cameraX, y + screenY())
                game.sounds.play(Sound.COIN)
            } else {
                game.sounds.play(Sound.FUEL)
                effects.stars(item.x, y)
            }
        }
    }

    /** Kleine Belohnung für eine geschaffte Bonus-Aufgabe. */
    private fun reward() {
        store.coins += BonusTask.COINS
        coins += BonusTask.COINS
        for (i in 0 until BonusTask.COINS) effects.coin(model.x - cameraX + (i - 2) * 45f, model.y + screenY() - 110f - 30f * (i % 2))
        effects.stars(model.x, model.y - 80f, 18)
    }

    private fun land() {
        game.sounds.play(Sound.LAND)
        for (dx in -2..2) effects.puff(model.x + dx * 45f, DriveModel.groundY(model.x + dx * 45f) - 8f, size = 15f)
    }

    /** Glück gehabt: auf den Rädern gelandet, es geht weiter. */
    private fun saved() {
        game.sounds.play(Sound.BUY)
        effects.stars(model.x, model.y - 60f, 16)
    }

    /** Überschlag: Sternchen und Staub bei jedem Aufprall. */
    private fun tumble(events: DriveModel.Events) {
        val first = events.tumbled
        val bounce = if (first) 0 else (model.tumble * 3f).toInt()
        if (!first && bounce == lastBounce) return
        lastBounce = bounce
        game.sounds.play(if (first) Sound.CRASH else Sound.LAND)
        if (first) {
            store.coins += events.consolation
            coins += events.consolation
            for (i in 0 until events.consolation) effects.coin(model.x - cameraX + (i - 1) * 60f, model.y + screenY() - 90f - 30f * (i % 2))
        }
        effects.stars(model.x, model.y, if (first) 14 else 5)
        for (dx in -2..2) effects.puff(model.x + dx * 40f, DriveModel.groundY(model.x + dx * 40f) - 10f, size = 18f)
    }

    override fun draw(c: Canvas) {
        val w = game.vw
        val h = game.vh
        val camera = cameraX
        val lift = screenY()
        Scenery.backdrop(c, w, h, camera, time)

        c.save()
        c.translate(-camera, lift)
        val first = floor(camera / Scenery.DECO_CELL).toInt() - 1
        val last = floor((camera + w) / Scenery.DECO_CELL).toInt() + 1
        for (cell in first..last) Scenery.deco(c, cell) { DriveModel.groundY(it) }
        Scenery.ground(c, camera - 20f, camera + w + 20f, h - lift + 20f) { DriveModel.groundY(it) }
        for (cell in floor(camera / 90f).toInt() - 1..floor((camera + w) / 90f).toInt() + 1) {
            Scenery.pebbles(c, cell, DriveModel.groundY(cell * 90f))
        }
        for (x in DriveModel.warningSigns(camera - 60f, camera + w + 60f)) Props.warningSign(c, x, DriveModel.groundY(x))
        for (item in model.itemsBetween(camera - 60f, camera + w + 60f)) {
            val y = DriveModel.groundY(item.x) - item.height
            if (item.type == DriveModel.ItemType.COIN) Props.coin(c, item.x, y, 27f, time)
            else Props.fuelCan(c, item.x, y - 6f, 1.05f)
        }
        bonus?.drawWorld(c, time)
        effects.drawWorld(c)
        car(c)
        c.restore()

        pedals.draw(c, model.throttle)
        drawHome(c)
        Controls.coinCounter(c, game.left + 116f, game.top + 56f, coins, time)
        Controls.fuelGauge(c, game.right - 30f, game.top + 56f, model.fuel, time)
        effects.drawCoins(c, game.left + 148f, game.top + 56f, time)
        bonus?.drawCard(c)
        over?.draw(c)
    }

    private fun car(c: Canvas) {
        val idle = if (abs(model.speed) < 5f) 0.8f * sin(time * 14f) else 0f
        c.save()
        c.translate(model.x, model.y + 4f)
        c.rotate(Math.toDegrees(model.angle.toDouble()).toFloat())
        c.translate(0f, DriveModel.CENTER)
        c.rotate(bonus?.shake ?: 0f, 0f, -20f)
        // Auf dem Dach drehen sich die Räder noch eine Weile in der Luft.
        val roll = model.x + if (model.onRoof >= 0f) 420f * (1f - exp(-model.onRoof * 1.2f)) else 0f
        val car = if (lost >= 0f) store.car.copy(extra = Extra.NONE) else store.car
        CarPainter.draw(c, car, roll, bob + idle, pitch.coerceIn(-5f, 5f), lights = true)
        c.restore()
        if (lost >= 0f) {
            val flight = min(lost, 1.5f)
            val x = lostX - 130f * flight
            val floor = DriveModel.groundY(x) + 3f
            val y = min(lostY - 420f * lost + 620f * lost * lost, floor)
            c.save()
            c.rotate(-720f * flight / 1.5f, x, y - 25f)
            CarPainter.extra(c, store.car.extra, x, y, 1f)
            c.restore()
        }

        val t = model.rescue
        if (t >= 0f) {
            val top = model.y + DriveModel.CENTER - CarPainter.height(store.car) - 30f
            val canY = top - 460f * (1 - t) * (1 - t)
            Props.parachute(c, model.x, canY - 130f)
            Props.fuelCan(c, model.x, canY, 1.1f)
        }
    }

    override val playing get() = over == null

    override val targets get() = over?.targets ?: (listOfNotNull(homeTarget, bonus?.target) + pedals.targets)

    override fun key(code: Int, down: Boolean) = over == null && pedals.key(code, down)

    override fun down(id: Int, x: Float, y: Float) {
        over?.let { return it.down(x, y) }
        if (hitsHome(x, y)) {
            game.openMenu()
            return
        }
        pedals.down(id, x)
    }

    override fun up(id: Int, x: Float, y: Float) = pedals.up(id)

    override fun cancel() {
        super.cancel()
        pedals.release()
    }
}
