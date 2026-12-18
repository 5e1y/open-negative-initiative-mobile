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
    fun eachSlotWipesItsOwnSpanAfterTheOneLeftOfIt() {
        assertEquals(0f, Timeline.wipe(0f, 0), e)
        assertEquals(1f, Timeline.wipe(f.wipeMs, 0), e)
        // The second frame has not begun when the first is a stagger in; it ends a stagger after the first.
        assertEquals(0f, Timeline.wipe(f.staggerMs, 1), e)
        assertTrue(Timeline.wipe(f.staggerMs, 0) > 0f)
        assertEquals(1f, Timeline.wipe(f.staggerMs + f.wipeMs, 1), e)
        assertTrue(Timeline.wipe(f.wipeMs, 1) < 1f)
        // Eased: past halfway by mid-span, and never back.
        assertTrue(Timeline.wipe(f.wipeMs / 2, 0) > 0.5f)
        val steps = (0..40).map { Timeline.wipe(it * 10f, 2) }
        assertEquals(steps.sorted(), steps)
        // A frame out of view has already switched.
        assertEquals(1f, Timeline.wipe(0f, -1), e)
    }

    @Test
    fun theCascadeEndsAsItsLastFrameIsWiped() {
        assertEquals(0f, Timeline.cascadeEnd(0), e)
        assertEquals(f.wipeMs, Timeline.cascadeEnd(1), e)
        assertEquals(3 * f.staggerMs + f.wipeMs, Timeline.cascadeEnd(4), e)
        assertEquals(1f, Timeline.wipe(Timeline.cascadeEnd(4), 3), e)
        assertTrue(Timeline.wipe(Timeline.cascadeEnd(4) - 1f, 3) < 1f)
        // The ready moment waits for the big frame too, and the editor comes after it.
        assertEquals(f.heroMs, Timeline.readyAt(1, plain = false), e)
        assertEquals(Timeline.cascadeEnd(5), Timeline.readyAt(5, plain = false), e)
        assertTrue(Timeline.readyAt(5, plain = false) < Timeline.openAt(reduced = false))
    }

    @Test
    fun reducedMotionIsOneCrossfadeAndAnEarlierEditor() {
        assertEquals(f.reducedMs, Timeline.readyAt(5, plain = true), e)
        assertEquals(f.reducedOpenMs, Timeline.openAt(reduced = true), e)
        assertEquals(f.totalMs, Timeline.openAt(reduced = false), e)
        assertEquals(1f, Timeline.hero(f.reducedMs, plain = true), e)
        assertEquals(0.5f, Timeline.fade(f.reducedMs / 2), e)
        // No spring: the check is whole from the start.
        assertEquals(1f, Timeline.checkIn(0f, reduced = true), e)
    }

    @Test
    fun theCheckSpringsInFromItsScaleAndSettles() {
        assertEquals(f.checkFrom, Timeline.checkIn(0f, reduced = false), e)
        // Underdamped: it overshoots once, then rests at its size.
        val peak = (0..60).maxOf { Timeline.checkIn(it * 10f, reduced = false) }
        assertTrue(peak > 1f && peak < 1.1f)
        assertEquals(1f, Timeline.checkIn(f.totalMs, reduced = false), 1e-3f)
    }

    @Test
    fun theMarksAndTheTotalLeaveOnTheirOwnSpans() {
        assertEquals(1f, Timeline.fadeOut(0f), e)
        assertEquals(0f, Timeline.fadeOut(f.fadeMs), e)
        assertEquals(1f, Timeline.totalOut(f.totalOutMs, plain = false), e)
        assertEquals(0.5f, Timeline.hero(f.heroMs / 2, plain = false), e)
        assertEquals(1f, Timeline.eyebrow(f.eyebrowMs), e)
    }
}
