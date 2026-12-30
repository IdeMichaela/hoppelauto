package com.github.idemichaela.hoppelauto.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Jedes Teil braucht in beiden Sprachen einen Namen zum Vorlesen. */
class PartNamesTest {
    private val sizes = mapOf(
        "garage_tabs" to 10, "bodies" to Body.entries.size, "car_colors" to CarColor.entries.size, "wheels" to Wheel.entries.size,
        "stickers" to Sticker.entries.size, "extras" to Extra.entries.size, "heads" to Skin.entries.size + Animal.entries.size,
        "hairstyles" to Hairstyle.entries.size,
        "hats" to Hat.entries.size, "hair" to Hair.entries.size, "worlds" to World.entries.size,
    )

    @Test
    fun `every part has a name in both languages`() {
        for (folder in listOf("values", "values-de")) {
            val arrays = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(File("src/main/res/$folder/arrays.xml")).getElementsByTagName("string-array")
            val found = (0 until arrays.length).map { arrays.item(it) as org.w3c.dom.Element }
                .associate { it.getAttribute("name") to it.getElementsByTagName("item").length }
            assertEquals(folder, sizes, found)
        }
    }
}
