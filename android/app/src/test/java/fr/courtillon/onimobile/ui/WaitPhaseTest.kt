package fr.courtillon.onimobile.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** A wait shows nothing for its grace, then the pressed thing works, then a Stop, then words. */
class WaitPhaseTest {
    @Test
    fun eachSignComesAtItsTime() {
        assertEquals(WaitPhase.NONE, waitPhase(0))
        assertEquals(WaitPhase.NONE, waitPhase(299))
        assertEquals(WaitPhase.SHOWN, waitPhase(300))
        assertEquals(WaitPhase.STOP, waitPhase(1000))
        assertEquals(WaitPhase.WORDS, waitPhase(1500))
        // Twin: a moment before each threshold is still the phase before it.
        assertEquals(WaitPhase.SHOWN, waitPhase(999))
        assertEquals(WaitPhase.STOP, waitPhase(1499))
    }
}
