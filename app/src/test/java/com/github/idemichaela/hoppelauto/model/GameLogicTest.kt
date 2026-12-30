package com.github.idemichaela.hoppelauto.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameLogicTest {
    private val dt = 1 / 60f

    @Test
    fun `gas right drives forward over all hills and collects coins`() {
        val m = DriveModel()
        var coins = 0
        m.press(1)
        var x = m.x
        repeat(60 * 60) {
            coins += m.update(dt).items.count { it.type == DriveModel.ItemType.COIN }
            assertTrue(m.x >= x)
            x = m.x
        }
        assertTrue("nur $x weit", x > 15_000f)
        assertTrue("nur $coins Münzen", coins > 60)
        assertTrue("Tank reicht bei Vollgas", m.fuel > 0f)
    }

    @Test
    fun `holding the gas gets faster than tapping`() {
        val m = DriveModel()
        m.press(1)
        repeat(60) { m.update(dt) }
        val early = m.speed
        var fastest = 0f
        repeat(60 * 8) {
            m.update(dt)
            fastest = maxOf(fastest, m.speed)
        }
        assertTrue("$early, dann $fastest", fastest > early * 1.3f)
    }

    @Test
    fun `hills make every car jump, and rollovers stay rare and end on the wheels`() {
        val wrong = ArrayList<String>()
        for (body in Body.entries) for (wheel in Wheel.entries) {
            val m = DriveModel(handling = CarConfig(body = body, wheel = wheel).handling)
            m.press(1)
            var jumps = 0
            var crashes = 0
            var highest = 0f
            repeat(60 * 60) {
                val events = m.update(dt)
                if (events.landing > 0f) jumps++
                if (events.tumbled) crashes++
                highest = maxOf(highest, DriveModel.groundY(m.x) - DriveModel.CENTER - m.y)
                if (m.onRoof > 0f) assertEquals(0f, m.speed, 0.001f)
            }
            if (jumps < 6 || crashes !in 1..10 || highest < 90f) wrong += "$body $wheel: $jumps Sprünge, $crashes Überschläge, Höhe $highest"
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun `no vehicle is safe from accidents in any world`() {
        val rides = Body.entries.flatMap { body -> Wheel.entries.flatMap { wheel -> World.entries.map { Triple(body, wheel, it) } } }
        val safe = rides.parallelStream().filter { (body, wheel, world) ->
            val m = DriveModel(handling = CarConfig(body = body, wheel = wheel).handling.on(world))
            m.press(1)
            (0 until 60 * 60).none { m.update(dt).tumbled }
        }.toList()
        assertEquals(emptyList<Any>(), safe)
    }

    @Test
    fun `going slowly over steep hills never rolls over`() {
        for (body in Body.entries) for (wheel in Wheel.entries) {
            val m = DriveModel(handling = CarConfig(body = body, wheel = wheel).handling)
            repeat(60 * 90) {
                m.press(careful(m))
                assertTrue("$body $wheel bei ${m.x}", !m.update(dt).tumbled)
            }
            assertTrue("$body $wheel nur ${m.x} weit", m.x > 20_000f)
        }
    }

    @Test
    fun `every world can be driven and ice slides`() {
        fun brakingDistance(world: World): Float {
            val m = DriveModel(handling = Handling().on(world))
            m.press(1)
            repeat(60 * 3) { m.update(dt) }
            m.press(0)
            repeat(40) { m.update(dt) }
            val x = m.x
            repeat(60) { m.update(dt) }
            return m.x - x
        }
        assertTrue(brakingDistance(World.SNOW) > brakingDistance(World.MEADOW) * 1.05f)
        val wrong = ArrayList<String>()
        for (world in World.entries) for (wheel in Wheel.entries) {
            val m = DriveModel(handling = CarConfig(wheel = wheel).handling.on(world))
            var crashes = 0
            repeat(60 * 90) {
                m.press(careful(m))
                if (m.update(dt).tumbled) crashes++
            }
            if (crashes > 0 || m.x < 18_000f) wrong += "$world $wheel: $crashes Überschläge, ${m.x} weit"
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun `jumping gets faster with the distance but only up to a limit`() {
        val m = JumpModel(random = Random(4))
        val speeds = List(6) {
            repeat(60 * 30) {
                if (m.shouldTap) m.tap()
                m.update(dt)
            }
            m.speed
        }
        assertTrue("$speeds", speeds[1] > speeds[0] && speeds[0] > JumpModel.MIN_SPEED)
        assertEquals(JumpModel.MAX_SPEED, speeds[4], 0.1f)
        assertEquals(speeds[4], speeds[5], 0.1f)
    }

    /** In der Luft vom Gas, vor steilen Hügeln langsam machen. */
    private fun careful(m: DriveModel) = when {
        m.airTime > 0.3f -> 0
        DriveModel.steepHills(m.x, m.x + 900f).isEmpty() -> 1
        m.speed > 430f -> -1
        m.speed > 330f -> 0
        else -> 1
    }

    @Test
    fun `too much gas in the air can roll the car over on normal hills too`() {
        val m = DriveModel()
        m.press(1)
        var normal = 0
        var all = 0
        repeat(60 * 120) {
            if (m.update(dt).tumbled) {
                all++
                if (DriveModel.steepHills(m.x - 900f, m.x + 200f).isEmpty()) normal++
            }
        }
        assertTrue("$normal von $all", normal in 1..8)
    }

    @Test
    fun `with some luck the car lands on its wheels and the ride goes on`() {
        var saved = 0
        var crashed = 0
        for (body in Body.entries) for (wheel in Wheel.entries) {
            val m = DriveModel(endless = false, handling = CarConfig(body = body, wheel = wheel).handling)
            m.press(1)
            var time = 0
            while (!m.gameOver && time++ < 60 * 60) {
                if (m.update(dt).saved) {
                    saved++
                    assertTrue(!m.gameOver)
                }
            }
            if (m.onRoof >= 0f) crashed++
        }
        assertTrue("gerettet $saved, auf dem Dach $crashed", saved > 5 && crashed > 60)
    }

    @Test
    fun `wide double obstacles need a second jump in the air`() {
        fun crashes(second: Boolean): Pair<Int, Int> {
            var hits = 0
            var doubles = 0
            for (seed in 0 until 10) {
                val m = JumpModel(random = Random(seed))
                repeat(60 * 120) {
                    if (m.shouldTap && (second || m.y == 0f)) m.tap()
                    val events = m.update(dt)
                    if (events.doubleJump) doubles++
                    if (events.hit != null) hits++
                }
            }
            return hits to doubles
        }
        val (hits, doubles) = crashes(second = true)
        assertEquals(0, hits)
        assertTrue("$doubles", doubles > 20)
        assertTrue(crashes(second = false).first > 10)
    }

    @Test
    fun `double obstacles appear later`() {
        val m = JumpModel(random = Random(7))
        var early = 0
        var late = 0
        val seen = HashSet<JumpModel.Obstacle>()
        repeat(60 * 150) {
            if (m.shouldTap) m.tap()
            m.update(dt)
            for (o in m.obstacles) if (o.partner != null && seen.add(o)) if (o.x < 7_000f) early++ else late++
        }
        assertEquals(0, early)
        assertTrue("nur $late", late > 5)
    }

    @Test
    fun `without endless mode a rollover ends the round`() {
        val m = DriveModel(endless = false)
        m.press(1)
        var tumbled = false
        var seconds = 0f
        while (!m.gameOver && seconds < 60f) {
            if (m.update(dt).tumbled) tumbled = true
            seconds += dt
        }
        assertTrue(tumbled && m.gameOver)
        // Das Auto bleibt auf dem Dach liegen.
        assertTrue("${m.angle}", kotlin.math.cos(m.angle) < -0.4f)
        val x = m.x
        m.press(1)
        repeat(120) { m.update(dt) }
        assertEquals(x, m.x, 0.001f)
        assertTrue(kotlin.math.cos(m.angle) < -0.4f)
        assertTrue("schon nach $seconds s", seconds > 8f)
    }

    @Test
    fun `every wheel can clear every obstacle`() {
        for (wheel in Wheel.entries) {
            val m = JumpModel(endless = false, bounce = wheel.bounce, random = Random(5))
            repeat(60 * 90) {
                if (m.shouldTap) m.tap()
                m.update(dt)
            }
            assertEquals("$wheel", JumpModel.State.RUN, m.state)
        }
    }

    @Test
    fun `parts have to be earned but stay reachable`() {
        val m = DriveModel()
        var coins = 0
        m.press(1)
        repeat(60 * 60) { coins += m.update(dt).items.count { it.type == DriveModel.ItemType.COIN } }
        val prices = (CarColor.entries + Body.entries + Wheel.entries + Sticker.entries + Extra.entries + World.entries + Skin.entries + Animal.entries + Hairstyle.entries + Hat.entries + Hair.entries).map { it.price }.filter { it > 0 }
        assertTrue("$coins Münzen pro Minute", prices.min() > coins / 2)
        assertTrue("$coins Münzen pro Minute", prices.max() < coins * 13)
    }

    @Test
    fun `gas left drives backward and a short tap moves the car`() {
        val m = DriveModel()
        m.press(-1)
        m.press(0)
        repeat(30) { m.update(dt) }
        assertTrue(m.x < -40f)
        repeat(60 * 12) { m.update(dt) }
        assertEquals("Auto rollt im Tal aus", 0f, m.speed, 0.001f)
    }

    @Test
    fun `empty tank is refilled by the parachute`() {
        val m = DriveModel()
        var rescued = false
        // Auf der Stelle hin und her, bis alles eingesammelt und der Tank leer ist.
        repeat(60 * 180) {
            m.press(if (it / 60 % 2 == 0) 1 else -1)
            val waiting = m.rescue >= 0f
            m.update(dt)
            if (waiting && m.rescue < 0f) {
                rescued = true
                assertTrue(m.fuel > 0.9f)
            }
        }
        assertTrue(rescued)
    }

    @Test
    fun `tapping when the hand appears clears every obstacle`() {
        for (seed in 0 until 30) {
            val m = JumpModel(random = Random(seed))
            var hits = 0
            repeat(60 * 90) {
                if (m.shouldTap) m.tap()
                if (m.update(dt).hit != null || m.state != JumpModel.State.RUN) hits++
            }
            assertEquals("seed $seed", 0, hits)
            assertTrue(m.cleared > 20)
        }
    }

    @Test
    fun `without tapping the game still goes on`() {
        val m = JumpModel(random = Random(1))
        repeat(60 * 120) { m.update(dt) }
        assertTrue("nur ${m.x} weit", m.x > 15_000f)
        assertEquals(0, m.cleared)
    }

    @Test
    fun `without endless mode an empty tank ends the round`() {
        val m = DriveModel(endless = false)
        var seconds = 0f
        while (!m.gameOver && seconds < 600f) {
            m.press(careful(m))
            m.update(dt)
            seconds += dt
        }
        assertTrue("nach $seconds s", seconds in 45f..300f)
        assertEquals(0f, m.speed, 0.001f)
        m.press(-1)
        val x = m.x
        repeat(60) { m.update(dt) }
        assertEquals(x, m.x, 0.001f)
    }

    @Test
    fun `without endless mode the first mistake ends the jump round`() {
        for (seed in 0 until 10) {
            val m = JumpModel(endless = false, random = Random(seed))
            repeat(60 * 20) { m.update(dt) }
            assertEquals(JumpModel.State.OVER, m.state)
            assertEquals(0, m.cleared)
        }
    }

    @Test
    fun `without endless mode good jumps keep the round going`() {
        val m = JumpModel(endless = false, random = Random(3))
        repeat(60 * 90) {
            if (m.shouldTap) m.tap()
            m.update(dt)
        }
        assertEquals(JumpModel.State.RUN, m.state)
        assertTrue(m.cleared > 20)
    }

    @Test
    fun `the car never stands on the water`() {
        for (seed in 0 until 10) {
            val m = JumpModel(endless = false, random = Random(seed))
            // Nur über Hindernisse springen, nicht über Schluchten.
            while (m.state == JumpModel.State.RUN) {
                val next = m.obstacles.first { it.end > m.x }
                if (next.kind != JumpModel.Kind.GAP && m.shouldTap) m.tap()
                m.update(dt)
                val gap = m.obstacles.firstOrNull { it.kind == JumpModel.Kind.GAP && it.end > m.x } ?: continue
                if (m.state == JumpModel.State.RUN && m.y == 0f) assertTrue("${m.x} / ${gap.x}", m.x + 40f < gap.x)
            }
            assertEquals(JumpModel.State.FALL, m.state)
        }
    }

    /** Fährt gleichmäßig um [target] und liefert den Verbrauch je 1000 Einheiten, ohne die Kanister. */
    private fun fuelPerDistance(target: Float): Float {
        val m = DriveModel()
        var used = 0f
        repeat(60 * 60) {
            m.press(if (m.speed < target) 1 else 0)
            val before = m.fuel
            m.update(dt)
            used += (before - m.fuel).coerceAtLeast(0f)
        }
        return used / m.x * 1000f
    }

    @Test
    fun `driving fast empties the tank faster even over the same distance`() {
        val slow = fuelPerDistance(250f)
        val fast = fuelPerDistance(600f)
        assertTrue("langsam $slow, schnell $fast", fast > slow * 1.3f)
    }

    @Test
    fun `at full throttle the fuel gauge does not stay green`() {
        val m = DriveModel()
        m.press(1)
        var green = 0
        val steps = 60 * 120
        repeat(steps) {
            m.update(dt)
            if (m.fuel >= 0.5f) green++
        }
        assertTrue("${100 * green / steps} % im grünen Bereich", green < steps * 0.85f)
    }

    @Test
    fun `a wrong bonus thing slows the car down only for a moment`() {
        val m = DriveModel()
        m.press(1)
        repeat(60 * 2) { m.update(dt) }
        val before = m.speed
        m.slowDown()
        repeat(36) { m.update(dt) }
        assertTrue("$before, dann ${m.speed}", m.speed < before * 0.75f && m.speed > 0f)
        repeat(60 * 2) { m.update(dt) }
        assertTrue("${m.speed} statt $before", m.speed > before * 0.75f)
    }

    @Test
    fun `slowing down at bonus spots never makes an obstacle impossible`() {
        for (seed in 0 until 20) {
            val m = JumpModel(endless = false, random = Random(seed))
            var next = m.nextSpot(0f)
            var slowed = 0
            repeat(60 * 90) {
                if (m.shouldTap) m.tap()
                m.update(dt)
                if (next != null && m.x > next) {
                    m.slowDown()
                    slowed++
                    next = m.nextSpot(m.x)
                } else if (next == null) next = m.nextSpot(m.x)
            }
            assertEquals("seed $seed", JumpModel.State.RUN, m.state)
            assertTrue("$slowed", slowed > 5)
        }
    }

    @Test
    fun `heads and vehicles keep the chosen color but animals start in their own`() {
        val pink = CarConfig(color = CarColor.PINK, hair = Hair.PINK)
        for (body in Body.entries) assertEquals(CarColor.PINK, pink.with(body).color)
        assertEquals(Hair.PINK, pink.with(Hairstyle.BRAID).hair)
        val duck = pink.with(Animal.DUCK)
        assertEquals(Hair.YELLOW, duck.hair)
        // Fellfarbe ändern lässt das Tier ein Tier bleiben, nochmal antippen lässt die Farbe in Ruhe.
        val blue = duck.with(Hair.BLUE)
        assertEquals(Animal.DUCK, blue.animal)
        assertEquals(Hair.BLUE, blue.with(Animal.DUCK).hair)
        assertEquals(Hair.BROWN, duck.with(Hairstyle.KID).hair)
        for (animal in Animal.entries) assertEquals("$animal", 0, animal.typicalHair.price)
    }

    @Test
    fun `a child comes back as it was before the animal`() {
        val child = CarConfig(skin = Skin.BROWN, hairstyle = Hairstyle.CURLS)
        assertTrue(child.has(Skin.BROWN) && child.has(Hairstyle.CURLS))
        val dog = child.with(Animal.DOG)
        assertTrue(dog.has(Animal.DOG))
        assertFalse(dog.has(Skin.BROWN) || dog.has(Hairstyle.CURLS))
        assertEquals(child, dog.with(Skin.BROWN))
        // Eine Frisur auszusuchen holt das Kind zurück, denn Tiere haben keine.
        assertEquals(child.copy(hairstyle = Hairstyle.LONG), dog.with(Hairstyle.LONG))
        for (skin in Skin.entries) assertEquals("$skin", 0, skin.price)
    }

    @Test
    fun `nobody can jump off the air above a gorge`() {
        var tried = 0
        for (seed in 0..40) {
            val m = JumpModel(endless = false, random = Random(seed))
            val gap = m.obstacles.first()
            if (gap.kind != JumpModel.Kind.GAP) continue
            // So weit vorher abspringen, dass das Auto mitten in der Schlucht herunterkommt, und dort hektisch tippen.
            while (gap.middle - m.x > 505f) m.update(1 / 60f)
            m.tap()
            repeat(10) { m.update(1 / 60f) }
            while (m.y > 0f && m.state == JumpModel.State.RUN) {
                if (m.y < 60f && m.vy < 0f) m.tap()
                m.update(1 / 60f)
            }
            tried++
            assertEquals("Start $seed", JumpModel.State.FALL, m.state)
        }
        assertTrue(tried > 5)
    }

    @Test
    fun `an old tap does not make the car jump after the rescue`() {
        var rescued = 0
        for (seed in 0 until 40) {
            val m = JumpModel(random = Random(seed))
            var tapping = true
            var before = m.state
            repeat(60 * 60) {
                // Hektisch tippen bis zum Sturz, danach nicht mehr, bis das Auto wieder fährt.
                if (m.state == JumpModel.State.RUN && tapping && it % 15 == 0) m.tap()
                val events = m.update(dt)
                if (m.state == JumpModel.State.FALL) tapping = false
                if (before == JumpModel.State.LIFT && m.state == JumpModel.State.RUN) rescued++
                if (!tapping) assertTrue("seed $seed bei ${m.x}", !events.jumped)
                if (events.landed) tapping = true
                before = m.state
            }
        }
        assertTrue("nur $rescued", rescued > 20)
    }

    @Test
    fun `jumping collects every coin once`() {
        val m = JumpModel(random = Random(2))
        val coins = ArrayList<JumpModel.Coin>()
        repeat(60 * 60) {
            if (m.shouldTap) m.tap()
            coins += m.update(dt).coins
            assertTrue(m.coins.none { it in coins })
        }
        assertTrue("nur ${coins.size}", coins.size > 20)
    }

    @Test
    fun `every rollover pays the consolation coins once`() {
        val m = DriveModel()
        m.press(1)
        var crashes = 0
        var coins = 0
        repeat(60 * 120) {
            val events = m.update(dt)
            if (events.tumbled) crashes++
            coins += events.consolation
        }
        assertTrue(crashes > 0)
        assertEquals(crashes * DriveModel.CRASH_COINS, coins)
    }

    @Test
    fun `the start is gentle in both directions`() {
        for (direction in intArrayOf(-1, 1)) {
            var crashed = 0
            for (body in Body.entries) for (wheel in Wheel.entries) {
                val m = DriveModel(handling = CarConfig(body = body, wheel = wheel).handling)
                m.press(direction)
                var tumbled = false
                while (kotlin.math.abs(m.x) < 4500f) {
                    if (m.update(dt).tumbled) tumbled = true
                    if (kotlin.math.abs(m.x) < 3000f) assertTrue("$body $wheel bei ${m.x}", !tumbled)
                }
                if (tumbled) crashed++
            }
            assertTrue("Richtung $direction: $crashed Autos", crashed < 20)
        }
    }

    @Test
    fun `a warning sign stands before every steep hill in both directions`() {
        val hills = DriveModel.steepHills(-50_000f, 50_000f)
        assertTrue(hills.any { it < 0f } && hills.any { it > 0f })
        val signs = DriveModel.warningSigns(-50_000f, 50_000f)
        for (hill in hills) assertEquals("$hill", 1, signs.count { kotlin.math.abs(it) < kotlin.math.abs(hill) && kotlin.math.abs(it - hill) < 600f })
        for (sign in signs) assertEquals(listOf(sign), DriveModel.warningSigns(sign - 1f, sign + 1f))
    }
}
