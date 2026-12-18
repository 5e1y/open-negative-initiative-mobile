package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The flat-field's diagram holds greys alone and fills its room. */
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
        assertEquals(DS.Colour.control, st.corner)
        assertTrue(st.even.red < st.centre.red && st.even.red > st.corner.red)
        // Twin: the accent is no grey.
        assertFalse(grey(DS.Colour.accent))
    }

    @Test
    fun theTilesAndTheirGapFillTheDiagram() {
        val st = FlatDiagramStyle
        assertEquals(st.width, st.tileWidth * 2 + st.tileGap)
        assertTrue(st.tileHeight < st.height && st.arrowLength < st.tileGap)
        // The larger drawing keeps the small one's shape within its room.
        assertTrue(st.bigWidth / st.width >= st.bigHeight / st.height)
    }
}
