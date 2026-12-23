package fr.courtillon.onimobile.ui

import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.FieldStyle
import fr.courtillon.onimobile.ds.ToolsStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The tools' bands and the stage they leave (direction §3.1), per window and font scale, never per roll. */
class ToolsLayoutTest {
    /** The height between the insets of the reference phone and of a small one. */
    private val tall = 858.dp
    private val small = 568.dp

    private fun size(h: androidx.compose.ui.unit.Dp, scale: Float = 1f) = ToolsStyle.sized(h < ToolsStyle.compactBelow, scale)

    @Test
    fun oneTierStandsUnderThePhoto() {
        assertEquals(84.dp, size(tall).carousel)
        assertEquals(76.dp, size(small).carousel)
        assertEquals(2, size(small).labelLines)
        assertEquals(2, size(tall, 1.3f).labelLines)
        // The tools on the photo and their air, then the row, or the control open in its place.
        assertEquals(48.dp + 8.dp + 84.dp, toolsHeight(size(tall)))
        assertEquals(48.dp + 8.dp + 76.dp, toolsHeight(size(small)))
        assertEquals(tall - DS.EditorStyle.bar - 140.dp - 4.dp, stageHeight(tall, size(tall)))
        assertEquals(small - DS.EditorStyle.bar - 132.dp - 4.dp, stageHeight(small, size(small)))
        // Twin: just under 700 between the insets is compact, at 700 it is not.
        assertEquals(132.dp, toolsHeight(size(699.dp)))
        assertEquals(140.dp, toolsHeight(size(700.dp)))
    }

    @Test
    fun largerTypeGrowsTheTierAndTheStageKeepsAQuarter() {
        for (h in listOf(tall, small, 380.dp + 56.dp + 240.dp)) for (scale in listOf(1f, 1.3f, 2f)) {
            val s = size(h, scale)
            assertTrue(toolsHeight(s) >= toolsHeight(size(h)))
            assertTrue("$h at $scale", stageHeight(h, s) >= h * ToolsStyle.stageFloor)
        }
        // Two label lines fill the 84 at 1.0; larger type grows the row (every swatch alike), the photo keeps the rest.
        assertEquals(94.dp, size(tall, 1.3f).carousel)
        assertEquals(116.dp, size(tall, 2f).carousel)
    }

    @Test
    fun aFacesNameStandsClearOfItsValue() {
        for (compact in listOf(false, true)) for (scale in listOf(1f, 1.3f, 2f)) {
            val s = ToolsStyle.sized(compact, scale)
            val value = (s.face - (DS.Type.body.lineHeight.value * scale).dp) / 2
            assertTrue("$compact at $scale", ToolsStyle.nameTop(s, scale) >= 0.dp && ToolsStyle.nameFoot(s, scale) <= value)
        }
        // Twin: a name at the value's own line would stand on it.
        assertTrue(ToolsStyle.nameTop(size(tall), 1f) + 22.dp > (size(tall).face - 22.dp) / 2)
    }

    @Test
    fun theSquareKeepsRoomForItsKeysAndThePhoto() {
        assertEquals(216.dp, FieldStyle.side(411.dp, tall))
        assertEquals(188.dp, FieldStyle.side(360.dp, tall))
        assertEquals(168.dp, FieldStyle.side(360.dp, small))
        assertEquals(203.dp, FieldStyle.beside(387.dp))
        assertEquals(152.dp, FieldStyle.beside(336.dp))
        // On its side the square and its three rows of keys stand within the window.
        for (h in listOf(336.dp, 387.dp)) assertTrue(FieldStyle.beside(h) + (48.dp + 8.dp) * 3 <= h - 16.dp)
    }

    @Test
    fun twoNameLinesStayInsideTheRingWithTheGlyphsAirUnderThem() {
        for (compact in listOf(false, true)) for (scale in listOf(1f, 1.3f, 2f)) {
            val size = ToolsStyle.sized(compact, scale)
            val glyph = if (compact) ToolsStyle.glyphCompact else ToolsStyle.glyph
            val air = ToolsStyle.swatchAir(size.ring, glyph)
            val bottom = ToolsStyle.labelTop(size.ring, glyph) + (DS.Type.caption.lineHeight.value * scale * size.labelLines).dp
            // The name's last line ends the glyph's air above the ring's inner edge, that air at least the name's off the ring's sides.
            assertTrue("$compact at $scale", bottom + air <= size.carousel - ToolsStyle.swatchWithin)
            assertTrue("$compact at $scale", air >= ToolsStyle.labelPad - ToolsStyle.swatchWithin)
        }
    }

    @Test
    fun theSideColumnAndRowHangOnTheFontScaleOnly() {
        // The upright swatch and the list's end (r29): 84 and 8 at 1.0, every square grown alike past it.
        for (scale in listOf(1f, 1.15f, 1.3f, 2f)) assertEquals(ToolsStyle.sized(false, scale).carousel + ToolsStyle.swatchEnds, ToolsStyle.sideColumn(scale))
        assertEquals(92.dp, ToolsStyle.sideColumn(1f))
        assertEquals(124.dp, ToolsStyle.sideColumn(2f))
        // The row on its side holds the zone and 8 of air (r24), until a Body line and its air outgrow it.
        assertEquals(76.dp, ToolsStyle.sideRowOf(false, 1f))
        assertEquals(72.dp, ToolsStyle.sideRowOf(true, 1f))
        assertEquals(76.dp, ToolsStyle.sideRowOf(false, 2f))
        assertEquals(76.dp, ToolsStyle.sideRowOf(true, 2f))
        assertEquals(87.dp, ToolsStyle.sideRowOf(false, 2.5f))
    }
}
