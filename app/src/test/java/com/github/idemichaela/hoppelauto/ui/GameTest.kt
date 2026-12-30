package com.github.idemichaela.hoppelauto.ui

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Insets
import android.graphics.PointF
import android.os.SystemClock
import android.text.Spanned
import android.text.style.LocaleSpan
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.Switch
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import com.github.idemichaela.hoppelauto.AndroidTest
import com.github.idemichaela.hoppelauto.MainActivity
import com.github.idemichaela.hoppelauto.R
import com.github.idemichaela.hoppelauto.data.Store
import com.github.idemichaela.hoppelauto.model.Body
import com.github.idemichaela.hoppelauto.model.BonusTask
import com.github.idemichaela.hoppelauto.model.CarColor
import com.github.idemichaela.hoppelauto.model.World
import com.github.idemichaela.hoppelauto.render.Controls
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowLooper
import java.util.Locale

/** Spielt die ganze App durch, bedient über dieselben Ziele wie TalkBack und Schaltersteuerung. */
class GameTest : AndroidTest() {
    private lateinit var controller: ActivityController<MainActivity>
    private lateinit var root: ViewGroup
    private lateinit var game: GameView
    // Klein, weil hier der Prozessor malt; das Spiel rechnet unabhängig davon in eigenen Einheiten.
    private val canvas = Canvas(Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888))
    private val store get() = game.store

    @Before
    fun start() {
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        root = controller.get().findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup
        game = root.getChildAt(0) as GameView
        resize(WIDTH, HEIGHT)
    }

    /** Sonst meldet sich noch laufende Musik-Berechnung erst im nächsten Test. */
    @After
    fun close() {
        controller.pause().stop().destroy()
    }

    private fun resize(width: Int, height: Int) {
        game.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        game.layout(0, 0, width, height)
    }

    private fun play(seconds: Float) = repeat((seconds * 30).toInt().coerceAtLeast(1)) {
        SystemClock.setCurrentTimeMillis(SystemClock.uptimeMillis() + 33)
        game.draw(canvas)
    }

    private fun target(label: String) = game.targets.firstOrNull { it.label.startsWith(label) }

    private fun press(id: Int) {
        val label = game.str(id)
        val target = target(label) ?: error("„$label“ fehlt, da sind: ${game.targets.map { it.label }}")
        target.action!!.invoke()
        play(0.1f)
    }

    private fun touch(action: Int, x: Float, y: Float) {
        val e = MotionEvent.obtain(0, 0, action, x, y, 0)
        game.onTouchEvent(e)
        e.recycle()
    }

    private fun openMenu(endless: Boolean = true) {
        press(if (endless) R.string.mode_endless else R.string.mode_ending)
        assertTrue(game.inMenu)
    }

    @Test
    fun `the first start asks for the mode, later ones do not`() {
        play(6f)
        assertNotNull(target(game.str(R.string.mode_title)))
        openMenu(endless = false)
        assertTrue(store.modeChosen)
        assertFalse(store.endless)
        controller.recreate()
        val again = (controller.get().findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup).getChildAt(0) as GameView
        assertNotNull(again.targets.firstOrNull { it.label == again.str(R.string.garage) })
    }

    @Test
    fun `the music of the chosen world plays on every screen`() {
        // Beim allerersten Start ist das die Wiese.
        play(0.1f)
        assertEquals(World.MEADOW, game.sounds.tune)
        openMenu()
        assertEquals(World.MEADOW, game.sounds.tune)
        press(R.string.garage)
        assertEquals(World.MEADOW, game.sounds.tune)
        // Anprobieren wechselt die Musik schon, ohne Kauf ist es danach wieder die alte.
        while (game.targets.none { it.key == World.SNOW }) game.targets.last { it.key.toString().startsWith("tab") }.action!!.invoke()
        game.targets.first { it.key == World.SNOW }.action!!.invoke()
        play(0.1f)
        assertEquals(World.MEADOW, store.world)
        assertEquals(World.SNOW, game.sounds.tune)
        press(R.string.to_menu)
        assertEquals(World.MEADOW, game.sounds.tune)
        press(R.string.garage)
        store.world = World.SNOW
        play(0.1f)
        assertEquals(World.SNOW, game.sounds.tune)
        press(R.string.to_menu)
        assertEquals(World.SNOW, game.sounds.tune)
        press(R.string.drive)
        assertEquals(World.SNOW, game.sounds.tune)
        store.music = false
        play(0.1f)
        assertEquals(null, game.sounds.tune)
        store.music = true
        play(0.1f)
        assertEquals(World.SNOW, game.sounds.tune)
        game.pause()
        play(0.1f)
        assertEquals(null, game.sounds.tune)
        game.resume()
    }

    @Test
    fun `the language switch changes the texts`() {
        openMenu()
        assertNotNull(target("Fahren"))
        press(R.string.language_switch)
        assertNotNull(target("Drive"))
        assertEquals("en", Store(controller.get()).language)
    }

    @Test
    fun `driving in every world collects coins and keeps them`() {
        openMenu()
        for (world in World.entries) {
            store.world = world
            val before = store.coins
            press(R.string.drive)
            game.onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT))
            play(8f)
            assertTrue("$world", store.coins > before)
            press(R.string.to_menu)
        }
    }

    @Test
    fun `holding the right half of the screen drives and letting go stops`() {
        openMenu()
        press(R.string.drive)
        touch(MotionEvent.ACTION_DOWN, WIDTH * 0.83f, HEIGHT * 0.74f)
        play(4f)
        assertTrue(store.coins > 0)
        touch(MotionEvent.ACTION_UP, WIDTH * 0.83f, HEIGHT * 0.74f)
        play(8f)
        val coins = store.coins
        play(2f)
        assertEquals(coins, store.coins)
    }

    @Test
    fun `without endless mode a crash shows the result and allows another round`() {
        openMenu(endless = false)
        press(R.string.jump)
        play(25f)
        assertNotNull(target(game.str(R.string.game_over)))
        assertEquals(World.MEADOW, game.sounds.tune)
        press(R.string.again)
        assertEquals(null, target(game.str(R.string.game_over)))
        assertFalse(game.inMenu)
    }

    @Test
    fun `endless jumping goes on after every mistake`() {
        openMenu()
        press(R.string.jump)
        repeat(20) {
            touch(MotionEvent.ACTION_DOWN, WIDTH * 0.5f, HEIGHT * 0.65f)
            play(1f)
        }
        assertEquals(null, target(game.str(R.string.game_over)))
        press(R.string.to_menu)
    }

    @Test
    fun `every part can be chosen in the garage`() {
        openMenu()
        store.unlockAll()
        press(R.string.garage)
        val tabs = game.list(R.array.garage_tabs)
        val lists = intArrayOf(
            R.array.bodies, R.array.car_colors, R.array.wheels, R.array.stickers, R.array.extras,
            R.array.heads, R.array.hairstyles, R.array.hair, R.array.hats, R.array.worlds,
        )
        for ((i, tab) in tabs.withIndex()) {
            // Reiter außerhalb des Bilds kommen beim Weiterblättern ins Bild.
            game.targets.first { it.label == tab }.action!!.invoke()
            play(0.1f)
            while (target(game.str(R.string.less)) != null) press(R.string.less)
            val missing = game.list(lists[i]).toMutableSet()
            while (true) {
                for (t in game.targets.filter { it.label in missing && it.action != null }) {
                    t.action!!.invoke()
                    missing -= t.label
                    play(0.03f)
                }
                if (target(game.str(R.string.more)) == null) break
                press(R.string.more)
            }
            assertEquals(tab, emptySet<String>(), missing)
        }
        assertEquals(World.entries.last(), store.world)
        assertEquals(Body.entries.last(), store.car.body)
    }

    @Test
    fun `parts are tried on first and bought with the second tap`() {
        openMenu()
        store.coins = CarColor.ORANGE.price
        press(R.string.garage)
        game.targets.first { it.label == game.list(R.array.garage_tabs)[1] }.action!!.invoke()
        val name = game.list(R.array.car_colors)[CarColor.ORANGE.ordinal]
        repeat(8) { if (target(name) == null) press(R.string.more) }
        target(name)!!.action!!.invoke()
        assertEquals(CarColor.RED, store.car.color)
        assertEquals(CarColor.ORANGE.price, store.coins)
        target(name)!!.action!!.invoke()
        assertEquals(CarColor.ORANGE, store.car.color)
        assertEquals(0, store.coins)
    }

    @Test
    fun `the parents' page switches settings and hides the game behind it`() {
        openMenu()
        press(R.string.parents_title)
        val panel = root.getChildAt(1) as ViewGroup
        assertTrue(game.targets.isEmpty())
        val switches = views(panel).filterIsInstance<Switch>()
        assertEquals(4, switches.size)
        switches.forEach { it.toggle() }
        assertFalse(store.sound || store.music || store.bonus || store.endless)
        closeButton().performClick()
        assertEquals(1, root.childCount)
        assertTrue(game.targets.isNotEmpty())
    }

    private fun closeButton() = views(root.getChildAt(1)).filterIsInstance<Button>().first { it.text.toString() == game.str(R.string.close) }

    @Test
    fun `the parents' page starts at the close button and follows the font size`() {
        // Wie mit Tastatur oder Controller bedient.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        start()
        openMenu()
        press(R.string.parents_title)
        val before = closeButton()
        assertTrue(before.hasFocus())
        controller.configurationChange(Configuration(controller.get().resources.configuration).apply { fontScale = 2f })
        assertEquals(2, root.childCount)
        val after = closeButton()
        assertTrue(after.hasFocus())
        assertTrue("${after.textSize} statt ${before.textSize}", after.textSize > before.textSize * 1.3f)
    }

    @Test
    fun `the parents' page tells screen readers its language and every heading`() {
        openMenu()
        press(R.string.language_switch)
        press(R.string.parents_title)
        val panel = root.getChildAt(1)
        assertFalse(panel.isClickable)
        for (text in views(panel).filterIsInstance<TextView>()) {
            val spans = (text.text as Spanned).getSpans(0, text.length(), LocaleSpan::class.java)
            assertEquals("${text.text.take(30)}", listOf("en"), spans.map { it.locale?.language })
            assertTrue("${text.text.take(30)}", text.isScreenReaderFocusable || text.isClickable)
        }
        assertTrue(views(panel).count { it.isAccessibilityHeading } > 4)
    }

    @Test
    fun `touches beside the parents' page do not reach the game`() {
        openMenu()
        val drive = target(game.str(R.string.drive))!!.area
        val scale = HEIGHT / game.vh
        press(R.string.parents_title)
        for (action in intArrayOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) touch(action, drive.centerX() * scale, drive.centerY() * scale)
        assertTrue(game.inMenu)
    }

    @Test
    fun `without a choice the app follows the language of the device`() {
        openMenu()
        val old = Locale.getDefault()
        try {
            controller.configurationChange(Configuration(controller.get().resources.configuration).apply { setLocale(Locale.ENGLISH) })
            Locale.setDefault(Locale.ENGLISH)
            game.deviceChanged()
            assertNotNull(target("Drive"))
        } finally {
            Locale.setDefault(old)
        }
    }

    @Test
    fun `back leads to the menu and from there out of the app`() {
        openMenu()
        press(R.string.garage)
        @Suppress("DEPRECATION") controller.get().onBackPressed()
        assertTrue(game.inMenu)
        assertFalse(controller.get().isFinishing)
        @Suppress("DEPRECATION") controller.get().onBackPressed()
        ShadowLooper.idleMainLooper()
        assertTrue(controller.get().isFinishing)
    }

    @Test
    fun `the keyboard reaches every button`() {
        openMenu()
        // Fahren, Springen, Garage
        repeat(3) { key(KeyEvent.KEYCODE_DPAD_RIGHT) }
        play(0.1f)
        key(KeyEvent.KEYCODE_ENTER)
        assertFalse(game.inMenu)
        assertNotNull(game.targets.firstOrNull { it.label == game.list(R.array.garage_tabs)[0] })
    }

    @Test
    fun `phones play in landscape`() {
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, controller.get().requestedOrientation)
    }

    @Test
    @Config(qualifiers = "de-w800dp-h1280dp-port-xhdpi")
    fun `tablets and open foldables may be turned freely`() {
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, controller.get().requestedOrientation)
    }

    @Test
    fun `folding decides again whether the screen may be turned`() {
        val activity = controller.get()
        for ((width, expected) in listOf(700 to ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, 360 to ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)) {
            controller.configurationChange(Configuration(activity.resources.configuration).apply { smallestScreenWidthDp = width })
            assertEquals("$width dp", expected, activity.requestedOrientation)
        }
    }

    @Test
    fun `every window shape shows all buttons`() {
        fun check(screen: String) {
            for ((width, height) in listOf(400 to 900, 600 to 960, 500 to 500, 640 to 480, 1200 to 350)) {
                resize(width, height)
                play(0.1f)
                val buttons = game.targets.filter { it.action != null }
                assertTrue("$screen bei $width × $height ohne Knöpfe", buttons.isNotEmpty())
                for (button in buttons) {
                    val inside = button.area.left >= 0 && button.area.top >= 0 && button.area.right <= game.vw && button.area.bottom <= game.vh
                    assertTrue("$screen bei $width × $height: ${button.label} ragt hinaus", inside)
                }
            }
        }
        check("Startfrage")
        store.chooseMode(true)
        val screens = listOf(MenuScreen(game, 0), GarageScreen(game), DriveScreen(game), JumpScreen(game))
        for (screen in screens) {
            game.open(screen)
            check(screen.javaClass.simpleName)
        }
    }

    @Test
    fun `resizing the window keeps the ride`() {
        store.chooseMode(true)
        val ride = DriveScreen(game)
        game.open(ride)
        game.onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT))
        play(20f)
        val coins = ride.earned
        assertTrue("nur $coins Münzen", coins > 0)
        resize(500, 500)
        play(0.1f)
        assertTrue("${ride.earned} statt $coins", ride.earned >= coins && !game.inMenu)
    }

    @Test
    fun `screen readers see every button with a label`() {
        openMenu()
        for (screen in intArrayOf(R.string.drive, R.string.jump, R.string.garage)) {
            press(screen)
            val nodes = game.accessibilityNodeProvider
            for (target in game.targets) {
                val node = nodes.createAccessibilityNodeInfo(id(target))!!
                assertTrue(target.label.isNotBlank())
                assertEquals(target.label, node.contentDescription.toString())
                assertEquals(target.action != null, node.isClickable)
            }
            assertTrue(nodes.performAction(id(target(game.str(R.string.to_menu))!!), AccessibilityNodeInfo.ACTION_CLICK, null))
            assertTrue(game.inMenu)
        }
    }

    private fun id(target: Target) = (game.accessibilityNodeProvider as GameNodes).idOf(target)

    private fun key(code: Int, down: Boolean = true, repeat: Int = 0) =
        if (down) game.onKeyDown(code, KeyEvent(0, 0, KeyEvent.ACTION_DOWN, code, repeat)) else game.onKeyUp(code, KeyEvent(KeyEvent.ACTION_UP, code))

    /** Bis eine Bonus-Aufgabe kommt; dabei fährt oder springt das Auto. */
    private fun waitForTask() {
        repeat(600) {
            if (game.targets.any { it.key == "task" }) return
            play(0.1f)
        }
        error("keine Aufgabe")
    }

    @Test
    fun `screen readers keep their button when a bonus task appears`() {
        openMenu()
        press(R.string.drive)
        val nodes = game.accessibilityNodeProvider
        val forward = id(target(game.str(R.string.forward))!!)
        assertTrue(nodes.performAction(forward, AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null))
        key(KeyEvent.KEYCODE_DPAD_RIGHT)
        waitForTask()
        val node = nodes.createAccessibilityNodeInfo(forward)!!
        assertEquals(game.str(R.string.forward), node.contentDescription.toString())
        assertTrue(node.isAccessibilityFocused)
    }

    @Test
    fun `a vanished button gives the focus back`() {
        openMenu()
        press(R.string.garage)
        val nodes = game.accessibilityNodeProvider
        val more = target(game.str(R.string.more))!!
        val id = id(more)
        assertTrue(nodes.performAction(id, AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null))
        while (target(game.str(R.string.more)) != null) press(R.string.more)
        assertTrue(nodes.performAction(id, AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS, null))
        while (target(game.str(R.string.less)) != null) press(R.string.less)
        assertTrue(nodes.performAction(id, AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null))
    }

    @Test
    fun `the home button works with the keyboard while playing`() {
        openMenu()
        for (screen in intArrayOf(R.string.drive, R.string.jump)) {
            press(screen)
            key(KeyEvent.KEYCODE_TAB)
            key(KeyEvent.KEYCODE_ENTER)
            assertTrue(game.inMenu)
        }
    }

    @Test
    fun `a wrong arrow key does not end the ride`() {
        openMenu()
        val arrows = intArrayOf(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN)
        for (screen in intArrayOf(R.string.drive, R.string.jump)) for (arrow in arrows) for (go in GameView.PRESS_KEYS) {
            press(screen)
            for (code in intArrayOf(arrow, go)) {
                key(code)
                key(code, down = false)
            }
            assertFalse("$arrow, dann $go", game.inMenu)
            press(R.string.to_menu)
        }
    }

    @Test
    fun `button numbers are never used again on another screen`() {
        openMenu()
        val nodes = game.accessibilityNodeProvider
        val seen = HashSet<Int>()
        for (screen in intArrayOf(R.string.drive, R.string.jump, R.string.garage)) {
            val old = id(target(game.str(screen))!!)
            assertTrue(nodes.performAction(old, AccessibilityNodeInfo.ACTION_CLICK, null))
            assertEquals(null, nodes.createAccessibilityNodeInfo(old))
            for (target in game.targets) assertTrue(target.label, seen.add(id(target)))
            press(R.string.to_menu)
        }
    }

    /** Mehrere Finger gleichzeitig; [finger] ist der, um den es geht. */
    private fun touch(action: Int, finger: Int, vararg at: PointF, flags: Int = 0) {
        val ids = Array(at.size) { MotionEvent.PointerProperties().apply { id = it } }
        val coords = Array(at.size) {
            MotionEvent.PointerCoords().apply {
                x = at[it].x
                y = at[it].y
            }
        }
        val time = SystemClock.uptimeMillis()
        val e = MotionEvent.obtain(time, time, action or (finger shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), at.size, ids, coords, 0, 0, 1f, 1f, 0, 0, 0, flags)
        game.onTouchEvent(e)
        e.recycle()
    }

    private fun middle(key: Any): PointF {
        val area = game.targets.first { it.key == key }.area
        val scale = HEIGHT / game.vh
        return PointF(area.centerX() * scale, area.centerY() * scale)
    }

    @Test
    fun `a resting thumb does not block the garage`() {
        openMenu()
        store.unlockAll()
        press(R.string.garage)
        val thumb = middle(Body.PICKUP)
        val part = middle(Body.RIDE_ON)
        touch(MotionEvent.ACTION_DOWN, 0, thumb)
        touch(MotionEvent.ACTION_POINTER_DOWN, 1, thumb, part)
        touch(MotionEvent.ACTION_POINTER_UP, 1, thumb, part)
        assertEquals(Body.RIDE_ON, store.car.body)
        touch(MotionEvent.ACTION_UP, 0, thumb)
        assertEquals(Body.RIDE_ON, store.car.body)
    }

    @Test
    fun `a rejected palm neither chooses a part nor a tab`() {
        openMenu()
        store.unlockAll()
        press(R.string.garage)
        val body = store.car.body
        for (key in listOf(Body.RIDE_ON, "tab1")) {
            val palm = middle(key)
            touch(MotionEvent.ACTION_DOWN, 0, palm)
            touch(MotionEvent.ACTION_UP, 0, palm, flags = MotionEvent.FLAG_CANCELED)
            assertEquals(body, store.car.body)
            assertTrue(game.targets.first { it.key == "tab0" }.selected)
        }
    }

    @Test
    fun `changing the tab under a resting finger is harmless`() {
        openMenu()
        store.unlockAll()
        press(R.string.garage)
        val scale = HEIGHT / game.vh
        // Der neunte Platz schaut unter dem sechsten hervor; die Landschaften haben nur sieben.
        val area = game.targets.first { it.key == Body.entries[5] }.area
        val finger = PointF(area.centerX() * scale, (area.bottom + 24f) * scale)
        val car = store.car
        touch(MotionEvent.ACTION_DOWN, 0, finger)
        while (game.targets.none { it.key == "tab9" && it.selected }) game.targets.last { it.key.toString().startsWith("tab") }.action!!.invoke()
        assertTrue(game.targets.any { it.key in World.entries })
        touch(MotionEvent.ACTION_UP, 0, finger)
        assertEquals(car, store.car)
        assertEquals(World.MEADOW, store.world)
    }

    @Test
    fun `system bars that stay visible cover nothing`() {
        store.chooseMode(true)
        val bars = WindowInsets.Builder().setInsets(WindowInsets.Type.statusBars(), Insets.of(0, 40, 0, 0))
            .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 30, 48)).build()
        for ((width, height) in listOf(400 to 900, 600 to 960, 500 to 500, 1200 to 350)) for (screen in listOf(MenuScreen(game), GarageScreen(game), ModeScreen(game))) {
            resize(width, height)
            game.dispatchApplyWindowInsets(bars)
            game.open(screen)
            val scale = width / game.vw
            for (button in game.targets.filter { it.action != null }) {
                val area = button.area
                val free = area.top * scale >= 39f && area.bottom * scale <= height - 47f && area.right * scale <= width - 29f
                assertTrue("${screen.javaClass.simpleName} bei $width × $height: ${button.label}", free)
            }
        }
    }

    @Test
    fun `the task card never covers the counters`() {
        store.chooseMode(true)
        for ((width, height) in listOf(400 to 900, 500 to 500, WIDTH to HEIGHT)) for (coins in intArrayOf(0, 45, 100, 888)) {
            resize(width, height)
            val bonus = BonusTask(floating = false)
            val view = BonusView(game, bonus, { coins }) { 0f }
            var x = 0f
            var cheered = false
            repeat(3000) {
                x += 12f
                view.update(1 / 60f, x, 0f, true)
                if (bonus.task == null) return@repeat
                if (bonus.cheering >= 0f) cheered = true
                // 3 Einheiten Umriss auf jeder Seite, rechts beginnt der Kanister bei 320.
                val counter = game.left + 116f + Controls.coinCounterWidth(coins)
                assertTrue("$width × $height, $coins Münzen: ${view.cardEdges}", view.cardEdges.start - 3f > counter && view.cardEdges.endInclusive + 3f < game.right - 320f)
            }
            assertTrue(cheered)
        }
    }

    @Test
    fun `pressing more twice with the keyboard only scrolls`() {
        openMenu()
        press(R.string.garage)
        val car = store.car
        val buttons = game.targets.filter { it.action != null }
        repeat(buttons.indexOfFirst { it.label == game.str(R.string.more) } + 1) { key(KeyEvent.KEYCODE_TAB) }
        repeat(2) {
            key(KeyEvent.KEYCODE_ENTER)
            play(0.1f)
        }
        assertEquals(car, store.car)
        // Weiter als eine Seite, und nichts wird anprobiert.
        assertEquals(null, target(game.list(R.array.bodies)[Body.MOTORCYCLE.ordinal]))
        assertTrue(game.targets.none { "150" in it.label })
    }

    @Test
    fun `releasing one of two forward keys keeps driving`() {
        val pressed = ArrayList<Int>()
        val pedals = Pedals(game) { pressed += it }
        pedals.key(KeyEvent.KEYCODE_DPAD_RIGHT, true)
        pedals.key(KeyEvent.KEYCODE_SPACE, true)
        pedals.key(KeyEvent.KEYCODE_SPACE, false)
        assertEquals(1, pressed.last())
        pedals.key(KeyEvent.KEYCODE_DPAD_RIGHT, false)
        assertEquals(0, pressed.last())
    }

    @Test
    fun `the garage opens where the chosen vehicle is`() {
        store.unlockAll()
        store.car = store.car.with(Body.TRACTOR)
        openMenu()
        press(R.string.garage)
        assertTrue(target(game.list(R.array.bodies)[Body.TRACTOR.ordinal])!!.selected)
    }

    @Test
    fun `a list stops where a resting finger lets go`() {
        openMenu()
        press(R.string.garage)
        fun top() = game.targets.first { it.key == Body.RIDE_ON }.area.bottom
        val start = game.targets.first { it.key == Body.RIDE_ON }.area
        val scale = HEIGHT / game.vh
        val x = start.centerX() * scale
        var y = start.centerY() * scale
        touch(MotionEvent.ACTION_DOWN, x, y)
        repeat(4) {
            play(0.03f)
            y -= 8f
            touch(MotionEvent.ACTION_MOVE, x, y)
        }
        play(0.5f)
        val before = top()
        touch(MotionEvent.ACTION_UP, x, y)
        play(0.5f)
        assertEquals(before, top(), 0.5f)
    }

    @Test
    fun `the screen stays on while playing but not forever`() {
        openMenu()
        assertFalse(game.keepScreenOn)
        press(R.string.drive)
        assertTrue(game.keepScreenOn)
        touch(MotionEvent.ACTION_DOWN, WIDTH * 0.83f, HEIGHT * 0.74f)
        SystemClock.setCurrentTimeMillis(SystemClock.uptimeMillis() + 600_000)
        play(0.1f)
        assertTrue(game.keepScreenOn)
        touch(MotionEvent.ACTION_UP, WIDTH * 0.83f, HEIGHT * 0.74f)
        SystemClock.setCurrentTimeMillis(SystemClock.uptimeMillis() + 600_000)
        play(0.1f)
        assertFalse(game.keepScreenOn)
    }

    private fun views(v: View): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else emptyList()

    private companion object {
        const val WIDTH = 800
        const val HEIGHT = 360
    }
}
