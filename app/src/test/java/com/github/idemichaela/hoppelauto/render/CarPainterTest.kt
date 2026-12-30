package com.github.idemichaela.hoppelauto.render

import android.graphics.Bitmap
import android.graphics.Canvas
import com.github.idemichaela.hoppelauto.AndroidTest
import com.github.idemichaela.hoppelauto.model.Animal
import com.github.idemichaela.hoppelauto.model.Body
import com.github.idemichaela.hoppelauto.model.CarColor
import com.github.idemichaela.hoppelauto.model.CarConfig
import com.github.idemichaela.hoppelauto.model.DriveModel
import com.github.idemichaela.hoppelauto.model.Extra
import com.github.idemichaela.hoppelauto.model.Hair
import com.github.idemichaela.hoppelauto.model.Hairstyle
import com.github.idemichaela.hoppelauto.model.Hat
import com.github.idemichaela.hoppelauto.model.Part
import com.github.idemichaela.hoppelauto.model.Skin
import com.github.idemichaela.hoppelauto.model.Sticker
import com.github.idemichaela.hoppelauto.model.Wheel
import com.github.idemichaela.hoppelauto.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow

/** Autos werden als fertige Bilder gemerkt. Diese Tests merken, wenn dabei ein altes Bild stehen bleibt. */
class CarPainterTest : AndroidTest() {
    private fun picture(width: Int = 420, height: Int = 420, paint: (Canvas) -> Unit): IntArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        paint(Canvas(bitmap))
        return IntArray(width * height).also { bitmap.getPixels(it, 0, width, 0, 0, width, height) }
    }

    private fun car(car: CarConfig, roll: Float = 0f, scale: Float = 1f) = picture {
        it.translate(210f, 360f)
        CarPainter.draw(it, car, roll, scale = scale)
    }

    private fun assertAllDifferent(parts: List<Part>, base: CarConfig = CarConfig()) {
        val seen = HashMap<Int, Part>()
        for (part in parts) {
            val twin = seen.put(car(base.with(part)).contentHashCode(), part)
            assertEquals("$part sieht aus wie $twin", null, twin)
        }
    }

    @Test
    fun `every part changes how the car looks`() {
        assertAllDifferent(Body.entries)
        assertAllDifferent(CarColor.entries)
        assertAllDifferent(Wheel.entries)
        assertAllDifferent(Sticker.entries)
        assertAllDifferent(Extra.entries)
        assertAllDifferent(Hat.entries)
        assertAllDifferent(Skin.entries + Animal.entries, CarConfig(hat = Hat.NONE))
        assertAllDifferent(Hairstyle.entries, CarConfig(hat = Hat.NONE))
        for (skin in Skin.entries) assertAllDifferent(Hair.entries, CarConfig(skin = skin, hat = Hat.NONE))
    }

    @Test
    fun `eye and mouth are easy to see on every skin`() {
        fun light(color: Int): Double {
            fun part(shift: Int) = ((color shr shift and 0xFF) / 255.0).let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
            return 0.2126 * part(16) + 0.7152 * part(8) + 0.0722 * part(0)
        }
        // 3 : 1 verlangen die WCAG für Grafik.
        for (skin in Skin.entries) assertTrue("$skin", (light(skin.argb) + 0.05) / (light(INK) + 0.05) > 3.5)
    }

    @Test
    fun `a remembered picture looks exactly like the first one`() {
        for (body in Body.entries) {
            val config = CarConfig(body = body)
            val first = car(config)
            car(config.with(CarColor.PINK))
            assertEquals("$body", first.contentHashCode(), car(config).contentHashCode())
        }
    }

    @Test
    fun `nothing is cut off at the edge of the remembered picture`() {
        // Die Bilder reichen von -165 bis 165 und von -180 bis 65 um die Achse, am Rand muss alles leer sein.
        for (body in Body.entries) for (hat in Hat.entries) {
            val config = CarConfig(body = body, hat = hat)
            val axle = CarPainter.height(config) - 128f
            val pixels = car(config)
            val top = (360f - axle - 180f).toInt()
            for (x in 0 until 420) assertEquals("$body $hat oben bei $x", 0, pixels[(top + 1) * 420 + x] ushr 24)
            for (y in 0 until 420) for (x in intArrayOf(210 - 164, 210 + 163)) assertEquals("$body $hat seitlich", 0, pixels[y * 420 + x] ushr 24)
        }
    }

    @Test
    fun `moving parts still move`() {
        // Nur der Teil über den Rädern zählt, die drehen sich immer.
        fun upper(body: Body, roll: Float): Int {
            val config = CarConfig(body = body)
            val rows = (360f - (CarPainter.height(config) - 128f) - 70f).toInt()
            return car(config, roll).copyOf(rows * 420).contentHashCode()
        }
        for (body in CarPainter.FLASHING) {
            assertEquals("$body", upper(body, 10f), upper(body, CarPainter.FLASH_WAY - 10f))
            assertNotEquals("$body", upper(body, 10f), upper(body, CarPainter.FLASH_WAY + 10f))
        }
        assertNotEquals(upper(Body.MIXER, 0f), upper(Body.MIXER, 40f))
        assertEquals(upper(Body.PICKUP, 0f), upper(Body.PICKUP, 40f))
    }

    @Test
    fun `the blue light never changes more than three times a second`() {
        for (body in CarPainter.FLASHING) for (wheel in Wheel.entries) for (world in World.entries) for (direction in intArrayOf(-1, 1)) {
            val m = DriveModel(handling = CarConfig(body = body, wheel = wheel).handling.on(world))
            m.press(direction)
            var fastest = 0f
            repeat(60 * 60) {
                m.update(1 / 60f)
                fastest = maxOf(fastest, abs(m.speed))
            }
            assertTrue("$body $wheel $world: $fastest", fastest < 3 * CarPainter.FLASH_WAY)
        }
    }

    @Test
    fun `the ground keeps its shape while the camera moves`() {
        val strip = Strip()
        val seen = HashSet<Float>()
        for (step in 0..40) {
            val from = -5000f + step * 0.7f
            strip.sample(from, from + 1700f, 12f)
            assertEquals(from, strip.x[0], 0f)
            assertEquals(from + 1700f, strip.x[strip.last], 0f)
            for (i in 1..strip.last) assertTrue(strip.x[i] > strip.x[i - 1])
            for (i in 1 until strip.last) seen += strip.x[i]
        }
        // Immer dieselben Stellen, nur am Rand kommen welche dazu.
        assertTrue("${seen.size}", seen.size < 150)
        strip.sample(3f, 100_000f, 12f)
        assertEquals(100_000f, strip.x[strip.last], 0f)
    }

    @Test
    fun `turning roof extras look different after half a turn`() {
        // Früher wurde der Propeller nur schmaler und breiter, nach einer halben Drehung war alles wie vorher.
        fun extra(extra: Extra, roll: Float) = picture(200, 200) {
            it.translate(100f, 150f)
            CarPainter.extra(it, extra, 0f, 0f, 1f, roll)
        }
        val half = PI.toFloat()
        val turning = mapOf(
            Extra.PROPELLER to 45f, Extra.HELICOPTER to 45f, Extra.RADAR to 70f, Extra.CAROUSEL to 70f, Extra.FERRIS_WHEEL to 80f, Extra.PINWHEEL to 52f,
        )
        for ((extra, scale) in turning) {
            val before = extra(extra, 10f)
            val after = extra(extra, 10f + half * scale)
            val changed = before.indices.count { before[it] != after[it] }
            assertTrue("$extra: $changed", changed > 300)
        }
    }

    @Test
    fun `the headlights reach beyond the widest screen and fade out`() {
        val before = Scenery.world
        Scenery.world = World.NIGHT
        val w = 2400
        val pixels = picture(w, 900) {
            it.translate(300f, 450f)
            CarPainter.draw(it, CarConfig(), lights = true)
        }
        Scenery.world = before
        fun brightest(x: Int) = (0 until 900).maxOf { pixels[it * w + x] ushr 24 }
        val light = (450 until w step 50).map(::brightest)
        assertTrue("$light", light.last() > 0)
        for (i in 1 until light.size) assertTrue("$light", light[i] in light[i - 1] - 12..light[i - 1] + 1)
    }

    @Test
    fun `other animals swim by on every underwater ride`() {
        val before = Scenery.world
        val shoal = Scenery.shoal
        Scenery.world = World.UNDERWATER
        val rides = (0 until 12).map { ride ->
            Scenery.shoal = ride
            picture(1200, 500) { Scenery.backdrop(it, 1200f, 720f, 0f, 1f) }.contentHashCode()
        }
        Scenery.world = before
        Scenery.shoal = shoal
        assertEquals(12, rides.toSet().size)
    }

    @Test
    fun `only the night has headlights`() {
        fun withLights() = picture(700) {
            it.translate(210f, 360f)
            CarPainter.draw(it, CarConfig(), lights = true)
        }.count { it != 0 }
        val before = Scenery.world
        Scenery.world = World.MEADOW
        val day = withLights()
        Scenery.world = World.NIGHT
        val night = withLights()
        Scenery.world = before
        assertTrue("$day / $night", night > day + 10_000)
    }

    @Test
    fun `the roof is above the wheels for every car`() {
        for (body in Body.entries) for (wheel in Wheel.entries) assertTrue("$body $wheel", CarPainter.roofHeight(CarConfig(body = body, wheel = wheel)) in 120f..230f)
    }
}
