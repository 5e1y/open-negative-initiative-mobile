package fr.courtillon.onimobile.ds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The film's geometry: frames a cell apart, holes at one pitch across cells, the gauge ending on a frame's edge. */
class FilmGeometryTest {
    // The phone's 2.625 px a dp: a frame of 108 dp, a gap of 6, a pad of 16, a hole of 7.
    private val d = 2.625f
    private val g = FilmGeometry(108 * d, 6 * d, 16 * d, 7 * d)

    @Test
    fun framesLieACellApartAfterThePad() {
        assertEquals(16 * d, g.frameLeft(0), 1e-3f)
        assertEquals((16 + 108) * d, g.frameRight(0), 1e-3f)
        assertEquals((16 + 3 * 114) * d, g.frameLeft(3), 1e-3f)
        assertEquals(g.frameRight(3) + 6 * d, g.frameLeft(4), 1e-3f)
    }

    @Test
    fun theHolesRunAtOnePitchAcrossEveryCellEightAFrame() {
        assertEquals(114 * d / 8, g.pitch, 1e-4f)
        assertEquals(14.25f * d, g.pitch, 1e-4f)
        for (k in -8 until 200) assertEquals(g.pitch, g.holeLeft(k + 1) - g.holeLeft(k), 1e-3f)
        // Each cell holds eight holes centred on its frame, so the run has no seam where two cells meet.
        for (i in 0 until 20) {
            val first = g.holeLeft(i * 8)
            val last = g.holeLeft(i * 8 + 7) + 7 * d
            assertEquals(g.frameLeft(i) - first, last - g.frameRight(i), 1e-3f)
        }
    }

    @Test
    fun theHolesInViewCoverTheViewport() {
        val viewport = 1080f
        for (scroll in listOf(0f, 13.7f, 299.25f, 1000f)) {
            val seen = g.holes(scroll, viewport)
            assertTrue(g.holeLeft(seen.first - 1) + 7 * d <= scroll)
            assertTrue(g.holeLeft(seen.last + 1) >= scroll + viewport)
        }
    }

    @Test
    fun theGaugeEndsOnTheLastLandedFramesRightEdge() {
        val order = (0 until 23).toList()
        for (n in 1..23) assertEquals(g.frameRight(n - 1), g.gaugeEnd(order, n.toFloat()), 1e-3f)
        assertEquals(g.frameLeft(0), g.gaugeEnd(order, 0f), 1e-3f)
        // Half way through a landing, half way from the last edge to the next.
        assertEquals((g.frameRight(4) + g.frameRight(5)) / 2, g.gaugeEnd(order, 5.5f), 1e-3f)
    }

    @Test
    fun theFlatFieldIsJumped() {
        // The flat-field third: the gauge goes from the second frame's edge straight to the fourth's.
        val order = listOf(0, 1, 3, 4)
        assertEquals(g.frameRight(1), g.gaugeEnd(order, 2f), 1e-3f)
        assertEquals(g.frameRight(3), g.gaugeEnd(order, 3f), 1e-3f)
    }

    @Test
    fun anEndBeyondTheViewportIsHeldToItsEdge() {
        val viewport = 1080f
        assertEquals(viewport, g.onScreen(g.frameRight(12), 0f, viewport), 0f)
        assertEquals(0f, g.onScreen(g.frameRight(2), g.scrollTo(8), viewport), 0f)
        assertEquals(g.frameRight(8) - g.scrollTo(7), g.onScreen(g.frameRight(8), g.scrollTo(7), viewport), 1e-3f)
        assertEquals(g.length(24) - viewport, g.maxScroll(24, viewport), 1e-3f)
        assertEquals(0f, g.maxScroll(2, viewport), 0f)
    }

    @Test
    fun theFramesInViewAreThoseTheViewportCuts() {
        assertEquals(0..2, g.frames(0f, 3 * 114 * d - 1, 24))
        // Frame seven laid at the pad, the end of frame six still in it.
        assertEquals(6..9, g.frames(g.scrollTo(7) + 1, 3 * 114 * d, 24))
    }
}
