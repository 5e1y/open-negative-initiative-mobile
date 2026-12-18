package fr.courtillon.onimobile.shots

import fr.courtillon.onimobile.ds.FakeTime
import fr.courtillon.onimobile.ds.RecordingActuator
import fr.courtillon.onimobile.ds.recording
import fr.courtillon.onimobile.roll.Told
import fr.courtillon.onimobile.ui.Hand
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The hand told of an undo or a redo: the column put away untaken, the dial the step moved made the hand's. */
class HandToldTest {
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val m by lazy { model(paparazzi.context) }
    private val time = FakeTime()

    @After
    fun after() = done()

    private fun hand() = Hand(m, recording(RecordingActuator(), time))

    @Test
    fun anUndoWhileListingPutsTheColumnAwayWithoutTakingItsRow() = alone {
        runTest {
            val hand = hand()
            val rows = hand.all()
            val moved = rows.drop(4).first { !it.keyed }
            m.pick(rows[0].id)
            hand.list()
            hand.at = 2f
            hand.told(Told.Moved(moved.id, keys = false, before = moved.control, redo = false, more = 0))
            assertFalse(hand.listing)
            assertEquals(moved.id, m.dial)
            assertTrue(hand.shown)
            assertTrue(hand.told is Told.Moved)
        }
    }

    @Test
    fun aWalkForgetsTheStepTold() = alone {
        runTest {
            val hand = hand()
            hand.told(Told.Named("Rotation", redo = false, more = 0))
            assertTrue(hand.told is Told.Named)
            hand.list()
            assertNull(hand.told)
        }
    }

    @Test
    fun eachStepToldRestartsTheReadout() = alone {
        runTest {
            val hand = hand()
            val d = hand.all().first { !it.keyed }
            val t = Told.Moved(d.id, keys = false, before = d.control, redo = false, more = 0)
            hand.told(t)
            val once = hand.lifted
            hand.told(t.copy(redo = true))
            assertEquals(once + 1, hand.lifted)
            assertEquals(true, hand.told?.redo)
        }
    }
}
