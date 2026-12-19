package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.DS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The finale's timeline read at chosen moments: each element's progress from the one clock. */
class FinaleTest {
    private val f = DS.FinaleStyle
    private val e = 1e-4f

    @Test
    fun theStripDevelopsLeftToRight() {
        assertEquals(0f, Timeline.fade(0f, 0), e)
        assertTrue(Timeline.fade(f.crossMs / 2, 0) > 0.5f)
        assertTrue(Timeline.fade(f.crossMs / 2, 0) > Timeline.fade(f.crossMs / 2, 3))
        assertEquals(Timeline.fade(f.crossMs, 50), Timeline.fade(f.crossMs, 8), e)
        assertEquals(1f, Timeline.fade(Timeline.readyAt(), 50), e)
    }

    @Test
    fun readyIsHeldBeforeTheEditorAndReducedIsOneCrossfade() {
        assertTrue(Timeline.openAt(reduced = false) - Timeline.readyAt() >= f.holdMs)
        assertEquals(Timeline.fade(f.crossMs / 3, 0, reduced = true), Timeline.fade(f.crossMs / 3, 5, reduced = true), e)
        assertTrue(Timeline.openAt(reduced = true) < Timeline.openAt(reduced = false))
    }

    @Test
    fun stopLeavesOnItsOwnSpan() {
        assertEquals(1f, Timeline.marks(0f), e)
        assertEquals(0f, Timeline.marks(f.fadeMs), e)
        assertEquals(1f, Timeline.held(f.heldMs), e)
    }
}
