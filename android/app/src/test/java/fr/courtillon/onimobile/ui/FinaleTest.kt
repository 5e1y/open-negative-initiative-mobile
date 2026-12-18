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
    fun theFrameAndTheStripCrossfadeTogetherBeforeTheEditor() {
        assertEquals(0f, Timeline.hero(0f), e)
        assertEquals(0.5f, Timeline.hero(f.crossMs / 2), e)
        assertEquals(1f, Timeline.fade(f.crossMs), e)
        assertEquals(Timeline.hero(f.crossMs / 3), Timeline.fade(f.crossMs / 3), e)
        assertEquals(f.crossMs, Timeline.readyAt(), e)
        assertTrue(Timeline.readyAt() <= Timeline.openAt(reduced = true))
        assertTrue(Timeline.openAt(reduced = true) < Timeline.openAt(reduced = false))
    }

    @Test
    fun theMarksLeaveOnTheirOwnSpan() {
        assertEquals(1f, Timeline.marks(0f), e)
        assertEquals(0f, Timeline.marks(f.fadeMs), e)
        assertEquals(1f, Timeline.held(f.heldMs), e)
    }
}
