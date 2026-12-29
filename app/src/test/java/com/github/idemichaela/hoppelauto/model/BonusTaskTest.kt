package com.github.idemichaela.hoppelauto.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

class BonusTaskTest {
    private val dt = 1 / 60f

    /** Fährt immer mit Vollgas und meldet jedes Ereignis samt der Aufgabe davor. */
    private fun ride(seconds: Int, seed: Int, direction: Int = 1, check: (BonusTask, BonusTask.Task?, Int, BonusTask.Events) -> Unit) {
        val m = DriveModel(endless = true)
        val bonus = BonusTask(Random(seed))
        m.press(direction)
        repeat(60 * seconds) {
            m.update(dt)
            val task = bonus.task
            val before = bonus.collected
            val events = bonus.update(dt, m.x, m.y + DriveModel.CENTER, m.tumble < 0f && m.onRoof < 0f) { DriveModel.groundY(it) }
            check(bonus, task, before, events)
        }
    }

    @Test
    fun `just driving solves tasks now and then`() {
        for (seed in 0 until 10) {
            var solved = 0
            ride(180, seed) { _, _, _, events -> if (events.solved) solved++ }
            assertTrue("$seed: $solved Aufgaben", solved in 2..15)
        }
    }

    @Test
    fun `tasks also come when driving backward or turning round`() {
        for (seed in 0 until 10) {
            var solved = 0
            ride(180, seed, -1) { _, _, _, events -> if (events.solved) solved++ }
            assertTrue("$seed: $solved Aufgaben", solved in 2..15)
        }
        val bonus = BonusTask(Random(1), floating = false)
        var x = 0f
        fun go(to: Float) {
            while (x != to) {
                x += if (to > x) 10f else -10f
                bonus.update(dt, x, 0f, true) { 0f }
                assertEquals(bonus.items.size, bonus.items.distinctBy { it.x }.size)
            }
        }
        go(1510f)
        assertTrue(bonus.task != null)
        go(1000f)
        go(-1500f)
        assertTrue("${bonus.items.map { it.x }}", bonus.collected > 0 || bonus.items.any { it.x < 0f })
    }

    @Test
    fun `free places are the same in both directions`() {
        for (x in -5000..5000 step 7) {
            val next = BonusTask.nextOnRoad(x.toFloat())
            assertEquals(next, BonusTask.nextOnRoad(BonusTask.previousOnRoad(next)), 0f)
            assertTrue(BonusTask.previousOnRoad(x.toFloat()) < x && next > x)
        }
    }

    /** Farbe als Lab-Wert, wie sie bei völliger Rot-, Grün- oder Blaublindheit aussieht (Machado u. a. 2009). */
    private fun seen(argb: Int, sight: List<Double>): List<Double> {
        val rgb = listOf(16, 8, 0).map { ((argb shr it and 255) / 255.0).let { v -> if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4) } }
        fun times(m: List<Double>, v: List<Double>) = List(3) { row -> (0..2).sumOf { m[row * 3 + it] * v[it] } }
        val xyz = times(listOf(0.4339, 0.3762, 0.1899, 0.2127, 0.7152, 0.0722, 0.0178, 0.1095, 0.8728), times(sight, rgb).map { it.coerceIn(0.0, 1.0) })
        val (x, y, z) = xyz.map { if (it > 0.008856) cbrt(it) else 7.787 * it + 16.0 / 116 }
        return listOf(116 * y - 16, 500 * (x - y), 200 * (y - z))
    }

    @Test
    fun `all colors that look alike with color blindness are known`() {
        val sights = mapOf(
            "rotblind" to listOf(0.152286, 1.052583, -0.204868, 0.114503, 0.786281, 0.099216, -0.003882, -0.048116, 1.051998),
            "grünblind" to listOf(0.367322, 0.860646, -0.227968, 0.280085, 0.672501, 0.047413, -0.011820, 0.042940, 0.968881),
            "blaublind" to listOf(1.255528, -0.076749, -0.178779, -0.078411, 0.930809, 0.147602, 0.004733, 0.691367, 0.303900),
        )
        for ((name, sight) in sights) for (a in BonusTask.Color.entries) for (b in BonusTask.Color.entries) {
            if (a == b) continue
            val distance = sqrt(seen(a.argb, sight).zip(seen(b.argb, sight)) { p, q -> (p - q) * (p - q) }.sum())
            assertTrue("$name: $a und $b, Abstand $distance", distance > 35 || a.looksLike(b))
        }
    }

    @Test
    fun `only the wanted things count`() {
        ride(300, 1) { bonus, task, before, events ->
            events.right?.let { assertTrue(task!!.wants(it)) }
            events.wrong?.let {
                assertTrue(!task!!.wants(it))
                assertEquals(before, bonus.collected)
            }
            if (events.solved) {
                assertEquals(task!!.count, bonus.collected)
                assertTrue(bonus.items.isEmpty())
            }
        }
    }

    @Test
    fun `tasks change and get a little harder`() {
        val tasks = ArrayList<BonusTask.Task>()
        ride(1200, 2) { bonus, before, _, _ -> bonus.task?.let { if (it !== before) tasks += it } }
        assertTrue(tasks.first().count in 2..3)
        tasks.zipWithNext { a, b ->
            assertNotEquals(a.color, b.color)
            assertNotEquals(a.kind, b.kind)
        }
        assertEquals(5, tasks.maxOf { it.count })
    }

    private class Ride(val met: Int, val wrong: Int, val solved: Int)

    /** Fährt drei Minuten; [patient] hält vor Falschem an und fährt erst los, wenn es nach oben schwebt. */
    private fun road(seed: Int, patient: Boolean): Ride {
        val m = DriveModel(endless = true)
        val bonus = BonusTask(Random(seed))
        val met = HashSet<BonusTask.Item>()
        var wrong = 0
        var solved = 0
        var going: BonusTask.Item? = null
        var lastHeight = 0f
        repeat(60 * 180) {
            val next = bonus.items.filter { it.x > m.x - 90f }.minByOrNull { it.x }
            var gas = 1
            if (next != null && !bonus.task!!.wants(next)) {
                val far = next.x - m.x
                if (far < 80f) met += next
                val height = bonus.heightOf(next)
                if (patient && far < 850f) {
                    if (far < 260f && height > 200f && height > lastHeight) going = next
                    if (going !== next) gas = if (far < 230f || m.speed > far * 0.4f) (if (m.speed > 40f) -1 else 0) else 1
                }
                lastHeight = height
            }
            m.press(gas)
            m.update(dt)
            val events = bonus.update(dt, m.x, m.y + DriveModel.CENTER, m.tumble < 0f && m.onRoof < 0f) { DriveModel.groundY(it) }
            if (events.wrong != null) wrong++
            if (events.solved) solved++
        }
        return Ride(met.size, wrong, solved)
    }

    @Test
    fun `waiting avoids wrong things on the road`() {
        val rides = (0 until 10).map { road(it, patient = true) }
        val met = rides.sumOf { it.met }
        val wrong = rides.sumOf { it.wrong }
        val fast = (0 until 10).map { road(it, patient = false) }
        println("WAIT geduldig $wrong von $met, sorglos ${fast.sumOf { it.wrong }} von ${fast.sumOf { it.met }}, gelöst ${rides.map { it.solved }} ${fast.map { it.solved }}")
        assertTrue("$wrong von $met", met > 50 && wrong * 5 < met)
        assertTrue(rides.all { it.solved >= 2 })
    }

    /** Springt über alle Hindernisse, auf Wunsch auch über falsche Sachen. */
    private fun jump(seed: Int, dodge: Boolean): Triple<Int, Int, JumpModel> {
        val m = JumpModel(endless = false, random = Random(seed))
        val bonus = BonusTask(Random(seed), 62f, false, 0.6f, m::nextSpot)
        var solved = 0
        var wrong = 0
        repeat(60 * 180) {
            val task = bonus.task
            val next = bonus.items.firstOrNull { it.x > m.x }
            val avoid = dodge && m.y == 0f && next != null && !task!!.wants(next) && next.x - m.x < m.speed * 0.6f
            if (m.shouldTap || avoid) m.tap()
            m.update(dt)
            val events = bonus.update(dt, m.x, -m.y, m.state == JumpModel.State.RUN) { 0f }
            if (events.solved) solved++
            if (events.wrong != null) wrong++
        }
        return Triple(solved, wrong, m)
    }

    @Test
    fun `tasks also work while jumping`() {
        for (seed in 0 until 10) {
            val (solved, _, m) = jump(seed, dodge = false)
            assertEquals("$seed", JumpModel.State.RUN, m.state)
            assertTrue("$seed: $solved Aufgaben", solved in 4..15)
        }
    }

    @Test
    fun `wrong things can be jumped over without hitting the next obstacle`() {
        for (seed in 0 until 10) {
            val (solved, wrong, m) = jump(seed, dodge = true)
            assertEquals("$seed", JumpModel.State.RUN, m.state)
            assertEquals("$seed", 0, wrong)
            assertTrue("$seed: $solved Aufgaben", solved >= 4)
        }
    }

    @Test
    fun `things keep clear of coins and fuel`() {
        val m = DriveModel()
        var x = 0f
        repeat(200) {
            x = BonusTask.nextOnRoad(x)
            assertTrue(m.itemsBetween(x - 120f, x + 120f).isEmpty())
        }
    }

    @Test
    fun `right and wrong things never differ only by easily confused colors`() {
        for (seed in 0 until 30) {
            val bonus = BonusTask(Random(seed), floating = false)
            var x = 0f
            repeat(20_000) {
                x += 10f
                bonus.update(dt, x, 0f, true) { 0f }
                val task = bonus.task ?: return@repeat
                assertTrue(bonus.items.none { it.kind == task.kind && it.color.looksLike(task.color) })
            }
        }
    }

    @Test
    fun `without bonus tasks the jump track stays dense`() {
        val m = JumpModel(random = Random(1), bonusSpots = false)
        assertEquals(null, m.nextSpot(0f))
        val gaps = m.obstacles.zipWithNext { a, b -> b.x - a.end }
        assertTrue("$gaps", gaps.all { it < 1400f })
    }
}
