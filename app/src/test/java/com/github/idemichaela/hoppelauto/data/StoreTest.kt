package com.github.idemichaela.hoppelauto.data

import android.content.Context
import com.github.idemichaela.hoppelauto.AndroidTest
import com.github.idemichaela.hoppelauto.model.Animal
import com.github.idemichaela.hoppelauto.model.Body
import com.github.idemichaela.hoppelauto.model.CarColor
import com.github.idemichaela.hoppelauto.model.CarConfig
import com.github.idemichaela.hoppelauto.model.Hair
import com.github.idemichaela.hoppelauto.model.Hairstyle
import com.github.idemichaela.hoppelauto.model.Hat
import com.github.idemichaela.hoppelauto.model.Skin
import com.github.idemichaela.hoppelauto.model.Sticker
import com.github.idemichaela.hoppelauto.model.Wheel
import com.github.idemichaela.hoppelauto.model.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment

class StoreTest : AndroidTest() {
    private val context: Context = RuntimeEnvironment.getApplication()

    /** Wie nach einem Neustart der App: liest alles neu vom Gerät. */
    private fun reopen() = Store(context)

    @Test
    fun `a new game starts without coins, with sound and without a chosen mode`() {
        val store = reopen()
        assertEquals(0, store.coins)
        assertEquals("de", store.language)
        assertTrue(store.sound && store.music && store.bonus)
        assertFalse(store.modeChosen || store.endless)
        assertEquals(CarConfig(), store.car)
        assertEquals(World.MEADOW, store.world)
    }

    @Test
    fun `everything is still there after a restart`() {
        val car = CarConfig(Body.JEEP, CarColor.PINK, Wheel.SPORT, Sticker.HEART, skin = Skin.BROWN, animal = Animal.CAT, hairstyle = Hairstyle.LONG, hat = Hat.NONE, hair = Hair.WHITE)
        reopen().apply {
            coins = 42
            language = "en"
            sound = false
            music = false
            bonus = false
            chooseMode(endless = true)
            this.car = car
            world = World.SNOW
        }
        val store = reopen()
        assertEquals(42, store.coins)
        assertEquals("en", store.language)
        assertFalse(store.sound || store.music || store.bonus)
        assertTrue(store.modeChosen && store.endless)
        assertEquals(car, store.car)
        assertEquals(World.SNOW, store.world)
    }

    @Test
    fun `buying costs the price once and needs enough coins`() {
        val store = reopen()
        store.coins = CarColor.GOLD.price - 1
        assertFalse(store.buy(CarColor.GOLD))
        assertFalse(store.isUnlocked(CarColor.GOLD))
        assertEquals(CarColor.GOLD.price - 1, store.coins)

        store.coins = CarColor.GOLD.price + 5
        assertTrue(store.buy(CarColor.GOLD))
        assertTrue(store.buy(CarColor.GOLD))
        assertEquals(5, store.coins)
        assertTrue(reopen().isUnlocked(CarColor.GOLD))
        // Gleicher Name, anderes Teil: Der Stern auf dem Reifen schaltet nicht den Aufkleber frei.
        store.coins = 1000
        store.buy(Wheel.STAR)
        assertFalse(store.isUnlocked(Sticker.STAR))
    }

    @Test
    fun `free parts never have to be bought`() {
        val store = reopen()
        for (part in listOf(Body.PICKUP, CarColor.RED, Wheel.NORMAL, Skin.BROWN, Hairstyle.BALD, Hair.WHITE, World.MEADOW)) assertTrue("$part", store.isUnlocked(part))
    }

    @Test
    fun `a part from another version falls back to the default`() {
        context.getSharedPreferences("game", Context.MODE_PRIVATE).edit().putString("body", "SPACESHIP").putString("world", "").commit()
        assertEquals(Body.PICKUP, reopen().car.body)
        assertEquals(World.MEADOW, reopen().world)
    }

    @Test
    fun `drivers from version 1_0_0 are kept`() {
        val prefs = context.getSharedPreferences("game", Context.MODE_PRIVATE)
        prefs.edit().putString("driver", "BRAID").putString("hair", "BLACK").putStringSet("bought", setOf("driver.BRAID", "driver.CAT")).commit()
        assertEquals(CarConfig(hairstyle = Hairstyle.BRAID, hair = Hair.BLACK), reopen().car)
        assertTrue(reopen().isUnlocked(Hairstyle.BRAID) && reopen().isUnlocked(Animal.CAT))
        assertFalse(reopen().isUnlocked(Hairstyle.BUN) || reopen().isUnlocked(Animal.DOG))
        prefs.edit().putString("driver", "CAT").commit()
        assertEquals(CarConfig(animal = Animal.CAT, hair = Hair.BLACK), reopen().car)
    }

    @Test
    fun `the test functions unlock everything and delete everything`() {
        val store = reopen()
        store.coins = 7
        store.unlockAll()
        for (part in Body.entries + Hair.entries + World.entries + Wheel.entries) assertTrue("$part", store.isUnlocked(part))
        assertEquals(7, store.coins)
        store.reset()
        assertEquals(0, reopen().coins)
        assertFalse(reopen().isUnlocked(Body.TRACTOR))
    }
}
