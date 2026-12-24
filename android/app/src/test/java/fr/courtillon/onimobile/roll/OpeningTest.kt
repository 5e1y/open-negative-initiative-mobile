package fr.courtillon.onimobile.roll

import fr.courtillon.onimobile.shots.alone
import fr.courtillon.onimobile.shots.done
import fr.courtillon.onimobile.shots.model
import fr.courtillon.onimobile.shots.paparazzi
import fr.courtillon.onimobile.shots.roll
import fr.courtillon.onimobile.shots.rollFolders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** An open stopped while the engine reads: its late result is dropped, and nothing of the last roll is left to peek at. */
@OptIn(ExperimentalCoroutinesApi::class)
class OpeningTest {
    // Only for layoutlib's context: nothing is rendered.
    @get:Rule
    val paparazzi = paparazzi("fr")

    private val main = StandardTestDispatcher()

    @After
    fun after() = done()

    /** The model on Home, its engine's read of a folder held at a gate until `gate` opens; `asked` once it began. */
    private fun opening(gate: CountDownLatch, asked: CountDownLatch, read: () -> uniffi.oni_mobile_ffi.Roll): RollModel {
        val m = model(paparazzi.context, step = Step.HOME)
        Dispatchers.setMain(main)
        m.reader = {
            asked.countDown()
            gate.await()
            read()
        }
        return m
    }

    /** Main's queue run until the engine's read begins: the folder is first looked at off the main thread. */
    private fun began(asked: CountDownLatch) {
        val until = System.currentTimeMillis() + 5_000
        while (asked.count > 0 && System.currentTimeMillis() < until) {
            main.scheduler.advanceUntilIdle()
            asked.await(5, TimeUnit.MILLISECONDS)
        }
        assertEquals(0L, asked.count)
    }

    /** Main's queue run until `job` ends, the engine's thread answering meanwhile. */
    private fun settle(job: Job) {
        val until = System.currentTimeMillis() + 5_000
        while (!job.isCompleted && System.currentTimeMillis() < until) {
            main.scheduler.advanceUntilIdle()
            Thread.sleep(5)
        }
        assertTrue(job.isCompleted)
    }

    @Test
    fun aStoppedOpenDropsItsLateResultAndClearsTheRoll() = alone {
        val (gate, asked) = CountDownLatch(1) to CountDownLatch(1)
        val m = opening(gate, asked) { roll() }
        val left = m.folder
        val job = m.openRoll(rollFolders()[1], From.HERO)
        assertEquals(From.HERO, m.opening?.from)
        began(asked)
        m.cancelOpen()
        assertNull(m.opening)
        assertFalse(m.busy)
        // The engine may hold the other roll already: a tap on the last one reads it again, at once.
        assertFalse(m.holds(left!!))
        gate.countDown()
        settle(job)
        assertTrue(job.isCancelled)
        // The engine read the other roll all the same: the last one's roll and photo are not shown as still open.
        assertNull(m.roll)
        assertNull(m.photo)
        assertEquals(left, m.folder)
        assertEquals(Step.HOME, m.step)
        assertNull(m.trouble)
    }

    @Test
    fun anOpenNotStoppedHasItsResultApplied() = alone {
        // Twin: the same read, not stopped, is taken; a folder with no photo leaves its slip, nothing said.
        val (gate, asked) = CountDownLatch(1) to CountDownLatch(1)
        val m = opening(gate, asked) { roll().copy(photos = emptyList(), prepared = emptyList()) }
        val job = m.openRoll(rollFolders()[1], From.HERO)
        began(asked)
        gate.countDown()
        settle(job)
        assertFalse(job.isCancelled)
        assertNotNull(m.roll)
        assertTrue(m.slip is Slip.Nothing)
        assertEquals(From.HERO, m.slip?.from)
        assertNull(m.trouble)
        assertNull(m.opening)
        assertFalse(m.busy)
    }

    @Test
    fun aLaunchWithNoSnapshotWaitsOnItsPile() = alone {
        val (gate, asked) = CountDownLatch(1) to CountDownLatch(1)
        val m = opening(gate, asked) { roll() }
        val path = rollFolders()[1]
        val job = m.openRoll(path)
        // Its wait is drawn on the pile it opens, as a tap there would draw it, and Back stops it.
        assertEquals(path, m.opening?.path)
        assertTrue(m.opening?.from == From.HERO || m.opening?.from == From.CARD)
        m.cancelOpen()
        gate.countDown()
        settle(job)
        // Twin: a launch standing on its snapshot shows the roll itself, no wait on Home.
        val kept = opening(CountDownLatch(0), CountDownLatch(1)) { roll() }
        val again = kept.openRoll(path, keep = true)
        assertNull(kept.opening)
        kept.cancelOpen()
        settle(again)
    }
}
