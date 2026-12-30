package com.github.idemichaela.hoppelauto.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import com.github.idemichaela.hoppelauto.AndroidTest
import com.github.idemichaela.hoppelauto.MainActivity
import com.github.idemichaela.hoppelauto.R
import com.github.idemichaela.hoppelauto.model.Animal
import com.github.idemichaela.hoppelauto.model.Body
import com.github.idemichaela.hoppelauto.model.BonusTask
import com.github.idemichaela.hoppelauto.model.CarColor
import com.github.idemichaela.hoppelauto.model.CarConfig
import com.github.idemichaela.hoppelauto.model.DriveModel
import com.github.idemichaela.hoppelauto.model.Extra
import com.github.idemichaela.hoppelauto.model.Hair
import com.github.idemichaela.hoppelauto.model.Hairstyle
import com.github.idemichaela.hoppelauto.model.Hat
import com.github.idemichaela.hoppelauto.model.JumpModel
import com.github.idemichaela.hoppelauto.model.Part
import com.github.idemichaela.hoppelauto.model.Skin
import com.github.idemichaela.hoppelauto.model.Sticker
import com.github.idemichaela.hoppelauto.model.Wheel
import com.github.idemichaela.hoppelauto.model.World
import com.github.idemichaela.hoppelauto.render.Pen
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.robolectric.Robolectric
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Malt mit -PwritePictures alle Bilder für die Stores neu, außer dem Icon: Das Spiel spielt sich dafür selbst bis zur
 * passenden Stelle. Strecke und Aufgaben sind zufällig, jeder Lauf ergibt also etwas andere Bilder. Vor dem Einchecken ansehen.
 */
class StorePicturesTest : AndroidTest() {
    private lateinit var game: GameView
    private val store get() = game.store
    private var width = 0
    private var height = 0

    /** Zum Weiterspielen ohne sichtbares Bild, das geht viel schneller. */
    private val tiny = Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888))

    @Test
    fun `write the pictures in German`() = write("de", "de-DE")

    @Test
    fun `write the pictures in English`() = write("en", "en-US")

    private fun write(language: String, locale: String) {
        assumeTrue(System.getProperty("writePictures") != null)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val root = controller.get().findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup
        game = root.getChildAt(0) as GameView
        if (store.language != language) game.toggleLanguage()
        store.chooseMode(endless = true)
        val images = File("../fastlane/metadata/android/$locale/images")
        phone(File(images, "phoneScreenshots"))
        tablet(File(images, "tenInchScreenshots"))
        for (file in File(images, "tenInchScreenshots").listFiles()!!) file.copyTo(File(images, "sevenInchScreenshots/${file.name}"), overwrite = true)
        foldable(File("../fastlane/play-foldable/$locale"))
        featureGraphic(File(images, "featureGraphic.png"))
        controller.pause().stop().destroy()
    }

    private val fireTruck = CarConfig(Body.FIRE, skin = Skin.BROWN, hairstyle = Hairstyle.CURLS, hat = Hat.NONE, hair = Hair.BLACK)
    private val snowCar = CarConfig(Body.BEETLE, CarColor.BLUE, extra = Extra.FLAG, skin = Skin.PALE, hat = Hat.NONE, hair = Hair.RED)
    private val excavator = CarConfig(Body.EXCAVATOR, CarColor.YELLOW, extra = Extra.PROPELLER, animal = Animal.DOG, hat = Hat.CHEF, hair = Hair.CARAMEL)

    private fun phone(folder: File) {
        fun file(n: Int) = File(folder, "$n.png")
        size(1920, 1080)
        menu(file(1), coins = 120, seconds = 1.7f)
        drive(file(2), World.CITY, fireTruck, until = 1900f)
        jump(file(3), World.NIGHT, CarConfig(Body.BEETLE, CarColor.TURQUOISE, Wheel.DONUT, Sticker.HEART, Extra.HELICOPTER)) { it.leaps(150f..330f) }
        garage(
            file(4), World.CLOUDS, tab = 5,
            car = CarConfig(Body.JEEP, CarColor.TURQUOISE, skin = Skin.BROWN, hairstyle = Hairstyle.PONYTAIL, hat = Hat.NONE, hair = Hair.BLACK),
        )
        drive(file(5), World.SNOW, snowCar, until = 1330f)
        drive(file(6), World.UNDERWATER, excavator, until = 1100f)
        drive(
            file(7), World.CLOUDS, until = 1330f,
            car = CarConfig(Body.MIXER, CarColor.GREEN, extra = Extra.BUNNY, animal = Animal.HAMSTER, hat = Hat.NONE, hair = Hair.CARAMEL),
        )
        task(file(8), CarConfig(Body.TOW, CarColor.ORANGE, sticker = Sticker.NONE, skin = Skin.OCHRE, hat = Hat.CAP, hair = Hair.BLACK))
    }

    private fun tablet(folder: File) {
        fun file(n: Int) = File(folder, "$n.png")
        size(2560, 1440)
        menu(file(1), coins = 640, seconds = 1.2f, car = CarConfig(extra = Extra.PROPELLER))
        drive(file(2), World.CITY, fireTruck, until = 1850f)
        garage(file(3), World.MEADOW, CarConfig(Body.JEEP, CarColor.TURQUOISE, skin = Skin.OCHRE), tab = 4, tryOn = Extra.PINWHEEL)
        drive(file(4), World.NIGHT, CarConfig(Body.TRANSPORTER, CarColor.ORANGE, Wheel.SPORT, extra = Extra.HELICOPTER), until = 1900f)
        val tractor = CarConfig(
            Body.TRACTOR, CarColor.PINK, Wheel.RAINBOW, Sticker.STAR, Extra.BUNNY,
            skin = Skin.OCHRE, hairstyle = Hairstyle.LONG, hat = Hat.NONE, hair = Hair.BLACK,
        )
        jump(file(5), World.CLOUDS, tractor) { it.cleared == 2 && it.leaps(150f..330f) }
        drive(file(6), World.UNDERWATER, excavator.with(Extra.CAROUSEL), until = 1900f)
    }

    private fun foldable(folder: File) {
        size(2048, 2048)
        drive(File(folder, "1_1x1.png"), World.CITY, fireTruck, until = 1850f)
        jump(File(folder, "4_1x1.png"), World.SNOW, snowCar) { it.leaps(60f..160f, JumpModel.Kind.GAP) }
        size(2048, 1536)
        garage(File(folder, "2_4x3.png"), World.MEADOW, CarConfig(), tab = 0)
        menu(File(folder, "5_4x3.png"), coins = 640, seconds = 1.7f)
        size(1920, 1200)
        jump(File(folder, "3_16x10.png"), World.SNOW, snowCar) { it.leaps(150f..400f, JumpModel.Kind.LOG) }
        drive(File(folder, "6_16x10.png"), World.CITY, fireTruck, until = 1900f)
        size(1200, 1920)
        drive(File(folder, "7_10x16.png"), World.UNDERWATER, excavator, until = 1200f)
        garage(File(folder, "8_10x16.png"), World.MEADOW, CarConfig(), tab = 4, tryOn = Extra.PROPELLER)
    }

    /** Ausschnitt ohne Knöpfe und Zähler: links das Auto, rechts ein Strohballen, darüber der Name. */
    private fun featureGraphic(file: File) {
        size(1293, 582)
        jump(file, World.MEADOW, CarConfig(), tap = false, paint = {
            val picture = Bitmap.createBitmap(1024, 500, Bitmap.Config.ARGB_8888)
            val c = Canvas(picture)
            c.translate(-151f, -70f)
            game.draw(c)
            c.translate(151f, 70f)
            Pen.text(c, game.context.getString(R.string.app_name), 512f, 92f, 120f)
            picture
        }) { m ->
            val first = m.obstacles.first()
            m.y == 0f && first.kind == JumpModel.Kind.HAY && first.partner == null && first.x - m.x in 820f..840f
        }
    }

    // ---- Szenen ----

    private fun prepare(world: World, car: CarConfig, coins: Int = 0, bonus: Boolean = false) {
        store.world = world
        store.car = car
        store.coins = coins
        store.bonus = bonus
    }

    private fun menu(file: File, coins: Int, seconds: Float, car: CarConfig = CarConfig()) {
        prepare(World.MEADOW, car, coins)
        game.open(MenuScreen(game))
        step((seconds * 60).toInt())
        save(file)
    }

    /** Vollgas bis zur Stelle [until] der Strecke. */
    private fun drive(file: File, world: World, car: CarConfig, until: Float) {
        prepare(world, car)
        val screen = DriveScreen(game)
        game.open(screen)
        step(20)
        val model = screen.secret<DriveModel>("model")
        touch(MotionEvent.ACTION_DOWN, 0.9f)
        repeat(3000) { if (model.x < until) step() }
        check(model.x >= until) { "$file: nur bis ${model.x} gekommen" }
        save(file)
        touch(MotionEvent.ACTION_UP, 0.9f)
    }

    /** Bonus-Aufgabe kurz nach dem ersten richtigen Fund, die nächste Sache ist schon im Bild. */
    private fun task(file: File, car: CarConfig) {
        repeat(150) {
            prepare(World.MEADOW, car, bonus = true)
            val screen = DriveScreen(game)
            game.open(screen)
            step(20)
            val model = screen.secret<DriveModel>("model")
            val bonus = screen.secret<BonusView>("bonus").secret<BonusTask>("bonus")
            touch(MotionEvent.ACTION_DOWN, 0.9f)
            var steps = 0
            while (bonus.collected != 1 && steps++ < 4000) step()
            step(18)
            val ground = DriveModel.groundY(model.x)
            val good = bonus.collected == 1 && model.tumble < 0f && model.onRoof < 0f && bonus.items.any {
                it.x - model.x in 280f..690f && DriveModel.groundY(it.x) - bonus.heightOf(it) - ground in -330f..-60f
            }
            if (good) save(file)
            touch(MotionEvent.ACTION_UP, 0.9f)
            if (good) return
        }
        error("$file: keine passende Aufgabe")
    }

    /** Springt von selbst über alles ([tap]), bis [wanted] zutrifft. */
    private fun jump(
        file: File, world: World, car: CarConfig, tap: Boolean = true, paint: () -> Bitmap = ::picture, wanted: (JumpModel) -> Boolean,
    ) {
        repeat(300) {
            prepare(world, car)
            val screen = JumpScreen(game)
            game.open(screen)
            step(20)
            val model = screen.secret<JumpModel>("model")
            while (model.cleared < 4 && model.state == JumpModel.State.RUN) {
                if (tap && model.shouldTap) {
                    touch(MotionEvent.ACTION_DOWN, 0.5f)
                    touch(MotionEvent.ACTION_UP, 0.5f)
                }
                step()
                if (wanted(model)) return save(file, paint())
            }
        }
        error("$file: keine passende Stelle")
    }

    /** Hoch in der Luft, und im Abstand [distance] kommt ein einzelnes Hindernis; ohne [kind] ist jedes recht außer einer Schlucht. */
    private fun JumpModel.leaps(distance: ClosedFloatingPointRange<Float>, kind: JumpModel.Kind? = null) = y > 120f && obstacles.any {
        (if (kind == null) it.kind != JumpModel.Kind.GAP else it.kind == kind) && it.partner == null && it.x - x in distance
    }

    private fun garage(file: File, world: World, car: CarConfig, tab: Int, tryOn: Part? = null) {
        prepare(world, car, coins = 640)
        game.open(GarageScreen(game))
        step()
        // Reiter außerhalb des Bilds kommen beim Weiterblättern ins Bild.
        while (game.targets.none { it.key == "tab$tab" && it.selected }) {
            val tabs = game.targets.filter { it.key.toString().startsWith("tab") }
            (tabs.firstOrNull { it.key == "tab$tab" } ?: tabs.last()).action!!.invoke()
        }
        if (tryOn != null) game.targets.first { it.key == tryOn }.action!!.invoke()
        step(120)
        save(file)
    }

    // ---- Werkzeug ----

    private fun size(w: Int, h: Int) {
        width = w
        height = h
        game.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        game.layout(0, 0, w, h)
    }

    /** Spielt [frames] Bilder weiter. */
    private fun step(frames: Int = 1) = repeat(frames) {
        SystemClock.setCurrentTimeMillis(SystemClock.uptimeMillis() + 17)
        game.draw(tiny)
    }

    private fun touch(action: Int, x: Float) {
        val e = MotionEvent.obtain(0, 0, action, width * x, height * 0.9f, 0)
        game.onTouchEvent(e)
        e.recycle()
    }

    private fun picture() = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { game.draw(Canvas(it)) }

    /** Als PNG ohne Transparenz, wie Google Play es verlangt. */
    private fun save(file: File, picture: Bitmap = picture()) {
        val pixels = IntArray(picture.width * picture.height)
        picture.getPixels(pixels, 0, picture.width, 0, 0, picture.width, picture.height)
        val image = BufferedImage(picture.width, picture.height, BufferedImage.TYPE_INT_RGB)
        image.setRGB(0, 0, picture.width, picture.height, pixels, 0, picture.width)
        ImageIO.write(image, "png", file)
    }

    /** Privates Feld eines Bildschirms: Nur für diese Bilder soll es im Spiel nicht öffentlich werden. */
    @Suppress("UNCHECKED_CAST")
    private fun <T> Any.secret(name: String) = javaClass.getDeclaredField(name).apply { isAccessible = true }.get(this) as T
}
