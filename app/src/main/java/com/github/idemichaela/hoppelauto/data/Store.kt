package com.github.idemichaela.hoppelauto.data

import android.content.Context
import android.content.SharedPreferences
import com.github.idemichaela.hoppelauto.model.Animal
import com.github.idemichaela.hoppelauto.model.Body
import com.github.idemichaela.hoppelauto.model.CarColor
import com.github.idemichaela.hoppelauto.model.CarConfig
import com.github.idemichaela.hoppelauto.model.Extra
import com.github.idemichaela.hoppelauto.model.Hair
import com.github.idemichaela.hoppelauto.model.Hairstyle
import com.github.idemichaela.hoppelauto.model.Hat
import com.github.idemichaela.hoppelauto.model.Part
import com.github.idemichaela.hoppelauto.model.Skin
import com.github.idemichaela.hoppelauto.model.Sticker
import com.github.idemichaela.hoppelauto.model.Wheel
import com.github.idemichaela.hoppelauto.model.World
import java.util.Locale

/** Spielstand, nur lokal auf dem Gerät. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("game", Context.MODE_PRIVATE)

    /** Guthaben; jede Änderung wird sofort gespeichert. */
    var coins: Int = prefs.getInt("coins", 0)
        set(value) {
            field = value
            save { putInt("coins", value) }
        }

    private var chosenLanguage = prefs.getString("language", null)

    /** Sprache der App, `de` oder `en`. Vor der ersten Wahl gilt die Sprache des Geräts. */
    var language: String
        get() = chosenLanguage ?: if (Locale.getDefault().language == "de") "de" else "en"
        set(value) {
            chosenLanguage = value
            save { putString("language", value) }
        }

    var sound: Boolean = prefs.getBoolean("sound", true)
        set(value) {
            field = value
            save { putBoolean("sound", value) }
        }

    var music: Boolean = prefs.getBoolean("music", true)
        set(value) {
            field = value
            save { putBoolean("music", value) }
        }

    /** Bonus-Aufgaben samt Sternen, Luftballons usw. */
    var bonus: Boolean = prefs.getBoolean("bonus", true)
        set(value) {
            field = value
            save { putBoolean("bonus", value) }
        }

    /** Falsch, bis jemand zum ersten Mal zwischen „Ohne Ende“ und „Mit Ende“ gewählt hat. */
    val modeChosen get() = prefs.getBoolean("modeChosen", false)

    /** Merkt sich die Antwort auf die Frage beim ersten Start. */
    fun chooseMode(endless: Boolean) {
        this.endless = endless
        save { putBoolean("modeChosen", true) }
    }

    /** Ohne Endlos-Modus ist die Fahrt nach Fehlern vorbei. */
    var endless: Boolean = prefs.getBoolean("endless", false)
        set(value) {
            field = value
            save { putBoolean("endless", value) }
        }

    var car: CarConfig = CarConfig(
        load("body", Body.PICKUP),
        load("color", CarColor.RED),
        load("wheel", Wheel.MONSTER),
        load("sticker", Sticker.FLAMES),
        load("extra", Extra.NONE),
        load("skin", Skin.LIGHT),
        // In „driver“ steht das Tier oder die Frisur, wie schon in Version 1.0.0.
        find<Animal>("driver"),
        find<Hairstyle>("hairstyle") ?: load("driver", Hairstyle.KID),
        load("hat", Hat.HELMET),
        load("hair", Hair.BROWN),
    )
        set(value) {
            field = value
            save {
                putString("body", value.body.name)
                putString("color", value.color.name)
                putString("wheel", value.wheel.name)
                putString("sticker", value.sticker.name)
                putString("extra", value.extra.name)
                putString("skin", value.skin.name)
                putString("driver", (value.animal ?: value.hairstyle).name)
                putString("hairstyle", value.hairstyle.name)
                putString("hat", value.hat.name)
                putString("hair", value.hair.name)
            }
        }

    var world: World = load("world", World.MEADOW)
        set(value) {
            field = value
            save { putString("world", value.name) }
        }

    /** Gekaufte Teile, siehe [key]. */
    private val bought = prefs.getStringSet("bought", emptySet())!!.toMutableSet()

    /** Kostenlos oder schon gekauft? */
    fun isUnlocked(part: Part) = part.price == 0 || key(part) in bought

    /** Kauft das Teil, falls genug Münzen da sind. */
    fun buy(part: Part): Boolean {
        if (isUnlocked(part)) return true
        if (coins < part.price) return false
        coins -= part.price
        bought += key(part)
        save { putStringSet("bought", bought.toSet()) }
        return true
    }

    /** Zum Testen: alle Teile ohne Münzen freischalten. */
    fun unlockAll() {
        bought += ALL_PARTS.filter { it.price > 0 }.map(::key)
        save { putStringSet("bought", bought.toSet()) }
    }

    /** Zum Testen: alles löschen wie bei einer neuen Installation. Danach braucht es einen neuen [Store]. */
    fun reset() = save { clear() }

    private fun save(change: SharedPreferences.Editor.() -> Unit) = prefs.edit().apply(change).apply()

    /** Name im Spielstand. Die Art gehört dazu, weil es etwa STAR als Reifen und als Aufkleber gibt. Nicht ändern, sonst sind Käufe weg. */
    private fun key(part: Part) = when (part) {
        is Body -> "body"
        is CarColor -> "color"
        is Wheel -> "wheel"
        is Extra -> "extra"
        is World -> "world"
        is Animal, is Hairstyle -> "driver"
        is Skin -> "skin"
        is Hat -> "hat"
        is Hair -> "hair"
        else -> "sticker"
    } + "." + part.name

    /** Unbekannte Namen aus einer anderen Version der App zählen als [default]. */
    private inline fun <reified T : Enum<T>> load(key: String, default: T): T = find<T>(key) ?: default

    private inline fun <reified T : Enum<T>> find(key: String): T? {
        val name = prefs.getString(key, null)
        return enumValues<T>().firstOrNull { it.name == name }
    }

    private companion object {
        val ALL_PARTS: List<Part> = Body.entries + CarColor.entries + Wheel.entries + Sticker.entries + Extra.entries +
            Skin.entries + Animal.entries + Hairstyle.entries + Hair.entries + Hat.entries + World.entries
    }
}
