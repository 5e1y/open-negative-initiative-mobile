package fr.courtillon.onimobile.ui

import androidx.compose.ui.unit.dp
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
    fun theToolsAre224AndCompact184() {
        assertEquals(224.dp, toolsHeight(tall, 1f))
        assertEquals(184.dp, toolsHeight(small, 1f))
        assertEquals(88.dp, ToolsStyle.sized(false, 1f).carousel)
        assertEquals(64.dp, ToolsStyle.sized(true, 1f).carousel)
        assertEquals(16.dp, ToolsStyle.sized(false, 1f).overline)
        assertEquals(490.dp, stageHeight(tall, toolsHeight(tall, 1f)))
        assertEquals(240.dp, stageHeight(small, toolsHeight(small, 1f)))
        // Twin: just under 700 between the insets is compact, at 700 it is not.
        assertEquals(184.dp, toolsHeight(699.dp, 1f))
        assertEquals(224.dp, toolsHeight(700.dp, 1f))
    }

    @Test
    fun largerTypeGrowsTheBandsAndTheStageKeepsAQuarter() {
        for (h in listOf(tall, small, 380.dp + 56.dp + 240.dp)) for (scale in listOf(1f, 1.3f, 2f)) {
            val t = toolsHeight(h, scale)
            assertTrue(t >= toolsHeight(h, 1f))
            if (h >= small) assertTrue("$h at $scale", stageHeight(h, t) >= h * ToolsStyle.stageFloor)
        }
        assertTrue(toolsHeight(tall, 2f) > toolsHeight(tall, 1.3f))
    }

    @Test
    fun theColumnOnItsSideHoldsTheRegularAnatomy() {
        // 914 by 411 on its side: 380 between the insets, the bar 56 over the column.
        val column = 380.dp - 56.dp
        assertEquals(272.dp, ToolsStyle.columnLeast)
        assertTrue(column >= ToolsStyle.columnLeast)
        assertEquals(224.dp, ToolsStyle.sized(column < ToolsStyle.columnLeast, 1f).total)
        // Twin: a column under its least takes the compact anatomy.
        assertEquals(184.dp, ToolsStyle.sized(ToolsStyle.columnLeast - 1.dp < ToolsStyle.columnLeast, 1f).total)
    }
}
