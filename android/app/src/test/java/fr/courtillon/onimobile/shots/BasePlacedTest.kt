package fr.courtillon.onimobile.shots

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import fr.courtillon.onimobile.roll.Effect
import fr.courtillon.onimobile.ui.ToolsState
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uniffi.oni_mobile_ffi.ScanPoint

/** The black's point let go frees the hand before the engine has read a thing: no job runs here, so nothing waits on one. */
class BasePlacedTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }

    @After
    fun after() = done()

    /** The point laid where the engine showed the black, `found` on the scan. */
    private fun place(found: ScanPoint = ScanPoint(0.5, 0.5), turns: UInt = 0u) = runBlocking {
        m.photo = m.photo?.copy(baseShown = found, quarterTurns = turns)
        m.placePoint()
    }

    private fun placed() {
        place()
        m.aimPoint(Offset(300f, 200f), Size(900f, 600f))
    }

    @Test
    fun letGoItGoesAtOnce() {
        placed()
        m.dragPoint(Offset(0.1f, 0f))
        m.dropPoint()
        assertNull(m.basePoint)
        assertTrue(m.loupe!!.leaving && m.loupe!!.committed)
        assertTrue(m.basing)
        assertEquals(1, m.basePicked)
        // Its tool put down after it, and a second lift, lay nothing more.
        m.cancelPoint()
        m.dropPoint()
        assertEquals(1, m.basePicked)
    }

    /** Found by the engine, the bare film has the point on it, turned with its photo. */
    @Test
    fun itStandsWhereTheBareFilmWasFound() {
        place(ScanPoint(0.25, 0.5), turns = 2u)
        assertEquals(Offset(0.75f, 0.5f), m.basePoint)
    }

    /** Confirmed where it stood, a black already laid is left as it is; still asked, it is laid there. */
    @Test
    fun unmovedOverABlackLaidItReadsNothing() {
        m.photo = m.photo?.copy(awaitingBase = false)
        placed()
        m.dropPoint()
        assertNull(m.basePoint)
        assertEquals(0, m.basePicked)
        m.photo = m.photo?.copy(awaitingBase = true)
        placed()
        m.dropPoint()
        assertEquals(1, m.basePicked)
    }

    /** Twin: put down or flicked away, nothing is laid. */
    @Test
    fun putDownOrPassedItLaysNothing() {
        placed()
        m.cancelPoint()
        assertNull(m.basePoint)
        assertFalse(m.loupe!!.committed)
        placed()
        m.passPoint(Offset(0.5f, 0.5f))
        assertNull(m.basePoint)
        assertEquals(0, m.basePicked)
        assertFalse(m.basing)
    }

    @Test
    fun flickedWhileTheBaseIsAskedItWaitsWhereItStood() {
        m.photo = m.photo?.copy(awaitingBase = true)
        placed()
        m.dragPoint(Offset(0.3f, 0f))
        m.passPoint(Offset(0.5f, 0.5f))
        assertEquals(Offset(0.5f, 0.5f), m.basePoint)
        assertEquals(0, m.basePicked)
    }

    @Test
    fun laidItsToolGoesAPhotoAloneLedOnToItsFilm() {
        val tools = ToolsState(LazyListState(), mutableStateMapOf())
        for (alone in listOf(false, true)) {
            tools.onRoll = Effect.Base
            tools.raised = true
            tools.based(alone)
            assertEquals(Effect.Stock.takeIf { alone }, tools.onRoll)
            assertEquals(alone, tools.raised)
        }
    }
}
