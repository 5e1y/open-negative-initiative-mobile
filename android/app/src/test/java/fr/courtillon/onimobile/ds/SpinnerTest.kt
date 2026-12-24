package fr.courtillon.onimobile.ds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The small wait's mark: its dashes lit by a count, one movement run out before the next. */
class SpinnerTest {
    @Test
    fun theDashesLightInTurn() {
        val n = DS.SpinnerStyle.dashes
        assertTrue((0 until n).all { dashLit(it, 0f) == 0f } && (0 until n).all { dashLit(it, 1f) == 1f })
        assertEquals(1f, dashLit(5, 0.5f), 0.001f)
        // Twin: the next one still waits.
        assertEquals(0f, dashLit(6, 0.5f), 0.001f)
    }

    /** Another step asked midway: the movement goes to its end, sooner, and the next one starts from the mark at rest. */
    @Test
    fun aMovementEndsBeforeTheNext() {
        fun runs(asked: MarkMove): Pair<Int, Float> {
            val clock = MarkClock(MarkMove.FILM, false)
            repeat(30) { clock.step(FRAME, MarkMove.FILM, false) }
            var frames = 0
            var last = clock.at
            while (clock.at >= last) {
                last = clock.at
                clock.step(FRAME, asked, false)
                frames++
            }
            assertEquals(asked, clock.move)
            return frames to clock.at
        }
        val (hurried, starts) = runs(MarkMove.PAGE)
        assertEquals(0f, starts, 0f)
        val (whole, _) = runs(MarkMove.FILM)
        assertTrue("$hurried frames against $whole", hurried < whole / 3 + 1)
    }

    /** A count begun on a mark already moving waits for its cycle's end, then puts the light out slowly. */
    @Test
    fun aCountTakesTheRingAtRest() {
        val clock = MarkClock(MarkMove.METER, false)
        clock.step(FRAME, MarkMove.METER, true)
        assertFalse(clock.counted)
        while (!clock.counted) clock.step(FRAME, MarkMove.METER, true)
        assertEquals(0f, clock.at, 0f)
        assertEquals(0f, clock.dimmed, 0f)
        repeat(30) { clock.step(FRAME, MarkMove.METER, true) }
        assertEquals(1f, clock.dimmed, 0f)
    }

    /** It comes in past its size, then lies at it. */
    @Test
    fun itComesOnASpring() {
        assertEquals(DS.SpinnerStyle.comeFrom, markCome(0f), 0.001f)
        assertTrue((0..60).maxOf { markCome(it * FRAME) } > 1.05f)
        assertEquals(1f, markCome(1.5f), 0.001f)
    }

    private companion object {
        const val FRAME = 1f / 60
    }
}
