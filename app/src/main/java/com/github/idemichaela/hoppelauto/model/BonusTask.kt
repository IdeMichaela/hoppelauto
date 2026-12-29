package com.github.idemichaela.hoppelauto.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Bonus beim Fahren und Springen: ab und zu eine zufällige Aufgabe wie „Sammle 3 blaue Sterne“. Die Sachen schweben
 * über freien Stellen der Strecke. Falsches bremst nur kurz (siehe `slowDown` der Spielmodi); ist die Aufgabe voll, geht die Fahrt normal weiter.
 */
class BonusTask(
    private val random: Random = Random,
    /** Höhe der Sachen über dem Boden. */
    private val height: Float = 95f,
    /**
     * Langsam auf und ab schweben: Unten sammelt das Auto die Sachen ein, oben passt es darunter durch.
     * So kann man auf Richtiges warten und Falsches auslassen.
     */
    private val floating: Boolean = true,
    /** Anteil der richtigen Sachen. */
    private val rightShare: Float = 0.55f,
    /** Nächste freie Stelle hinter einer Position oder null, solange keine bekannt ist. */
    private val nextPlace: (Float) -> Float? = ::nextOnRoad,
    /** Dasselbe rückwärts: freie Stelle vor einer Position. */
    private val previousPlace: (Float) -> Float? = ::previousOnRoad,
) {
    enum class Color(val argb: Int) {
        RED(0xFFE5382E.toInt()), BLUE(0xFF2F86E0.toInt()), YELLOW(0xFFFFD43B.toInt()),
        PURPLE(0xFF9A5AD6.toInt()), GREEN(0xFF43B649.toInt());

        /** Bei Farbenfehlsichtigkeit schwer zu unterscheiden; solche Paare stehen sich in Aufgaben nie gegenüber. */
        fun looksLike(other: Color) = setOf(this, other) in CONFUSING

        private companion object {
            val CONFUSING = setOf(setOf(RED, GREEN), setOf(YELLOW, GREEN), setOf(BLUE, GREEN), setOf(BLUE, PURPLE))
        }
    }

    /** Formen der Sachen. */
    enum class Kind { STAR, BALLOON, HEART, BALL, FLOWER }

    /** Was gerade gesammelt werden soll. */
    class Task(val count: Int, val color: Color, val kind: Kind) {
        fun wants(item: Item) = item.color == color && item.kind == kind
    }

    /** Eine Sache an der Stelle [x] der Strecke. [phase] versetzt das Schweben, damit nicht alle im Takt gehen. */
    class Item(val color: Color, val kind: Kind, val x: Float, internal val phase: Float = 0f)

    /** Was in einem Schritt passiert ist, für Töne und Effekte. */
    class Events {
        var right: Item? = null
        var wrong: Item? = null
        var solved = false
    }

    /** Laufende Aufgabe, null = gerade keine. */
    var task: Task? = null
        private set

    /** Zahl der richtigen Sachen in dieser Aufgabe. */
    var collected = 0
        private set

    /** Sekunden seit Beginn der Aufgabe. */
    var age = 0f
        private set

    /** Sekunden seit dem Lösen, sonst -1. */
    var cheering = -1f
        private set

    private var clock = 0f
    private var last: Task? = null
    private var solved = 0

    /** Nach der Strecke [pause] ab [restedAt] kommt die nächste Aufgabe, egal in welche Richtung. */
    private var restedAt = 0f
    private var pause = FIRST

    /** Bis hierhin ist die Strecke vorwärts und rückwärts schon belegt. */
    private var placedTo = 0f
    private var placedFrom = 0f
    private var wrongInRow = 0
    private val ahead = ArrayList<Item>()

    /** Sachen, die gerade auf der Strecke liegen. */
    val items: List<Item> get() = ahead

    /**
     * @param x Position des Autos
     * @param foot Höhe der Räder, wie [ground] nach unten positiv
     * @param active Falsch, solange sich das Auto überschlägt
     */
    fun update(dt: Float, x: Float, foot: Float, active: Boolean, ground: (Float) -> Float): Events {
        val events = Events()
        clock += dt
        if (cheering >= 0f) {
            cheering += dt
            if (cheering > CHEER) {
                cheering = -1f
                task = null
                restedAt = x
                pause = PAUSE
            }
            return events
        }
        val current = task
        if (current == null) {
            if (active && abs(x - restedAt) > pause) begin(x)
            return events
        }
        age += dt
        while (true) {
            val at = nextPlace(placedTo)?.takeIf { it < x + VIEW } ?: break
            ahead += place(current, at)
            placedTo = at
        }
        while (true) {
            val at = previousPlace(placedFrom)?.takeIf { it > x - VIEW } ?: break
            ahead += place(current, at)
            placedFrom = at
        }
        // Weit weg wird aufgeräumt; wer umkehrt, findet dort wieder etwas Neues.
        ahead.removeAll { abs(it.x - x) > 2 * VIEW }
        placedTo = placedTo.coerceAtMost(x + 2 * VIEW)
        placedFrom = placedFrom.coerceAtLeast(x - 2 * VIEW)
        if (!active) return events
        val item = ahead.firstOrNull {
            abs(it.x - x) < REACH && ground(it.x) - heightOf(it) in foot - CAR_HEIGHT..foot + 15f
        } ?: return events
        ahead -= item
        if (!current.wants(item)) {
            events.wrong = item
            return events
        }
        events.right = item
        if (++collected == current.count) {
            solved++
            ahead.clear()
            cheering = 0f
            events.solved = true
        }
        return events
    }

    /** Aktuelle Höhe über dem Boden. */
    fun heightOf(item: Item): Float {
        if (!floating) return height
        // Unten und oben bleibt es jeweils einen Moment stehen, Richtiges länger unten, Falsches länger oben.
        val share = if (task?.wants(item) == true) 0.3f else 0.75f
        val wave = (share + 0.85f * sin(clock * 2 * PI.toFloat() / PERIOD + item.phase)).coerceIn(0f, 1f)
        return height + LIFT * wave
    }

    /** Neue Aufgabe, nie zweimal nacheinander dieselbe Farbe oder Form. */
    private fun begin(x: Float) {
        // Erst zwei bis drei Sachen und drei Farben, später etwas mehr.
        val count = 2 + random.nextInt(2 + (solved / 2).coerceAtMost(2))
        task = Task(count, colors().filter { it != last?.color }.random(random), Kind.entries.filter { it != last?.kind }.random(random))
        last = task
        collected = 0
        age = 0f
        wrongInRow = 0
        placedTo = x + VIEW
        placedFrom = x - VIEW
    }

    /** Spätestens das dritte Teil ist ein richtiges. */
    private fun place(task: Task, x: Float): Item {
        val right = wrongInRow >= 2 || random.nextFloat() < rightShare
        wrongInRow = if (right) 0 else wrongInRow + 1
        val phase = random.nextFloat() * 2 * PI.toFloat()
        if (right) return Item(task.color, task.kind, x, phase)
        // Am Anfang unterscheidet sich nur die Farbe, später auch mal die Form.
        return if (solved >= 2 && random.nextFloat() < 0.4f) Item(task.color, Kind.entries.filter { it != task.kind }.random(random), x, phase)
        else Item(colors().filter { it != task.color && !it.looksLike(task.color) }.random(random), task.kind, x, phase)
    }

    /** Je mehr Aufgaben geschafft sind, desto mehr Farben kommen vor. */
    private fun colors() = Color.entries.take(if (solved < 2) 3 else if (solved < 5) 4 else 5)

    companion object {
        /** Kleine Belohnung für eine geschaffte Aufgabe. */
        const val COINS = 5

        /** So lange wird nach dem Lösen gejubelt. */
        const val CHEER = 2.2f
        private const val FIRST = 1500f
        private const val PAUSE = 3000f
        private const val VIEW = 1500f
        private const val REACH = 85f

        /** So hoch über den Rädern berührt das Auto noch etwas. */
        private const val CAR_HEIGHT = 190f
        private const val LIFT = 215f
        private const val PERIOD = 4.6f

        /** Beim Fahren ein Platz je Streckenabschnitt, mitten zwischen den Münzen. So bleibt Zeit zum Anhalten. */
        fun nextOnRoad(after: Float): Float = (Math.floorDiv(after.toInt(), DriveModel.SEGMENT) + 1) * DriveModel.SEGMENT.toFloat()

        fun previousOnRoad(before: Float): Float = -nextOnRoad(-before)
    }
}
