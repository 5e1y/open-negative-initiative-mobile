package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.DS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

/** The carousel's window: the rows it composes and the ink it gives them. */
class CarouselTest {
    private val st = DS.DialStyle

    @Test
    fun theWindowComposesOnlyTheRowsNearItClampedAtTheRollsEnds() {
        for (size in listOf(1, 2, 5, 9, 12, 41)) for (lit in 0 until size) {
            val rows = composed(lit, size)
            assertTrue(rows.count() <= st.window + 2 * st.spare)
            assertTrue(rows.first >= 0 && rows.last <= size - 1)
            assertTrue(lit in rows)
        }
        assertEquals(0..4, composed(0, 41))
        assertEquals(36..40, composed(40, 41))
        assertEquals(16..24, composed(20, 41))
        // Twin: a short roll composes all of it, none past its ends.
        assertEquals(0..2, composed(1, 3))
    }

    @Test
    fun everyRowWithInkIsComposedWhereverTheColumnStands() {
        val size = 41
        var at = 0f
        while (at <= size - 1) {
            val rows = composed(at.roundToInt(), size)
            for (i in 0 until size) if (inkAt(i - at) > 0f) assertTrue("row $i at $at", i in rows)
            at += 0.05f
        }
    }

    @Test
    fun theInkTableIsMetContinuouslyAndEndsAtNothing() {
        st.ink.forEachIndexed { i, v -> assertEquals(v, inkAt(i.toFloat()), 1e-6f) }
        assertEquals(inkAt(1.5f), inkAt(-1.5f), 0f)
        assertEquals((st.ink[0] + st.ink[1]) / 2, inkAt(0.5f), 1e-6f)
        assertEquals(0f, inkAt(st.ink.size.toFloat()), 0f)
        assertEquals(0f, inkAt(st.ink.size + 2.5f), 0f)
        // Continuous and falling: no step between two near distances, never darker further out.
        var f = 0f
        val d = 1e-3f
        while (f < st.ink.size + 1f) {
            assertTrue(abs(inkAt(f + d) - inkAt(f)) < 2e-3f)
            assertTrue(inkAt(f + d) <= inkAt(f))
            f += d
        }
    }
}
