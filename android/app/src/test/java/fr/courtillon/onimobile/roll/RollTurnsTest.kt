package fr.courtillon.onimobile.roll

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RollTurnsTest {
    @Test
    fun aLateCompletionOfRollAIsStaleOnceRollBOpens() {
        val turns = RollTurns()
        val a = turns.open()
        val photoOfA = a
        val b = turns.open()
        // Roll A's photo open lands after B was asked: it must not touch B's photo or panel.
        assertFalse(turns.fresh(photoOfA))
        assertTrue(turns.fresh(b))
    }

    @Test
    fun anAbandonedRestoreIsStaleToo() {
        val turns = RollTurns()
        val restore = turns.open()
        turns.open()
        assertFalse(turns.fresh(restore))
    }
}
