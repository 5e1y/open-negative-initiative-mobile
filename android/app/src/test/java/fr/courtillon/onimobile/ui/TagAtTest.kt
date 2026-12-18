package fr.courtillon.onimobile.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.Bounds
import uniffi.oni_mobile_ffi.Displayed

/** Where the tags sit on the print, from where the engine lays it on its stage. */
class TagAtTest {
    private val stage = Bounds(0.0, 0.0, 1080.0, 1800.0)
    private val tag = Size(150f, 63f)
    private val inset = 32f

    private fun displayed(photo: Bounds, stage: Bounds = this.stage) =
        Displayed(photo, stage, scale = 0.2, fit = 0.2, fitted = true, fullWidth = 6000.0, fullHeight = 4000.0, quarters = 0u, mirrored = false, most = 4.0)

    /** A photo letterboxed in its stage carries its tags inside its own corners, not the stage's. */
    @Test
    fun aLetterboxedPhotoHoldsItsTagsInItsOwnCorners() {
        val d = displayed(Bounds(40.0, 567.0, 1040.0, 1233.0))
        assertEquals(Offset(72f, 599f), tagAt(d, Corner.TOP_LEFT, tag, inset))
        assertEquals(Offset(1040f - 32f - 150f, 599f), tagAt(d, Corner.TOP_RIGHT, tag, inset))
        // Twin: the same photo laid elsewhere moves its tags with it.
        val lower = displayed(Bounds(40.0, 767.0, 1040.0, 1433.0))
        assertEquals(Offset(72f, 799f), tagAt(lower, Corner.TOP_LEFT, tag, inset))
    }

    /** Zoomed past the stage, the tags stay on what is seen: along the stage's edges, the photo's where one is in view. */
    @Test
    fun aPhotoZoomedPastItsStageKeepsItsTagsOnTheStage() {
        val d = displayed(Bounds(-900.0, -400.0, 2100.0, 1600.0))
        assertEquals(Offset(32f, 32f), tagAt(d, Corner.TOP_LEFT, tag, inset))
        assertEquals(Offset(1080f - 32f - 150f, 32f), tagAt(d, Corner.TOP_RIGHT, tag, inset))
        // Panned until its right edge and its top are in view, those two are the photo's again.
        val panned = displayed(Bounds(-2100.0, 200.0, 900.0, 2200.0))
        assertEquals(Offset(900f - 32f - 150f, 232f), tagAt(panned, Corner.TOP_RIGHT, tag, inset))
        assertEquals(Offset(32f, 232f), tagAt(panned, Corner.TOP_LEFT, tag, inset))
    }

    /** A stage that does not begin at the surface's corner, a band over its top, bounds the tags all the same. */
    @Test
    fun theStageBoundsTheTagsWhereverItLies() {
        val d = displayed(Bounds(-900.0, -400.0, 2100.0, 1600.0), Bounds(200.0, 100.0, 1080.0, 1800.0))
        assertEquals(Offset(232f, 132f), tagAt(d, Corner.TOP_LEFT, tag, inset))
    }

    /** What is seen of the photo narrower than two tags need holds one alone. */
    @Test
    fun aNarrowPhotoIsCrowded() {
        val crowd = 472f
        assertTrue(crowded(displayed(Bounds(340.0, 0.0, 740.0, 1800.0)), crowd))
        assertFalse(crowded(displayed(Bounds(40.0, 567.0, 1040.0, 1233.0)), crowd))
        // A wide photo of which the stage shows a sliver is as crowded as a narrow one.
        assertTrue(crowded(displayed(Bounds(780.0, 0.0, 3780.0, 1800.0)), crowd))
        // Twin: zoomed past the stage on both sides, the stage's width is what counts.
        assertFalse(crowded(displayed(Bounds(-900.0, -400.0, 2100.0, 1600.0)), crowd))
    }
}
