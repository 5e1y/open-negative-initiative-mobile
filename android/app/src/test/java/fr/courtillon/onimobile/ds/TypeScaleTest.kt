package fr.courtillon.onimobile.ds

import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Direction §2.3 and §8: one family in five sizes, every figure tabular, a pocket's name alone in the display face. */
class TypeScaleTest {
    @Test
    fun theScaleIsOneFamilyInFiveSizes() {
        assertTrue(DS.Type.scale.all { it.fontFamily == DS.Type.family })
        assertEquals(listOf(12f to 16f, 15f to 22f, 19f to 24f, 23f to 28f), DS.Type.scale.map { it.fontSize.value to it.lineHeight.value }.distinct())
        assertEquals(setOf(FontWeight.Normal, FontWeight.Medium), DS.Type.scale.map { it.fontWeight }.toSet())
        // A pocket's name alone is in the display face, 34/38.
        assertEquals(DS.Type.displayFamily, DS.Type.pocket.fontFamily)
        assertEquals(34f to 38f, DS.Type.pocket.fontSize.value to DS.Type.pocket.lineHeight.value)
        assertNotEquals(DS.Type.family, DS.Type.displayFamily)
    }

    @Test
    fun rolesAreProportionalAndReadoutsTabular() {
        for (style in DS.Type.scale + DS.Type.pocket + DS.Type.pocketCount) assertTrue("${style.fontSize} is proportional", "tnum" !in style.fontFeatureSettings.orEmpty())
        for (role in FigureRole.entries) assertTrue("$role carries tnum", "tnum" in figureStyle(role).fontFeatureSettings.orEmpty())
    }

    /** A face or a size set outside the roles anywhere in the app's sources, or a clamp beside a pocket's. */
    private val loose = Regex("""FontFamily\(|fontSize = \d|Type\.clamp|MaxScale""")

    @Test
    fun noScreenSetsItsOwnFaceSizeOrClamp() {
        val ui = File("src/main/java/fr/courtillon/onimobile/ui")
        val found = ui.walk().filter { it.isFile && it.extension == "kt" }.flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line -> if (loose.containsMatchIn(line)) "${file.name}:${i + 1}: ${line.trim()}" else null }
        }.toList()
        assertEquals(emptyList<String>(), found)
        // Twin: the pattern finds a face set by hand.
        assertTrue(loose.containsMatchIn("""    val face = FontFamily(Font(R.font.x))"""))
        assertFalse(loose.containsMatchIn("""    Label(text, role = TextRole.CAPTION)"""))
    }
}
