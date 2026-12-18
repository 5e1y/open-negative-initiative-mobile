package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.DS
import fr.courtillon.onimobile.ds.FakeTime
import fr.courtillon.onimobile.ds.Fine
import fr.courtillon.onimobile.ds.FineStyle
import fr.courtillon.onimobile.ds.RailStyle
import fr.courtillon.onimobile.ds.railDrift
import fr.courtillon.onimobile.ds.railLit
import fr.courtillon.onimobile.ds.railOvershoot
import fr.courtillon.onimobile.ds.railShift
import fr.courtillon.onimobile.roll.dialOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The turned dial's arithmetic: a rail's lean and give, fine mode's hysteresis, the row an idle one gives way to. */
class TurnTest {
    private val hold = DS.DialStyle.detentHold
    private val detent = DS.DialStyle.detent.value

    @Test
    fun aRailLeansWholeWhereItsDetentIsCrossed() {
        assertEquals(0f, railDrift(2f, 2, hold), 0f)
        assertEquals(1f, railDrift(2.5f + hold, 2, hold), 1e-6f)
        assertEquals(-1f, railDrift(1.5f - hold, 2, hold), 1e-6f)
        // Past the crossing it leans no further.
        assertEquals(1f, railDrift(9f, 2, hold), 0f)
        // Twin: half the way to the crossing is half the lean.
        assertEquals(0.5f, railDrift(2f + (0.5f + hold) / 2, 2, hold), 1e-6f)
    }

    @Test
    fun aRailGivesAShareOfThePushPastAnEndAndNoMoreThanItsMost() {
        assertEquals(0f, railOvershoot(0.4f, -1f, 2f, detent), 0f)
        assertEquals(detent * RailStyle.rubber, railOvershoot(3f, -1f, 2f, detent), 1e-4f)
        assertEquals(-detent * RailStyle.rubber / 2, railOvershoot(-1.5f, -1f, 2f, detent), 1e-4f)
        assertEquals(RailStyle.rubberMax.value, railOvershoot(40f, -1f, 2f, detent), 0f)
        assertEquals(-RailStyle.rubberMax.value, railOvershoot(-40f, -1f, 2f, detent), 0f)
    }

    @Test
    fun theRowGoesAgainstTheLeanTowardTheNeighbourOnThatSide() {
        // Leaning on, the next name 100 px away comes `follow` of the way; leaning back, the one before, 60 px away.
        assertEquals(-100f * RailStyle.follow, railShift(1f, 60f, 100f, 0f), 1e-4f)
        assertEquals(60f * RailStyle.follow, railShift(-1f, 60f, 100f, 0f), 1e-4f)
        // At an end no name is leaned to: the row only gives.
        assertEquals(-12f, railShift(1f, 60f, 0f, 12f), 1e-4f)
    }

    @Test
    fun theNameLeanedToRisesAsTheWellsOwnGives() {
        assertEquals(1f, railLit(1, 1, 0f), 0f)
        assertEquals(0f, railLit(2, 1, 0f), 0f)
        assertEquals(1f, railLit(2, 1, 1f), 0f)
        assertEquals(0f, railLit(0, 1, 1f), 0f)
        assertEquals(0.4f, railLit(0, 1, -0.4f), 1e-6f)
        // The well's own name, leaned off whole, is drawn at `far` of its size.
        val scale = RailStyle.near + (1f - RailStyle.near) * railLit(1, 1, 1f)
        assertEquals(RailStyle.far, scale, 1e-6f)
    }

    @Test
    fun fineModeIsEarnedByAHandSlowLongEnoughAndLeftOnlyPastItsWayOut() {
        val time = FakeTime()
        val fine = Fine { time.now }
        val slow = FineStyle.enter - 0.1f
        assertFalse(fine.feed(slow))
        time.advance(FineStyle.holdMs - 1)
        assertFalse(fine.feed(slow))
        time.advance(1)
        assertTrue(fine.feed(slow))
        // Between the way in and the way out it holds: no flicker.
        assertTrue(fine.feed((FineStyle.enter + FineStyle.leave) / 2))
        assertFalse(fine.feed(FineStyle.leave + 0.01f))
        // Twin: a quick move in the middle of a slow stretch starts the wait again.
        fine.reset()
        assertFalse(fine.feed(slow))
        time.advance(FineStyle.holdMs / 2)
        assertFalse(fine.feed(1f))
        time.advance(FineStyle.holdMs / 2)
        assertFalse(fine.feed(slow))
        time.advance(FineStyle.holdMs)
        assertTrue(fine.feed(slow))
    }

    @Test
    fun anIdleRowGivesWayToTheNearestTheHandCanTurn() {
        val idle = listOf(false, true, true, false, true, false)
        // A live row stands.
        assertEquals(3, nearestLive(idle, 3, 1))
        assertEquals(0, nearestLive(idle, 1, 1))
        assertEquals(3, nearestLive(idle, 2, -1))
        // As near either side, the one the walk heads to.
        assertEquals(5, nearestLive(idle, 4, 1))
        assertEquals(3, nearestLive(idle, 4, -1))
        // A column all idle keeps its row.
        assertEquals(1, nearestLive(listOf(true, true, true), 1, 1))
    }

    @Test
    fun aDialKeptForASlidersKeysIsTheSliders() {
        assertEquals("exposure", dialOf("exposure#keys"))
        assertEquals("exposure", dialOf("exposure"))
        assertEquals(null, dialOf(null))
    }
}
