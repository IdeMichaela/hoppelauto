package com.github.idemichaela.hoppelauto.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin

/**
 * Spiellogik „Fahren“ ohne Android-Abhängigkeiten. y zeigt nach unten, Winkel im Uhrzeigersinn.
 * [x] und [y] sind der Schwerpunkt des Autos. An Kuppen hebt es ab und dreht sich in der Luft.
 * Wer zu schnell über einen steilen Hügel fliegt oder in der Luft zu lange Gas gibt, überschlägt sich
 * und bleibt auf dem Dach liegen: Fahrt vorbei. Mit Glück landet es doch noch auf den Rädern und fährt weiter.
 * Im Endlos-Modus hüpft es nach einem Moment von selbst zurück auf die Räder.
 */
class DriveModel(
    private val endless: Boolean = true,
    private val handling: Handling = Handling(),
    /** Höhe des Autos über dem Boden; das zählt, wenn es auf dem Dach liegt. */
    private val height: Float = 160f,
) {
    private val gravity = GRAVITY * handling.gravity

    enum class ItemType { COIN, FUEL }

    /** Münze oder Kanister, [height] über dem Boden. [id] ist auf der ganzen Strecke eindeutig. */
    class Item(val id: Int, val type: ItemType, val x: Float, val height: Float)

    /** Was in einem Schritt passiert ist, für Effekte. */
    class Events {
        var items: List<Item> = emptyList()

        /** Wucht einer Landung, 0 = keine. */
        var landing = 0f

        var tumbled = false

        /** Trostmünzen für einen Überschlag: Er soll Spaß machen, nicht ärgern. */
        var consolation = 0

        /** Nach Salto oder Kullern doch auf den Rädern gelandet. */
        var saved = false
    }

    /** Höhe des Schwerpunkts und Neigung des Autos. */
    private class Stance(val y: Float, val angle: Float)

    var x = 0f
        private set
    var y = stance(0f).y
        private set
    var angle = stance(0f).angle
        private set

    /** Einheiten je Sekunde, rückwärts negativ. */
    var speed = 0f
        private set

    /** Senkrechte Geschwindigkeit. */
    var vy = 0f
        private set

    /** Tankfüllung, 0..1. */
    var fuel = 1f
        private set

    /** Zeit in der Luft, 0 = am Boden. */
    var airTime = 0f
        private set

    /** 0..1, solange das Auto nach einem Überschlag kullert, sonst -1. */
    var tumble = -1f
        private set

    /** Sekunden, die das Auto schon auf dem Dach liegt, sonst -1. */
    var onRoof = -1f
        private set

    /** Tank leer oder auf dem Dach (nur ohne Endlos-Modus). */
    var gameOver = false
        private set

    /** 0..1, solange der Rettungskanister am Fallschirm herunterschwebt, sonst -1. */
    var rescue = -1f
        private set

    private var held = 0
    private var tapDirection = 0
    private var tapTime = 0f
    private var spin = 0f

    /** Zu schnell über den steilen Hügel: Das Auto dreht sich, bis es auf dem Boden aufschlägt. */
    private var flipping = false

    /** In diesem Flug wurde zu lange Gas gegeben. */
    private var tipped = false
    private var tumbleFrom = 0f
    private var tumbleTurns = 0f
    private var tumbleLift = 0f
    private var lucky = false
    private var emptyTime = 0f
    private val collected = HashSet<Int>()
    private var farthest = 0f

    /** 0..1: Wer den Finger auf dem Pedal lässt, wird nach und nach schneller. */
    private var boost = 0f

    /** So lange bremst ein falsches Bonus-Teil noch. */
    private var slowTime = 0f

    /** Ohne Endlos-Modus steigt der Verbrauch mit der Strecke, sonst reichen die Kanister ewig. */
    private val thirst get() = if (endless) 1f else 1f + farthest / 50_000f

    /** Richtung, in die der Motor gerade zieht: -1 zurück, 0 nichts, 1 vor. */
    val throttle: Int
        get() = when {
            gameOver || fuel <= 0f || rescue >= 0f || tumble >= 0f || onRoof >= 0f -> 0
            held != 0 -> held
            tapTime > 0f -> tapDirection
            else -> 0
        }

    /** Richtung, in die gedrückt wird: -1 zurück, 0 losgelassen, 1 vor. Kurzes Antippen wirkt [MIN_PUSH] Sekunden. */
    fun press(direction: Int) {
        held = direction
        if (direction != 0) {
            tapDirection = direction
            tapTime = MIN_PUSH
        }
    }

    /** Falsches Bonus-Teil erwischt: Das Auto wird kurz langsamer. */
    fun slowDown() {
        slowTime = SLOW_SECONDS
        boost = 0f
    }

    /** Verbrauch je Sekunde mit Gas. Schnelles Fahren braucht deutlich mehr, auch auf dieselbe Strecke gerechnet. */
    private fun consumption(): Float {
        val fast = speed / MAX_SPEED
        return thirst * (IDLE_USE + SPEED_USE * fast * fast)
    }

    /** Rechnet [dt] Sekunden weiter. */
    fun update(dt: Float): Events {
        val events = Events()
        val pull = throttle
        tapTime -= dt
        slowTime -= dt
        if (pull != 0) fuel = (fuel - consumption() * dt).coerceAtLeast(0f)
        when {
            onRoof >= 0f -> lie(dt)
            tumble >= 0f -> roll(dt, events)
            airTime > 0f -> fly(dt, pull, events)
            else -> drive(dt, pull)
        }
        farthest = maxOf(farthest, abs(x))
        refuel(dt)
        events.items = itemsBetween(x - REACH, x + REACH).filter { y + CENTER < groundY(it.x) + 40f && y + CENTER > groundY(it.x) - it.height - 130f }
        for (item in events.items) {
            collected += item.id
            if (item.type == ItemType.FUEL) fuel += CAN_SHARE * (1f - fuel)
        }
        return events
    }

    /** Mit den Rädern am Boden. */
    private fun drive(dt: Float, pull: Int) {
        val slope = slope(x)
        if (pull != 0) {
            // Bergab schneller, bergauf langsamer, aber es geht immer voran.
            boost = if (speed * pull > 0f) (boost + dt / BOOST_SECONDS).coerceAtMost(1f) else 0f
            val hill = (1f + 0.6f * slope * pull).coerceIn(0.6f, 1.25f)
            val target = pull * (BASE_SPEED + (MAX_SPEED - BASE_SPEED) * boost) * handling.speed * hill * if (slowTime > 0f) 0.45f else 1f
            speed = approach(speed, target, 700f * handling.grip * handling.traction * dt)
        } else {
            boost = (boost - 2f * dt).coerceAtLeast(0f)
            // Ausrollen: Loslassen bremst schnelle Autos deutlich, im Hang rollt das Auto ins Tal.
            speed = approach(speed + slope * 420f * dt, 0f, (230f + 0.6f * abs(speed)) * handling.traction * dt)
            if (rescue >= 0f || gameOver || abs(speed) < 25f && abs(slope) < 0.3f) speed = approach(speed, 0f, 400f * dt)
        }
        val nextX = x + speed * dt
        val ground = stance(nextX)
        val fall = vy + gravity * dt
        x = nextX
        if (verticalSpeed() - fall > 2f) {
            // Der Boden fällt schneller weg als das Auto: Es hebt ab.
            vy = fall
            y += fall * dt
            airTime = dt
            // Ohne Gas geht es auch etwas schneller noch gut.
            val safe = SAFE_SPEED * (0.4f + 0.6f * handling.grip) * if (held * speed <= 0f) 1.4f else 1f
            // Nur an der Kuppe, nicht beim Hinunterrollen dahinter.
            val crest = if (speed > 0f) steepHills(x - 20f, x + RAMP_DOWN) else steepHills(x - RAMP_DOWN, x + 20f)
            if (abs(speed) > safe && crest.isNotEmpty()) {
                flipping = true
                vy -= 200f
                // Jeder Hügel wirft etwas anders ab. Je schneller, desto wilder; schwere Autos drehen sich langsamer.
                val kick = 0.95f + 0.3f * sin(crest.first() * 0.0043f)
                spin = -sign(speed) * kick * (3.6f + (abs(speed) - safe) / 100f) / handling.weight.coerceIn(0.7f, 1.6f)
            }
            return
        }
        vy = verticalSpeed()
        y = ground.y
        val before = angle
        angle += (ground.angle - angle) * (16f * dt).coerceAtMost(1f)
        if (dt > 0f) spin = ((angle - before) / dt).coerceIn(-1.6f, 1.6f)
    }

    /** In der Luft: Gas dreht das Auto, sonst richtet es sich zum Boden aus. */
    private fun fly(dt: Float, pull: Int, events: Events) {
        airTime += dt
        vy += gravity * dt
        x += speed * dt
        y += vy * dt
        val ground = stance(x)
        val tilt = normalize(angle - ground.angle)
        // Bei weiten Sprüngen zu lange Gas gegeben: Das Auto kippt nach hinten. Loslassen richtet es wieder auf.
        val tipping = pull != 0 && held != 0 && airTime > TIP_AFTER && abs(x) > SAFE_START
        val level = normalize(angle - atan2(groundY(x + 220f) - groundY(x - 80f), 300f))
        if (tipping) tipped = true
        if (tipping && !flipping) spin -= pull * TIP_TURN / handling.weight.coerceAtMost(TIP_WEIGHT) * dt
        else if (!flipping) spin = (spin + (-pull * AIR_TURN / handling.weight - level * 24f) * dt) * (1f - 6f * dt)
        spin = spin.coerceIn(-7f, 7f)
        angle += spin * dt

        if (flipping || tipped && minOf(abs(tilt), abs(normalize(angle))) > SAFE_TILT) {
            if (flipping && airTime < 0.5f || !roofTouches()) return
            if (abs(tilt) > WHEELS_DOWN) return startTumble(events)
            // Der Salto ist aufgegangen!
            events.saved = true
            flipping = false
            spin = 0f
            land(ground, vy - verticalSpeed(), events)
            return
        }
        val impact = vy - verticalSpeed()
        if (impact > 0f && y >= ground.y - 45f * abs(sin(tilt))) land(ground, impact, events)
    }

    /** Aufsetzen auf den Rädern mit der Wucht [impact]. */
    private fun land(ground: Stance, impact: Float, events: Events) {
        if (airTime > 0.15f) events.landing = impact
        angle = ground.angle + normalize(angle - ground.angle)
        y = minOf(y, ground.y)
        tipped = false
        val bounce = handling.bounce / handling.weight
        if (impact * bounce > 70f) {
            // Weiche Reifen federn noch einmal hoch.
            vy = verticalSpeed() - impact * bounce
            spin *= 0.3f
            airTime = 0.001f
        } else {
            vy = verticalSpeed()
            airTime = 0f
        }
    }

    /** Das Auto schlägt auf. Hier entscheidet sich, ob es auf den Rädern oder auf dem Dach endet. */
    private fun startTumble(events: Events) {
        events.tumbled = true
        events.consolation = CRASH_COINS
        flipping = false
        tipped = false
        tumble = 0f
        angle = normalize(angle)
        tumbleFrom = angle
        val direction = if (abs(spin) > 0.3f) sign(spin) else sign(angle)
        // Fehlt nicht mehr viel, kippt das Auto auf die Räder zurück. Sonst bleibt es auf dem Dach liegen.
        val toWheels = if (direction * angle > 0f) TURN - abs(angle) else abs(angle)
        val toRoof = if (direction * angle > 0f) PI_F - abs(angle) else PI_F + abs(angle)
        lucky = toWheels < LUCKY_ANGLE
        tumbleTurns = direction * ((if (lucky) toWheels else toRoof) + if (abs(speed) > 450f) TURN else 0f)
        tumbleLift = y - restY(stance(x), angle)
        airTime = 0f
    }

    /** Kullern bis zur Ruhelage. */
    private fun roll(dt: Float, events: Events) {
        tumble += dt / TUMBLE_SECONDS
        val t = tumble.coerceAtMost(1f)
        speed = approach(speed, 130f * (1f - t) * sign(speed), 520f * dt)
        x += speed * dt
        val ground = stance(x)
        angle = tumbleFrom + (tumbleTurns + ground.angle * t) * (1f - (1f - t) * (1f - t))
        // Drei kleiner werdende Hüpfer.
        y = restY(ground, angle) + tumbleLift * (1f - t) - 110f * (1f - t) * abs(sin(t * 3f * PI_F))
        if (tumble < 1f) return
        tumble = -1f
        speed = 0f
        if (lucky) {
            events.saved = true
            backOnWheels(ground)
        } else onRoof = 0f
    }

    /** Das Auto liegt auf dem Dach und schaukelt aus. */
    private fun lie(dt: Float) {
        onRoof += dt
        val ground = stance(x)
        val t = ((onRoof - LIE_SECONDS) / 0.7f).coerceIn(0f, 1f)
        if (!endless || t == 0f) {
            angle = ground.angle + PI_F + 0.16f * sin(onRoof * 9f) * exp(-onRoof * 2.2f)
            y = restY(ground, angle)
            if (!endless && onRoof > 0.5f) gameOver = true
            return
        }
        // Endlos-Modus: mit einem Hops zurück auf die Räder.
        angle = ground.angle + PI_F * (1f + t)
        y = restY(ground, angle) - 130f * 4 * t * (1 - t)
        if (t >= 1f) {
            onRoof = -1f
            backOnWheels(ground)
        }
    }

    private fun backOnWheels(ground: Stance) {
        angle = ground.angle
        y = ground.y
        vy = verticalSpeed()
        spin = 0f
        boost = 0f
    }

    /** Höhe des Schwerpunkts, wenn das Auto mit [angle] gedreht auf dem Boden aufliegt. */
    private fun restY(ground: Stance, angle: Float): Float {
        val turned = angle - ground.angle
        val rest = maxOf(CENTER + (height - 2 * CENTER) * (1f - cos(turned)) / 2f, 112f * abs(sin(turned)))
        return ground.y + CENTER - rest
    }

    /** Leerer Tank: Im Endlos-Modus kommt ein Kanister am Fallschirm, sonst ist die Fahrt vorbei. */
    private fun refuel(dt: Float) {
        if (rescue >= 0f) {
            rescue += dt / RESCUE_SECONDS
            if (rescue >= 1f) {
                rescue = -1f
                fuel = 1f
            }
            return
        }
        emptyTime = if (fuel <= 0f) emptyTime + dt else 0f
        val stopped = abs(speed) < 12f || emptyTime > 4f
        if (fuel <= 0f && stopped && airTime == 0f && tumble < 0f && onRoof < 0f) {
            speed = 0f
            if (endless) rescue = 0f else gameOver = true
        }
    }

    /** Berührt bei gekipptem Auto irgendeine Ecke den Boden? */
    private fun roofTouches(): Boolean = CORNERS.any { (cx, cy) ->
        val px = x + cx * cos(angle) - cy * sin(angle)
        val py = y + cx * sin(angle) + cy * cos(angle)
        py > groundY(px)
    }

    /** So schnell würde das Auto auf und ab gehen, wenn es am Boden bliebe. */
    private fun verticalSpeed() = (stance(x + 3f).y - stance(x - 3f).y) / 6f * speed

    /** Noch nicht eingesammelte Dinge im Bereich. */
    fun itemsBetween(from: Float, to: Float): List<Item> {
        val result = ArrayList<Item>()
        val first = Math.floorDiv(from.toInt(), SEGMENT) - 1
        val last = Math.floorDiv(to.toInt(), SEGMENT) + 1
        for (segment in first..last) {
            for (i in -1..1) {
                val itemX = segment * SEGMENT + SEGMENT / 2f + i * 85f
                val id = segment * 5 + i + 2
                if (itemX !in from..to || id in collected) continue
                val isFuel = i == 0 && Math.floorMod(segment, 4) == 2
                result += Item(id, if (isFuel) ItemType.FUEL else ItemType.COIN, itemX, 135f - 13f * i * i)
            }
        }
        return result
    }

    companion object {
        /** Trostmünzen je Überschlag. */
        const val CRASH_COINS = 3

        /** So schräg darf ein Salto höchstens landen. */
        private const val WHEELS_DOWN = 0.45f
        private const val PI_F = PI.toFloat()
        const val MAX_SPEED = 730f

        /** Halber Radstand und Höhe des Schwerpunkts über dem Boden. */
        const val AXLE = 72f
        const val CENTER = 55f

        /** Länge eines Streckenabschnitts mit je drei Münzen. */
        const val SEGMENT = 900
        private const val BASE_SPEED = 430f
        private const val BOOST_SECONDS = 4f
        private const val GRAVITY = 900f
        private const val AIR_TURN = 5f
        private const val TIP_TURN = 11f
        private const val TIP_AFTER = 0.3f

        /** Mehr Gewicht hilft beim Kippen nicht, sonst könnten die schweren Fahrzeuge nie einen Unfall haben. */
        private const val TIP_WEIGHT = 1.15f
        private const val SAFE_TILT = 1f

        /** Auf den ersten Metern kippt noch nichts. */
        private const val SAFE_START = 3000f

        /** Schneller sollte man nicht über einen steilen Hügel fahren. */
        private const val SAFE_SPEED = 370f
        private const val LUCKY_ANGLE = 1.3f
        private const val LIE_SECONDS = 1.4f
        private const val TUMBLE_SECONDS = 1.7f
        private const val MIN_PUSH = 0.45f

        /** Tankfüllungen je Sekunde: Grundverbrauch mit Gas und Zuschlag bei Höchstgeschwindigkeit. */
        private const val IDLE_USE = 0.008f
        private const val SPEED_USE = 0.08f

        /** So viel vom fehlenden Benzin füllt ein Kanister auf. Dadurch pendelt sich die Anzeige je nach Tempo ein. */
        private const val CAN_SHARE = 0.55f
        private const val SLOW_SECONDS = 0.8f
        private const val RESCUE_SECONDS = 2.2f
        private const val REACH = 75f
        private const val TURN = 2 * PI.toFloat()

        /** Abstand und Form der Schanzen. */
        private const val RAMP_CELL = 1700
        private const val RAMP_UP = 340f
        private const val RAMP_DOWN = 200f
        private const val SIGN_BEFORE = 520f

        private val CORNERS = listOf(-AXLE to CENTER, AXLE to CENTER, -60f to -68f, 45f to -68f, -115f to 0f, 115f to 0f)

        /** Höhe des Bodens. Die Strecke ist endlos und immer dieselbe. */
        fun groundY(x: Float): Float {
            var y = 115f * sin(x / 610f) + 72f * sin(x / 420f) + 30f * sin(x / 230f + 1.3f)
            val cell = Math.floorDiv(x.toInt(), RAMP_CELL)
            for (k in cell..cell + 1) {
                y -= rampHeight(k) * ramp(x - rampX(k))
            }
            return y
        }

        private fun rampX(k: Int) = k * RAMP_CELL + 850f + 200f * sin(k * 2.4f)

        /** Jeder fünfte Hügel ist steil, aber nicht der, der rückwärts gleich nach dem Start käme. */
        private fun isSteep(k: Int) = Math.floorMod(k, 5) == 3 && abs(rampX(k)) > SAFE_START
        private fun rampHeight(k: Int) = if (isSteep(k)) 200f else 100f + 28f * sin(k * 1.7f)

        /** Warnschilder im Bereich: vor jedem steilen Hügel, vom Start aus gesehen. */
        fun warningSigns(from: Float, to: Float): List<Float> =
            steepHills(from - SIGN_BEFORE, to + SIGN_BEFORE).map { if (it > 0f) it - SIGN_BEFORE else it + SIGN_BEFORE }.filter { it in from..to }

        /** Kuppen der steilen Hügel im Bereich. */
        fun steepHills(from: Float, to: Float): List<Float> =
            (Math.floorDiv(from.toInt(), RAMP_CELL) - 1..Math.floorDiv(to.toInt(), RAMP_CELL) + 1)
                .filter(::isSteep).map(::rampX).filter { it in from..to }

        /** Schanze der Höhe 1 mit der Kante bei 0: wird immer steiler, dahinter geht es schnell hinab. */
        private fun ramp(d: Float): Float = when {
            d <= -RAMP_UP || d >= RAMP_DOWN -> 0f
            d <= 0f -> (1f + d / RAMP_UP).let { it * it }
            else -> (1f + cos(PI.toFloat() * d / RAMP_DOWN)) / 2f
        }

        /** Steigung, positiv geht es bergab. */
        fun slope(x: Float): Float = (groundY(x + 40f) - groundY(x - 40f)) / 80f

        /** Lage des Autos, wenn beide Räder bei [x] auf dem Boden stehen. */
        private fun stance(x: Float): Stance {
            var angle = 0f
            var foot = 0f
            var dx = AXLE
            repeat(6) {
                val footX = x - CENTER * sin(angle)
                val rear = groundY(footX - dx)
                val front = groundY(footX + dx)
                angle = atan2(front - rear, 2 * dx)
                foot = (rear + front) / 2
                dx = AXLE * 2 * dx / hypot(2 * dx, front - rear)
            }
            return Stance(foot - CENTER * cos(angle), angle)
        }

        /** Winkel zwischen -180° und 180°, im Bogenmaß. */
        private fun normalize(a: Float): Float {
            var r = a % TURN
            if (r > PI) r -= TURN
            if (r < -PI) r += TURN
            return r
        }

        private fun approach(value: Float, target: Float, step: Float) =
            if (abs(target - value) <= step) target
            else if (target > value) value + step else value - step
    }
}
