package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.PocketColours
import fr.courtillon.onimobile.ds.pocketColours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** A roll's pocket is one object: every screen has it from `RollPocket.kt`, none puts one together itself. */
class OnePocketTest {
    /** What makes a roll's pocket: its look, its sticker, its colours, its recipe. */
    private val made = Regex("""looks\.of\(|\brememberSticker\(|\bpocketColours\(|\bfilmColours\(|\bPocketRecipe\(|PocketLook\.PLAIN|PocketStyle\.plain\b""")

    /** What else may name one of them, and why: a line holding the word is let through. */
    private val allowed = mapOf(
        // The sticker's own file cuts it and reads its colours; the grid's head wears the sticker alone.
        "Stickers.kt" to listOf(""),
        // The side of a roll's prints, and the empty pocket of a Home with no roll.
        "HomeScreen.kt" to listOf("printSide(cell, p.m.looks.of(path))", "PilePrint.Blank }"),
        // The workshop tries looks on the pocket it was given, a plain one read for its fan alone.
        "PocketStudio.kt" to listOf("PocketRecipe(look, film, name, count, wide,", "recipe.copy(look = PocketLook.PLAIN)"),
        // No roll named yet, so no pocket of one.
        "OpeningScreen.kt" to listOf("pocket?.look ?: PocketLook.PLAIN"),
    )

    private fun strays(name: String, lines: List<String>) = lines.filter { line ->
        made.containsMatchIn(line) && !line.startsWith("import ") && allowed[name].orEmpty().none { it in line }
    }

    @Test
    fun everyScreenHasItsPocketFromOnePlace() {
        val screens = File("src/main/java/fr/courtillon/onimobile/ui").walkTopDown().filter { it.extension == "kt" && it.name != "RollPocket.kt" }.toList()
        assertTrue(screens.any { it.name == "Export.kt" })
        assertEquals(emptyList<String>(), screens.flatMap { f -> strays(f.name, f.readLines()).map { "${f.name}: ${it.trim()}" } })
        // Twin: the export's old pocket, put together on the spot, is found.
        assertEquals(1, strays("Export.kt", listOf("val art = rememberPocketArt(PocketRecipe(m.looks.of(path), sticker?.colours, name, count, wide, scale))")).size)
    }

    /** A film's canister as each screen's sticker draws it, `side` pixels wide. */
    private fun coloursAt(side: Int): PocketColours {
        val art = ImageIO.read(File("src/test/resources/canisters/kodak-portra160.png"))
        val drawn = BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB)
        drawn.createGraphics().apply { setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR) }.drawImage(art, 0, 0, side, side, null)
        return pocketColours(drawn.getRGB(0, 0, side, side, null, 0, side), side)
    }

    /** Why a film's colours are read once, at one size: a Portra 160's foot goes from pale to yellow on a screen that draws it smaller. */
    @Test
    fun aFilmsColoursDependOnTheSizeTheyAreReadAt() {
        assertEquals(coloursAt(COLOURS_READ_AT), coloursAt(COLOURS_READ_AT))
        assertNotEquals(coloursAt(COLOURS_READ_AT), coloursAt(200))
    }
}
