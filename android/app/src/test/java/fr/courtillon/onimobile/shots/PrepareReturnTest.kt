package fr.courtillon.onimobile.shots

import androidx.compose.runtime.snapshots.Snapshot
import fr.courtillon.onimobile.roll.Step
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.PrepareStep

/** Prepare opened from an idle control's reason, and the editor it comes back to. */
class PrepareReturnTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    /** `body` in a snapshot of its own, dropped once it ends, so no state posts news to a session that renders nothing. */
    private fun alone(body: () -> Unit) {
        val own = Snapshot.takeMutableSnapshot()
        try {
            own.enter(body)
        } finally {
            own.dispose()
        }
    }

    @Test
    fun leftAtTheFlatFieldItComesBackOnTheControlsBlockOpen() = alone {
        m.blocks = idleBlocks(french = true)
        m.folded = setOf("Flat-field")
        m.startPrepare(at = PrepareStep.FLAT_FIELD, back = "flat.tint")
        assertEquals(PrepareStep.FLAT_FIELD, m.prepareAt)
        // The film step as toFilm lays it for a roll already open: its coroutine is held in the shots.
        m.prep.again = true
        m.step = Step.FILM
        m.leaveFilm()
        assertEquals(Step.EDITOR, m.step)
        assertTrue(m.panelOpen)
        assertEquals("flat.tint", m.returnTo)
        assertNull(m.prepareAt)
        assertFalse("Flat-field" in m.folded)
    }

    @Test
    fun openedForNoControlItComesBackWithThePanelClosed() = alone {
        m.panelOpen = true
        m.startPrepare()
        // The film step as toFilm lays it for a roll already open: its coroutine is held in the shots.
        m.prep.again = true
        m.step = Step.FILM
        m.leaveFilm()
        assertEquals(Step.EDITOR, m.step)
        assertFalse(m.panelOpen)
        assertNull(m.returnTo)
    }
}
