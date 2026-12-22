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
    fun theToolsAre168AndCompact148() {
        // The zone holds a slider's value over its − track + line (r24): a target and 20 of air, 16 compact.
        assertEquals(68.dp, ToolsStyle.sized(false, 1f).zone)
        assertEquals(64.dp, ToolsStyle.sized(true, 1f).zone)
        assertEquals(84.dp, ToolsStyle.sized(false, 1f).carousel)
        assertEquals(76.dp, ToolsStyle.sized(true, 1f).carousel)
        assertEquals(2, ToolsStyle.sized(true, 1f).labelLines)
        assertEquals(2, ToolsStyle.sized(false, 1.3f).labelLines)
        // The tools: the zone, the rise to the row, the row and its foot.
        assertEquals(68.dp + 8.dp + 84.dp + 8.dp, toolsHeight(tall, 1f))
        assertEquals(64.dp + 4.dp + 76.dp + 4.dp, toolsHeight(small, 1f))
        // No strip (r24): the stage is what the bar, the tools, the tools on the photo, two tiers of air and the tools' foot leave.
        assertEquals(tall - DS.EditorStyle.bar - 56.dp - 168.dp - 12.dp * 2 - 4.dp, stageHeight(tall, toolsHeight(tall, 1f)))
        assertEquals(small - DS.EditorStyle.bar - 56.dp - 148.dp - 12.dp * 2 - 4.dp, stageHeight(small, toolsHeight(small, 1f)))
        // Twin: just under 700 between the insets is compact, at 700 it is not.
        assertEquals(148.dp, toolsHeight(699.dp, 1f))
        assertEquals(168.dp, toolsHeight(700.dp, 1f))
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
    fun twoLabelLinesHoldTheRowAt84AndLargerTypeGrowsEverySwatch() {
        // Two label lines fill the 84 at 1.0; larger type grows the row (every swatch alike), the photo keeps the rest.
        assertEquals(84.dp, ToolsStyle.sized(false, 1f).carousel)
        assertEquals(94.dp, ToolsStyle.sized(false, 1.3f).carousel)
        assertEquals(116.dp, ToolsStyle.sized(false, 2f).carousel)
        // Only the row's two lines grow it: the same tools with a one-line row stand 32 lower at 2.0.
        assertEquals(32.dp, toolsHeight(tall, 2f) - ToolsStyle.sized(false, 2f).copy(carousel = 84.dp).total)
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
