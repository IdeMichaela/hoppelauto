package com.github.idemichaela.hoppelauto.ui

import android.graphics.Canvas
import android.graphics.RectF
import com.github.idemichaela.hoppelauto.R
import com.github.idemichaela.hoppelauto.model.BonusTask
import com.github.idemichaela.hoppelauto.render.Controls
import com.github.idemichaela.hoppelauto.render.GOLD
import com.github.idemichaela.hoppelauto.render.INK
import com.github.idemichaela.hoppelauto.render.Pen
import com.github.idemichaela.hoppelauto.render.Props
import com.github.idemichaela.hoppelauto.sound.Sound
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** Zeigt die Bonus-Aufgabe: Sachen auf der Strecke, Zählkarte oben, Pling und Wackeln. */
class BonusView(
    private val game: GameView,
    private val bonus: BonusTask,
    /** Münzen dieser Runde: Neben ihrem Zähler steht die Karte. */
    private val coins: () -> Int,
    /** Höhe des Bodens an einer Stelle, nach unten positiv. */
    private val ground: (Float) -> Float,
) {
    /** Zeit seit dem letzten falschen Teil, das im Bogen davonhüpft. */
    private var wrongAge = 9f
    private var wrong: BonusTask.Item? = null
    private var wrongY = 0f

    /** Die neue Zahl steigt am Fundort auf. */
    private var countAge = 9f
    private var countX = 0f

    /** Wackeln des Autos nach einem falschen Teil, in Grad. */
    val shake get() = 8f * sin(wrongAge * 30f) * exp(-wrongAge * 4.5f)

    /** Position, Höhe der Räder und ob das Auto gerade normal fährt, siehe [BonusTask.update]. */
    fun update(dt: Float, x: Float, foot: Float, active: Boolean): BonusTask.Events {
        wrongAge += dt
        countAge += dt
        val before = bonus.task
        val events = bonus.update(dt, x, foot, active, ground)
        events.right?.let {
            // Beim letzten Teil klingt gleich die Fanfare.
            if (!events.solved) game.sounds.play(Sound.RIGHT)
            countAge = 0f
            countX = it.x
        }
        events.wrong?.let {
            game.sounds.play(Sound.WRONG)
            wrongAge = 0f
            wrong = it
            wrongY = y(it)
        }
        if (events.solved) game.sounds.play(Sound.BUY)
        if (before !== bonus.task || events.right != null) game.targetsChanged()
        return events
    }

    /** Höhe einer Sache in Weltkoordinaten. */
    fun y(item: BonusTask.Item) = ground(item.x) - bonus.heightOf(item)

    /** Sachen auf der Strecke, in Weltkoordinaten. */
    fun drawWorld(c: Canvas, time: Float) {
        for (item in bonus.items) Props.collectible(c, item.kind, item.color.argb, item.x, y(item) + 6f * sin(time * 3f + item.x), 40f)
        wrong?.let {
            val t = wrongAge
            if (t < 1.1f) {
                c.save()
                c.translate(it.x + 330f * t, wrongY - 420f * t + 560f * t * t)
                c.rotate(300f * t)
                Props.collectible(c, it.kind, it.color.argb, 0f, 0f, 40f * (1f - t / 1.1f))
                c.restore()
            }
        }
        if (countAge < 1.1f) {
            val number = bonus.collected.toString()
            Pen.text(c, number, countX, ground(countX) - 230f - 60f * countAge, 110f * min(countAge / 0.15f, 1f), GOLD)
        }
    }

    /** Platz für die Karte zwischen Münzzähler und Tank. */
    private val slot: RectF
        get() {
            val left = game.left + maxOf(262f, 116f + Controls.coinCounterWidth(coins()) + 16f)
            return RectF(left, game.top + 12f, game.right - 336f, game.top + 118f)
        }

    /** Halbe Breite der Karte in voller Größe. */
    private val half get() = min(250f, slot.width() / 2)

    /** 0..1: Die Karte wandert von der Mitte an ihren Platz oben. */
    private val move get() = ((bonus.age - 1.6f) / 0.5f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

    /** Vergrößerung der Karte. Am Anfang ist sie größer, aber nur, wenn sie dabei nichts verdeckt. */
    private val zoom: Float
        get() {
            val large = (slot.width() / 2 / half - 1f).coerceIn(0f, 0.25f)
            val leave = if (bonus.cheering < 0f) 1f else ((BonusTask.CHEER - bonus.cheering) / 0.25f).coerceIn(0f, 1f)
            val cheer = if (bonus.cheering >= 0f) 1f + 0.05f * sin(bonus.cheering * 14f) else 1f
            return (1f + large * (1f - move)) * min(bonus.age / 0.2f, 1f) * leave * cheer
        }

    /** Linker und rechter Rand der Karte, so wie sie gerade zu sehen ist. */
    val cardEdges get() = slot.centerX().let { it - half * zoom..it + half * zoom }

    /** Die Aufgabe erscheint groß und wandert dann nach oben zwischen Münzen und Tank. Gesammeltes bekommt einen Haken. */
    fun drawCard(c: Canvas) {
        val task = bonus.task ?: return
        val move = move
        val half = half
        val s = zoom
        val x = slot.centerX()
        val y = game.top + 74f + 26f * (1f - move)
        c.save()
        c.translate(x, y)
        c.scale(s, s)
        Pen.box(c, -half, -62f, half, 62f, 28f, 0xFFFFF6DF.toInt(), 6f)
        if (bonus.cheering >= 0f) Pen.text(c, game.str(R.string.task_done), 0f, -34f, 42f, GOLD, maxWidth = 2 * half - 36f)
        else Pen.text(c, describe(task), 0f, -34f, 32f, maxWidth = 2 * half - 36f)
        val step = min(72f, (2 * half - 30f) / task.count)
        for (i in 0 until task.count) {
            val at = (i - (task.count - 1) / 2f) * step
            val have = i < bonus.collected
            c.drawCircle(at, 22f, 31f, Pen.fill(0x18000000))
            Props.collectible(c, task.kind, task.color.argb, at, 22f, if (have) 30f else 30f - 9f * move)
            if (have) for ((color, width) in listOf(INK to 12f, 0xFF7BE04A.toInt() to 6f)) {
                c.drawLine(at + 5f, 36f, at + 12f, 44f, Pen.line(color, width))
                c.drawLine(at + 12f, 44f, at + 27f, 24f, Pen.line(color, width))
            }
        }
        c.restore()
    }

    /** Laufende Aufgabe zum Vorlesen. */
    val target: Target?
        get() = bonus.task?.let {
            Target(slot, describe(it) + ": " + bonus.collected + "/" + it.count, key = "task")
        }

    private fun describe(task: BonusTask.Task): String {
        val color = when (task.color) {
            BonusTask.Color.RED -> R.string.color_red
            BonusTask.Color.BLUE -> R.string.color_blue
            BonusTask.Color.YELLOW -> R.string.color_yellow
            BonusTask.Color.GREEN -> R.string.color_green
            BonusTask.Color.PURPLE -> R.string.color_purple
        }
        val kind = when (task.kind) {
            BonusTask.Kind.STAR -> R.string.kind_stars
            BonusTask.Kind.BALLOON -> R.string.kind_balloons
            BonusTask.Kind.HEART -> R.string.kind_hearts
            BonusTask.Kind.BALL -> R.string.kind_balls
            BonusTask.Kind.FLOWER -> R.string.kind_flowers
        }
        return game.str(R.string.task_text, task.count, game.str(color), game.str(kind))
    }
}
