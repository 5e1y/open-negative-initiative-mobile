package fr.courtillon.onimobile.ui

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.snapshots.Snapshot
import fr.courtillon.onimobile.ds.FakeTime
import fr.courtillon.onimobile.ds.PullStyle
import fr.courtillon.onimobile.ds.RecordingActuator
import fr.courtillon.onimobile.ds.Word
import fr.courtillon.onimobile.ds.recording
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sheet's lift: the rest a release chooses, by how far the pull went and how fast it was let go. */
class LiftTest {
    /** A screen's frames, each a sixtieth of a second after the last, as fast as the spring asks for them. */
    private class Frames : MonotonicFrameClock {
        private var nanos = 0L

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            nanos += 16_666_667L
            return onFrame(nanos)
        }
    }

    /** `body` in a snapshot of its own, dropped once it ends: the lift's states reach no screen another test laid. */
    private fun <T> alone(body: () -> T): T {
        val own = Snapshot.takeMutableSnapshot()
        try {
            return own.enter(body)
        } finally {
            own.dispose()
        }
    }

    /** A sheet a thousand pixels tall on a screen of one pixel a dp. */
    private fun lift(from: Rest = Rest.CLOSED) = Lift(from, { PullStyle.fling.value }).apply { span(WAY) }

    /** Where the sheet rests once a pull from closed is let go at `share` of its way, `speed` pixels a second up. */
    private fun released(share: Float, speed: Float): Rest? = alone {
        val lift = lift()
        lift.drag(share * WAY)
        assertEquals(null, lift.rest)
        runBlocking(Frames()) { lift.settle(speed) }
        lift.rest
    }

    @Test
    fun aSlowReleaseOpensPastTheShareAndFallsBackShortOfIt() {
        assertEquals(Rest.CLOSED, released(0.25f, 0f))
        assertEquals(Rest.OPEN, released(0.35f, 0f))
        // Twin: the share is the token's, so the two releases stand either side of it.
        assertTrue(0.25f < PullStyle.share && PullStyle.share < 0.35f)
    }

    @Test
    fun aFlickOpensFromAnywhere() {
        assertEquals(Rest.OPEN, released(0.1f, 900f))
        // Twins: the same pull let go under the flick's speed falls back, and a flick down closes a sheet nearly up.
        assertEquals(Rest.CLOSED, released(0.1f, 700f))
        assertEquals(Rest.CLOSED, released(0.9f, -900f))
    }

    @Test
    fun theSheetStandsWhereItsLiftIs() = alone {
        val lift = lift()
        assertEquals(0f, lift.offset)
        assertFalse(lift.shown)
        assertTrue(lift.settled)
        lift.drag(0.1f * WAY)
        assertEquals(0.1f, lift.share, 1e-6f)
        assertTrue(lift.shown)
        assertFalse(lift.settled)
        runBlocking(Frames()) { lift.go(Rest.OPEN) }
        assertEquals(WAY, lift.offset)
        assertEquals(Rest.OPEN, lift.rest)
        runBlocking(Frames()) { lift.go(Rest.CLOSED) }
        assertFalse(lift.shown)
    }

    @Test
    fun aSheetLaidOpenStartsWhereItsPictureAsks() = alone {
        val lift = Lift(Rest.OPEN, { PullStyle.fling.value }, start = 0.5f)
        // Before its way is known it shows, so one pass lays it.
        assertTrue(lift.shown)
        lift.span(WAY)
        assertEquals(WAY / 2, lift.offset)
        assertTrue(lift.shown)
        // A way laid again leaves it where the hand has it.
        lift.span(WAY)
        assertEquals(WAY / 2, lift.offset)
    }

    @Test
    fun onItsSideAMoveLandsAtOnce() = alone {
        val lift = Lift(Rest.CLOSED, { PullStyle.fling.value })
        lift.span(null)
        // No frame is given: a spring would wait for one for ever.
        runBlocking { lift.go(Rest.OPEN) }
        assertTrue(lift.shown)
        runBlocking { lift.go(Rest.CLOSED) }
        assertFalse(lift.shown)
        // Upright again, the sheet it left open stands open.
        runBlocking { lift.go(Rest.OPEN) }
        lift.span(WAY)
        assertEquals(WAY, lift.offset)
    }

    @Test
    fun aPullHoldsWhereItWouldOpenAndTicksAsItLandsOpen() {
        val heard = RecordingActuator()
        val time = FakeTime()
        val felt = PullFelt(recording(heard, time))
        fun at(pulled: Boolean, share: Float, rest: Rest?) {
            time.advance(100)
            felt.at(pulled, share, rest)
        }
        at(true, 0f, null)
        at(true, 0.2f, null)
        at(true, 0.31f, null)
        at(true, 0.5f, null)
        assertEquals(listOf(Word.HOLD), heard.words)
        // Fallen back under the share, it holds again as it comes back up.
        at(true, 0.2f, null)
        at(true, 0.4f, null)
        assertEquals(listOf(Word.HOLD, Word.HOLD), heard.words)
        at(false, 0.6f, null)
        at(false, 1f, Rest.OPEN)
        at(false, 1f, Rest.OPEN)
        assertEquals(listOf(Word.HOLD, Word.HOLD, Word.TICK), heard.words)
    }

    @Test
    fun aKeyOrAPullThatFallsBackSaysNothing() {
        val heard = RecordingActuator()
        val time = FakeTime()
        val felt = PullFelt(recording(heard, time))
        fun at(pulled: Boolean, share: Float, rest: Rest?) {
            time.advance(100)
            felt.at(pulled, share, rest)
        }
        // A key: the sheet rises and lands with no hand on the band.
        at(false, 0f, Rest.CLOSED)
        at(false, 0.5f, null)
        at(false, 1f, Rest.OPEN)
        // A pull let go short of the share.
        at(true, 0.1f, null)
        at(false, 0.05f, null)
        at(false, 0f, Rest.CLOSED)
        // A pull begun on a sheet already past the share, drawn down and closed.
        at(true, 1f, null)
        at(true, 0.1f, null)
        at(false, 0f, Rest.CLOSED)
        assertEquals(emptyList<Word>(), heard.words)
    }

    private companion object {
        const val WAY = 1000f
    }
}
