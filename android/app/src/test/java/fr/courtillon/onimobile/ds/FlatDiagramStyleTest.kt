package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The flat-field's diagram holds greys alone and fills its room; its words are the same in both languages. */
class FlatDiagramStyleTest {
    private fun grey(c: Color): Boolean {
        val argb = c.toArgb()
        return (argb shr 16 and 0xFF) == (argb shr 8 and 0xFF) && (argb shr 8 and 0xFF) == (argb and 0xFF)
    }

    @Test
    fun theDiagramIsDrawnInGreys() {
        val st = FlatDiagramStyle
        assertTrue(listOf(st.centre, st.corner, st.even, st.arrow, st.arrowOff).all(::grey))
        // Uneven light falls to the lifted grey, and the evened tile lies between its centre and its corners.
        assertEquals(DS.Colour.lifted, st.corner)
        assertTrue(st.even.red < st.centre.red && st.even.red > st.corner.red)
        // Twin: the accent is no grey.
        assertFalse(grey(DS.Signal.accent))
    }

    @Test
    fun theTilesAndTheirGapFillTheDiagram() {
        val st = FlatDiagramStyle
        assertEquals(st.width, st.tileWidth * 2 + st.tileGap)
        assertTrue(st.tileHeight < st.height && st.arrowLength < st.tileGap)
        // The larger drawing keeps the small one's shape within its room.
        assertTrue(st.bigWidth / st.width >= st.bigHeight / st.height)
    }

    private fun words(dir: String): Map<String, String> =
        Regex("""<string name="(\w+)">(.*?)</string>""").findAll(File("src/main/res/$dir/strings_w2_58.xml").readText())
            .associate { it.groupValues[1] to it.groupValues[2].replace("\\u202F", "\u202F") }

    @Test
    fun itsWordsAreSaidInBothLanguages() {
        val (en, fr) = words("values") to words("values-fr")
        assertTrue(en.isNotEmpty())
        assertEquals(en.keys, fr.keys)
        assertEquals(emptyList<String>(), (en.values + fr.values).filter { '\'' in it || '"' in it })
        val bare = fr.filterValues { Regex("""[^\u202F][:;?!%]""").containsMatchIn(it) }.keys.toList()
        assertEquals(emptyList<String>(), bare)
        // Twin: a high sign after a plain space is found.
        assertTrue(Regex("""[^\u202F][:;?!%]""").containsMatchIn("Pourquoi ?"))
    }
}
