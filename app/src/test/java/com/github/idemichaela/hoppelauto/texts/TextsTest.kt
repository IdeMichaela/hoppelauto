package com.github.idemichaela.hoppelauto.texts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.imageio.ImageIO
import javax.xml.parsers.DocumentBuilderFactory

/** Texte und Bilder für App und Stores: vollständig, in beiden Sprachen und in den Grenzen von Google Play und F-Droid. */
class TextsTest {
    private fun strings(folder: String): Map<String, String> {
        val all = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$folder/strings.xml")).getElementsByTagName("string")
        return (0 until all.length).map { all.item(it) as Element }.filter { it.getAttribute("translatable") != "false" }.associate { it.getAttribute("name") to it.textContent }
    }

    private fun plurals(folder: String): Map<String, Map<String, String>> {
        val all = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$folder/strings.xml")).getElementsByTagName("plurals")
        return (0 until all.length).map { all.item(it) as Element }.associate { plural ->
            val items = plural.getElementsByTagName("item")
            plural.getAttribute("name") to (0 until items.length).map { items.item(it) as Element }.associate { it.getAttribute("quantity") to it.textContent }
        }
    }

    private fun placeholders(text: String) = Regex("""%\d\$[ds]|\{\w+\}""").findAll(text).map { it.value }.sorted().toList()

    @Test
    fun `every text exists in both languages with the same placeholders`() {
        val english = strings("values")
        val german = strings("values-de")
        assertEquals(english.keys, german.keys)
        for ((name, text) in english) {
            assertTrue(name, text.isNotBlank() && german.getValue(name).isNotBlank())
            assertEquals(name, placeholders(text), placeholders(german.getValue(name)))
        }
    }

    @Test
    fun `counted texts have singular and plural in both languages`() {
        val english = plurals("values")
        val german = plurals("values-de")
        assertEquals(english.keys, german.keys)
        for ((name, forms) in english + german.mapKeys { "${it.key} (de)" }) {
            assertEquals(name, setOf("one", "other"), forms.keys)
            for (text in forms.values) assertEquals(name, listOf($$"%1$d"), placeholders(text))
        }
    }

    @Test
    fun `legal texts name the current address and nothing is left open`() {
        for (folder in listOf("values", "values-de")) {
            val texts = strings(folder)
            for (needed in listOf("Michaela Ide", "69214 Eppelheim", "www.impressum-ohne-adresse.de", "www.antavi.de", "idemichaela.github.io/impressum")) {
                assertTrue("$folder: $needed", needed in texts.getValue("imprint_html"))
            }
        }
        val files = File("..").listFiles { f -> f.name.endsWith(".md") }!!.toList() + File("src/main/res").walk().filter { it.name == "strings.xml" }
        for (file in files) assertTrue("$file", Regex("""\[(ADRESSE|E-MAIL|TODO)]""").find(file.readText()) == null)
    }

    private val locales = listOf("de-DE", "en-US").map { File("../fastlane/metadata/android/$it") }

    @Test
    fun `store texts fit the limits of both stores`() {
        val versionCode = Regex("""versionCode = (\d+)""").find(File("build.gradle.kts").readText())!!.groupValues[1]
        for (folder in locales) for ((name, limit) in mapOf("title" to 30, "short_description" to 80, "full_description" to 4000, "changelogs/$versionCode" to 500)) {
            val text = File(folder, "$name.txt").readText().trim()
            assertTrue("$folder $name: ${text.length} Zeichen", text.length in 1..limit)
        }
    }

    @Test
    fun `store pictures have the sizes Google Play asks for`() {
        for (folder in locales) {
            fun size(name: String) = ImageIO.read(File(folder, "images/$name")).let {
                assertTrue("$folder $name ist durchsichtig", !it.colorModel.hasAlpha())
                it.width to it.height
            }
            assertEquals(512 to 512, size("icon.png"))
            assertEquals(1024 to 500, size("featureGraphic.png"))
            for ((kind, wanted) in mapOf("phoneScreenshots" to (1920 to 1080), "sevenInchScreenshots" to (2560 to 1440), "tenInchScreenshots" to (2560 to 1440))) {
                val shots = File(folder, "images/$kind").list()!!
                assertTrue("$folder $kind: ${shots.size} Bilder", shots.size in 3..8)
                for (shot in shots) assertEquals("$folder $kind $shot", wanted, size("$kind/$shot"))
            }
        }
    }

    @Test
    fun `pictures for foldables have the shapes Google Play asks for`() {
        val shapes = mapOf("1x1" to 1f, "4x3" to 4f / 3f, "16x10" to 1.6f, "10x16" to 0.625f)
        for (locale in locales) {
            val shots = File("../fastlane/play-foldable/${locale.name}").listFiles()!!
            assertTrue("$locale: ${shots.size} Bilder", shots.size in 3..8)
            assertEquals("$locale", shapes.keys, shots.map { it.nameWithoutExtension.substringAfter("_") }.toSet())
            for (shot in shots) {
                val image = ImageIO.read(shot)
                assertTrue("$shot ist durchsichtig", !image.colorModel.hasAlpha())
                assertTrue("$shot ist zu groß", shot.length() <= 8_000_000)
                assertTrue("$shot: ${image.width} × ${image.height}", image.width in 960..3840 && image.height in 960..3840)
                assertEquals("$shot", shapes.getValue(shot.nameWithoutExtension.substringAfter("_")), image.width / image.height.toFloat(), 0.001f)
            }
        }
    }
}
