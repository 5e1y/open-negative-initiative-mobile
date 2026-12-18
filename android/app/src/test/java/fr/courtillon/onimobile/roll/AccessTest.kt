package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessTest {
    @Test
    fun aPickWithoutAccessSendsThePersonAway() = alone {
        val s = asked(AccessState(), PICK)
        assertEquals(Phase.AWAY, s.phase)
        assertEquals(PICK, s.pending)
    }

    @Test
    fun comingBackWithoutItRefusesAndKeepsWhatWasAsked() = alone {
        val (s, run) = resumed(asked(AccessState(), "/r"), granted = false)
        assertEquals(Phase.REFUSED, s.phase)
        assertEquals("/r", s.pending)
        assertNull(run)
        // Twin: never asked, nothing is refused.
        assertEquals(Phase.UNASKED, resumed(AccessState(), granted = false).first.phase)
    }

    @Test
    fun theSheetSetAsideKeepsWhatWasAsked() = alone {
        val s = dismissed(lost(asked(AccessState(), "/r"), "/r"))
        assertEquals(Phase.REFUSED, s.phase)
        assertEquals("/r", s.pending)
        assertNull(s.lost)
    }

    @Test
    fun accessGivenRunsWhatWasAskedOnce() = alone {
        val (s, run) = resumed(resumed(asked(AccessState(), PICK), false).first, granted = true)
        assertEquals(Phase.GRANTED, s.phase)
        assertEquals(PICK, run)
        assertTrue(s.justGranted)
        val (again, twice) = resumed(s, granted = true)
        assertNull(twice)
        assertFalse(settled(again).justGranted)
        // Given without being asked here, at a launch: nothing runs, no check is drawn.
        val (cold, none) = resumed(AccessState(), granted = true)
        assertNull(none)
        assertFalse(cold.justGranted)
    }

    @Test
    fun accessTakenBackIsRefused() = alone {
        assertEquals(Phase.REFUSED, revoked(AccessState(Phase.GRANTED)).phase)
        assertEquals(Phase.REFUSED, resumed(AccessState(Phase.GRANTED), granted = false).first.phase)
    }

    @Test
    fun theListShownSurvives() = alone {
        val s = asked(AccessState(), PICK, listed = true)
        assertTrue(resumed(s, false).first.listed)
        assertTrue(asked(dismissed(s), "/r").listed)
    }
}
