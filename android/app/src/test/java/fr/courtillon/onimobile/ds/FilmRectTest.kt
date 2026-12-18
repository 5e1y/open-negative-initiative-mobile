package fr.courtillon.onimobile.ds

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** The film's place in its pane, one rule for the measuring step and for Preparing. */
class FilmRectTest {
    /** A phone on its side less the column beside the film, in pixels, and the margin both steps keep. */
    private val pane = Size(1402f, 1080f)
    private val margin = 42f

    @Test
    fun theFrameStaysWhereTheMeasuringStepLeftIt() {
        // The measuring step lays the frame it read, Preparing a smaller glimpse of the same shape.
        val window = filmRect(pane, IntSize(900, 600), margin)
        val preparing = filmRect(pane, IntSize(480, 320), margin)
        assertEquals(window.left, preparing.left, 0.01f)
        assertEquals(window.top, preparing.top, 0.01f)
        assertEquals(window.width, preparing.width, 0.01f)
        assertEquals(window.height, preparing.height, 0.01f)
        // Twin: a frame of another shape lies elsewhere, so the check reads the shape.
        assertNotEquals(window.height, filmRect(pane, IntSize(600, 600), margin).height, 0.01f)
    }

    @Test
    fun theFrameIsWholeCentredAndKeepsItsMargin() {
        // A 3:2 frame is wider than the pane's shape: held by the width, its margin kept at the sides.
        val wide = filmRect(pane, IntSize(900, 600), margin)
        assertEquals(margin, wide.left, 0.01f)
        assertEquals(pane.width - margin, wide.right, 0.01f)
        assertEquals(wide.width / 1.5f, wide.height, 0.01f)
        assertEquals(pane.height / 2, wide.center.y, 0.01f)
        // A frame on its end is held by the height, in the middle of the width.
        val tall = filmRect(pane, IntSize(600, 900), margin)
        assertEquals(margin, tall.top, 0.01f)
        assertEquals(pane.height - margin, tall.bottom, 0.01f)
        assertEquals(pane.width / 2, tall.center.x, 0.01f)
        // Twin: without its margin the frame reaches the pane's edge.
        assertEquals(0f, filmRect(pane, IntSize(900, 600), 0f).left, 0.01f)
    }

    @Test
    fun aPaneTooSmallOrNoFrameLaysNothing() {
        assertEquals(Size.Zero, filmRect(Size(60f, 60f), IntSize(900, 600), margin).size)
        assertEquals(Size.Zero, filmRect(pane, IntSize(0, 0), margin).size)
    }
}
