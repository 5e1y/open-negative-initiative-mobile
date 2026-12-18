package fr.courtillon.onimobile.ds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** The film's perforations under a scrolling strip: one even row, whichever frame the scroll has reached. */
class RailPhaseTest {
    // A phone at three pixels a dp: a cell of 114 dp holding eight holes of 7 dp, 3 dp of padding before the first.
    private val cell = 342f
    private val pitch = cell / 8
    private val pad = 9f
    private val hole = 21f

    private fun row(first: Int, offset: Float) = (0 until 40).map { holeX(it, first, offset, cell, pad, pitch, hole) }

    @Test
    fun theFirstHoleStandsHalfAGapIntoTheFirstFrame() {
        // At rest the hole before the film's start is out of view; the next opens the first cell.
        val holes = row(0, 0f)
        assertEquals(pad + (pitch - hole) / 2 - pitch, holes[0], 0f)
        assertEquals(pad + (pitch - hole) / 2, holes[1], 0f)
    }

    /** Where the holes over frame `index` stand from its left edge, the strip scrolled by `scroll`. */
    private fun inFrame(index: Int, scroll: Float, pitch: Float): List<Float> {
        val first = (scroll / cell).toInt()
        val left = pad + index * cell - scroll
        return (0 until 80).map { holeX(it, first, scroll - first * cell, cell, pad, pitch, hole) - left }.filter { it >= 0 && it < cell }
    }

    @Test
    fun theHolesStayEvenAcrossAFramesEdge() {
        for (scroll in listOf(0f, cell - 1, cell, cell + 1, 2 * cell + 100)) {
            val first = (scroll / cell).toInt()
            row(first, scroll - first * cell).zipWithNext { a, b -> assertEquals(pitch, b - a, 0f) }
            // Every frame carries the same eight holes at the same places: no seam where one ends.
            assertEquals(8, inFrame(3, scroll, pitch).size)
            assertEquals(inFrame(3, scroll, pitch), inFrame(4, scroll, pitch))
            assertEquals(inFrame(3, 0f, pitch), inFrame(3, scroll, pitch))
        }
        // A frame's end and the next one's start are one place on the film.
        assertEquals(row(0, cell), row(1, 0f))
        // Twin: a pitch that does not divide the frame lays each frame's holes elsewhere.
        assertNotEquals(inFrame(3, 0f, 40f), inFrame(4, 0f, 40f))
    }

    @Test
    fun aPixelOfScrollMovesEveryHoleAPixel() {
        for (scroll in 0 until (2 * cell).toInt()) {
            val (first, next) = scroll / cell.toInt() to (scroll + 1) / cell.toInt()
            val before = row(first, scroll - first * cell)
            val after = row(next, scroll + 1 - next * cell)
            // The hole leaving on the left hands its place in the row to the next.
            val shift = if (after[0] > before[0]) 1 else 0
            for (k in 0 until 39 - shift) assertEquals(before[k + shift] - 1, after[k], 0f)
        }
    }
}
