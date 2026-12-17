package fr.courtillon.onimobile.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A split's seam across a photo laid from 100 to 1100 pixels, a tag needing 120 of them. */
class WipeTest {
    private fun wipe() = Wipe(100f, 1100f, 120f)

    @Test
    fun theSeamStaysOnThePhoto() {
        val w = wipe()
        assertEquals(100f, w.enter(40f))
        assertEquals(600f, w.move(600f))
        assertEquals(1100f, w.move(1500f))
        assertEquals(100f, w.move(-20f))
    }

    @Test
    fun aSlideLeaningSidewaysPastTheSlopSplits() {
        assertTrue(Wipe.dominant(20f, 10f, 16f))
        assertTrue(Wipe.dominant(-20f, 10f, 16f))
        // Short of the slop, upright, or at the diagonal: no split.
        assertFalse(Wipe.dominant(12f, 2f, 16f))
        assertFalse(Wipe.dominant(4f, 30f, 16f))
        assertFalse(Wipe.dominant(20f, 15f, 16f))
    }

    @Test
    fun eachSideIsArrivedAtOnceUntilTheSeamIsBack() {
        val w = wipe()
        w.enter(600f)
        assertNull(w.arrived())
        w.move(100f)
        assertEquals(Wipe.Edge.LEFT, w.arrived())
        assertNull(w.arrived())
        // Pressed on past it, and nudged back less than a hundredth of the width: still the one arrival.
        w.move(50f)
        w.move(105f)
        w.move(100f)
        assertNull(w.arrived())
        // Back a hundredth of the width, the side is felt again.
        w.move(110f)
        w.move(100f)
        assertEquals(Wipe.Edge.LEFT, w.arrived())
        w.move(1100f)
        assertEquals(Wipe.Edge.RIGHT, w.arrived())
        w.move(2000f)
        assertNull(w.arrived())
    }

    @Test
    fun aSplitOpenedOnASideHasNotArrivedThere() {
        val w = wipe()
        w.enter(1200f)
        w.move(1100f)
        assertNull(w.arrived())
    }

    @Test
    fun aTagGivesWayWhereItsSideRunsShort() {
        val w = wipe()
        w.enter(600f)
        assertEquals(true to true, w.labels())
        w.move(200f)
        assertEquals(false to true, w.labels())
        w.move(1000f)
        assertEquals(true to false, w.labels())
    }
}
