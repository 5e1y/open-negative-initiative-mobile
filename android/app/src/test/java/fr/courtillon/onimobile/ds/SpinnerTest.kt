package fr.courtillon.onimobile.ds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The small wait's mark: its dashes lit by a count, its ring wound notch by notch. */
class SpinnerTest {
    @Test
    fun theDashesLightInTurn() {
        val n = DS.SpinnerStyle.dashes
        assertTrue((0 until n).all { dashLit(it, 0f) == 0f } && (0 until n).all { dashLit(it, 1f) == 1f })
        assertEquals(1f, dashLit(5, 0.5f), 0.001f)
        // Twin: the next one still waits.
        assertEquals(0f, dashLit(6, 0.5f), 0.001f)
    }

    @Test
    fun itWindsWholeNotchesAndRestsBetweenThem() {
        val notch = 360f / DS.SpinnerStyle.notches
        assertEquals(DS.SpinnerStyle.notches.toFloat(), wound(359.99f), 0.01f)
        assertEquals(wound(notch * 0.7f), wound(notch * 0.95f), 0.001f)
        // Twin: it does move at the notch's start.
        assertNotEquals(wound(0f), wound(notch * 0.3f), 0.1f)
    }
}
