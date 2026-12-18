package fr.courtillon.onimobile.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import uniffi.oni_mobile_ffi.Control
import uniffi.oni_mobile_ffi.Idle
import uniffi.oni_mobile_ffi.Lit
import uniffi.oni_mobile_ffi.PrepareStep
import uniffi.oni_mobile_ffi.Readout

/** Where a block's idle reasons are said: once under its title, or under each row. */
class IdleTest {
    private val flat = Idle("Available with a flat-field", PrepareStep.FLAT_FIELD)
    private val sheet = Idle("Not on a contact sheet", null)

    private fun slider(idle: Boolean, why: Idle?) =
        Readout(null, "0", "", false, "0", true).let { Control.Slider("s", "S", 0.5f, 0.5f, listOf(), it, it, idle, why, listOf(), Lit.Level, null, true, false) }

    @Test
    fun aBlockIdleWholeForOneReasonSaysItOnce() {
        assertEquals(IdleNotes(flat, emptySet()), idleNotes(listOf(slider(true, flat), Control.Switch("w", "W", true, true, flat, true, false))))
    }

    @Test
    fun mixedReasonsAreSaidUnderEachRow() {
        assertEquals(IdleNotes(null, setOf(0, 1)), idleNotes(listOf(slider(true, flat), slider(true, sheet))))
    }

    @Test
    fun aLiveControlKeepsTheReasonsOnTheirRows() {
        assertEquals(IdleNotes(null, setOf(1)), idleNotes(listOf(slider(false, null), slider(true, flat))))
    }

    @Test
    fun aReasonOnALiveControlOrNoneAtAllSaysNothing() {
        assertEquals(IdleNotes(null, emptySet()), idleNotes(listOf(slider(false, flat), slider(true, null))))
        assertEquals(IdleNotes(null, emptySet()), idleNotes(emptyList()))
    }
}
