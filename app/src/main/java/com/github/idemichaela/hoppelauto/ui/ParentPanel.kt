package com.github.idemichaela.hoppelauto.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Html
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.LocaleSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import com.github.idemichaela.hoppelauto.R
import com.github.idemichaela.hoppelauto.render.INK
import java.util.Locale

/** Seite für die Eltern: Schalter und rechtliche Hinweise, als normale Views (mit Scrollen und Vorlesehilfe). */
class ParentPanel(private val context: Context, private val game: GameView, close: () -> Unit) {
    /** Die ganze Seite, zum Einhängen über dem Spiel. */
    val view = FrameLayout(context)
    private val dp = context.resources.displayMetrics.density
    private val locale = Locale.forLanguageTag(game.store.language)
    private val fontScale = context.resources.configuration.fontScale
    private val closeButton: Button

    /** Falsch, wenn sich Schriftgröße, Anzeigegröße oder Sprache geändert haben: Dann muss die Seite neu aufgebaut werden. */
    val upToDate
        get() = dp == context.resources.displayMetrics.density && fontScale == context.resources.configuration.fontScale &&
            locale.language == game.store.language

    init {
        view.setBackgroundColor(0x99000000.toInt())
        if (Build.VERSION.SDK_INT >= 28) view.accessibilityPaneTitle = spoken(R.string.parents_title)
        // Leisten, die sich in Fenstern nicht ausblenden lassen, sollen nichts verdecken.
        if (Build.VERSION.SDK_INT >= 30) view.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        closeButton = Button(context).apply {
            text = spoken(R.string.close)
            textSize = 17f
            textLocale = locale
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            minHeight = px(48)
            setPadding(px(20), 0, px(20), 0)
            background = rounded(0xFF1F6FC4.toInt(), 24)
            stateListAnimator = null
            setOnClickListener { close() }
        }
        val header = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(heading(R.string.parents_title, 24f), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(closeButton)
        }

        val store = game.store
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            section(
                R.string.settings,
                option(R.string.sound, null, store.sound) { store.sound = it },
                option(R.string.music, R.string.music_hint, store.music) { store.music = it },
                option(R.string.bonus, R.string.bonus_hint, store.bonus) { store.bonus = it },
                option(R.string.endless, R.string.endless_hint, store.endless) { store.endless = it },
            )
            if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) section(
                R.string.testing,
                risky(R.string.unlock_all, R.string.unlock_all_warning) { store.unlockAll() },
                risky(R.string.reset, R.string.reset_warning) {
                    store.reset()
                    (context as Activity).recreate()
                },
            )
            section(R.string.imprint, html(R.string.imprint_html))
            section(R.string.privacy, html(R.string.privacy_html))
            section(R.string.accessibility, html(R.string.accessibility_html))
            section(
                R.string.licenses,
                html(R.string.licenses_html, version),
                label(context.assets.open("LICENSE-APACHE").bufferedReader().use { it.readText() }, 12f, Locale.ENGLISH).apply {
                    setPadding(0, px(16), 0, 0)
                },
            )
        }
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(24), px(16), px(24), px(8))
            background = rounded(0xFFFFF3D9.toInt(), 24).apply { setStroke(px(3), INK) }
            addView(header)
            addView(
                ScrollView(context).apply { addView(content) },
                LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = px(12) },
            )
        }
        view.addView(card, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT).apply { setMargins(px(48), px(20), px(48), px(20)) })
    }

    /** Nach dem Einhängen aufrufen, vorher nimmt der Knopf keinen Fokus an. */
    fun shown() {
        view.requestApplyInsets()
        closeButton.requestFocus()
    }

    /** Die Sprache der App kann eine andere sein als die des Geräts, das muss auch die Vorlesehilfe wissen. */
    private fun spoken(s: CharSequence, language: Locale = locale) =
        SpannableStringBuilder(s).apply { setSpan(LocaleSpan(language), 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE) }

    private fun spoken(text: Int) = spoken(game.str(text))

    /** Ein Abschnitt als eigenes weißes Feld mit Überschrift und deutlichem Abstand zum nächsten. */
    private fun LinearLayout.section(title: Int, vararg parts: View) {
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(20), px(16), px(20), px(20))
            background = rounded(Color.WHITE, 16).apply { setStroke(px(1), 0xFFD9CBA8.toInt()) }
            addView(heading(title, 20f).apply { setPadding(0, 0, 0, px(8)) })
            for (part in parts) addView(part, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        addView(box, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = px(28) })
    }

    private fun px(v: Int) = (v * dp).toInt()

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        cornerRadius = radius * dp
        setColor(color)
    }

    private fun label(s: CharSequence, size: Float, language: Locale = locale) = TextView(context).apply {
        text = spoken(s, language)
        textSize = size
        textLocale = language
        setTextColor(INK)
        // Jeder Text einzeln, sonst liest TalkBack ganze Abschnitte am Stück und findet die Überschriften nicht.
        if (Build.VERSION.SDK_INT >= 28) isScreenReaderFocusable = true
    }

    private fun heading(text: Int, size: Float) = label(game.str(text), size).apply {
        typeface = Typeface.DEFAULT_BOLD
        if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
    }

    private fun html(text: Int, version: String = "") =
        label(Html.fromHtml(game.str(text).replace("{version}", version), Html.FROM_HTML_MODE_LEGACY).trim(), 16f).apply {
            setTextIsSelectable(true)
            // Sonst springt die Seite beim Antippen zum Anfang des Textes.
            revealOnFocusHint = false
        }

    /** Knopf, der erst nach einer Warnung etwas tut. */
    private fun risky(title: Int, warning: Int, action: () -> Unit) = Button(context).apply {
        text = spoken(title)
        textSize = 17f
        textLocale = locale
        isAllCaps = false
        minHeight = px(48)
        setOnClickListener {
            AlertDialog.Builder(context)
                .setTitle(spoken(title))
                .setMessage(spoken(warning))
                .setNegativeButton(spoken(R.string.cancel), null)
                .setPositiveButton(spoken(title)) { _, _ -> action() }
                .show()
        }
    }

    /** Schalter samt Erklärung in einem Element: Tippen geht überall, vorgelesen wird alles zusammen. */
    private fun option(title: Int, hint: Int?, value: Boolean, change: (Boolean) -> Unit) = Switch(context).apply {
        text = spoken(SpannableStringBuilder(game.str(title)).apply {
            setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (hint != null) append("\n" + game.str(hint), RelativeSizeSpan(0.8f), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        })
        textSize = 18f
        textLocale = locale
        setTextColor(INK)
        minHeight = px(48)
        switchPadding = px(24)
        setPadding(0, px(8), 0, px(8))
        isChecked = value
        setOnCheckedChangeListener { _, on -> change(on) }
    }
}
