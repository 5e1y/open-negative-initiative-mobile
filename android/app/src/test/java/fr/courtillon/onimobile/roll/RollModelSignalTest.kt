package fr.courtillon.onimobile.roll

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.oni_mobile_ffi.Act
import uniffi.oni_mobile_ffi.Doing

/** The model's work signal on a virtual clock: when it shows, how long it holds, what drops it. */
@OptIn(ExperimentalCoroutinesApi::class)
class RollModelSignalTest {
    /** The signal driven by `asked`, as the model drives it, its showings counted. */
    private class Watched(val scope: TestScope) {
        val asked = MutableStateFlow(Work.NONE)
        var shown = false
        var episodes = 0
        val job = scope.launch {
            signal(asked, { scope.testScheduler.currentTime }) { on ->
                shown = on
                if (on) episodes++
            }
        }

        /** `work` asked now, then `ms` of the clock run. */
        fun ask(work: Work, ms: Long = 0) {
            asked.value = work
            scope.runCurrent()
            if (ms > 0) {
                scope.advanceTimeBy(ms)
                scope.runCurrent()
            }
        }
    }

    @Test
    fun workShorterThanTheWaitNeverSignals() = runTest {
        val w = Watched(this)
        w.ask(Work.UNDER_WAY, 250)
        w.ask(Work.NONE, 1000)
        assertFalse(w.shown)
        assertEquals(0, w.episodes)
        w.job.cancel()
    }

    @Test
    fun workAsLongAsTheWaitSignals() = runTest {
        val w = Watched(this)
        w.ask(Work.UNDER_WAY, 299)
        assertFalse(w.shown)
        w.ask(Work.UNDER_WAY, 1)
        assertTrue(w.shown)
        assertEquals(1, w.episodes)
        w.job.cancel()
    }

    @Test
    fun workEndingJustAfterTheSignalHoldsItItsWholeHold() = runTest {
        val w = Watched(this)
        w.ask(Work.UNDER_WAY, 300)
        assertTrue(w.shown)
        // The work ends 50 ms after the signal showed: it stays to 400 ms after it showed, then goes.
        w.ask(Work.UNDER_WAY, 50)
        w.ask(Work.NONE, 349)
        assertTrue(w.shown)
        w.ask(Work.NONE, 1)
        assertFalse(w.shown)
        assertEquals(1, w.episodes)
        w.job.cancel()
    }

    @Test
    fun aBlipWhileShownIsOneEpisode() = runTest {
        val w = Watched(this)
        w.ask(Work.UNDER_WAY, 500)
        // The work stops 50 ms and takes again: the signal holds through it, announced once.
        w.ask(Work.NONE, 50)
        w.ask(Work.UNDER_WAY, 1000)
        assertTrue(w.shown)
        assertEquals(1, w.episodes)
        w.job.cancel()
    }

    @Test
    fun beforeDropsItAtOnce() = runTest {
        val w = Watched(this)
        w.ask(Work.UNDER_WAY, 320)
        assertTrue(w.shown)
        w.ask(Work.HIDDEN)
        assertFalse(w.shown)
        w.job.cancel()
    }

    @Test
    fun releasingBeforeWithWorkStillUnderWayWaitsAgain() = runTest {
        val w = Watched(this)
        w.ask(Work.UNDER_WAY, 320)
        w.ask(Work.HIDDEN, 1000)
        w.ask(Work.UNDER_WAY, 299)
        assertFalse(w.shown)
        w.ask(Work.UNDER_WAY, 1)
        assertTrue(w.shown)
        assertEquals(2, w.episodes)
        w.job.cancel()
    }

    /** What the engine says stands between two of its steps, and leaves with the wait or as another photo's begins. */
    @Test
    fun theEnginesStepIsToldAsLongAsItsWait() = runTest {
        val asked = MutableStateFlow<Pair<Boolean, Int?>>(false to null)
        var engine: Doing? = Doing(Act.READING, 0u, 0u, emptyList(), null)
        var told: Doing? = null
        val job = launch { overhear(asked, { engine }) { told = it } }
        fun run(ms: Long = 200) { advanceTimeBy(ms); runCurrent() }
        run()
        // Twin: work no one waits on is not told.
        assertEquals(null, told)
        asked.value = true to 3
        run()
        assertEquals(Act.READING, told?.act)
        engine = null
        run()
        assertEquals(Act.READING, told?.act)
        asked.value = true to 4
        run()
        assertEquals(null, told)
        engine = Doing(Act.CONVERTING, 0u, 0u, emptyList(), null)
        run()
        assertEquals(Act.CONVERTING, told?.act)
        asked.value = false to null
        run()
        assertEquals(null, told)
        job.cancel()
    }
}
