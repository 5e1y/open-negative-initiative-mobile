package fr.courtillon.onimobile.ui

import androidx.compose.ui.unit.dp
import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.ToolsStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The tools' bands and the stage they leave (direction §3.1), per window and font scale, never per roll. */
class ToolsLayoutTest {
    /** The height between the insets of the reference phone and of a small one. */
    private val tall = 858.dp
    private val small = 568.dp

    @Test
    fun theToolsAre160AndCompact136() {
        assertEquals(160.dp, toolsHeight(tall, 1f))
        assertEquals(136.dp, toolsHeight(small, 1f))
        assertEquals(88.dp, ToolsStyle.sized(false, 1f).carousel)
        assertEquals(80.dp, ToolsStyle.sized(true, 1f).carousel)
        assertEquals(2, ToolsStyle.sized(true, 1f).labelLines)
        assertEquals(2, ToolsStyle.sized(false, 1.3f).labelLines)
        assertEquals(56.dp, ToolsStyle.sized(false, 1f).zone)
        assertEquals(554.dp, stageHeight(tall, toolsHeight(tall, 1f)))
        assertEquals(288.dp, stageHeight(small, toolsHeight(small, 1f)))
        // Twin: just under 700 between the insets is compact, at 700 it is not.
        assertEquals(136.dp, toolsHeight(699.dp, 1f))
        assertEquals(160.dp, toolsHeight(700.dp, 1f))
    }

    @Test
    fun largerTypeGrowsTheBandsAndTheStageKeepsAQuarter() {
        for (h in listOf(tall, small, 380.dp + 56.dp + 240.dp)) for (scale in listOf(1f, 1.3f, 2f)) {
            val t = toolsHeight(h, scale)
            assertTrue(t >= toolsHeight(h, 1f))
            if (h >= small) assertTrue("$h at $scale", stageHeight(h, t, scale) >= h * ToolsStyle.stageFloor)
        }
        assertTrue(toolsHeight(tall, 2f) > toolsHeight(tall, 1.3f))
    }

    @Test
    fun twoLabelLinesHoldTheRowAt88AndLargerTypeGrowsEverySwatch() {
        // Two label lines fill the 88 at 1.0; larger type grows the row (every swatch alike), the photo keeps the rest.
        assertEquals(88.dp, ToolsStyle.sized(false, 1f).carousel)
        assertEquals(98.dp, ToolsStyle.sized(false, 1.3f).carousel)
        assertEquals(120.dp, ToolsStyle.sized(false, 2f).carousel)
        // Only the row's two lines grow it: the same tools with a one-line row stand 32 lower at 2.0.
        assertEquals(32.dp, toolsHeight(tall, 2f) - ToolsStyle.sized(false, 2f).copy(carousel = 88.dp).total)
        assertEquals(88.dp, DS.StripStyle.bandOf(1f))
        assertEquals(93.dp, DS.StripStyle.bandOf(1.3f))
        assertEquals(104.dp, DS.StripStyle.bandOf(2f))
        assertTrue(stageHeight(tall, toolsHeight(tall, 2f), 2f) >= tall * ToolsStyle.stageFloor)
    }

    @Test
    fun twoNameLinesStayInsideTheRingWithTheGlyphsAirUnderThem() {
        for (compact in listOf(false, true)) for (scale in listOf(1f, 1.3f, 2f)) {
            val size = ToolsStyle.sized(compact, scale)
            val glyph = if (compact) ToolsStyle.glyphCompact else ToolsStyle.glyph
            val air = ToolsStyle.swatchAir(size.ring, glyph)
            val bottom = ToolsStyle.labelTop(size.ring, glyph) + (DS.Type.caption.lineHeight.value * scale * size.labelLines).dp
            // The name's last line ends the glyph's air above the ring's inner edge, that air at least the side padding.
            assertTrue("$compact at $scale", bottom + air <= size.carousel - ToolsStyle.swatchWithin)
            assertTrue("$compact at $scale", air >= ToolsStyle.labelPad)
        }
    }

    @Test
    fun theSideColumnAndRowHangOnTheFontScaleOnly() {
        assertEquals(104.dp, ToolsStyle.sideColumn(1f))
        assertEquals(120.dp, ToolsStyle.sideColumn(1.15f))
        assertEquals(136.dp, ToolsStyle.sideColumn(1.3f))
        assertEquals(160.dp, ToolsStyle.sideColumn(2f))
        assertEquals(64.dp, ToolsStyle.sideRowOf(false, 1f))
        assertEquals(56.dp, ToolsStyle.sideRowOf(true, 1f))
        assertEquals(64.dp, ToolsStyle.sideRowOf(false, 1.3f))
        assertEquals(76.dp, ToolsStyle.sideRowOf(false, 2f))
    }
}
