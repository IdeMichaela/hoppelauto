package com.github.idemichaela.hoppelauto.ui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.accessibility.AccessibilityNodeProvider
import com.github.idemichaela.hoppelauto.R
import com.github.idemichaela.hoppelauto.data.Store
import com.github.idemichaela.hoppelauto.model.World
import com.github.idemichaela.hoppelauto.render.Controls
import com.github.idemichaela.hoppelauto.render.GOLD
import com.github.idemichaela.hoppelauto.render.INK
import com.github.idemichaela.hoppelauto.render.Pen
import com.github.idemichaela.hoppelauto.render.Scenery
import com.github.idemichaela.hoppelauto.sound.SoundPlayer
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** Ein Bildschirm. Alle Koordinaten sind virtuell, siehe [GameView]. */
abstract class Screen(protected val game: GameView) {
    protected val store get() = game.store
    protected var time = 0f

    /** Münzen dieser Runde, die im Menü noch zum Guthaben gezählt werden. */
    open val earned get() = 0

    /** Eine Runde läuft: Der Bildschirm soll nicht ausgehen. */
    open val playing get() = false

    /** Landschaft, deren Musik gerade laufen soll. */
    open val music: World get() = store.world

    /** Rechnet [dt] Sekunden weiter, höchstens 0,05. */
    open fun update(dt: Float) {
        time += dt
    }

    /** Zeichnet ein Bild. */
    abstract fun draw(c: Canvas)

    /** Knöpfe und Anzeigen für Vorlesehilfe, Schaltersteuerung und Tastatur. */
    open val targets: List<Target> get() = emptyList()

    /** Taste gedrückt oder losgelassen; wahr = der Bildschirm hat sie selbst verwendet. */
    open fun key(code: Int, down: Boolean) = false

    /** Finger [id] aufgesetzt, bewegt, losgelassen. */
    open fun down(id: Int, x: Float, y: Float) {}
    open fun move(id: Int, x: Float, y: Float) {}
    open fun up(id: Int, x: Float, y: Float) {}

    /** Finger loslassen: Der Bildschirm wird verlassen oder die App pausiert. */
    open fun cancel() = game.sounds.engineOff()

    // Runder Knopf oben links: Haus in den Spielen, Pfeil in der Werkstatt.
    private val homeX get() = game.left + 58f
    private val homeY get() = game.top + 56f

    protected fun drawHome(c: Canvas, arrow: Boolean = false) {
        c.save()
        c.translate(homeX, homeY)
        Pen.sprite(c, if (arrow) "back" else "home", -42f, -42f, 42f, 42f) {
            Pen.circle(it, 0f, 0f, 38f, 0xFFFF8A3D.toInt(), 6f)
            if (arrow) Controls.backIcon(it, 0f, 0f) else Controls.homeIcon(it, 0f, 0f, 0.85f)
        }
        c.restore()
    }

    protected val homeTarget
        get() = Target(RectF(homeX - 46f, homeY - 46f, homeX + 46f, homeY + 46f), game.str(R.string.to_menu)) { game.openMenu() }

    protected fun hitsHome(x: Float, y: Float) = x < homeX + 56f && y < homeY + 56f
}

/** Spielfläche: mindestens 720 hoch und 1000 breit in virtuellen Einheiten, skaliert auf jedes Display. */
class GameView(context: Context) : View(context) {
    val store = Store(context)
    val sounds = SoundPlayer(context, { store.sound }, { store.music })

    /** Der Info-Knopf wurde gedrückt. */
    var onParents: () -> Unit = {}

    /** Ein anderer Bildschirm ist zu sehen. */
    var onScreenChanged: () -> Unit = {}

    var vw = 1280f
        private set
    var vh = 720f
        private set

    /** Ränder, die Kameraausschnitte und sichtbare Systemleisten freihalten. */
    var left = 0f
        private set
    var right = 1280f
        private set
    var top = 0f
        private set
    var bottom = 720f
        private set

    private var scale = 1f
    private var screen: Screen? = null
    private var lastFrame = 0L
    private var running = false
    private var fade = 0f
    private lateinit var texts: Context
    private val nodes = GameNodes(this)

    /** Mit Pfeiltasten oder Tab angesteuerter Knopf, siehe [Target.key]. */
    private var cursor: Any? = null

    /** Sein Platz in der Liste, falls er inzwischen verschwunden ist. */
    private var cursorAt = 0

    private var touching = false
    private var lastInput = 0L

    /** In den Android-Einstellungen sind Animationen abgeschaltet: Das Menü hält still. */
    val calm get() = !ValueAnimator.areAnimatorsEnabled()

    val targets get() = if (covered) emptyList() else screen?.targets.orEmpty()

    init {
        defaultFocusHighlightEnabled = false
        applyLanguage()
    }

    /** „Zurück“ beendet hier die App. */
    val inMenu get() = screen is MenuScreen || screen is ModeScreen

    /** Text in der Sprache der App, die eine andere sein kann als die des Geräts. */
    fun str(id: Int, vararg values: Any): String = texts.getString(id, *values)

    /** Text mit einer Anzahl, in Einzahl oder Mehrzahl. */
    fun count(id: Int, n: Int): String = texts.resources.getQuantityString(id, n, n)

    fun list(id: Int): Array<String> = texts.resources.getStringArray(id)

    /** Solange die Elternseite offen ist, sind die Knöpfe dahinter weder für Vorlesehilfen noch per Tastatur erreichbar. */
    var covered = true
        set(value) {
            field = value
            isFocusable = !value
            isFocusableInTouchMode = !value
            if (!value) requestFocus()
            importantForAccessibility = if (value) IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else IMPORTANT_FOR_ACCESSIBILITY_YES
            nodes.changed(newScreen = true)
        }

    /** Knöpfe oder Beschriftungen haben sich geändert. */
    fun targetsChanged() = nodes.changed()

    /** Virtuelles Rechteck in Pixeln dieser Fläche. */
    fun pixels(r: RectF) = Rect((r.left * scale).toInt(), (r.top * scale).toInt(), (r.right * scale).toInt(), (r.bottom * scale).toInt())

    /** Wechselt zwischen Deutsch und Englisch. */
    fun toggleLanguage() {
        store.language = if (store.language == "de") "en" else "de"
        applyLanguage()
        targetsChanged()
    }

    /** Beide Sprachen sind immer dabei, siehe enableSplit in build.gradle.kts. */
    private fun applyLanguage() {
        val config = Configuration(resources.configuration)
        config.setLocale(Locale.forLanguageTag(store.language))
        texts = context.createConfigurationContext(config)
    }

    /** Die Einstellungen des Geräts haben sich geändert, vielleicht auch die Sprache. */
    fun deviceChanged() {
        applyLanguage()
        targetsChanged()
    }

    /** Wechselt den Bildschirm. */
    fun open(next: Screen) {
        val previous = screen
        previous?.cancel()
        screen = next
        // Nur zwischen zwei Bildschirmen überblenden, beim Start nicht weiß aufblitzen.
        if (previous != null && !calm) fade = 1f
        cursor = null
        lastInput = SystemClock.uptimeMillis()
        nodes.changed(newScreen = true)
        onScreenChanged()
        invalidate()
    }

    /** Beim allerersten Start kommt vor dem Menü die Frage „Ohne oder mit Ende?“. */
    fun openFirst() = if (store.modeChosen) openMenu() else open(ModeScreen(this))

    /** Zurück ins Menü. Münzen der Runde zählen dort zum Guthaben. */
    fun openMenu() = open(MenuScreen(this, screen?.earned ?: 0))

    /** App ist wieder im Vordergrund: Spielzeit läuft weiter, ohne die Pause nachzuholen. */
    fun resume() {
        running = true
        lastFrame = 0L
        invalidate()
    }

    /** App ist im Hintergrund: Spiel und Töne anhalten. */
    fun pause() {
        running = false
        screen?.cancel()
        sounds.musicOff()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        layoutVirtual()
        if (Build.VERSION.SDK_INT >= 29) {
            // Kinder halten den Finger gern am Rand: dort keine Zurück-Geste auslösen.
            val zone = (200 * resources.displayMetrics.density).toInt()
            systemGestureExclusionRects = listOf(Rect(0, h - zone, w, h))
        }
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        layoutVirtual(insets)
        return super.onApplyWindowInsets(insets)
    }

    private fun layoutVirtual(insets: WindowInsets? = rootWindowInsets) {
        if (width == 0 || height == 0) return
        // Im geteilten Bildschirm und in Fenstern lassen sich die Leisten nicht ausblenden. Sonst sind sie weg und die Werte 0.
        val bars = Rect()
        if (Build.VERSION.SDK_INT >= 30) insets?.getInsets(WindowInsets.Type.systemBars())?.let { bars.set(it.left, it.top, it.right, it.bottom) }
        scale = min((height - bars.top - bars.bottom).coerceAtLeast(1) / 720f, (width - bars.left - bars.right).coerceAtLeast(1) / 1000f)
        Pen.resolution = scale
        vw = width / scale
        vh = height / scale
        bottom = vh - bars.bottom / scale
        if (Build.VERSION.SDK_INT >= 28) insets?.displayCutout?.let { cutout ->
            bars.left = max(bars.left, cutout.safeInsetLeft)
            bars.right = max(bars.right, cutout.safeInsetRight)
            bars.top = max(bars.top, cutout.safeInsetTop)
        }
        left = bars.left / scale
        right = vw - bars.right / scale
        top = bars.top / scale
    }

    /** Spielschleife: rechnet die Zeit seit dem letzten Bild weiter, zeichnet und bestellt das nächste. */
    override fun onDraw(canvas: Canvas) {
        val current = screen ?: return
        val now = SystemClock.elapsedRealtimeNanos()
        val dt = if (lastFrame == 0L) 0f else min((now - lastFrame) / 1e9f, 0.05f)
        lastFrame = now
        if (running) {
            current.update(dt)
            // Hier statt beim Wechsel des Bildschirms: Zwischen Menü, Garage und Fahrt läuft dieselbe Musik ohne Lücke weiter.
            sounds.music(current.music)
        }
        // Auch mit ruhig liegendem Finger anlassen, aber nicht ewig, wenn niemand mehr spielt.
        val awake = current.playing && (touching || SystemClock.uptimeMillis() - lastInput < AWAKE_MILLIS)
        if (keepScreenOn != awake) keepScreenOn = awake
        canvas.save()
        canvas.scale(scale, scale)
        Scenery.world = store.world
        // update() kann den Bildschirm nicht wechseln, Berührungen kommen zwischen den Bildern.
        current.draw(canvas)
        if (cursor != null) buttons().firstOrNull { it.key == cursor }?.area?.let {
            canvas.drawRoundRect(it.grown(8f), 30f, 30f, Pen.line(INK, 16f))
            canvas.drawRoundRect(it.grown(8f), 30f, 30f, Pen.line(GOLD, 9f))
        }
        if (fade > 0f) {
            canvas.drawColor(((fade * 255).toInt() shl 24) or 0xFFFFFF)
            fade = max(0f, fade - dt * 4f)
        }
        canvas.restore()
        if (running) postInvalidateOnAnimation()
    }

    @SuppressLint("ClickableViewAccessibility") // Reine Spielfläche ohne Einzel-Klick
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (covered) return true
        cursor = null
        touching = e.actionMasked != MotionEvent.ACTION_UP && e.actionMasked != MotionEvent.ACTION_CANCEL
        lastInput = SystemClock.uptimeMillis()
        val i = e.actionIndex
        // Hat Android einen aufliegenden Handballen erkannt, zählt er wie ein Finger, der weggezogen wurde.
        val palm = Build.VERSION.SDK_INT >= 33 && e.flags and MotionEvent.FLAG_CANCELED != 0
        val x = if (palm) OUTSIDE else e.getX(i) / scale
        val y = if (palm) OUTSIDE else e.getY(i) / scale
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> screen?.down(e.getPointerId(i), x, y)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> screen?.up(e.getPointerId(i), x, y)
            MotionEvent.ACTION_MOVE -> for (k in 0 until e.pointerCount) {
                screen?.move(e.getPointerId(k), e.getX(k) / scale, e.getY(k) / scale)
            }
            MotionEvent.ACTION_CANCEL -> screen?.cancel()
        }
        return true
    }

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = nodes

    override fun dispatchHoverEvent(e: MotionEvent) =
        nodes.hover(e, e.x / scale, e.y / scale) || super.dispatchHoverEvent(e)

    private fun buttons() = targets.filter { it.action != null }

    /** Tastatur, Spielcontroller oder Taster: In den Spielen fahren und springen, sonst Knöpfe ansteuern. */
    override fun onKeyDown(code: Int, e: KeyEvent): Boolean {
        val current = screen ?: return false
        lastInput = SystemClock.uptimeMillis()
        if (e.repeatCount > 0 && code in PLAY_KEYS) return true
        val buttons = buttons()
        val at = buttons.indexOfFirst { it.key == cursor }
        if (code in PRESS_KEYS && at >= 0) {
            buttons[at].action?.invoke()
            return true
        }
        if (current.key(code, true)) {
            cursor = null
            return true
        }
        // Beim Spielen wählt nur Tab Knöpfe aus. Sonst träfe der nächste Sprung nach einem falschen Pfeil das Haus.
        if (current.playing && code in ARROWS) return true
        val step = when (code) {
            KeyEvent.KEYCODE_TAB -> if (e.isShiftPressed) -1 else 1
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN -> 1
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_UP -> -1
            in PRESS_KEYS -> 0
            else -> return super.onKeyDown(code, e)
        }
        if (buttons.isEmpty()) return true
        cursorAt = when {
            cursor == null -> 0
            at >= 0 -> Math.floorMod(at + step, buttons.size)
            // Der Knopf ist weg: bei seinem Nachbarn weitermachen.
            else -> Math.floorMod(if (step < 0) cursorAt - 1 else cursorAt, buttons.size)
        }
        cursor = buttons[cursorAt].key
        return true
    }

    override fun onKeyUp(code: Int, e: KeyEvent) = screen?.key(code, false) == true || super.onKeyUp(code, e)

    companion object {
        /** Tasten zum Auslösen, auch von einfachen Tastern. */
        val PRESS_KEYS = setOf(KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_BUTTON_A)
        private val PLAY_KEYS = PRESS_KEYS + KeyEvent.KEYCODE_DPAD_LEFT + KeyEvent.KEYCODE_DPAD_RIGHT + KeyEvent.KEYCODE_DPAD_UP
        private val ARROWS = setOf(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN)

        /** Weit weg von allen Knöpfen. */
        private const val OUTSIDE = -10_000f
        private const val AWAKE_MILLIS = 120_000L
    }
}

/** Rechteck, das auf jeder Seite um [by] größer ist. */
fun RectF.grown(by: Float) = RectF(left - by, top - by, right + by, bottom + by)
