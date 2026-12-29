package com.github.idemichaela.hoppelauto.model

import kotlin.math.abs
import kotlin.random.Random

/**
 * Spiellogik „Springen“ ohne Android-Abhängigkeiten. Die Höhe über dem Boden steht in [y].
 * Im Endlos-Modus fliegen gerammte Hindernisse weg, und aus Schluchten hebt ein Ballon das Auto heraus.
 * Sonst ist nach dem ersten Fehler Schluss.
 */
class JumpModel(
    private val endless: Boolean = true,
    bounce: Float = 0.15f,
    private val random: Random = Random.Default,
    /** Zwischen den Hindernissen Platz für Bonus-Sachen lassen. */
    private val bonusSpots: Boolean = true,
) {
    /** Weiche Reifen springen höher. */
    private val jumpSpeed = JUMP_SPEED * (1f + 0.25f * bounce)
    private val flightTime = 2 * jumpSpeed / GRAVITY

    /** Schlucht und Hindernisse mit ihrer Größe. */
    enum class Kind(val width: Float, val height: Float) {
        GAP(250f, 0f), STONE(74f, 50f), LOG(92f, 46f), HAY(84f, 62f), CONE(50f, 56f)
    }

    /**
     * [partner]: Das zweite eines engen Doppelhindernisses, beide schafft man mit einem Sprung.
     * [far]: Das zweite eines weiten Doppelhindernisses, dafür springt man in der Luft noch einmal.
     */
    class Obstacle(val kind: Kind, val x: Float, val partner: Obstacle? = null, val far: Boolean = false) {
        val end get() = x + kind.width
        val middle get() = x + kind.width / 2
        var hit = false
        var passed = false
    }

    /** Münze, [y] über dem Boden. */
    class Coin(val x: Float, val y: Float)

    /** Normal unterwegs, Sturz in die Schlucht, Rettung mit dem Ballon, Runde vorbei. */
    enum class State { RUN, FALL, LIFT, OVER }

    /** Was in einem Schritt passiert ist, für Effekte. */
    class Events {
        val coins = ArrayList<Coin>()
        var hit: Obstacle? = null
        var landed = false
        var jumped = false
        var doubleJump = false
    }

    var x = 0f
        private set
    var y = 0f
        private set
    var vy = 0f
        private set
    var speed = MIN_SPEED
        private set
    var state = State.RUN
        private set

    /** Zahl der geschafften Hindernisse. */
    var cleared = 0
        private set

    /** 0..1 während der Ballonfahrt. */
    var lift = 0f
        private set

    val obstacles = ArrayList<Obstacle>()
    val coins = ArrayList<Coin>()

    /** Freie Stellen für Bonus-Sachen, mit genug Platz, um Falsches zu überspringen. */
    private val spots = ArrayList<Float>()

    /** Nächste freie Stelle hinter [after], null = noch keine bekannt. */
    fun nextSpot(after: Float): Float? = spots.firstOrNull { it > after }

    /** Bis hierhin ist die Strecke schon gebaut. */
    private var lastEnd = 200f
    private var coinsOnRoad = false

    /** Ein etwas zu früher Tipp gilt noch so lange. */
    private var tapBuffer = 0f
    private var airJumpUsed = false

    /** So lange bremst ein falsches Bonus-Teil noch. */
    private var slowTime = 0f
    private var fallGap: Obstacle? = null
    private var liftFromX = 0f

    init {
        generate()
    }

    /** Springen, in der Luft noch einmal für den Doppelsprung. */
    fun tap() {
        if (state == State.RUN) tapBuffer = 0.28f
    }

    /** Falsches Bonus-Teil erwischt: Das Auto wird kurz langsamer, bis zum nächsten Hindernis hat es wieder Schwung. */
    fun slowDown() {
        slowTime = 0.7f
    }

    /** Guter Moment zum Tippen (für die Tipp-Hand). */
    val shouldTap: Boolean
        get() {
            if (state != State.RUN) return false
            if (y > 0f || vy > 0f) return secondJumpDue
            val next = obstacles.firstOrNull { !it.hit && it.end > x } ?: return false
            val middle = if (next.partner != null) (next.x + next.partner.end) / 2 else next.middle
            return middle - x < speed * flightTime * 0.62f
        }

    /** In der Luft vor dem zweiten Teil eines weiten Doppelhindernisses: jetzt noch einmal tippen. */
    val secondJumpDue: Boolean
        get() {
            if (airJumpUsed || y < AIR_JUMP_HEIGHT || vy > 0f) return false
            val second = obstacles.firstOrNull { it.far && !it.hit && it.middle > x } ?: return false
            return second.middle - x < speed * flightTime * 0.52f
        }

    /** Rechnet [dt] Sekunden weiter. */
    fun update(dt: Float): Events {
        val events = Events()
        when (state) {
            State.RUN -> run(dt, events)
            State.FALL -> {
                val gap = fallGap!!
                x += (gap.middle - x) * (6f * dt).coerceAtMost(1f)
                vy -= GRAVITY * dt
                y += vy * dt
                if (y < FALL_DEPTH) {
                    state = if (endless) State.LIFT else State.OVER
                    lift = 0f
                    liftFromX = x
                }
            }
            State.OVER -> y = if (y > 0f) (y - 400f * dt).coerceAtLeast(0f) else y
            State.LIFT -> {
                lift = (lift + dt / LIFT_SECONDS).coerceAtMost(1f)
                // Erst senkrecht aus der Schlucht, dann hinüber auf die andere Seite.
                y = FALL_DEPTH + (LIFT_HEIGHT - FALL_DEPTH) * smooth((lift / 0.6f).coerceAtMost(1f))
                x = liftFromX + (fallGap!!.end + 170f - liftFromX) * smooth(((lift - 0.5f) / 0.5f).coerceIn(0f, 1f))
                if (lift >= 1f) {
                    state = State.RUN
                    vy = 0f
                    speed = MIN_SPEED
                }
            }
        }
        val taken = coins.filter { abs(it.x - x) < 85f && abs(it.y - (y + 60f)) < 95f }
        if (taken.isNotEmpty()) {
            events.coins += taken
            coins.removeAll(taken.toSet())
        }

        obstacles.removeAll { it.end < x - 1500f }
        coins.removeAll { it.x < x - 1500f }
        spots.removeAll { it < x - 1500f }
        generate()
        return events
    }

    private fun run(dt: Float, events: Events) {
        slowTime -= dt
        speed = if (slowTime > 0f) (speed - 900f * dt).coerceAtLeast(minOf(speed, SLOW_SPEED)) else (speed + 220f * dt).coerceAtMost(cruise())
        x += speed * dt
        tapBuffer -= dt

        if (y > 0f || vy > 0f) {
            vy -= GRAVITY * dt
            y += vy * dt
            if (y <= 0f) {
                y = 0f
                vy = 0f
                airJumpUsed = false
                events.landed = true
            } else if (tapBuffer > 0f && !airJumpUsed && y > AIR_JUMP_HEIGHT && vy < 250f) {
                // Doppelsprung, aber nicht schon beim Abheben durch hektisches Tippen.
                tapBuffer = 0f
                airJumpUsed = true
                vy = jumpSpeed * 0.9f
                events.jumped = true
                events.doubleJump = true
            }
        }
        if (y == 0f) {
            val gap = obstacles.firstOrNull { it.kind == Kind.GAP && x + FRONT > it.x && x - REAR < it.end }
            // Genau an der Kante gilt der Tipp noch, mitten über der Schlucht ist nichts zum Abspringen.
            val ground = gap == null || x - speed * dt + FRONT <= gap.x
            if (tapBuffer > 0f && ground) {
                tapBuffer = 0f
                vy = jumpSpeed
                events.jumped = true
            } else if (gap != null) {
                gap.hit = true
                fallGap = gap
                vy = 0f
                // Sonst löst der alte Tipp nach der Rettung noch einen Doppelsprung aus.
                tapBuffer = 0f
                state = State.FALL
                return
            }
        }
        for (o in obstacles) {
            if (o.hit || o.passed) continue
            if (o.kind != Kind.GAP && x + HALF > o.x && x - HALF < o.end && y < o.kind.height * 0.8f) {
                o.hit = true
                o.partner?.hit = true
                events.hit = o
                speed = MIN_SPEED * 0.4f
                if (!endless) state = State.OVER
            } else if (x - HALF > o.end) {
                o.passed = true
                cleared++
            }
        }
    }

    /** Steigt mit der Strecke von 0 auf 1 und bleibt dann dort, damit es für Kinder schaffbar bleibt. */
    private fun level(x: Float) = (x / FULL_LEVEL).coerceIn(0f, 1f)

    /** Normale Geschwindigkeit an dieser Stelle. */
    private fun cruise() = MIN_SPEED + (MAX_SPEED - MIN_SPEED) * level(x)

    /** Baut die Strecke vor dem Auto weiter. */
    private fun generate() {
        while (lastEnd < x + 3200f) {
            // Später stehen die Hindernisse etwas dichter, und es gibt mehr Schluchten.
            val level = level(lastEnd)
            // Nie zweimal nacheinander Münzen am Boden, damit Bonus-Sachen nicht zu lange auf sich warten lassen.
            coinsOnRoad = if (bonusSpots) !coinsOnRoad && random.nextInt(3) == 0 else random.nextBoolean()
            val spot = bonusSpots && !coinsOnRoad
            val start = lastEnd + (if (spot) 1620f else 900f) - 60f * level + random.nextInt((450 - 200 * level).toInt())
            val kind = if (random.nextFloat() < 0.4f + 0.15f * level) Kind.GAP else Kind.entries[1 + random.nextInt(4)]
            // Doppelt gibt es erst nach einer Weile, dann immer öfter.
            val double = kind != Kind.GAP && level > 0.25f && random.nextFloat() < 0.6f * level
            val far = double && level > 0.4f && random.nextBoolean()
            val second = if (double) Obstacle(Kind.entries[1 + random.nextInt(4)], start + kind.width + if (far) 320f else 10f, far = far) else null
            val o = Obstacle(kind, start, if (far) null else second)
            obstacles += o
            if (second != null) obstacles += second
            val end = second?.end ?: o.end
            for (i in -2..2) coins += Coin((o.x + end) / 2 + i * 75f, 270f - 22f * i * i)
            val mid = (lastEnd + start) / 2
            if (coinsOnRoad) for (i in -1..1) coins += Coin(mid + i * 80f, 60f)
            if (spot) spots += mid
            lastEnd = end
        }
    }

    companion object {
        const val GRAVITY = 1300f
        const val JUMP_SPEED = 880f
        const val MIN_SPEED = 360f
        const val MAX_SPEED = 580f
        private const val SLOW_SPEED = 250f

        /** Nach dieser Strecke (gut eine Minute) wird es nicht mehr schwerer. */
        private const val FULL_LEVEL = 30_000f
        const val FALL_DEPTH = -420f
        const val LIFT_HEIGHT = 130f
        private const val LIFT_SECONDS = 2.6f
        private const val HALF = 50f

        /** Erst ab dieser Höhe zählt ein Tippen als Doppelsprung, darunter für die Landung. */
        private const val AIR_JUMP_HEIGHT = 90f

        /** Ragt das Auto so weit über die Kante, fällt es: vorn das Vorderrad, hinten etwas nachsichtiger. */
        private const val FRONT = 45f
        private const val REAR = 20f

        /** Weicher Übergang von 0 auf 1. */
        private fun smooth(t: Float) = t * t * (3 - 2 * t)
    }
}
