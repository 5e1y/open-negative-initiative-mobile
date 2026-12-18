package fr.courtillon.onimobile.roll

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When the roll is offered the open photo's orientation, and how the strip's tiles turn to it. */
class OfferTest {
    @Test
    fun aRollIsOfferedOnceEnoughOfItStandsOtherwise() {
        assertTrue(offered(apart = 35, frames = 36))
        assertTrue(offered(apart = 2, frames = 3))
        // Too short a roll: one or two photos are turned by hand as fast.
        assertFalse(offered(apart = 2, frames = 2))
        assertFalse(offered(apart = 1, frames = 2))
        // One other photo standing otherwise is no roll to turn.
        assertFalse(offered(apart = 1, frames = 36))
        assertFalse(offered(apart = 0, frames = 36))
        // Once seen on this roll, never again.
        assertFalse(offered(apart = 35, frames = 36, seen = true))
    }

    @Test
    fun anOfferIsPendingUntilTakenOrTakenBack() {
        val offer = Offer(apart = 35, turns = 1, mirrored = false)
        assertTrue(offer.pending)
        assertFalse(offer.copy(turned = 35).pending)
        assertFalse(offer.copy(turned = 35, undone = "Orientation").pending)
    }

    @Test
    fun aTileTurnsTheWayTheEngineTurnsItsPhoto() {
        // The engine's quarter turn is counter-clockwise on the screen, whose degrees run clockwise.
        assertEquals(Turn(-90f, false), Turn.between(0, false, 1, false))
        assertEquals(Turn(-180f, false), Turn.between(0, false, 2, false))
        // Three quarters one way is one the other: the shorter way round.
        assertEquals(Turn(90f, false), Turn.between(0, false, 3, false))
        assertEquals(Turn(90f, false), Turn.between(1, false, 0, false))
        // Twin: a photo standing as its target does not move.
        assertEquals(Turn(0f, false), Turn.between(2, true, 2, true))
    }

    @Test
    fun aMirrorReversesTheTurnAndFlipsOnlyWhereItChanges() {
        // The mirror is laid on the turned picture, so under it the same quarter reads the other way.
        assertEquals(Turn(90f, false), Turn.between(0, true, 1, true))
        assertEquals(Turn(90f, true), Turn.between(0, false, 1, true))
        assertEquals(Turn(-90f, true), Turn.between(0, true, 1, false))
        assertTrue(Turn.between(0, false, 0, true).flipped)
    }

    @Test
    fun aTurnTakenBackIsItsInverse() {
        assertEquals(Turn(90f, false), Turn(-90f, false).back())
        // A flip then a turn is undone by the same flip then the same turn.
        assertEquals(Turn(90f, true), Turn(90f, true).back())
    }
}
