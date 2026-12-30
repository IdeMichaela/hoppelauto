package com.github.idemichaela.hoppelauto.ui

import android.graphics.Canvas
import android.graphics.RectF
import android.view.KeyEvent
import com.github.idemichaela.hoppelauto.R
import com.github.idemichaela.hoppelauto.model.BonusTask
import com.github.idemichaela.hoppelauto.model.Extra
import com.github.idemichaela.hoppelauto.model.JumpModel
import com.github.idemichaela.hoppelauto.render.CarPainter
import com.github.idemichaela.hoppelauto.render.Controls
import com.github.idemichaela.hoppelauto.render.Effects
import com.github.idemichaela.hoppelauto.render.Props
import com.github.idemichaela.hoppelauto.render.Scenery
import com.github.idemichaela.hoppelauto.sound.Sound
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

/** Spielmodus „Springen“: verbindet [JumpModel] mit Bild und Ton. */
class JumpScreen(game: GameView) : Screen(game) {
    private val model = JumpModel(store.endless, store.car.wheel.bounce, bonusSpots = store.bonus)
    private val effects = Effects()
    private var coins = 0

    /** Die Sachen schweben tief: durchfahren sammelt sie ein, drüberspringen lässt sie aus. Null = abgeschaltet. */
    private val bonus =
        if (store.bonus) BonusView(game, BonusTask(height = 62f, floating = false, rightShare = 0.6f, nextPlace = model::nextSpot, previousPlace = { null }), { coins }) { 0f } else null
    override val earned get() = if (over == null) coins else 0
    private var over: GameOverCard? = null
    private var angle = 0f

    /** Purzelbaum nach einem Zusammenstoß: welcher, und seit wann (-1 = keiner). */
    private var crash = Crash.SALTO
    private var tumble = -1f
    private var splashed = false

    /** Beim Doppelsprung schlägt das Auto einen Salto: Zeit seitdem, sonst -1. */
    private var salto = -1f
    private var doubleJumps = 0
    private var squash = 0f
    private var squashV = 0f
    private var puffTimer = 0f

    /** Umgefahrene Hindernisse fliegen weg: Zeit seit dem Rempler. */
    private val flying = HashMap<JumpModel.Obstacle, Float>()

    /** Bei hohen Sprüngen rückt die Kamera weg, damit das Auto im Bild bleibt. */
    private val zoom get() = ((groundY - 10f) / (model.y.coerceAtLeast(0f) + CarPainter.height(store.car) + 60f)).coerceAtMost(1f)

    /** Von der Strecke zum Bildschirm. */
    private fun screenX(x: Float) = game.vw * CAR_AT + (x - model.x) * zoom

    /** Von der Höhe über dem Boden zum Bildschirm. */
    private fun screenY(height: Float) = groundY - height * zoom

    private val groundY get() = game.vh * 0.76f

    /** Ab dieser Tiefe platscht es; in sehr hohen Fenstern spätestens da, wo der Ballon wartet. */
    private val water get() = (groundY - Scenery.water(groundY, game.vh + 10f)).coerceAtLeast(JumpModel.FALL_DEPTH)

    init {
        Scenery.shoal = Random.nextInt(10_000)
    }

    override fun update(dt: Float) {
        super.update(dt)
        over?.update(dt)
        if (tumble >= 0f) tumble(dt)
        val before = model.state
        val events = model.update(dt)
        // Erst zählen, dann kommt vielleicht die Ergebniskarte.
        for (coin in events.coins) {
            store.coins++
            coins++
            effects.coin(screenX(coin.x), screenY(coin.y))
        }
        // Zuerst auswürfeln: Die Ergebniskarte wartet das Ende dieses Purzelbaums ab.
        if (events.hit != null) crash = Crash.entries.random()
        sounds(before, events)
        if (model.state == JumpModel.State.OVER) game.sounds.musicOff() else game.sounds.music(store.world)
        bonus?.let { b ->
            val found = b.update(dt, model.x, -model.y, model.state == JumpModel.State.RUN && tumble < 0f)
            found.right?.let { effects.stars(it.x, groundY + b.y(it), 8) }
            if (found.wrong != null) model.slowDown()
            if (found.solved) reward()
        }
        events.hit?.let {
            flying[it] = 0f
            it.partner?.let { second -> flying[second] = -0.12f }
            effects.stars(it.middle, groundY - 60f)
            tumble = 0f
        }
        if (events.landed) {
            squashV = 150f
            for (dx in -2..2) effects.puff(model.x + dx * 45f, groundY - 8f)
        }
        if (model.y > water) splashed = false
        else if (!splashed) {
            splashed = true
            game.sounds.play(Sound.CRASH, 0.4f)
            for (i in 0..14) effects.puff(model.x + (i - 7) * 16f, groundY - water - 20f * (i % 4), 0xDD8FD8FF.toInt(), 16f)
        }
        if (events.doubleJump) {
            salto = 0f
            doubleJumps++
            effects.stars(model.x, groundY - model.y - 40f, 6)
        } else if (events.jumped) for (dx in -1..1) effects.puff(model.x + dx * 60f, groundY - 8f)
        if (salto >= 0f) salto = if (salto > SALTO_SECONDS || model.y <= 0f) -1f else salto + dt
        for (o in flying.keys.toList()) flying[o] = flying.getValue(o) + dt
        flying.entries.removeAll { it.value > 1.6f }
        effects.update(dt)

        squashV += (-squash * 320f - squashV * 13f) * dt
        squash += squashV * dt
        val target = when (model.state) {
            JumpModel.State.RUN -> if (model.y > 0f) (-model.vy * 0.018f).coerceIn(-15f, 15f) else 0f
            JumpModel.State.FALL -> 32f
            JumpModel.State.OVER -> if (model.y < 0f) 32f else 0f
            JumpModel.State.LIFT -> 5f * sin(time * 4f)
        }
        angle += (target - angle) * (9f * dt).coerceAtMost(1f)

        puffTimer -= dt
        if (puffTimer <= 0f && model.state == JumpModel.State.RUN && model.y == 0f) {
            puffTimer = 0.14f
            effects.puff(model.x - 120f, groundY - 8f, size = 9f)
        }
    }

    /** Kleine Belohnung für eine geschaffte Bonus-Aufgabe. */
    private fun reward() {
        store.coins += BonusTask.COINS
        coins += BonusTask.COINS
        for (i in 0 until BonusTask.COINS) effects.coin(screenX(model.x) + (i - 2) * 45f, screenY(model.y + 160f) - 30f * (i % 2))
        effects.stars(model.x, groundY - model.y - 130f, 18)
    }

    /** Sternchen und Staub bei jedem Aufprall des Purzelbaums. */
    private fun tumble(dt: Float) {
        val hop = crash.seconds / crash.hops
        val before = (tumble / hop).toInt()
        tumble += dt
        if (tumble <= crash.seconds + hop && (tumble / hop).toInt() > before) {
            game.sounds.play(Sound.LAND)
            squashV = 170f
            effects.stars(model.x + drift(), groundY - 40f, 7)
            for (dx in -2..2) effects.puff(model.x + drift() + dx * 45f, groundY - 8f, size = 18f)
        }
        if (tumble > crash.seconds + HOP && model.state != JumpModel.State.OVER) tumble = -1f
    }

    /** Nur wenn die Runde vorbei ist, kullert das Auto ein Stück weiter. */
    private fun drift() =
        if (model.state == JumpModel.State.OVER) crash.drift * (tumble / crash.seconds).coerceIn(0f, 1f) else 0f

    private fun sounds(before: JumpModel.State, events: JumpModel.Events) {
        val sounds = game.sounds
        if (events.coins.isNotEmpty()) sounds.play(Sound.COIN)
        if (events.jumped) sounds.play(Sound.JUMP, 0.5f)
        if (events.landed) sounds.play(Sound.LAND)
        if (events.hit != null) sounds.play(Sound.CRASH)
        if (model.state == JumpModel.State.RUN) sounds.engine(if (model.y > 0f) 0.9f else 0.6f) else sounds.engineOff()
        if (model.state == before) return
        when (model.state) {
            JumpModel.State.FALL -> sounds.play(Sound.FALL, 0.5f)
            JumpModel.State.LIFT -> sounds.play(Sound.FUEL)
            JumpModel.State.OVER -> {
                val crashed = events.hit != null
                if (!crashed) sounds.play(Sound.GAME_OVER)
                over = GameOverCard(game, coins, model.cleared, if (crashed) crash.seconds + HOP + 0.4f else 0.6f) { game.open(JumpScreen(game)) }
            }
            JumpModel.State.RUN -> Unit
        }
    }

    override fun draw(c: Canvas) {
        val w = game.vw
        val h = game.vh
        val ground = groundY
        Scenery.backdrop(c, w, h, model.x - w * CAR_AT, time)

        c.save()
        c.translate(w * CAR_AT, ground)
        c.scale(zoom, zoom)
        c.translate(-model.x, -ground)
        // Sichtbarer Ausschnitt der Strecke
        val left = model.x - w * CAR_AT / zoom
        val right = left + w / zoom
        val bottom = ground + (h - ground) / zoom
        val gaps = model.obstacles.filter { it.kind == JumpModel.Kind.GAP }

        for (cell in floor(left / Scenery.DECO_CELL).toInt() - 1..floor((right) / Scenery.DECO_CELL).toInt() + 1) {
            val x = Scenery.decoX(cell)
            if (model.obstacles.none { x > it.x - 80f && x < it.end + 80f }) Scenery.deco(c, cell) { ground }
        }

        for (gap in gaps) {
            if (gap.end > left && gap.x < right) Scenery.gorge(c, gap.x, gap.end, ground, h + 10f, time, bottom + 10f)
        }
        // In der Schlucht fällt das Auto hinter die Grasnarbe, sonst steht es davor.
        val behind = model.state != JumpModel.State.RUN && model.y < 0f
        if (behind) car(c, ground)
        var from = left - 40f
        for (gap in gaps) {
            if (gap.end < from) continue
            if (gap.x > right + 40f) break
            if (gap.x > from) Scenery.ground(c, from, gap.x, bottom + 30f) { ground }
            from = gap.end
        }
        if (from < right + 40f) Scenery.ground(c, from, right + 40f, bottom + 30f) { ground }

        for (o in model.obstacles) {
            if (o.end < left - 60f || o.x > right + 60f) continue
            if (o.hit && o !in flying) continue
            val t = (flying[o] ?: 0f).coerceAtLeast(0f)
            c.save()
            c.translate(o.x + 420f * t, ground - 620f * t + 900f * t * t + 3f)
            c.rotate(400f * t, o.kind.width / 2, -o.kind.height / 2)
            Props.obstacle(c, o.kind)
            c.restore()
        }
        for (coin in model.coins) {
            if (coin.x > left - 40f && coin.x < right + 40f) Props.coin(c, coin.x, ground - coin.y, 27f, time)
        }
        c.save()
        c.translate(0f, ground)
        bonus?.drawWorld(c, time)
        c.restore()
        effects.drawWorld(c)
        if (!behind) car(c, ground)
        c.restore()

        drawHome(c)
        Controls.coinCounter(c, game.left + 116f, game.top + 56f, coins, time)
        Controls.clearedCounter(c, game.right - 30f, game.top + 56f, model.cleared)
        effects.drawCoins(c, game.left + 148f, game.top + 56f, time)
        if (model.cleared < 3 && model.shouldTap || doubleJumps < 3 && model.secondJumpDue) Controls.hand(c, w * 0.72f, h * 0.48f, store.car.skin.argb, time)
        bonus?.drawCard(c)
        over?.draw(c)
    }

    private fun car(c: Canvas, ground: Float) {
        c.save()
        val t = (tumble / crash.seconds).coerceIn(0f, 1f)
        val last = ((tumble - crash.seconds) / HOP).coerceIn(0f, 1f)
        val height = crash.height * abs(sin(t * crash.hops * PI.toFloat())) * (1f - 0.5f * t) + 45f * 4 * last * (1 - last)
        c.translate(model.x + drift(), ground - model.y + 4f - height)
        if (model.state == JumpModel.State.OVER && tumble >= 0f) {
            // Runde vorbei: eine halbe Drehung mehr, das Auto bleibt auf dem Dach liegen.
            val turn = 360f * crash.turns * t + sign(crash.turns.toFloat()) * 180f * t
            val upside = (1f - cos(Math.toRadians(turn.toDouble()).toFloat())) / 2f
            c.translate(0f, -(CarPainter.roofHeight(store.car) - 120f) * upside)
            c.rotate(turn, 0f, -60f)
        } else c.rotate(360f * crash.turns * t, 0f, -60f)
        if (model.state == JumpModel.State.LIFT) Props.balloon(c, 0f, -CarPainter.height(store.car) - 130f)
        c.rotate(angle + (bonus?.shake ?: 0f), 0f, -50f)
        if (salto >= 0f) c.rotate(-360f * (salto / SALTO_SECONDS).coerceAtMost(1f), 0f, -70f)
        val upsideDown = model.state == JumpModel.State.OVER && tumble >= 0f
        val car = if (upsideDown) store.car.copy(extra = Extra.NONE) else store.car
        CarPainter.draw(c, car, model.x + if (upsideDown) tumble * 160f else 0f, squash.coerceIn(-10f, 12f), lights = true)
        c.restore()
    }

    override val playing get() = over == null

    override val targets
        get() = over?.targets ?: listOfNotNull(
            homeTarget, bonus?.target,
            Target(RectF(0f, game.top + 120f, game.vw, game.vh), game.str(R.string.jump)) { model.tap() },
        )

    override fun key(code: Int, down: Boolean): Boolean {
        if (over != null || code !in GameView.PRESS_KEYS && code != KeyEvent.KEYCODE_DPAD_UP) return false
        if (down) model.tap()
        return true
    }

    override fun down(id: Int, x: Float, y: Float) {
        over?.let { return it.down(x, y) }
        if (hitsHome(x, y)) game.openMenu() else model.tap()
    }

    /** Verschiedene Purzelbäume, im Endlos-Modus enden alle auf den Rädern. */
    private enum class Crash(val height: Float, val turns: Int, val hops: Int, val drift: Float, val seconds: Float) {
        SALTO(300f, 1, 1, 60f, 1f),
        DOUBLE(400f, 2, 1, 140f, 1.35f),
        BACKWARD(300f, -1, 1, -90f, 1f),
        ROLLING(150f, 2, 3, 420f, 1.6f),
    }

    private companion object {
        /** Platz des Autos in der Bildbreite. */
        const val CAR_AT = 0.27f
        const val HOP = 0.35f
        const val SALTO_SECONDS = 0.55f
    }
}
